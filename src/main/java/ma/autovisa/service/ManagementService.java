package ma.autovisa.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.BiConsumer;
import ma.autovisa.domain.Certification;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.User;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.persistence.DeviceDao;
import ma.autovisa.persistence.EventLogDao;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.InspectionSummary;
import ma.autovisa.persistence.StatisticsDao;
import ma.autovisa.persistence.Transactions;
import ma.autovisa.persistence.UserDao;

/** Operations reserved for the centre manager. */
public class ManagementService extends GuardedService {
    private static final List<Role> MANAGER = List.of(Role.MANAGER);

    private final Transactions transactions;
    private final InspectionDao inspections;
    private final UserDao users;
    private final DeviceDao equipment;
    private final StatisticsDao statistics;

    public ManagementService(User user, EventLog log, Clock clock, Transactions transactions, InspectionDao inspections,
                             UserDao users, DeviceDao equipment, StatisticsDao statistics) {
        super(user, log, clock);
        this.transactions = transactions;
        this.inspections = inspections;
        this.users = users;
        this.equipment = equipment;
        this.statistics = statistics;
    }

    // ----- inspections

    public List<InspectionSummary> pendingRetests() {
        return guard("List of retests", MANAGER, () -> {
            inspections.lapseOverdue(Deadlines.earliestClosing(today()));
            return inspections.awaitingRetest();
        });
    }

    public Inspection reopen(long number, int inspectorId) {
        return updateInspection("Reopen inspection no. " + number, number, inspectorId, (inspection, inspector) -> {
            inspection.reopen(inspector, today());
            inspections.insertReport(inspection.currentReport());
        });
    }

    public Inspection reassign(long number, int inspectorId) {
        return updateInspection("Reassign inspection no. " + number, number, inspectorId, Inspection::reassign);
    }

    private Inspection updateInspection(String operation, long number, int inspectorId, BiConsumer<Inspection, Inspector> work) {
        return guard(operation, MANAGER, () -> {
            Inspection updated = transactions.execute(() -> {
                Inspection inspection = inspections.lock(number).orElseThrow(() -> new InvalidInputException("Inspection no. " + number + " does not exist."));
                work.accept(inspection, requireInspector(inspectorId));
                inspections.update(inspection);
                return inspection;
            });
            trace(operation, "Inspector: " + updated.inspector().fullName());
            return updated;
        });
    }

    // ----- inspectors and certifications

    public List<Inspector> inspectors() { return guard("List of inspectors", MANAGER, users::inspectors); }

    public void addInspector(String username, String password, String lastName, String firstName) {
        manage("Add an inspector", firstName + " " + lastName, () -> {
            requireFilled(username, lastName, firstName);
            if (password == null || password.length() < 8) throw new InvalidInputException("The password must have at least 8 characters.");
            users.insertInspector(username.strip(), Passwords.hash(password), lastName.strip(), firstName.strip());
        });
    }

    public void removeInspector(Inspector inspector) { manage("Remove an inspector", inspector.fullName(), () -> users.deactivate(inspector.id())); }

    public void certify(int inspectorId, Device device, LocalDate obtained, LocalDate expiration) {
        manage("Certification", "Inspector no. " + inspectorId + " on " + device, () -> {
            if (device == null) throw new InvalidInputException("Choose a device.");
            // A renewed certification replaces the old one in the database; the inspector object is reloaded afterwards.
            users.saveCertification(new Certification(requireInspector(inspectorId), device, obtained, expiration));
        });
    }

    public void removeCertification(Certification certification) {
        manage("Remove a certification", certification.inspector().fullName() + " on " + certification.device(), () -> users.removeCertification(certification));
    }

    // ----- devices

    public List<Device> devices() { return guard("Inventory", MANAGER, equipment::inventory); }

    public void addDevice(String serialNumber, String description, String driverCode, LocalDate calibratedUntil) {
        manage("Add a device", description, () -> {
            requireFilled(serialNumber, description, driverCode);
            if (calibratedUntil == null) throw new InvalidInputException("Enter the calibration expiry date.");
            equipment.insert(serialNumber.strip(), description.strip(), driverCode, calibratedUntil);
        });
    }

    public void updateCalibration(Device device, LocalDate end) {
        manage("Calibration", device.description() + " until " + end, () -> {
            if (end == null) throw new InvalidInputException("Enter the calibration expiry date.");
            equipment.updateCalibration(device.id(), end);
        });
    }

    public void removeDevice(Device device) { manage("Remove a device", device.description(), () -> equipment.remove(device.id())); }

    // ----- event log and statistics

    public List<EventLogDao.Entry> log(EventLogDao.Kind kind) { return guard("View the event log", MANAGER, () -> log.latest(kind)); }
    public MonthlyStatement monthlyStatement(YearMonth month) { return guard("Monthly statement", MANAGER, () -> new MonthlyStatement(month, statistics.ofMonth(month))); }

    private void manage(String operation, String detail, Runnable work) {
        guard(operation, MANAGER, () -> { work.run(); return null; });
        trace(operation, detail);
    }

    private Inspector requireInspector(int id) {
        return users.inspector(id).orElseThrow(() -> new InvalidInputException("Choose an active inspector."));
    }

    private static void requireFilled(String... values) {
        for (String v : values) if (v == null || v.isBlank()) throw new InvalidInputException("All fields are required.");
    }
}
