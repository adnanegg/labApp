package ma.autovisa.persistence.jdbc;

import ma.autovisa.persistence.CounterDao;

public class CounterDaoJdbc extends DaoJdbc implements CounterDao {
    public CounterDaoJdbc(ConnectionSource source) { super(source); }

    /** The UPDATE locks the row: a second workstation waits for the end of the first one's transaction. */
    @Override public long next(String name) {
        return source.execute(() -> {
            write("UPDATE counter SET value = value + 1 WHERE name = ?", name);
            return findOne("SELECT value FROM counter WHERE name = ?", rs -> rs.getLong(1), name).orElseThrow();
        });
    }
}
