package ma.autovisa.persistence;

import java.time.LocalDateTime;
import java.util.List;

public interface EventLogDao {
    enum Kind {
        FAILURE("Failure"), RULE("Rule broken"), ACTION("Action");
        private final String label;
        Kind(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Entry(LocalDateTime recordedAt, Kind kind, String user, String operation, String detail) { }

    void insert(Entry entry);
    /** Most recent first; a null kind means all. */
    List<Entry> latest(Kind kind, int maximum);
}
