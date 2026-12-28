package ma.autovisa.device;

/** The only three things the centre's devices have in common. */
public interface MeasuringDevice {
    /** Runs the measurement and waits for its end. Blocking: call it off the interface thread. */
    void runMeasurement(MeasurementMonitor monitor);
    /** Value of the last completed measurement. */
    double readValue();
    boolean isCalibrated();
}
