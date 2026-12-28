package ma.autovisa.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.User;
import ma.autovisa.error.AccessRefusedException;
import ma.autovisa.error.AutoVisaException;
import ma.autovisa.error.TechnicalFailureException;

/**
 * Base of the services. Every operation goes through {@link #guard}: the access right is checked,
 * the failure logged, and nothing but an AutoVisaException reaches the interface.
 */
abstract class GuardedService {
    protected final User user;
    protected final EventLog log;
    protected final Clock clock;

    GuardedService(User user, EventLog log, Clock clock) {
        this.user = user;
        this.log = log;
        this.clock = clock;
    }

    protected <T> T guard(String operation, List<Role> roles, Supplier<T> work) {
        try {
            if (!roles.contains(user.role()))
                throw new AccessRefusedException("This operation is not available to the role “" + user.role() + "”.");
            return work.get();
        } catch (AutoVisaException e) {
            log.failure(user.fullName(), operation, e);
            throw e;
        } catch (RuntimeException e) {
            log.failure(user.fullName(), operation, e);
            throw new TechnicalFailureException("An unexpected error occurred. It has been logged; the application is still usable.", e);
        }
    }

    protected void trace(String operation, String detail) { log.action(user.fullName(), operation, detail); }

    /** To the second: this is the precision every target database keeps. */
    protected LocalDateTime now() { return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS); }
    protected LocalDate today() { return LocalDate.now(clock); }
}
