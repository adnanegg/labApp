package ma.autovisa.domain;

/** The only three verdicts provided for by the regulations. */
public enum Verdict {
    PASS("Pass"), FAIL("Fail"), RETEST("Retest required");

    private final String label;
    Verdict(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
