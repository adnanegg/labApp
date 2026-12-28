package ma.autovisa.error;

/** Operation the inspection's path does not provide for in its current state. */
public class ForbiddenTransitionException extends BusinessRuleException {
    public ForbiddenTransitionException(String message) { super(message); }
}
