package ma.autovisa.persistence.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Finding;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.InspectionState;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Lane;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Report;
import ma.autovisa.domain.ReportLine;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.Verdict;
import ma.autovisa.domain.VerdictResult;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.InspectionSummary;
import ma.autovisa.persistence.VehicleDao;

public class InspectionDaoJdbc extends DaoJdbc implements InspectionDao {
    private static final String SUMMARY =
            "SELECT i.number, i.opened_at, i.plate_number, v.category, i.inspector_id, u.first_name, u.last_name, i.lane_number, i.state, r.closed_at "
            + "FROM inspection i JOIN vehicle v ON v.plate_number = i.plate_number JOIN app_user u ON u.id = i.inspector_id "
            + "JOIN report r ON r.inspection_number = i.number AND r.round = 1 ";

    private final VehicleDao vehicles;

    public InspectionDaoJdbc(ConnectionSource source, VehicleDao vehicles) {
        super(source);
        this.vehicles = vehicles;
    }

    @Override public Optional<Inspection> find(long number) { return load(number, ""); }
    @Override public Optional<Inspection> lock(long number) { return load(number, " FOR UPDATE"); }

    /** Columns of the inspection table, while the rest is being gathered. */
    private record Header(String plateNumber, int inspectorId, Lane lane, LocalDateTime openingTime, InspectionState state, String reason) { }

    private Optional<Inspection> load(long number, String lockClause) {
        return source.execute(() -> findOne(
                "SELECT plate_number, inspector_id, lane_number, opened_at, state, end_reason FROM inspection WHERE number = ?" + lockClause,
                rs -> new Header(rs.getString(1), rs.getInt(2), new Lane(rs.getInt(3), "Lane " + rs.getInt(3)),
                        rs.getObject(4, LocalDateTime.class), InspectionState.valueOf(rs.getString(5)), rs.getString(6)), number)
                .map(e -> assemble(number, e)));
    }

    private Inspection assemble(long number, Header e) {
        Vehicle vehicle = vehicles.find(new PlateNumber(e.plateNumber())).orElseThrow();
        Map<String, Checkpoint> points = vehicle.pointsToCheck().stream()
                .collect(Collectors.toMap(Checkpoint::code, Function.identity()));
        Map<Integer, List<Inspection.RecordedLine>> linesByRound = new TreeMap<>();
        list("SELECT l.round, l.point_code, l.severity, l.value, l.notes, l.recorded_at, l.device_id, "
                + "d.serial_number, d.description, d.driver_code, d.calibrated_until, u.id AS uid, u.username, u.last_name, u.first_name, u.inspection_count "
                + "FROM report_line l JOIN app_user u ON u.id = l.inspector_id LEFT JOIN device d ON d.id = l.device_id "
                + "WHERE l.inspection_number = ? ORDER BY l.round, l.position",
                rs -> linesByRound.computeIfAbsent(rs.getInt("round"), r -> new ArrayList<>()).add(readLine(rs, points)), number);
        List<Inspection.Visit> visits = list(
                "SELECT round, verdict, immobilised, reason, closed_at FROM report WHERE inspection_number = ? ORDER BY round",
                rs -> new Inspection.Visit(linesByRound.getOrDefault(rs.getInt("round"), List.of()), readResult(rs),
                        rs.getObject("closed_at", LocalDateTime.class)), number);
        // The inspector is loaded even after leaving the centre: a past inspection keeps the name.
        Inspector inspector = findOne("SELECT id AS uid, username, last_name, first_name, inspection_count FROM app_user WHERE id = ?",
                InspectionDaoJdbc::readInspector, e.inspectorId()).orElseThrow();
        return Inspection.restore(number, vehicle, inspector, e.lane(), e.openingTime(), e.state(), e.reason(), visits);
    }

    private static Inspection.RecordedLine readLine(ResultSet rs, Map<String, Checkpoint> points) throws SQLException {
        String code = rs.getString("point_code");
        Checkpoint point = points.getOrDefault(code, Checkpoint.visual(code, code)); // point since removed from the reference list
        double v = rs.getDouble("value");
        Double value = rs.wasNull() ? null : v;
        int deviceId = rs.getInt("device_id");
        Device device = rs.wasNull() ? null : new Device(deviceId, rs.getString("serial_number"), rs.getString("description"),
                rs.getString("driver_code"), rs.getObject("calibrated_until", LocalDate.class));
        return new Inspection.RecordedLine(point, new Finding(Severity.valueOf(rs.getString("severity")), value, rs.getString("notes")),
                readInspector(rs), device, rs.getObject("recorded_at", LocalDateTime.class));
    }

