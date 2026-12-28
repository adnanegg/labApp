package ma.autovisa.error;

/** No vehicle registered under this plate number. */
public class UnknownVehicleException extends BusinessRuleException {
    public UnknownVehicleException(String message) { super(message); }
}
