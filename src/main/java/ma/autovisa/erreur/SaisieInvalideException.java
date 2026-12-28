package ma.autovisa.erreur;

/** Valeur saisie absente ou mal formée. */
public class SaisieInvalideException extends RegleMetierException {
    public SaisieInvalideException(String message) { super(message); }
}
