package ma.autovisa.domain;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ma.autovisa.domain.PrintableDocument.Field;
import ma.autovisa.error.ForbiddenTransitionException;

/**
 * Report of one visit: round 1 for the first visit, round 2 for the retest.
 * It is composed of its lines, which do not exist without it.
 */
public class Report implements Printable {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Inspection inspection;
    private final int round;
    private final Map<String, ReportLine> lines = new LinkedHashMap<>();
    private VerdictResult result;
    private LocalDateTime closedAt;

    Report(Inspection inspection, int round) {
        this.inspection = inspection;
        this.round = round;
    }

    /** Creates the line of the given point. A point already recorded cannot be recorded twice. */
    ReportLine addLine(Checkpoint point, Finding finding, Inspector inspector, Device device, LocalDateTime when) {
        if (lines.containsKey(point.code()))
            throw new ForbiddenTransitionException("“" + point.label() + "” is already recorded: a recorded value can no longer be changed.");
        ReportLine line = new ReportLine(point, finding, inspector, device, when);
        lines.put(point.code(), line);
        return line;
    }

    /** Only {@link Inspection#close} calls this method, with the result computed by the rule. */
    void seal(VerdictResult result, LocalDateTime when) {
        if (this.result != null) throw new ForbiddenTransitionException("This report is already sealed.");
        this.result = result;
        this.closedAt = when;
    }

    public Inspection inspection() { return inspection; }
    public int round() { return round; }
    public boolean isSealed() { return result != null; }
    public VerdictResult result() { return result; }
    public LocalDateTime closedAt() { return closedAt; }
    public boolean contains(Checkpoint point) { return lines.containsKey(point.code()); }
    public List<ReportLine> lines() { return Collections.unmodifiableList(new ArrayList<>(lines.values())); }

    @Override public String fileName() { return "Report-" + inspection.number() + "-" + round; }

    @Override public PrintableDocument toDocument() {
        Vehicle v = inspection.vehicle();
        List<List<String>> table = new ArrayList<>();
        for (ReportLine l : lines.values())
            table.add(List.of(l.point().label(), l.finding().severity().toString(), l.displayedValue(),
                    l.device() == null ? "Visual" : l.device().description(),
                    l.finding().notes() == null ? "" : l.finding().notes()));
        List<Field> footer = new ArrayList<>();
        if (result != null) {
            footer.add(new Field("Verdict", result.verdict().toString().toUpperCase()));
            footer.add(new Field("Reason", result.reason()));
            if (result.immobilised()) footer.add(new Field("Immediate action", "VEHICLE IMMOBILISED"));
            if (result.verdict() == Verdict.RETEST)
                footer.add(new Field("Retest before", DateTimeFormatter.ofPattern("dd/MM/yyyy").format(inspection.retestDeadline())));
        }
        return new PrintableDocument(
                round == 1 ? "Technical inspection report" : "Retest report",
                "Inspection no. " + inspection.number(),
                List.of(new Field("Plate number", v.plateNumber().toString()),
                        new Field("Category", v.category()),
                        new Field("Vehicle", v.make() + " " + v.model() + ", " + v.colour()),
                        new Field("Owner", v.owner()),
                        new Field("Inspector", inspection.inspector().fullName()),
                        new Field("Closed on", closedAt == null ? "—" : FORMAT.format(closedAt))),
                List.of("Point checked", "Finding", "Value", "Method", "Notes"), table, footer);
    }
}
