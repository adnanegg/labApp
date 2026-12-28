package ma.autovisa.service;

import java.time.Clock;
import java.util.List;
import java.util.function.Function;
import ma.autovisa.device.DriverCatalogue;
import ma.autovisa.device.MeasurementMonitor;
import ma.autovisa.device.MeasuringDevice;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Finding;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Invoice;
import ma.autovisa.domain.Operation;
import ma.autovisa.domain.ReportLine;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.User;
import ma.autovisa.error.AccessRefusedException;
import ma.autovisa.error.DeviceNotCalibratedException;
import ma.autovisa.error.ForbiddenTransitionException;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.error.MeasurementInterruptedException;
import ma.autovisa.persistence.CounterDao;
import ma.autovisa.persistence.DeviceDao;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.InvoiceDao;
import ma.autovisa.persistence.Transactions;
import ma.autovisa.persistence.UserDao;
import ma.autovisa.persistence.VehicleDao;

/** Operations of the inspection lane: entry, device reading, closing, abandonment. */
public class InspectionService extends GuardedService {
    private static final List<Role> INSPECTOR = List.of(Role.INSPECTOR);

    private final Transactions transactions;
    private final InspectionDao inspections;
    private final VehicleDao vehicles;
    private final UserDao users;
    private final DeviceDao equipment;
    private final InvoiceDao invoices;
    private final CounterDao counters;
    private final DriverCatalogue drivers;

    public InspectionService(User user, EventLog log, Clock clock, Transactions transactions, InspectionDao inspections,
                             VehicleDao vehicles, UserDao users, DeviceDao equipment, InvoiceDao invoices,
                             CounterDao counters, DriverCatalogue drivers) {
        super(user, log, clock);
        this.transactions = transactions;
        this.inspections = inspections;
        this.vehicles = vehicles;
        this.users = users;
        this.equipment = equipment;
        this.invoices = invoices;
        this.counters = counters;
        this.drivers = drivers;
    }

    /** Result entered by hand. A point that calls for a device then requires a justification. */
    public Inspection recordResult(long number, Checkpoint point, Severity severity, String notes) {
        return guard("Finding on inspection no. " + number, INSPECTOR, () -> {
            if (severity == null) throw new InvalidInputException("Choose a finding.");
            String note = notes == null || notes.isBlank() ? null : notes.strip();
            if (point.isMeasurable() && note == null)
                throw new InvalidInputException("“" + point.label() + "” is measured with a device: justify the manual entry in the notes.");
            return record(number, point, new Finding(severity, null, note), currentUser(), null);
        });
    }

    /** Device reading. Everything is checked before starting the measurement, which lasts several seconds. */
    public Inspection takeMeasurement(long number, Checkpoint point, int deviceId, MeasurementMonitor monitor) {
        return guard("Reading “" + point.label() + "” on inspection no. " + number, INSPECTOR, () -> {
            Inspector me = currentUser();
            Device device = equipment.find(deviceId).orElseThrow(() -> new InvalidInputException("This device is no longer in the inventory."));
            checkBeforeMeasurement(number, point, device, me);
            MeasuringDevice instrument = drivers.connect(device, today());
            if (!instrument.isCalibrated())
                throw new DeviceNotCalibratedException("The calibration of “" + device.description() + "” has expired: measurement refused.");
            instrument.runMeasurement(monitor);
            if (monitor.interruptionRequested())
                throw new MeasurementInterruptedException("Reading interrupted: no value was recorded.");
            double value = instrument.readValue();
            return record(number, point, new Finding(point.threshold().evaluate(value), value, null), me, device);
        });
    }

    private void checkBeforeMeasurement(long number, Checkpoint point, Device device, Inspector me) {
        if (!point.isMeasurable() || !drivers.measures(device, point.threshold().measurementType()))
            throw new InvalidInputException("“" + device.description() + "” does not measure “" + point.label() + "”.");
        me.requireCertification(device, today());
        Inspection inspection = inspections.find(number).orElseThrow(() -> missing(number));
        inspection.require(Operation.RECORD);
        if (inspection.currentReport().contains(point))
            throw new ForbiddenTransitionException("“" + point.label() + "” is already recorded: a recorded value can no longer be changed.");
    }

    private Inspection record(long number, Checkpoint point, Finding finding, Inspector author, Device device) {
        return onInspection(number, inspection -> {
            ReportLine line = inspection.record(point, finding, author, device, now());
            inspections.insertLine(inspection.currentReport(), line);
            inspections.update(inspection);
            return inspection;
        });
    }

    /**
     * Closing. Verdict, state, vehicle validity, inspector's counter and invoice are written
     * in a single transaction: a power cut at any moment leaves none of them.
     */
    public Inspection close(long number) {
        return guard("Close inspection no. " + number, INSPECTOR, () -> {
            Inspection closed = onInspection(number, inspection -> {
                requireAssignment(inspection);
                inspection.require(Operation.CLOSE);
                Invoice invoice = inspection.close(counters.next(CounterDao.INVOICE), now());
                inspections.saveVerdict(inspection.currentReport());
                inspections.update(inspection);
                vehicles.update(inspection.vehicle());
                users.incrementCount(inspection.inspector());
                invoices.insert(invoice);
                return inspection;
            });
            trace("Close inspection no. " + number, closed.currentReport().result().verdict().toString());
            return closed;
        });
    }

    public Inspection abandon(long number, String reason) {
        return guard("Abandon inspection no. " + number, INSPECTOR, () -> {
            Inspection inspection = onInspection(number, x -> {
                requireAssignment(x);
                x.abandon(reason);
                inspections.update(x);
                return x;
            });
            trace("Abandon inspection no. " + number, reason);
            return inspection;
        });
    }

    /** Devices able to measure this point, calibrated or not: a possible refusal will be explained. */
    public List<Device> devicesFor(Checkpoint point) {
        return guard("List of devices", INSPECTOR, () -> !point.isMeasurable() ? List.of()
                : equipment.inventory().stream().filter(device -> drivers.measures(device, point.threshold().measurementType())).toList());
    }

    /** Reloads the inspection under lock, then applies the work in the same transaction. */
    private Inspection onInspection(long number, Function<Inspection, Inspection> work) {
        return transactions.execute(() -> work.apply(inspections.lock(number).orElseThrow(() -> missing(number))));
    }

    private void requireAssignment(Inspection inspection) {
        if (!inspection.inspector().equals(user))
            throw new AccessRefusedException("Inspection no. " + inspection.number() + " is assigned to " + inspection.inspector().fullName() + ".");
    }

    private Inspector currentUser() {
        return users.inspector(user.id()).orElseThrow(() -> new AccessRefusedException("Your account has been deactivated."));
    }

    private static InvalidInputException missing(long number) {
        return new InvalidInputException("Inspection no. " + number + " does not exist.");
    }
}
