package ma.autovisa.error;

/** The measuring device does not respond or responds badly. */
public class DeviceFailureException extends TechnicalFailureException {
    public DeviceFailureException(String message, Throwable cause) { super(message, cause); }
}
