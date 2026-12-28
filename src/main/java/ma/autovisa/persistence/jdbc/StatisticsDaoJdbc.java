package ma.autovisa.persistence.jdbc;

import java.time.YearMonth;
import java.util.List;
import ma.autovisa.persistence.StatisticsDao;

public class StatisticsDaoJdbc extends DaoJdbc implements StatisticsDao {
    public StatisticsDaoJdbc(ConnectionSource source) { super(source); }

    @Override public List<Row> ofMonth(YearMonth month) {
        return list("SELECT v.category, u.first_name, u.last_name, COUNT(*) AS inspections, "
                + "SUM(CASE WHEN r.verdict = 'RETEST' THEN 1 ELSE 0 END) AS retests "
                + "FROM report r JOIN inspection i ON i.number = r.inspection_number "
                + "JOIN vehicle v ON v.plate_number = i.plate_number JOIN app_user u ON u.id = i.inspector_id "
                + "WHERE r.round = 1 AND r.closed_at >= ? AND r.closed_at < ? "
                + "GROUP BY v.category, u.id, u.first_name, u.last_name ORDER BY v.category, u.last_name",
                rs -> new Row(rs.getString("category"), rs.getString("first_name") + " " + rs.getString("last_name"), rs.getInt("inspections"), rs.getInt("retests")),
                month.atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay());
    }
}
