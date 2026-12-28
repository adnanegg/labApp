package ma.autovisa.erreur;

/** Le serveur de base de données ne répond pas. */
public class BaseInjoignableException extends PanneTechniqueException {
    public BaseInjoignableException(Throwable cause) { super("La base de données est injoignable. Rien n'a été enregistré ; réessayez dès que le serveur est rétabli.", cause); }
}
