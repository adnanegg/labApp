package ma.autovisa.service;

import java.time.Clock;
import java.util.List;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Lane;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.User;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.category.CategoryCatalogue;
import ma.autovisa.error.BusinessRuleException;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.error.UnknownVehicleException;
import ma.autovisa.persistence.CounterDao;
import ma.autovisa.persistence.DeviceDao;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.Transactions;
import ma.autovisa.persistence.UserDao;
import ma.autovisa.persistence.VehicleDao;

/** Operations of the reception desk. */
public class ReceptionService extends GuardedService {
    private static final List<Role> RECEPTION = List.of(Role.RECEPTION);

    private final Transactions transactions;
    private final VehicleDao vehicles;
    private final InspectionDao inspections;
    private final UserDao users;
    private final DeviceDao equipment;
    private final CounterDao counters;

    public ReceptionService(User user, EventLog log, Clock clock, Transactions transactions, VehicleDao vehicles,
                            InspectionDao inspections, UserDao users, DeviceDao equipment, CounterDao counters) {
        super(user, log, clock);
        this.transactions = transactions;
        this.vehicles = vehicles;
        this.inspections = inspections;
        this.users = users;
        this.equipment = equipment;
        this.counters = counters;
    }

    public Vehicle findVehicle(String input) {
        return guard("Search for a vehicle", List.of(Role.RECEPTION, Role.MANAGER), () -> {
            PlateNumber plate = new PlateNumber(input);
            return vehicles.find(plate).orElseThrow(() -> new UnknownVehicleException("No vehicle registered as “" + plate + "”."));
        });
    }

    public Vehicle registerVehicle(String category, VehicleData data) {
        return guard("Register a vehicle", RECEPTION, () -> {
            data.plateNumber().requireValidFormat();
            Vehicle v = CategoryCatalogue.create(category, data);
            vehicles.insert(v);
            trace("Register a vehicle", v.plateNumber() + " (" + v.category() + ")");
            return v;
        });
    }

    public Vehicle updateVehicle(String plateNumber, String colour, String owner) {
        return guard("Update a vehicle", RECEPTION, () -> transactions.execute(() -> {
            Vehicle v = requireVehicle(plateNumber);
            v.updateDetails(colour, owner);
            vehicles.update(v);
            return v;
        }));
    }

    /**
     * Opens an inspection. The vehicle is locked during the operation: two receptionists opening
     * at the same time for the same plate go one after the other, and the second is refused.
     */
    public Inspection openInspection(String plateNumber, int inspectorId, Lane lane) {
        return guard("Open an inspection", RECEPTION, () -> {
            inspections.lapseOverdue(Deadlines.earliestClosing(today()));
            Inspection opened = transactions.execute(() -> {
                Vehicle v = requireVehicle(plateNumber);
                inspections.activeInspection(v.plateNumber()).ifPresent(n -> {
                    throw new BusinessRuleException("Vehicle " + v.plateNumber() + " already has an active inspection: no. " + n + ".");
                });
                Inspector inspector = users.inspector(inspectorId).orElseThrow(() -> new InvalidInputException("Choose an active inspector."));
                Inspection inspection = Inspection.open(counters.next(CounterDao.INSPECTION), v, inspector, lane, now());
                inspections.insert(inspection);
                return inspection;
            });
            trace("Open an inspection", "no. " + opened.number() + ", " + opened.vehicle().plateNumber());
            return opened;
        });
    }

    public void cancelInspection(long number, String reason) {
        guard("Cancel inspection no. " + number, RECEPTION, () -> {
            transactions.execute(() -> {
                Inspection inspection = inspections.lock(number).orElseThrow(() -> new InvalidInputException("Inspection no. " + number + " does not exist."));
                inspection.cancel(reason);
                inspections.update(inspection);
                return inspection;
            });
            trace("Cancel inspection no. " + number, reason);
            return null;
        });
    }

    public List<Inspector> inspectors() { return guard("List of inspectors", List.of(Role.RECEPTION, Role.MANAGER), users::inspectors); }
    public List<Lane> lanes() { return guard("List of lanes", RECEPTION, equipment::lanes); }

    private Vehicle requireVehicle(String plateNumber) {
        PlateNumber plate = new PlateNumber(plateNumber);
        return vehicles.lock(plate).orElseThrow(() -> new UnknownVehicleException("No vehicle registered as “" + plate + "”."));
    }
}
