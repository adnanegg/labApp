package ma.autovisa.service;

import java.util.Comparator;
import ma.autovisa.persistence.InspectionSummary;

/** Sort orders offered for the daily list. */
public enum InspectionSort {
    TIME("Arrival time", Comparator.comparing(InspectionSummary::openingTime)),
    PLATE("Plate number", Comparator.comparing(InspectionSummary::plateNumber)),
    INSPECTOR("Inspector", Comparator.comparing(InspectionSummary::inspector));

    private final String label;
    private final Comparator<InspectionSummary> order;

    InspectionSort(String label, Comparator<InspectionSummary> order) {
        this.label = label;
        this.order = order.thenComparing(InspectionSummary::number);
    }

    public Comparator<InspectionSummary> order() { return order; }
    @Override public String toString() { return label; }
}
