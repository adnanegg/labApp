package ma.autovisa.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import ma.autovisa.domain.PrintableDocument.Field;

/** Invoice issued on closing. It copies the customer: a later sale of the vehicle must not rewrite it. */
public record Invoice(long number, long inspectionNumber, int round, LocalDateTime date, String customer,
                      String plateNumber, String description, BigDecimal amountExclTax) implements Printable {

    public static final BigDecimal VAT_RATE = new BigDecimal("0.20");

    public BigDecimal vatAmount() { return amountExclTax.multiply(VAT_RATE).setScale(2, RoundingMode.HALF_UP); }
    public BigDecimal amountInclTax() { return amountExclTax.add(vatAmount()).setScale(2, RoundingMode.HALF_UP); }

    @Override public String fileName() { return "Invoice-" + number; }

    @Override public PrintableDocument toDocument() {
        return new PrintableDocument("Invoice", "Invoice no. " + number,
                List.of(new Field("Customer", customer),
                        new Field("Plate number", plateNumber),
                        new Field("Inspection", "no. " + inspectionNumber),
                        new Field("Date", DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").format(date))),
                List.of("Description", "Quantity", "Amount excl. tax"),
                List.of(List.of(description, "1", amountExclTax.setScale(2, RoundingMode.HALF_UP) + " MAD")),
                List.of(new Field("VAT (20%)", vatAmount() + " MAD"), new Field("Total incl. tax", amountInclTax() + " MAD")));
    }
}
