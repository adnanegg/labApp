package ma.autovisa.erreur;

/**
 * Racine des erreurs que le logiciel sait expliquer à l'utilisateur.
 * Deux familles seulement en descendent : la règle enfreinte et la panne.
 * C'est cette distinction qui alimente le journal.
 */
public abstract class AutoVisaException extends RuntimeException {
    protected AutoVisaException(String message, Throwable cause) { super(message, cause); }
}
