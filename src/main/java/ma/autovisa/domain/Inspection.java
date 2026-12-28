package ma.autovisa.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ma.autovisa.error.ForbiddenTransitionException;
import ma.autovisa.error.InvalidInputException;

/**
 * Inspection file, guardian of the regulatory path. Every operation goes through
 * {@link #require}; no setter allows a state or a verdict to be set directly.
 */
public class Inspection {
    private final long number;
    private final Vehicle vehicle;
    private final Lane lane;
    private final LocalDateTime openedAt;
    private final List<Report> reports = new ArrayList<>();
    private Inspector inspector;
    private InspectionState state;
    private String endReason;

    private Inspection(long number, Vehicle vehicle, Inspector inspector, Lane lane, LocalDateTime openedAt,
                       InspectionState state, String endReason) {
        this.number = number;
        this.vehicle = vehicle;
        this.inspector = inspector;
        this.lane = lane;
        this.openedAt = openedAt;
        this.state = state;
        this.endReason = endReason;
    }

    /** Opens a new inspection; its report is born with it. */
    public static Inspection open(long number, Vehicle vehicle, Inspector inspector, Lane lane, LocalDateTime when) {
        Inspection inspection = new Inspection(number, vehicle, inspector, lane, when, InspectionState.OPEN, null);
        inspection.reports.add(new Report(inspection, 1));
        return inspection;
    }

    // ----- operations of the path

    public ReportLine record(Checkpoint point, Finding finding, Inspector author, Device device, LocalDateTime when) {
        require(Operation.RECORD);
        if (!pointsToCheck().contains(point))
            throw new InvalidInputException("“" + point.label() + "” is not one of the points to check for this inspection.");
        ReportLine line = currentReport().addLine(point, finding, author, device, when);
        state = InspectionState.IN_PROGRESS;
        return line;
    }

    /**
     * Applies the category's rule, seals the report, updates the vehicle and the inspector's counter,
     * and draws up the invoice. The verdict is never a parameter: it is computed.
     */
    public Invoice close(long invoiceNumber, LocalDateTime when) {
        require(Operation.CLOSE);
        List<Checkpoint> remaining = remainingPoints();
        if (!remaining.isEmpty())
            throw new ForbiddenTransitionException("Cannot close: still to be checked: "
                    + String.join(", ", remaining.stream().map(Checkpoint::label).toList()) + ".");
        Report report = currentReport();
        VerdictResult result = vehicle.verdictRule().apply(consolidatedLines());
        if (report.round() > 1 && result.verdict() == Verdict.RETEST)
            result = new VerdictResult(Verdict.FAIL, result.immobilised(), result.reason() + " after retest");
        report.seal(result, when);
        state = InspectionState.after(result.verdict());
        vehicle.updateValidity(result.verdict(), when.toLocalDate());
        inspector.countInspection();
        return bill(invoiceNumber, report, when);
    }

    private Invoice bill(long invoiceNumber, Report report, LocalDateTime when) {
        boolean visit = report.round() == 1;
        BigDecimal amount = visit ? vehicle.inspectionFee()
                : vehicle.inspectionFee().divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
        return new Invoice(invoiceNumber, number, report.round(), when, vehicle.owner(),
                vehicle.plateNumber().toString(),
                (visit ? "Periodic inspection " : "Retest ") + vehicle.category(), amount);
    }

    public void cancel(String reason) {
        require(Operation.CANCEL);
        finish(InspectionState.CANCELLED, reason);
    }

    public void abandon(String reason) {
        require(Operation.ABANDON);
        finish(InspectionState.ABANDONED, reason);
    }

    private void finish(InspectionState end, String reason) {
        if (reason == null || reason.isBlank()) throw new InvalidInputException("Enter a reason.");
        state = end;
        endReason = reason.strip();
    }

    /** Reopens for a retest, only once and within the legal deadline. */
    public void reopen(Inspector inspector, LocalDate day) {
        require(Operation.REOPEN);
        if (deadlinePassed(day))
            throw new ForbiddenTransitionException("The deadline of " + CentreRules.RETEST_DEADLINE_DAYS
                    + " days has passed: inspection no. " + number + " has lapsed, a full inspection is required.");
        this.inspector = inspector;
        reports.add(new Report(this, reports.size() + 1));
        state = InspectionState.IN_PROGRESS;
    }

    public void reassign(Inspector newInspector) {
        require(Operation.REASSIGN);
        inspector = newInspector;
    }

    /** Checks that the current state allows the operation, and otherwise refuses it with a readable message. */
    public void require(Operation operation) {
        if (!state.allows(operation))
            throw new ForbiddenTransitionException("Cannot " + operation + ": inspection no. " + number
                    + " is “" + state.toString().toLowerCase() + "”.");
    }

    // ----- queries

    /** All points for the first visit; only those that were defective for the retest. */
    public List<Checkpoint> pointsToCheck() {
        if (reports.size() == 1) return vehicle.pointsToCheck();
        return reports.get(0).lines().stream()
                .filter(l -> l.finding().severity().isDefect()).map(ReportLine::point).toList();
    }

    public List<Checkpoint> remainingPoints() {
        Report report = currentReport();
        return pointsToCheck().stream().filter(p -> !report.contains(p)).toList();
    }

    /** Last known finding of each point: the retest replaces the first visit wherever it took place. */
    private List<ReportLine> consolidatedLines() {
        Map<String, ReportLine> byPoint = new LinkedHashMap<>();
        for (Report report : reports)
            for (ReportLine l : report.lines()) byPoint.put(l.point().code(), l);
        return List.copyOf(byPoint.values());
    }

    public boolean deadlinePassed(LocalDate day) { return day.isAfter(retestDeadline()); }

    public LocalDate retestDeadline() {
        return reports.get(0).closedAt().toLocalDate().plusDays(CentreRules.RETEST_DEADLINE_DAYS);
    }

    public Report currentReport() { return reports.get(reports.size() - 1); }
    public List<Report> reports() { return Collections.unmodifiableList(reports); }
    public long number() { return number; }
    public Vehicle vehicle() { return vehicle; }
    public Inspector inspector() { return inspector; }
    public Lane lane() { return lane; }
    public LocalDateTime openedAt() { return openedAt; }
    public InspectionState state() { return state; }
    public String endReason() { return endReason; }

    // ----- reading back from the database

    /**
     * Rebuilds an inspection already recorded. Reserved for the persistence layer: the visits
     * supplied already passed the checks above on the day they were entered.
     */
    public static Inspection restore(long number, Vehicle vehicle, Inspector inspector, Lane lane, LocalDateTime openingTime,
                                     InspectionState state, String endReason, List<Visit> visits) {
        Inspection inspection = new Inspection(number, vehicle, inspector, lane, openingTime, state, endReason);
        for (Visit visit : visits) {
            Report report = new Report(inspection, inspection.reports.size() + 1);
            for (RecordedLine line : visit.recorded()) report.addLine(line.point(), line.finding(), line.author(), line.device(), line.when());
            if (visit.result() != null) report.seal(visit.result(), visit.closedAt());
            inspection.reports.add(report);
        }
        return inspection;
    }

    public record Visit(List<RecordedLine> recorded, VerdictResult result, LocalDateTime closedAt) { }
    public record RecordedLine(Checkpoint point, Finding finding, Inspector author, Device device, LocalDateTime when) { }
}
