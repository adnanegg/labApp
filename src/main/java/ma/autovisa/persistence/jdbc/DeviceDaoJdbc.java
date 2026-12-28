package ma.autovisa.persistence.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Lane;
import ma.autovisa.persistence.DeviceDao;

public class DeviceDaoJdbc extends DaoJdbc implements DeviceDao {
    private static final String SELECT =
            "SELECT id, serial_number, description, driver_code, calibrated_until FROM device WHERE active = TRUE ";

    public DeviceDaoJdbc(ConnectionSource source) { super(source); }

    @Override public List<Device> inventory() { return list(SELECT + "ORDER BY description", DeviceDaoJdbc::read); }
    @Override public Optional<Device> find(int id) { return findOne(SELECT + "AND id = ?", DeviceDaoJdbc::read, id); }

    @Override public void insert(String serialNumber, String description, String driverCode, LocalDate calibratedUntil) {
        insert("A device already has the serial number “" + serialNumber + "”.",
                "INSERT INTO device (serial_number, description, driver_code, calibrated_until) VALUES (?, ?, ?, ?)",
                serialNumber, description, driverCode, calibratedUntil);
    }

    @Override public void updateCalibration(int id, LocalDate end) { write("UPDATE device SET calibrated_until = ? WHERE id = ?", end, id); }
    /** Logical removal: past reports still mention the device. */
    @Override public void remove(int id) { write("UPDATE device SET active = FALSE WHERE id = ?", id); }

    @Override public List<Lane> lanes() {
        return list("SELECT number, label FROM lane ORDER BY number", rs -> new Lane(rs.getInt(1), rs.getString(2)));
    }

    static Device read(ResultSet rs) throws SQLException {
        return new Device(rs.getInt("id"), rs.getString("serial_number"), rs.getString("description"),
                rs.getString("driver_code"), rs.getObject("calibrated_until", LocalDate.class));
    }
}
