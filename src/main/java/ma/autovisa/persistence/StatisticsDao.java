package ma.autovisa.persistence;

import java.time.YearMonth;
import java.util.List;

public interface StatisticsDao {
    /** Inspections and retests ordered over the month, for one category and inspector. */
    record Row(String category, String inspector, int inspections, int retestsOrdered) { }

    List<Row> ofMonth(YearMonth month);
}
