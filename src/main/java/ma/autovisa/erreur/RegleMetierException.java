package ma.autovisa.erreur;

/** L'utilisateur a demandé quelque chose que le métier interdit : le logiciel fonctionne, il refuse. */
public class RegleMetierException extends AutoVisaException {
    public RegleMetierException(String message) { super(message, null); }
}
