package ma.autovisa.domaine;

public enum Role {
    ACCUEIL("Agent d'accueil"), INSPECTEUR("Inspecteur"), CHEF("Chef de centre");

    private final String libelle;
    Role(String libelle) { this.libelle = libelle; }
    @Override public String toString() { return libelle; }
}
