package ma.autovisa.persistence;

import java.util.List;
import ma.autovisa.domain.Invoice;

public interface InvoiceDao {
    void insert(Invoice invoice);
    List<Invoice> ofInspection(long inspectionNumber);
}
