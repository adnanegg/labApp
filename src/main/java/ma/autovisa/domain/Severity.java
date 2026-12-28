package ma.autovisa.domain;

/** Severity of a finding, from least to most severe (the declaration order matters). */
public enum Severity {
    NONE("Compliant"), MINOR("Minor defect"), MAJOR("Major defect"), CRITICAL("Critical defect");

    private final String label;
    Severity(String label) { this.label = label; }
    public boolean isDefect() { return this != NONE; }
    @Override public String toString() { return label; }
}
