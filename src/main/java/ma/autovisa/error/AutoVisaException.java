package ma.autovisa.error;

/**
 * Root of the errors the software can explain to the user.
 * Only two families descend from it: the broken rule and the failure.
 * This distinction is what feeds the event log.
 */
public abstract class AutoVisaException extends RuntimeException {
    protected AutoVisaException(String message, Throwable cause) { super(message, cause); }
}
