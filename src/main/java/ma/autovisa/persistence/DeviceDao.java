package ma.autovisa.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Lane;

/** The centre's equipment: devices and lanes. */
public interface DeviceDao {
    List<Device> inventory();
    Optional<Device> find(int id);
    void insert(String serialNumber, String description, String driverCode, LocalDate calibratedUntil);
    void updateCalibration(int id, LocalDate calibratedUntil);
    void remove(int id);
    List<Lane> lanes();
}
