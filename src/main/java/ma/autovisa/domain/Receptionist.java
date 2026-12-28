package ma.autovisa.domain;

/** Receptionist: vehicles, opening inspections and printing. */
public class Receptionist extends User {
    public Receptionist(int id, String username, String lastName, String firstName) { super(id, username, lastName, firstName); }
    @Override public Role role() { return Role.RECEPTION; }
}
