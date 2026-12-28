package ma.autovisa.domain;

/** Operations subject to the regulatory path of the inspection. */
public enum Operation {
    RECORD("record a finding"), CLOSE("close"), CANCEL("cancel"), ABANDON("abandon"),
    REOPEN("reopen for retest"), REASSIGN("reassign");

    private final String label;
    Operation(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
