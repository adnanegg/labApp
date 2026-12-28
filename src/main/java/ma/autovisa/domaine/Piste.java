package ma.autovisa.domaine;

/** Ligne de contrôle physique du centre. Nommée « piste » pour ne pas la confondre avec une ligne de procès-verbal. */
public record Piste(int numero, String libelle) {
    @Override public String toString() { return libelle; }
}
