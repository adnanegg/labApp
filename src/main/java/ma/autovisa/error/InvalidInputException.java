package ma.autovisa.error;

/** Input missing or malformed. */
public class InvalidInputException extends BusinessRuleException {
    public InvalidInputException(String message) { super(message); }
}
