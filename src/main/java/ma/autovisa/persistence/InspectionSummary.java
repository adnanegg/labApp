package ma.autovisa.persistence;

import java.time.LocalDateTime;
import ma.autovisa.domain.InspectionState;

/** One row of a list: what must be shown, without loading the whole inspection. */
public record InspectionSummary(long number, LocalDateTime openingTime, String plateNumber, String category,
                            int inspectorId, String inspector, int lane, InspectionState state, LocalDateTime visitClosedAt) { }
