package ma.autovisa.domaine;

/** Opérations soumises au parcours réglementaire du dossier. */
public enum Operation {
    SAISIR("saisir un résultat"), CLOTURER("clôturer"), ANNULER("annuler"), ABANDONNER("abandonner"),
    ROUVRIR("rouvrir en contre-visite"), REAFFECTER("réaffecter");

    private final String libelle;
    Operation(String libelle) { this.libelle = libelle; }
    @Override public String toString() { return libelle; }
}
