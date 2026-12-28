package ma.autovisa.persistence.jdbc;

import java.time.LocalDateTime;
import java.util.List;
import ma.autovisa.domain.Invoice;
import ma.autovisa.persistence.InvoiceDao;

public class InvoiceDaoJdbc extends DaoJdbc implements InvoiceDao {
    public InvoiceDaoJdbc(ConnectionSource source) { super(source); }

    @Override public void insert(Invoice invoice) {
        write("INSERT INTO invoice (number, inspection_number, round, issued_at, customer, plate_number, description, amount_excl_tax) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                invoice.number(), invoice.inspectionNumber(), invoice.round(), invoice.date(), invoice.customer(), invoice.plateNumber(), invoice.description(), invoice.amountExclTax());
    }

    @Override public List<Invoice> ofInspection(long inspectionNumber) {
        return list("SELECT * FROM invoice WHERE inspection_number = ? ORDER BY round",
                rs -> new Invoice(rs.getLong("number"), rs.getLong("inspection_number"), rs.getInt("round"), rs.getObject("issued_at", LocalDateTime.class),
                        rs.getString("customer"), rs.getString("plate_number"), rs.getString("description"), rs.getBigDecimal("amount_excl_tax")), inspectionNumber);
    }
}
