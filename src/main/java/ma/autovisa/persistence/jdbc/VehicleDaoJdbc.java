package ma.autovisa.persistence.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.category.CategoryCatalogue;
import ma.autovisa.persistence.VehicleDao;

public class VehicleDaoJdbc extends DaoJdbc implements VehicleDao {
    private static final String SELECT =
            "SELECT plate_number, category, make, model, colour, owner, valid_until FROM vehicle WHERE plate_number = ?";

    public VehicleDaoJdbc(ConnectionSource source) { super(source); }

    @Override public Optional<Vehicle> find(PlateNumber plateNumber) { return findOne(SELECT, VehicleDaoJdbc::read, plateNumber.value()); }
    @Override public Optional<Vehicle> lock(PlateNumber plateNumber) { return findOne(SELECT + " FOR UPDATE", VehicleDaoJdbc::read, plateNumber.value()); }

    @Override public void insert(Vehicle v) {
        insert("Vehicle " + v.plateNumber() + " has just been registered from another workstation: search again.",
                "INSERT INTO vehicle (plate_number, category, make, model, colour, owner, valid_until) VALUES (?, ?, ?, ?, ?, ?, ?)",
                v.plateNumber().value(), v.category(), v.make(), v.model(), v.colour(), v.owner(), v.validUntil());
    }

    @Override public void update(Vehicle v) {
        write("UPDATE vehicle SET colour = ?, owner = ?, valid_until = ? WHERE plate_number = ?",
                v.colour(), v.owner(), v.validUntil(), v.plateNumber().value());
    }

    private static Vehicle read(ResultSet rs) throws SQLException {
        return CategoryCatalogue.create(rs.getString("category"), new VehicleData(
                new PlateNumber(rs.getString("plate_number")), rs.getString("make"), rs.getString("model"),
                rs.getString("colour"), rs.getString("owner"), rs.getObject("valid_until", LocalDate.class)));
    }
}
