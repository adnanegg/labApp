package ma.autovisa.domain;

/** Person who signs in to the software. */
public abstract class User {
    private final int id;
    private final String username;
    private final String lastName;
    private final String firstName;

    protected User(int id, String username, String lastName, String firstName) {
        this.id = id;
        this.username = username;
        this.lastName = lastName;
        this.firstName = firstName;
    }

    public abstract Role role();

    public int id() { return id; }
    public String username() { return username; }
    public String lastName() { return lastName; }
    public String firstName() { return firstName; }
    public String fullName() { return firstName + " " + lastName; }

    @Override public boolean equals(Object o) { return o instanceof User u && u.id == id; }
    @Override public int hashCode() { return Integer.hashCode(id); }
    @Override public String toString() { return fullName(); }
}
