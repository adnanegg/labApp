package ma.autovisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import ma.autovisa.device.DriverCatalogue;
import ma.autovisa.device.MeasurementMonitor;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.InspectionState;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Lane;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.error.AccessRefusedException;
import ma.autovisa.error.AutoVisaException;
import ma.autovisa.error.BusinessRuleException;
import ma.autovisa.error.DatabaseUnreachableException;
import ma.autovisa.error.DeviceNotCalibratedException;
import ma.autovisa.error.ForbiddenTransitionException;
import ma.autovisa.error.InvalidCertificationException;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.error.MeasurementInterruptedException;
import ma.autovisa.error.TechnicalFailureException;
import ma.autovisa.error.UnknownVehicleException;
import ma.autovisa.persistence.EventLogDao.Kind;
import ma.autovisa.persistence.jdbc.ConnectionSource;
import ma.autovisa.service.Centre;
import ma.autovisa.service.Centre.Session;
import ma.autovisa.service.DailyInspections;
import ma.autovisa.service.InspectionSort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests on a real database loaded with demo-data.sql. They write to it: give them a separate database.
 * AUTOVISA_TEST_URL, AUTOVISA_TEST_USER and AUTOVISA_TEST_PASSWORD point to it; without them, they are skipped.
 */
@EnabledIfEnvironmentVariable(named = "AUTOVISA_TEST_URL", matches = ".+")
class IntegrationTest {
    private static final String URL = System.getenv("AUTOVISA_TEST_URL"), ACCOUNT = System.getenv("AUTOVISA_TEST_USER"),
            SECRET = System.getenv("AUTOVISA_TEST_PASSWORD");
    private static final MeasurementMonitor NO_MONITOR = new MeasurementMonitor() {
        @Override public void progress(double fraction) { }
        @Override public boolean interruptionRequested() { return false; }
    };
    private static int counter = 0;

