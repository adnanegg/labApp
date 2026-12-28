package ma.autovisa.erreur;

/** Le matériel ou l'infrastructure a failli : l'utilisateur n'y est pour rien. */
public class PanneTechniqueException extends AutoVisaException {
    public PanneTechniqueException(String message, Throwable cause) { super(message, cause); }
}
