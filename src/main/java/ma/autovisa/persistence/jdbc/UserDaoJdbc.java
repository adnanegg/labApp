package ma.autovisa.persistence.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import ma.autovisa.domain.CentreManager;
import ma.autovisa.domain.Certification;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Receptionist;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.User;
import ma.autovisa.persistence.UserDao;

public class UserDaoJdbc extends DaoJdbc implements UserDao {
    private static final String COLUMNS = "SELECT id, username, password_hash, last_name, first_name, role, inspection_count FROM app_user ";
    private static final String CERTIFICATIONS =
            "SELECT c.inspector_id, c.obtained_on, c.expires_on, d.id, d.serial_number, d.description, d.driver_code, d.calibrated_until "
            + "FROM certification c JOIN device d ON d.id = c.device_id WHERE d.active = TRUE ";

    public UserDaoJdbc(ConnectionSource source) { super(source); }

    @Override public Optional<Account> findAccount(String username) {
        return findOne(COLUMNS + "WHERE username = ? AND active = TRUE",
                rs -> new Account(read(rs), rs.getString("password_hash")), username);
    }

    @Override public List<Inspector> inspectors() {
        List<Inspector> list = list(COLUMNS + "WHERE role = 'INSPECTOR' AND active = TRUE ORDER BY last_name, first_name", rs -> (Inspector) read(rs));
        Map<Integer, Inspector> byId = list.stream().collect(Collectors.toMap(Inspector::id, Function.identity()));
        list(CERTIFICATIONS + "ORDER BY d.description", rs -> attach(byId.get(rs.getInt("inspector_id")), rs));
        return list;
    }

    @Override public Optional<Inspector> inspector(int id) {
        Optional<Inspector> found = findOne(COLUMNS + "WHERE id = ? AND role = 'INSPECTOR' AND active = TRUE", rs -> (Inspector) read(rs), id);
        found.ifPresent(i -> list(CERTIFICATIONS + "AND c.inspector_id = ?", rs -> attach(i, rs), id));
        return found;
    }

    @Override public void insertInspector(String username, String hash, String lastName, String firstName) {
        insert("The username “" + username + "” is already taken.",
                "INSERT INTO app_user (username, password_hash, last_name, first_name, role) VALUES (?, ?, ?, ?, 'INSPECTOR')",
                username, hash, lastName, firstName);
    }

    @Override public void deactivate(int id) { write("UPDATE app_user SET active = FALSE WHERE id = ?", id); }

    /** Increment done by the database: two simultaneous closings do count as two. */
    @Override public void incrementCount(Inspector i) {
        write("UPDATE app_user SET inspection_count = inspection_count + 1 WHERE id = ?", i.id());
    }

    /** A renewal replaces the dates of the existing certification. */
    @Override public void saveCertification(Certification certification) {
        source.execute(() -> {
            removeCertification(certification);
            return write("INSERT INTO certification (inspector_id, device_id, obtained_on, expires_on) VALUES (?, ?, ?, ?)",
                    certification.inspector().id(), certification.device().id(), certification.obtainedOn(), certification.expiresOn());
        });
    }

    @Override public void removeCertification(Certification certification) {
        write("DELETE FROM certification WHERE inspector_id = ? AND device_id = ?", certification.inspector().id(), certification.device().id());
    }

    private static Certification attach(Inspector i, ResultSet rs) throws SQLException {
        return i == null ? null : new Certification(i, DeviceDaoJdbc.read(rs),
                rs.getObject("obtained_on", LocalDate.class), rs.getObject("expires_on", LocalDate.class));
    }

    private static User read(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String username = rs.getString("username"), lastName = rs.getString("last_name"), firstName = rs.getString("first_name");
        return switch (Role.valueOf(rs.getString("role"))) {
            case RECEPTION -> new Receptionist(id, username, lastName, firstName);
            case INSPECTOR -> new Inspector(id, username, lastName, firstName, rs.getInt("inspection_count"));
            case MANAGER -> new CentreManager(id, username, lastName, firstName);
        };
    }
}