    /** Clock that the test can move forward by sixty days. */
    private static final class AdjustableClock extends Clock {
        Duration offset = Duration.ZERO;
        @Override public ZoneId getZone() { return ZoneId.systemDefault(); }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return Instant.now().plus(offset); }
    }

    @TempDir Path directory;
    private final AdjustableClock clock = new AdjustableClock();
    private Centre centre;
    private Session reception, inspector, manager;

    @BeforeEach void open() {
        DriverCatalogue drivers = new DriverCatalogue();
        drivers.add(new TestDevice.Provider("REG_SMOKE", "OPACITY"));
        drivers.add(new TestDevice.Provider("SERIAL_BRAKE", "BRAKING"));
        TestDevice.value = 1.0;
        centre = new Centre(new ConnectionSource(URL, ACCOUNT, SECRET), clock, drivers, directory);
        reception = centre.signIn("salma", "demo1234");
        inspector = centre.signIn("yassine", "demo1234");
        manager = centre.signIn("manager", "demo1234");
    }

    @AfterEach void closeCentre() { centre.close(); }

    private String newCar(String category) {
        String plate = "T" + System.nanoTime() % 1_000_000_000L + "-" + (++counter);
        reception.reception().registerVehicle(category, new VehicleData(new PlateNumber(plate), "Dacia", "Duster", "Green", "Test customer", null));
        return plate;
    }

    private Inspection open(String category) { return reception.reception().openInspection(newCar(category), inspector.user().id(), new Lane(1, "Lane 1")); }

    private Inspection checkAll(Inspection inspection, Severity steering) {
        for (Checkpoint p : inspection.remainingPoints()) {
            if (p.isMeasurable()) inspector.inspections().takeMeasurement(inspection.number(), p, inspector.inspections().devicesFor(p).get(0).id(), NO_MONITOR);
            else inspector.inspections().recordResult(inspection.number(), p, p.code().equals("STEERING") ? steering : Severity.NONE, null);
        }
        return inspector.queries().inspection(inspection.number());
    }

    private static Object sql(String query) throws SQLException {
        try (Connection c = DriverManager.getConnection(URL, ACCOUNT, SECRET); Statement s = c.createStatement()) {
            if (!s.execute(query)) return s.getUpdateCount();
            try (ResultSet rs = s.getResultSet()) { return rs.next() ? rs.getObject(1) : null; }
        }
    }

    @Test void nominalPathUpToTheDocuments() throws Exception {
        Inspection inspection = checkAll(open("LV"), Severity.NONE);
        inspector.inspections().close(inspection.number());
        Inspection reloaded = reception.queries().inspection(inspection.number());
        assertEquals(InspectionState.CLOSED_PASS, reloaded.state());
        assertEquals(LocalDate.now().plusMonths(12), reloaded.vehicle().validUntil());
        assertEquals(5, reloaded.currentReport().lines().size());
        var documents = reception.queries().documents(inspection.number());
        assertEquals(2, documents.size());
        for (var doc : documents) assertTrue(Files.size(reception.queries().print(doc)) > 1000);
        assertThrows(ForbiddenTransitionException.class, () -> inspector.inspections().close(inspection.number()));
    }

    @Test void ifOneClosingWriteFailsNoneRemains() throws Exception {
        Inspection inspection = checkAll(open("LV"), Severity.NONE);
        // The invoice, the last write, will collide with this one (only one per round).
        sql("INSERT INTO invoice (number, inspection_number, round, issued_at, customer, plate_number, description, amount_excl_tax) VALUES ("
                + (1_000_000 + inspection.number()) + ", " + inspection.number() + ", 1, CURRENT_TIMESTAMP, 'x', 'x', 'x', 0)");
        Object countBefore = sql("SELECT inspection_count FROM app_user WHERE username = 'yassine'");
        Object invoiceBefore = sql("SELECT value FROM counter WHERE name = 'INVOICE'");

        assertThrows(TechnicalFailureException.class, () -> inspector.inspections().close(inspection.number()));

        Inspection reloaded = reception.queries().inspection(inspection.number());
        assertEquals(InspectionState.IN_PROGRESS, reloaded.state());
        assertNull(reloaded.currentReport().result());
        assertNull(reloaded.vehicle().validUntil());
        assertEquals(countBefore, sql("SELECT inspection_count FROM app_user WHERE username = 'yassine'"));
        assertEquals(invoiceBefore, sql("SELECT value FROM counter WHERE name = 'INVOICE'"));

        sql("DELETE FROM invoice WHERE number = " + (1_000_000 + inspection.number()));
        assertEquals(InspectionState.CLOSED_PASS, inspector.inspections().close(inspection.number()).state());
    }

    @Test void apostropheAndInjectionAreJustValues() {
        for (String input : List.of("123'A'6", "' OR '1'='1", "x'; DROP TABLE vehicle; --"))
            assertThrows(BusinessRuleException.class, () -> reception.reception().findVehicle(input), input);
        assertThrows(UnknownVehicleException.class, () -> reception.reception().findVehicle("' OR 1=1"));
        assertNotNull(reception.reception().findVehicle(" 12345 a 6 "));
    }

    @Test void twoReceptionistsCreateOnlyOneInspection() throws Exception {
        String plate = newCar("LV");
        Session other = centre.signIn("karim", "demo1234");
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Callable<Inspection> a = () -> reception.reception().openInspection(plate, inspector.user().id(), new Lane(1, ""));
            Callable<Inspection> b = () -> other.reception().openInspection(plate, inspector.user().id(), new Lane(2, ""));
            int successes = 0;
            for (Future<Inspection> f : threads.invokeAll(List.of(a, b))) {
                try { f.get(); successes++; } catch (java.util.concurrent.ExecutionException e) { assertInstanceOf(BusinessRuleException.class, e.getCause()); }
            }
            assertEquals(1, successes);
            assertEquals(1, reception.queries().history(plate).size());
        } finally { threads.shutdown(); }
        assertThrows(InvalidInputException.class, () -> reception.reception().registerVehicle("LV",
                new VehicleData(new PlateNumber(plate), "Other", "Other", "Red", "Another name", null)));
    }

    @Test void fiveWorkstationsOpenAtOnceWithoutGapOrDuplicate() throws Exception {
        List<String> plates = java.util.stream.IntStream.range(0, 25).mapToObj(i -> newCar("LV")).toList();
        ExecutorService threads = Executors.newFixedThreadPool(5);
        try {
            List<Callable<Long>> tasks = plates.stream().<Callable<Long>>map(p ->
                    () -> reception.reception().openInspection(p, inspector.user().id(), new Lane(1, "")).number()).toList();
            var numbers = new java.util.TreeSet<Long>();
            for (Future<Long> f : threads.invokeAll(tasks)) numbers.add(f.get());
            assertEquals(25, numbers.size());
            assertEquals(24, numbers.last() - numbers.first());
        } finally { threads.shutdown(); }
    }

    @Test void retestThenLapse() {
        Inspection inspection = checkAll(open("LV"), Severity.MAJOR);
        inspector.inspections().close(inspection.number());
        assertTrue(manager.management().pendingRetests().stream().anyMatch(r -> r.number() == inspection.number()));
        Inspection reopened = manager.management().reopen(inspection.number(), inspector.user().id());
        assertEquals(List.of("STEERING"), reopened.remainingPoints().stream().map(Checkpoint::code).toList());
        checkAll(reopened, Severity.NONE);
        assertEquals(InspectionState.CLOSED_PASS, inspector.inspections().close(inspection.number()).state());
        assertEquals(4, reception.queries().documents(inspection.number()).size());

        Inspection late = checkAll(open("LV"), Severity.MAJOR);
        inspector.inspections().close(late.number());
        clock.offset = Duration.ofDays(61);
        assertThrows(ForbiddenTransitionException.class, () -> manager.management().reopen(late.number(), inspector.user().id()));
        manager.management().pendingRetests();
        assertEquals(InspectionState.LAPSED, manager.queries().inspection(late.number()).state());
        assertNotNull(reception.reception().openInspection(late.vehicle().plateNumber().value(), inspector.user().id(), new Lane(1, "")));
    }

    @Test void measurementsRefusedOrInterrupted() {
        Inspection inspection = open("LV");
        Checkpoint opacity = inspection.pointsToCheck().stream().filter(Checkpoint::isMeasurable).findFirst().orElseThrow();
        List<Device> smokeMeters = inspector.inspections().devicesFor(opacity);
        Device goodMeter = smokeMeters.stream().filter(a -> a.serialNumber().equals("OP-1187")).findFirst().orElseThrow();
        Device expired = smokeMeters.stream().filter(a -> a.serialNumber().equals("OP-0412")).findFirst().orElseThrow();
        assertThrows(DeviceNotCalibratedException.class, () -> inspector.inspections().takeMeasurement(inspection.number(), opacity, expired.id(), NO_MONITOR));
        Session mehdi = centre.signIn("mehdi", "demo1234"); // expired certification
        assertThrows(InvalidCertificationException.class, () -> mehdi.inspections().takeMeasurement(inspection.number(), opacity, goodMeter.id(), NO_MONITOR));
        AtomicBoolean stop = new AtomicBoolean();
        assertThrows(MeasurementInterruptedException.class, () -> inspector.inspections().takeMeasurement(inspection.number(), opacity, goodMeter.id(), new MeasurementMonitor() {
            @Override public void progress(double f) { stop.set(true); }
            @Override public boolean interruptionRequested() { return stop.get(); }
        }));
        assertEquals(InspectionState.OPEN, reception.queries().inspection(inspection.number()).state());
        assertThrows(InvalidInputException.class, () -> inspector.inspections().recordResult(inspection.number(), opacity, Severity.NONE, ""));
    }

    @Test void aValueCannotChangeEvenDirectlyInTheDatabase() {
        Inspection inspection = checkAll(open("LV"), Severity.NONE);
        assertThrows(SQLException.class, () -> sql("UPDATE report_line SET severity = 'NONE' WHERE inspection_number = " + inspection.number()));
        assertThrows(ForbiddenTransitionException.class,
                () -> inspector.inspections().recordResult(inspection.number(), inspection.pointsToCheck().get(0), Severity.MAJOR, null));
    }

    @Test void deletingAnInspectionKeepsTheDevice() throws Exception {
        Inspection inspection = checkAll(open("LV"), Severity.NONE);
        Object devices = sql("SELECT COUNT(*) FROM device");
        sql("DELETE FROM inspection WHERE number = " + inspection.number());
        assertEquals(0, ((Number) sql("SELECT COUNT(*) FROM report_line WHERE inspection_number = " + inspection.number())).intValue());
        assertEquals(devices, sql("SELECT COUNT(*) FROM device"));
    }

    @Test void everyoneHasTheirOwnRights() {
        Inspection inspection = open("LV");
        assertThrows(AccessRefusedException.class, () -> inspector.reception().cancelInspection(inspection.number(), "x"));
        assertThrows(AccessRefusedException.class, () -> reception.management().log(null));
        assertThrows(AccessRefusedException.class, () -> manager.inspections().close(inspection.number()));
        assertThrows(AccessRefusedException.class, () -> centre.signIn("manager", "bad"));
        checkAll(inspection, Severity.NONE);
        Session hajar = centre.signIn("hajar", "demo1234");
        assertThrows(AccessRefusedException.class, () -> hajar.inspections().close(inspection.number()));
        manager.management().reassign(inspection.number(), hajar.user().id());
        assertEquals(InspectionState.CLOSED_PASS, hajar.inspections().close(inspection.number()).state());
    }

    @Test void theLogTellsFailuresFromRules() throws Exception {
        assertThrows(UnknownVehicleException.class, () -> reception.reception().findVehicle("MISSING-1"));
        centre.close();
        assertTrue(manager.management().log(Kind.RULE).stream().anyMatch(e -> e.detail().contains("MISSING-1")));
        assertTrue(Files.readString(directory.resolve("log/autovisa.log")).contains("RULE"));
    }

    @Test void databaseDownGivesAClearError() throws Exception {
        String closedUrl = URL.replaceFirst(":(\\d+)/", ":1/");
        try (Centre offline = new Centre(new ConnectionSource(closedUrl, ACCOUNT, SECRET), clock, new DriverCatalogue(), directory.resolve("offline"))) {
            AutoVisaException e = assertThrows(DatabaseUnreachableException.class, () -> offline.signIn("salma", "demo1234"));
            assertTrue(e.getMessage().contains("unreachable"));
        }
        assertTrue(Files.readString(directory.resolve("offline/log/autovisa.log")).contains("FAILURE"));
    }

    @Test void dailyListSortedAndIndexed() {
        Inspection inspection = open("HV");
        DailyInspections day = manager.queries().todaysInspections();
        assertEquals("HV", day.find(inspection.number()).orElseThrow().category());
        assertFalse(day.find(-1).isPresent());
        var plates = day.sortBy(InspectionSort.PLATE).stream().map(r -> r.plateNumber()).toList();
        assertEquals(plates.stream().sorted().toList(), plates);
    }

    @Test void managerTasksAndMonthlyStatement() {
        String serial = "S" + System.nanoTime();
        manager.management().addDevice(serial, "New smoke meter", "REG_SMOKE", LocalDate.now().plusYears(1));
        Device newDevice = manager.management().devices().stream().filter(a -> a.serialNumber().equals(serial)).findFirst().orElseThrow();
        manager.management().addInspector("i" + serial, "longpassword", "New", "Inspector");
        Inspector recruit = manager.management().inspectors().stream().filter(i -> i.username().equals("i" + serial)).findFirst().orElseThrow();
        manager.management().certify(recruit.id(), newDevice, LocalDate.now(), LocalDate.now().plusYears(1));
        manager.management().certify(recruit.id(), newDevice, LocalDate.now(), LocalDate.now().plusYears(2)); // renewal
        recruit = manager.management().inspectors().stream().filter(i -> i.username().equals("i" + serial)).findFirst().orElseThrow();
        assertEquals(1, recruit.certifications().size());
        manager.management().removeDevice(newDevice);
        manager.management().removeInspector(recruit);
        inspector.inspections().close(checkAll(open("LV"), Severity.MAJOR).number());
        var statement = manager.management().monthlyStatement(YearMonth.now());
        assertTrue(statement.totalInspections() > 0 && statement.retestRate() > 0 && statement.retestRate() <= 1);
    }
}
