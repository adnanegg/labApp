package ma.autovisa.domain;

/** Centre manager: inventory, certifications, retests, event log and statistics. */
public class CentreManager extends User {
    public CentreManager(int id, String username, String lastName, String firstName) { super(id, username, lastName, firstName); }
    @Override public Role role() { return Role.MANAGER; }
}