    private static Inspector readInspector(ResultSet rs) throws SQLException {
        return new Inspector(rs.getInt("uid"), rs.getString("username"), rs.getString("last_name"), rs.getString("first_name"), rs.getInt("inspection_count"));
    }

    private static VerdictResult readResult(ResultSet rs) throws SQLException {
        String verdict = rs.getString("verdict");
        return verdict == null ? null : new VerdictResult(Verdict.valueOf(verdict), rs.getBoolean("immobilised"), rs.getString("reason"));
    }

    @Override public void insert(Inspection inspection) {
        write("INSERT INTO inspection (number, plate_number, inspector_id, lane_number, opened_at, state) VALUES (?, ?, ?, ?, ?, ?)",
                inspection.number(), inspection.vehicle().plateNumber().value(), inspection.inspector().id(), inspection.lane().number(), inspection.openedAt(), inspection.state());
        insertReport(inspection.currentReport());
    }

    @Override public void update(Inspection inspection) {
        write("UPDATE inspection SET state = ?, inspector_id = ?, end_reason = ? WHERE number = ?",
                inspection.state(), inspection.inspector().id(), inspection.endReason(), inspection.number());
    }

    @Override public void insertReport(Report report) {
        write("INSERT INTO report (inspection_number, round) VALUES (?, ?)", report.inspection().number(), report.round());
    }

    @Override public void insertLine(Report report, ReportLine l) {
        insert("“" + l.point().label() + "” has just been recorded from another workstation.",
                "INSERT INTO report_line (inspection_number, round, point_code, position, severity, value, notes, inspector_id, device_id, recorded_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                report.inspection().number(), report.round(), l.point().code(), report.lines().size(), l.finding().severity(), l.finding().value(),
                l.finding().notes(), l.inspector().id(), l.device() == null ? null : l.device().id(), l.recordedAt());
    }

    @Override public void saveVerdict(Report report) {
        VerdictResult r = report.result();
        write("UPDATE report SET verdict = ?, immobilised = ?, reason = ?, closed_at = ? WHERE inspection_number = ? AND round = ? AND verdict IS NULL",
                r.verdict(), r.immobilised(), r.reason(), report.closedAt(), report.inspection().number(), report.round());
    }

    @Override public Optional<Long> activeInspection(PlateNumber plateNumber) {
        return findOne("SELECT number FROM inspection WHERE plate_number = ? AND state IN ('OPEN', 'IN_PROGRESS', 'AWAITING_RETEST')",
                rs -> rs.getLong(1), plateNumber.value());
    }

    @Override public List<InspectionSummary> ofDay(LocalDate day) {
        return list(SUMMARY + "WHERE (i.opened_at >= ? AND i.opened_at < ?) OR i.state IN ('OPEN', 'IN_PROGRESS') ORDER BY i.opened_at, i.number",
                InspectionDaoJdbc::readSummary, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    @Override public List<InspectionSummary> awaitingRetest() {
        return list(SUMMARY + "WHERE i.state = 'AWAITING_RETEST' ORDER BY r.closed_at", InspectionDaoJdbc::readSummary);
    }

    @Override public List<InspectionSummary> history(PlateNumber plateNumber) {
        return list(SUMMARY + "WHERE i.plate_number = ? ORDER BY i.opened_at DESC", InspectionDaoJdbc::readSummary, plateNumber.value());
    }

    @Override public int lapseOverdue(LocalDateTime closedBefore) {
        return write("UPDATE inspection SET state = 'LAPSED' WHERE state = 'AWAITING_RETEST' AND number IN "
                + "(SELECT inspection_number FROM report WHERE round = 1 AND closed_at < ?)", closedBefore);
    }

    private static InspectionSummary readSummary(ResultSet rs) throws SQLException {
        return new InspectionSummary(rs.getLong("number"), rs.getObject("opened_at", LocalDateTime.class), rs.getString("plate_number"),
                rs.getString("category"), rs.getInt("inspector_id"), rs.getString("first_name") + " " + rs.getString("last_name"), rs.getInt("lane_number"),
                InspectionState.valueOf(rs.getString("state")), rs.getObject("closed_at", LocalDateTime.class));
    }
}
