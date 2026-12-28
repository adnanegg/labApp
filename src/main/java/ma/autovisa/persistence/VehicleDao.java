package ma.autovisa.persistence;

import java.util.Optional;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Vehicle;

public interface VehicleDao {
    Optional<Vehicle> find(PlateNumber plateNumber);
    /** Like {@link #find}, but reserves the vehicle until the end of the transaction. */
    Optional<Vehicle> lock(PlateNumber plateNumber);
    void insert(Vehicle vehicle);
    void update(Vehicle vehicle);
}
