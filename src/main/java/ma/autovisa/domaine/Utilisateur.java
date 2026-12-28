package ma.autovisa.domaine;

/** Personne qui se connecte au logiciel. */
public abstract class Utilisateur {
    private final int id;
    private final String identifiant;
    private final String nom;
    private final String prenom;

    protected Utilisateur(int id, String identifiant, String nom, String prenom) {
        this.id = id;
        this.identifiant = identifiant;
        this.nom = nom;
        this.prenom = prenom;
    }

    public abstract Role role();

    public int id() { return id; }
    public String identifiant() { return identifiant; }
    public String nom() { return nom; }
    public String prenom() { return prenom; }
    public String nomComplet() { return prenom + " " + nom; }

    @Override public boolean equals(Object o) { return o instanceof Utilisateur u && u.id == id; }
    @Override public int hashCode() { return Integer.hashCode(id); }
    @Override public String toString() { return nomComplet(); }
}
