package ma.autovisa.domaine;

import java.util.Set;

/** Cycle de vie du dossier. Chaque état énumère ce qu'il autorise ; tout le reste est refusé. */
public enum EtatDossier {
    OUVERT("Ouvert", Operation.SAISIR, Operation.ANNULER, Operation.REAFFECTER),
    EN_COURS("En cours", Operation.SAISIR, Operation.CLOTURER, Operation.ABANDONNER, Operation.REAFFECTER),
    ATTENTE_CONTRE_VISITE("En attente de contre-visite", Operation.ROUVRIR),
    CLOTURE_FAVORABLE("Clôturé favorable"),
    CLOTURE_DEFAVORABLE("Clôturé défavorable"),
    CADUC("Caduc"),
    ANNULE("Annulé"),
    ABANDONNE("Abandonné");

    private final String libelle;
    private final Set<Operation> autorisees;

    EtatDossier(String libelle, Operation... autorisees) {
        this.libelle = libelle;
        this.autorisees = Set.of(autorisees);
    }

    public boolean autorise(Operation operation) { return autorisees.contains(operation); }

    static EtatDossier apres(Verdict verdict) {
        return switch (verdict) {
            case FAVORABLE -> CLOTURE_FAVORABLE;
            case DEFAVORABLE -> CLOTURE_DEFAVORABLE;
            case CONTRE_VISITE -> ATTENTE_CONTRE_VISITE;
        };
    }

    @Override public String toString() { return libelle; }
}
