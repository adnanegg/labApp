package ma.autovisa.persistence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Report;
import ma.autovisa.domain.ReportLine;

public interface InspectionDao {
    Optional<Inspection> find(long number);
    /** Like {@link #find}, but reserves the inspection until the end of the transaction. */
    Optional<Inspection> lock(long number);
    void insert(Inspection inspection);
    void update(Inspection inspection);
    void insertReport(Report report);
    void insertLine(Report report, ReportLine line);
    void saveVerdict(Report report);
    /** Inspection still active (open, in progress or awaiting retest) for this vehicle. */
    Optional<Long> activeInspection(PlateNumber plateNumber);
    /** Inspections opened that day, plus those from another day still on the lanes. */
    List<InspectionSummary> ofDay(LocalDate day);
    List<InspectionSummary> awaitingRetest();
    List<InspectionSummary> history(PlateNumber plateNumber);
    /** Marks as lapsed the inspections closed before the limit; returns how many. */
    int lapseOverdue(LocalDateTime closedBefore);
}
