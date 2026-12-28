package ma.autovisa.error;

/** The device's calibration has expired: no measurement is acceptable. */
public class DeviceNotCalibratedException extends BusinessRuleException {
    public DeviceNotCalibratedException(String message) { super(message); }
}
