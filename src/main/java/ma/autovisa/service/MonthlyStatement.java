package ma.autovisa.service;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import ma.autovisa.domain.Printable;
import ma.autovisa.domain.PrintableDocument;
import ma.autovisa.domain.PrintableDocument.Field;
import ma.autovisa.persistence.StatisticsDao.Row;

/** Statistical statement of a month. It prints with the same button as the other documents. */
public record MonthlyStatement(YearMonth month, List<Row> lines) implements Printable {

    public int totalInspections() { return lines.stream().mapToInt(Row::inspections).sum(); }

    /** Share of inspections closed with a retest ordered, between 0 and 1. */
    public double retestRate() {
        int total = totalInspections();
        return total == 0 ? 0 : lines.stream().mapToInt(Row::retestsOrdered).sum() / (double) total;
    }

    public static String percentage(double rate) { return String.format(Locale.UK, "%.1f%%", rate * 100); }

    @Override public String fileName() { return "Statement-" + month; }

    @Override public PrintableDocument toDocument() {
        List<List<String>> table = new ArrayList<>();
        for (Row l : lines)
            table.add(List.of(l.category(), l.inspector(), String.valueOf(l.inspections()), String.valueOf(l.retestsOrdered()),
                    percentage(l.retestsOrdered() / (double) l.inspections())));
        String label = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK).format(month);
        return new PrintableDocument("Monthly statistical statement", label, List.of(new Field("Period", label)),
                List.of("Category", "Inspector", "Inspections", "Retests", "Rate"), table,
                List.of(new Field("Total inspections", String.valueOf(totalInspections())), new Field("Retest rate", percentage(retestRate()))));
    }
}
