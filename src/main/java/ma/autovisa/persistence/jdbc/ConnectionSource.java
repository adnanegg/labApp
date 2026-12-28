package ma.autovisa.persistence.jdbc;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.function.Supplier;
import ma.autovisa.error.DatabaseUnreachableException;
import ma.autovisa.error.TechnicalFailureException;
import ma.autovisa.persistence.Transactions;

/**
 * The only place where a connection is opened and closed. During a transaction, the connection is
 * attached to the running thread: all DAOs called by that thread write through the same one.
 */
public class ConnectionSource implements Transactions {
    /** Work given a connection that the caller neither opens nor closes. */
    @FunctionalInterface
    interface Work<T> { T execute(Connection connection) throws SQLException; }

    private final String url;
    private final String user;
    private final String password;
    private final ThreadLocal<Connection> currentTransaction = new ThreadLocal<>();

    public ConnectionSource(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Reads the settings from the environment, or else from autovisa.properties. */
    public static ConnectionSource fromConfiguration() {
        Properties p = new Properties();
        Path file = Path.of(System.getProperty("autovisa.config", "autovisa.properties"));
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file)) {
                p.load(r);
            } catch (IOException e) {
                throw new TechnicalFailureException("The file " + file.toAbsolutePath() + " cannot be read.", e);
            }
        }
        String url = parameter("AUTOVISA_DB_URL", p, "db.url");
        if (url == null)
            throw new TechnicalFailureException("Connection not configured: create " + file.toAbsolutePath()
                    + " from autovisa.properties.example.", null);
        return new ConnectionSource(url, parameter("AUTOVISA_DB_USER", p, "db.user"), parameter("AUTOVISA_DB_PASSWORD", p, "db.password"));
    }

    private static String parameter(String variable, Properties p, String key) {
        String v = System.getenv(variable);
        return v != null ? v : p.getProperty(key);
    }

    @Override public <T> T execute(Supplier<T> work) {
        if (currentTransaction.get() != null) return work.get(); // already in a transaction: join it
        try (Connection c = open()) {
            c.setAutoCommit(false);
            currentTransaction.set(c);
            try {
                T result = work.get();
                c.commit();
                return result;
            } catch (RuntimeException | Error | SQLException e) {
                rollBack(c, e);
                throw e;
            } finally {
                currentTransaction.remove();
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** If the rollback itself fails (server stopped), the server rolls back on its side: keep the original error. */
    private static void rollBack(Connection c, Throwable original) {
        try {
            c.rollback();
        } catch (SQLException e) {
            original.addSuppressed(e);
        }
    }

    /** Light query, for the status bar indicator. */
    public boolean isReachable() {
        try (Connection c = open()) {
            return c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    <T> T withConnection(Work<T> work) {
        try {
            Connection current = currentTransaction.get();
            if (current != null) return work.execute(current);
            try (Connection c = open()) {
                return work.execute(c);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    private Connection open() throws SQLException { return DriverManager.getConnection(url, user, password); }

    /** SQLSTATE codes are standardised: this translation holds for every server. */
    private static TechnicalFailureException translate(SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        if (state.startsWith("08") || state.startsWith("57P")) return new DatabaseUnreachableException(e);
        if (state.startsWith("28")) return new TechnicalFailureException("The database refuses the connection: check the account in autovisa.properties.", e);
        if (state.startsWith("23")) return new DuplicateException(e);
        if (state.startsWith("40")) return new TechnicalFailureException("Another workstation was working on the same data. Nothing was recorded; try again.", e);
        return new TechnicalFailureException("The database rejected the operation. Nothing was recorded.", e);
    }

    /** Integrity constraint violated. Internal to this package: each DAO turns it into a business message. */
    static class DuplicateException extends TechnicalFailureException {
        DuplicateException(SQLException e) { super("A database constraint forbids this record. Nothing was recorded.", e); }
    }
}
