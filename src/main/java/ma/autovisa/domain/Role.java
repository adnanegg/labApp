package ma.autovisa.domain;

public enum Role {
    RECEPTION("Receptionist"), INSPECTOR("Inspector"), MANAGER("Centre manager");

    private final String label;
    Role(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
