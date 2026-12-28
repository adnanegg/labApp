package ma.autovisa;

import java.time.LocalDate;
import ma.autovisa.device.DriverProvider;
import ma.autovisa.device.MeasurementMonitor;
import ma.autovisa.device.MeasuringDevice;
import ma.autovisa.domain.Device;

/** Third manufacturer: replies at once, with a value chosen by the test. */
class TestDevice implements MeasuringDevice {
    static double value = 1.0;
    private final boolean calibrated;

    TestDevice(boolean calibrated) { this.calibrated = calibrated; }

    @Override public void runMeasurement(MeasurementMonitor monitor) { monitor.progress(1); }
    @Override public double readValue() { return value; }
    @Override public boolean isCalibrated() { return calibrated; }

    record Provider(String code, String measurementType) implements DriverProvider {
        @Override public String label() { return "Test device"; }
        @Override public MeasuringDevice connect(Device device, LocalDate day) { return new TestDevice(device.calibrationValid(day)); }
    }
}
