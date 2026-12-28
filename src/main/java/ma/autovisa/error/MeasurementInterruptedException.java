package ma.autovisa.error;

/** Reading stopped at the inspector's request: nothing is recorded. */
public class MeasurementInterruptedException extends BusinessRuleException {
    public MeasurementInterruptedException(String message) { super(message); }
}
