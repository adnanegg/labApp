package ma.autovisa.error;

/** The hardware or the infrastructure failed: the user is not to blame. */
public class TechnicalFailureException extends AutoVisaException {
    public TechnicalFailureException(String message, Throwable cause) { super(message, cause); }
}
