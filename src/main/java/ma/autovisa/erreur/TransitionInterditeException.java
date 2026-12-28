package ma.autovisa.erreur;

/** Opération que le parcours du dossier ne prévoit pas dans son état actuel. */
public class TransitionInterditeException extends RegleMetierException {
    public TransitionInterditeException(String message) { super(message); }
}
