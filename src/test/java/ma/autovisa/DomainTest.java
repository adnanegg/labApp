package ma.autovisa;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import ma.autovisa.device.MeasurementMonitor;
import ma.autovisa.device.SmokeMeterAdapter;
import ma.autovisa.device.vendor.RegisterSmokeMeter;
import ma.autovisa.domain.Certification;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Finding;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.InspectionState;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Invoice;
import ma.autovisa.domain.Lane;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.Verdict;
import ma.autovisa.domain.category.CategoryCatalogue;
import ma.autovisa.error.ForbiddenTransitionException;
import ma.autovisa.error.InvalidCertificationException;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.error.MeasurementInterruptedException;
import org.junit.jupiter.api.Test;

class DomainTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 9, 0);
    private final Inspector inspector = new Inspector(1, "i", "Tazi", "Mehdi", 0);

    private static Vehicle vehicle(String category, String plate, String colour) {
        return CategoryCatalogue.create(category, new VehicleData(new PlateNumber(plate), "M", "X", colour, "P", null));
    }

    private Inspection inspectionOf(String category) { return Inspection.open(1, vehicle(category, "1-A-1", "Grey"), inspector, new Lane(1, "Lane 1"), NOW); }

    private void checkAll(Inspection inspection, Map<String, Severity> defects) {
        for (Checkpoint p : inspection.remainingPoints())
            inspection.record(p, new Finding(defects.getOrDefault(p.code(), Severity.NONE), null, null), inspector, null, NOW);
    }

    private Verdict verdict(String category, Map<String, Severity> defects) {
        Inspection inspection = inspectionOf(category);
        checkAll(inspection, defects);
        inspection.close(1, NOW);
        return inspection.currentReport().result().verdict();
    }

    @Test void samePlateSameVehicle() {
        assertEquals(vehicle("LV", "123 a 6", "Grey"), vehicle("LV", "123-A-6", "Red"));
        assertEquals(vehicle("LV", "123 a 6", "Grey").hashCode(), vehicle("LV", "123-A-6", "Red").hashCode());
        assertNotEquals(vehicle("LV", "123-A-6", "Grey"), vehicle("LV", "124-A-6", "Grey"));
    }

    @Test void airBrakesDoNotApplyToLightVehicles() {
        assertEquals(5, vehicle("LV", "1", "x").pointsToCheck().size());
        assertEquals(7, vehicle("HV", "1", "x").pointsToCheck().size());
    }

    @Test void threeMinorDefectsOnALightVehicleStillPass() {
        var three = Map.of("LIGHTING", Severity.MINOR, "STEERING", Severity.MINOR, "BODYWORK", Severity.MINOR);
        assertEquals(Verdict.PASS, verdict("LV", three));
        var four = Map.of("LIGHTING", Severity.MINOR, "STEERING", Severity.MINOR, "BODYWORK", Severity.MINOR, "TYRES", Severity.MINOR);
        assertEquals(Verdict.RETEST, verdict("LV", four));
        assertEquals(Verdict.FAIL, verdict("LV", Map.of("STEERING", Severity.CRITICAL)));
    }

    @Test void aBrakingDefectImmobilisesTheHeavyVehicle() {
        Inspection inspection = inspectionOf("HV");
        checkAll(inspection, Map.of("AIR_BRAKES", Severity.MINOR));
        inspection.close(1, NOW);
        assertEquals(InspectionState.CLOSED_FAIL, inspection.state());
        assertTrue(inspection.currentReport().result().immobilised());
    }

    @Test void newCategoryWithoutTouchingTheCode() {
        assertEquals(Verdict.PASS, verdict("MOTO", Map.of("STAND", Severity.MINOR)));
        assertEquals(Verdict.RETEST, verdict("MOTO", Map.of("STAND", Severity.MINOR, "STEERING", Severity.MINOR)));
    }

    @Test void closingUpdatesVehicleCounterAndInvoice() {
        Inspection inspection = inspectionOf("LV");
        checkAll(inspection, Map.of());
        Invoice invoice = inspection.close(42, NOW);
        assertEquals(LocalDate.of(2028, 1, 4), inspection.vehicle().validUntil());
        assertEquals(1, inspector.inspectionCount());
        assertEquals("360.00", invoice.amountInclTax().toString());
    }

    @Test void cancellationOnlyBeforeTheFirstMeasurement() {
        Inspection inspection = inspectionOf("LV");
        assertThrows(ForbiddenTransitionException.class, () -> inspection.abandon("reason"));
        inspection.record(inspection.remainingPoints().get(0), new Finding(Severity.NONE, null, null), inspector, null, NOW);
        assertEquals(InspectionState.IN_PROGRESS, inspection.state());
        assertThrows(ForbiddenTransitionException.class, () -> inspection.cancel("mistake"));
        assertThrows(InvalidInputException.class, () -> inspection.abandon(" "));
        inspection.abandon("Customer left");
        assertEquals(InspectionState.ABANDONED, inspection.state());
    }

    @Test void closingRefusedIfAPointIsMissing() {
        Inspection inspection = inspectionOf("LV");
        inspection.record(inspection.remainingPoints().get(0), new Finding(Severity.NONE, null, null), inspector, null, NOW);
        assertThrows(ForbiddenTransitionException.class, () -> inspection.close(1, NOW));
        assertEquals(InspectionState.IN_PROGRESS, inspection.state());
    }

    @Test void aRecordedValueCannotBeReplaced() {
        Inspection inspection = inspectionOf("LV");
        Checkpoint p = inspection.remainingPoints().get(0);
        inspection.record(p, new Finding(Severity.NONE, null, null), inspector, null, NOW);
        assertThrows(ForbiddenTransitionException.class, () -> inspection.record(p, new Finding(Severity.MAJOR, null, null), inspector, null, NOW));
    }

    @Test void aPassedInspectionIsFrozen() {
        Inspection inspection = inspectionOf("LV");
        checkAll(inspection, Map.of());
        inspection.close(1, NOW);
        assertThrows(ForbiddenTransitionException.class, () -> inspection.close(2, NOW));
        assertThrows(ForbiddenTransitionException.class, () -> inspection.reopen(inspector, NOW.toLocalDate()));
        assertThrows(ForbiddenTransitionException.class, () -> inspection.cancel("x"));
        assertThrows(ForbiddenTransitionException.class, () -> inspection.reassign(inspector));
    }

    @Test void retestOnlyOnceAndWithinTheDeadline() {
        Inspection inspection = inspectionOf("LV");
        checkAll(inspection, Map.of("STEERING", Severity.MAJOR));
        inspection.close(1, NOW);
        assertThrows(ForbiddenTransitionException.class, () -> inspection.reopen(inspector, NOW.toLocalDate().plusDays(61)));
        assertDoesNotThrow(() -> inspection.reopen(inspector, NOW.toLocalDate().plusDays(60)));
        assertEquals(1, inspection.pointsToCheck().size());
        checkAll(inspection, Map.of("STEERING", Severity.MAJOR));
        inspection.close(2, NOW.plusDays(60));
        assertEquals(InspectionState.CLOSED_FAIL, inspection.state()); // no second retest
        assertThrows(ForbiddenTransitionException.class, () -> inspection.reopen(inspector, NOW.toLocalDate().plusDays(60)));
    }

    @Test void expiredOrMissingCertification() {
        Device device = new Device(1, "S", "Tester", "X", LocalDate.MAX);
        LocalDate day = NOW.toLocalDate();
        assertThrows(InvalidCertificationException.class, () -> inspector.requireCertification(device, day));
        new Certification(inspector, device, day.minusYears(1), day);
        assertDoesNotThrow(() -> inspector.requireCertification(device, day));
        assertThrows(InvalidCertificationException.class, () -> inspector.requireCertification(device, day.plusDays(1)));
    }

    @Test void aReadingCanBeInterrupted() {
        AtomicInteger calls = new AtomicInteger();
        var smokeMeter = new SmokeMeterAdapter(new RegisterSmokeMeter(), true);
        assertThrows(MeasurementInterruptedException.class, () -> smokeMeter.runMeasurement(new MeasurementMonitor() {
            @Override public void progress(double fraction) { calls.incrementAndGet(); }
            @Override public boolean interruptionRequested() { return calls.get() >= 3; }
        }));
        assertTrue(Double.isNaN(smokeMeter.readValue()));
        assertFalse(calls.get() > 3);
    }
}
