package ma.autovisa.device;

import java.time.LocalDate;
import ma.autovisa.device.vendor.RegisterSmokeMeter;
import ma.autovisa.domain.Device;
import ma.autovisa.error.DeviceFailureException;

/** Translates the smoke meter's registers into {@link MeasuringDevice}. */
public class SmokeMeterAdapter implements MeasuringDevice {
    private final RegisterSmokeMeter smokeMeter;
    private final boolean calibrated;
    private double value = Double.NaN;

    public SmokeMeterAdapter(RegisterSmokeMeter smokeMeter, boolean calibrated) {
        this.smokeMeter = smokeMeter;
        this.calibrated = calibrated;
    }

    @Override public void runMeasurement(MeasurementMonitor monitor) {
        smokeMeter.write(RegisterSmokeMeter.COMMAND, 1);
        try {
            int state;
            do {
                Polling.pause(monitor);
                state = smokeMeter.read(RegisterSmokeMeter.STATE);
                if (state < 0) throw new DeviceFailureException("The smoke meter stopped during the measurement.", null);
                monitor.progress(state / 100.0);
            } while (state < 100);
            value = smokeMeter.read(RegisterSmokeMeter.VALUE) / 100.0;
        } finally {
            smokeMeter.write(RegisterSmokeMeter.COMMAND, 0);
        }
    }

    @Override public double readValue() { return value; }
    @Override public boolean isCalibrated() { return calibrated; }

    public static class Provider implements DriverProvider {
        @Override public String code() { return "REG_SMOKE"; }
        @Override public String label() { return "Smoke meter (registers)"; }
        @Override public String measurementType() { return "OPACITY"; }
        @Override public MeasuringDevice connect(Device device, LocalDate day) {
            return new SmokeMeterAdapter(new RegisterSmokeMeter(), device.calibrationValid(day));
        }
    }
}
