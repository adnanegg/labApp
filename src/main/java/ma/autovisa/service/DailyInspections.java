package ma.autovisa.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.autovisa.persistence.InspectionSummary;

/** The day's inspections, indexed by number: finding one does not require going through the whole day. */
public class DailyInspections {
    private final Map<Long, InspectionSummary> byNumber = new HashMap<>();

    public DailyInspections(List<InspectionSummary> inspections) { inspections.forEach(d -> byNumber.put(d.number(), d)); }

    public Optional<InspectionSummary> find(long number) { return Optional.ofNullable(byNumber.get(number)); }
    public List<InspectionSummary> sortBy(InspectionSort sort) { return byNumber.values().stream().sorted(sort.order()).toList(); }
}
