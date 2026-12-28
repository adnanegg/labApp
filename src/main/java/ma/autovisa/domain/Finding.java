package ma.autovisa.domain;

/** Result of a check, before it becomes a line of the report. */
public record Finding(Severity severity, Double value, String notes) { }
