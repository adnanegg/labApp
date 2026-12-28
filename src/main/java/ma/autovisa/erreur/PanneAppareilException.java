package ma.autovisa.erreur;

/** L'appareil de mesure ne répond pas ou répond mal. */
public class PanneAppareilException extends PanneTechniqueException {
    public PanneAppareilException(String message, Throwable cause) { super(message, cause); }
}
