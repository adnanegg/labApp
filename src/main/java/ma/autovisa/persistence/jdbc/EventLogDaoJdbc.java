package ma.autovisa.persistence.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import ma.autovisa.persistence.EventLogDao;

public class EventLogDaoJdbc extends DaoJdbc implements EventLogDao {
    private static final String SELECT = "SELECT recorded_at, kind, user_name, operation, detail FROM event_log ";
    private static final String LATEST_FIRST = "ORDER BY id DESC LIMIT ?";

    public EventLogDaoJdbc(ConnectionSource source) { super(source); }

    @Override public void insert(Entry e) {
        write("INSERT INTO event_log (recorded_at, kind, user_name, operation, detail) VALUES (?, ?, ?, ?, ?)",
                e.recordedAt(), e.kind(), truncate(e.user(), 100), truncate(e.operation(), 150), truncate(e.detail(), 500));
    }

    @Override public List<Entry> latest(Kind kind, int maximum) {
        return kind == null ? list(SELECT + LATEST_FIRST, EventLogDaoJdbc::read, maximum)
                : list(SELECT + "WHERE kind = ? " + LATEST_FIRST, EventLogDaoJdbc::read, kind, maximum);
    }

    private static Entry read(ResultSet rs) throws SQLException {
        return new Entry(rs.getObject("recorded_at", LocalDateTime.class), Kind.valueOf(rs.getString("kind")),
                rs.getString("user_name"), rs.getString("operation"), rs.getString("detail"));
    }

    private static String truncate(String s, int maxLength) { return s.length() <= maxLength ? s : s.substring(0, maxLength - 1) + "…"; }
}
