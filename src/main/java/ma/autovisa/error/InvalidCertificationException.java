package ma.autovisa.error;

/** Inspector not certified, or certification expired, on the requested device. */
public class InvalidCertificationException extends BusinessRuleException {
    public InvalidCertificationException(String message) { super(message); }
}
