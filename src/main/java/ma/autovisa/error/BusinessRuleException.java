package ma.autovisa.error;

/** The user asked for something the business forbids: the software works, it refuses. */
public class BusinessRuleException extends AutoVisaException {
    public BusinessRuleException(String message) { super(message, null); }
}
