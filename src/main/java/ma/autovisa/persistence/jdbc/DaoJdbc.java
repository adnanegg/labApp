package ma.autovisa.persistence.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ma.autovisa.error.InvalidInputException;

/**
 * Base of the DAOs. Every query goes through here: parameters always bound by PreparedStatement,
 * statements and results always closed, even after an error.
 */
abstract class DaoJdbc {
    @FunctionalInterface
    interface RowReader<T> { T read(ResultSet rs) throws SQLException; }

    protected final ConnectionSource source;

    DaoJdbc(ConnectionSource source) { this.source = source; }

    protected <T> List<T> list(String sql, RowReader<T> reader, Object... parameters) {
        return source.withConnection(c -> {
            try (PreparedStatement ps = prepare(c, sql, parameters); ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) result.add(reader.read(rs));
                return result;
            }
        });
    }

    protected <T> Optional<T> findOne(String sql, RowReader<T> reader, Object... parameters) {
        return list(sql, reader, parameters).stream().findFirst();
    }

    protected int write(String sql, Object... parameters) {
        return source.withConnection(c -> {
            try (PreparedStatement ps = prepare(c, sql, parameters)) {
                return ps.executeUpdate();
            }
        });
    }

    /** Insertion whose duplicate can be explained to the user. */
    protected void insert(String duplicateMessage, String sql, Object... parameters) {
        try {
            write(sql, parameters);
        } catch (ConnectionSource.DuplicateException e) {
            throw new InvalidInputException(duplicateMessage);
        }
    }

    private static PreparedStatement prepare(Connection c, String sql, Object... parameters) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        try {
            for (int i = 0; i < parameters.length; i++)
                ps.setObject(i + 1, parameters[i] instanceof Enum<?> e ? e.name() : parameters[i]);
            return ps;
        } catch (SQLException e) {
            ps.close();
            throw e;
        }
    }
}
