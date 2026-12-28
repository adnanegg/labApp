package ma.autovisa.device;

import java.time.LocalDate;
import ma.autovisa.domain.Device;

/** Extension point for a new device: an adapter, its provider, one line in META-INF/services. */
public interface DriverProvider {
    String code();
    String label();
    /** Quantity measured, to be matched with the one a checkpoint expects. */
    String measurementType();
    MeasuringDevice connect(Device device, LocalDate day);
}
