package ma.autovisa.service;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Printable;
import ma.autovisa.domain.Report;
import ma.autovisa.domain.Role;
import ma.autovisa.domain.User;
import ma.autovisa.error.BusinessRuleException;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.persistence.InspectionDao;
import ma.autovisa.persistence.InspectionSummary;
import ma.autovisa.persistence.InvoiceDao;

/** Viewing and printing, available to every role. */
public class QueryService extends GuardedService {
    private static final List<Role> ALL = List.of(Role.values());

    private final InspectionDao inspections;
    private final InvoiceDao invoices;
    private final PdfGenerator generator;

    public QueryService(User user, EventLog log, Clock clock, InspectionDao inspections, InvoiceDao invoices, PdfGenerator generator) {
        super(user, log, clock);
        this.inspections = inspections;
        this.invoices = invoices;
        this.generator = generator;
    }

    public DailyInspections todaysInspections() { return guard("Today's inspections", ALL, () -> new DailyInspections(inspections.ofDay(today()))); }

    public Inspection inspection(long number) {
        return guard("View an inspection", ALL,
                () -> inspections.find(number).orElseThrow(() -> new InvalidInputException("Inspection no. " + number + " does not exist.")));
    }

    public List<InspectionSummary> history(String plateNumber) {
        return guard("Vehicle history", ALL, () -> inspections.history(new PlateNumber(plateNumber)));
    }

    /** Sealed reports and invoices of the inspection, ready for the same print button. */
    public List<Printable> documents(long number) {
        return guard("Documents of inspection no. " + number, ALL, () -> {
            List<Printable> documents = new ArrayList<>();
            inspection(number).reports().stream().filter(Report::isSealed).forEach(documents::add);
            documents.addAll(invoices.ofInspection(number));
            if (documents.isEmpty()) throw new BusinessRuleException("Inspection no. " + number + " is not closed: nothing to print.");
            return documents;
        });
    }

    public Path print(Printable document) { return guard("Printing", ALL, () -> generator.generate(document)); }
}
