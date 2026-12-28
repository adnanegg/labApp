package ma.autovisa.service;

import java.nio.file.Path;
import java.time.Clock;
import ma.autovisa.device.DriverCatalogue;
import ma.autovisa.domain.User;
import ma.autovisa.error.AccessRefusedException;
import ma.autovisa.error.AutoVisaException;
import ma.autovisa.persistence.CounterDao;
import ma.autovisa.persistence.DeviceDao;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.InvoiceDao;
import ma.autovisa.persistence.UserDao;
import ma.autovisa.persistence.UserDao.Account;
import ma.autovisa.persistence.VehicleDao;
import ma.autovisa.persistence.jdbc.ConnectionSource;
import ma.autovisa.persistence.jdbc.CounterDaoJdbc;
import ma.autovisa.persistence.jdbc.DeviceDaoJdbc;
import ma.autovisa.persistence.jdbc.EventLogDaoJdbc;
import ma.autovisa.persistence.jdbc.InspectionDaoJdbc;
import ma.autovisa.persistence.jdbc.InvoiceDaoJdbc;
import ma.autovisa.persistence.jdbc.StatisticsDaoJdbc;
import ma.autovisa.persistence.jdbc.UserDaoJdbc;
import ma.autovisa.persistence.jdbc.VehicleDaoJdbc;

/**
 * Assembly point: the only class outside the jdbc package that knows the persistence implementation.
 * It opens a session when a user signs in.
 */
public class Centre implements AutoCloseable {
    private final ConnectionSource source;
    private final Clock clock;
    private final DriverCatalogue drivers;
    private final PdfGenerator generator;
    private final EventLog log;
    private final VehicleDao vehicles;
    private final InspectionDao inspections;
    private final UserDao users;
    private final DeviceDao equipment;
    private final InvoiceDao invoices;
    private final CounterDao counters;

    public Centre(ConnectionSource source, Clock clock, DriverCatalogue drivers, Path directory) {
        this.source = source;
        this.clock = clock;
        this.drivers = drivers;
        this.generator = new PdfGenerator(directory.resolve("documents"));
        this.log = new EventLog(new EventLogDaoJdbc(source), directory.resolve("log").resolve("autovisa.log"), clock);
        this.vehicles = new VehicleDaoJdbc(source);
        this.inspections = new InspectionDaoJdbc(source, vehicles);
        this.users = new UserDaoJdbc(source);
        this.equipment = new DeviceDaoJdbc(source);
        this.invoices = new InvoiceDaoJdbc(source);
        this.counters = new CounterDaoJdbc(source);
    }

    /** Services of the signed-in user. */
    public record Session(User user, ReceptionService reception, InspectionService inspections,
                          ManagementService management, QueryService queries) { }

    public Session signIn(String username, String password) {
        try {
            Account account = users.findAccount(username.strip())
                    .filter(c -> Passwords.check(password, c.hash()))
                    .orElseThrow(() -> new AccessRefusedException("Incorrect username or password."));
            User u = account.user();
            log.action(u.fullName(), "Sign in", u.role().toString());
            return new Session(u,
                    new ReceptionService(u, log, clock, source, vehicles, inspections, users, equipment, counters),
                    new InspectionService(u, log, clock, source, inspections, vehicles, users, equipment, invoices, counters, drivers),
                    new ManagementService(u, log, clock, source, inspections, users, equipment, new StatisticsDaoJdbc(source)),
                    new QueryService(u, log, clock, inspections, invoices, generator));
        } catch (AutoVisaException e) {
            log.failure(username, "Sign in", e);
            throw e;
        }
    }

    public boolean databaseReachable() { return source.isReachable(); }
    public DriverCatalogue drivers() { return drivers; }
    public EventLog log() { return log; }
    @Override public void close() { log.close(); }
}
