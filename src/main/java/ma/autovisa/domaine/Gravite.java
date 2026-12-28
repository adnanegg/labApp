package ma.autovisa.domaine;

/** Gravité d'un constat, de la moins à la plus sévère (l'ordre de déclaration compte). */
public enum Gravite {
    AUCUN("Conforme"), MINEUR("Défaut mineur"), MAJEUR("Défaut majeur"), CRITIQUE("Défaut critique");

    private final String libelle;
    Gravite(String libelle) { this.libelle = libelle; }
    public boolean estDefaut() { return this != AUCUN; }
    @Override public String toString() { return libelle; }
}
