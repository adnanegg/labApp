package ma.autovisa.domain;

/** Physical inspection lane of the centre, not to be confused with a line of a report. */
public record Lane(int number, String label) {
    @Override public String toString() { return label; }
}
