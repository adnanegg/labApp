package ma.autovisa.erreur;

/** Le rôle de l'utilisateur ne lui ouvre pas cette opération. */
public class AccesRefuseException extends RegleMetierException {
    public AccesRefuseException(String message) { super(message); }
}
