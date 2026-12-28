package ma.autovisa.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import ma.autovisa.domain.CentreRules;

/** Turns the legal deadline into a bound for the database. */
final class Deadlines {
    private Deadlines() { }

    /** An inspection closed before this instant can no longer lead to a retest. */
    static LocalDateTime earliestClosing(LocalDate day) {
        return day.minusDays(CentreRules.RETEST_DEADLINE_DAYS).atStartOfDay();
    }
}
