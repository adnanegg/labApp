package ma.autovisa.error;

/** The user's role does not give access to this operation. */
public class AccessRefusedException extends BusinessRuleException {
    public AccessRefusedException(String message) { super(message); }
}
