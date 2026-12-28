package ma.autovisa.device;

import java.time.LocalDate;
import ma.autovisa.device.vendor.SerialBrakeTester;
import ma.autovisa.domain.Device;
import ma.autovisa.error.DeviceFailureException;

/** Translates the brake tester's frame dialogue into {@link MeasuringDevice}. */
public class BrakeTesterAdapter implements MeasuringDevice {
    private final SerialBrakeTester brakeTester;
    private final boolean calibrated;
    private double value = Double.NaN;

    public BrakeTesterAdapter(SerialBrakeTester brakeTester, boolean calibrated) {
        this.brakeTester = brakeTester;
        this.calibrated = calibrated;
    }

    @Override public void runMeasurement(MeasurementMonitor monitor) {
        if (!"ACK".equals(brakeTester.send("START"))) throw new DeviceFailureException("The brake tester refuses to start.", null);
        try {
            while (true) {
                Polling.pause(monitor);
                String[] reply = brakeTester.send("STAT").split(";");
                switch (reply[0]) {
                    case "RUN" -> monitor.progress(Double.parseDouble(reply[1]));
                    case "END" -> { value = Double.parseDouble(reply[1]); monitor.progress(1); return; }
                    default -> throw new DeviceFailureException("Unexpected reply from the brake tester.", null);
                }
            }
        } finally {
            brakeTester.send("STOP"); // never leave the rollers running, even after an interruption
        }
    }

    @Override public double readValue() { return value; }
    @Override public boolean isCalibrated() { return calibrated; }

    public static class Provider implements DriverProvider {
        @Override public String code() { return "SERIAL_BRAKE"; }
        @Override public String label() { return "Brake tester (serial link)"; }
        @Override public String measurementType() { return "BRAKING"; }
        @Override public MeasuringDevice connect(Device device, LocalDate day) {
            return new BrakeTesterAdapter(new SerialBrakeTester(), device.calibrationValid(day));
        }
    }
}
