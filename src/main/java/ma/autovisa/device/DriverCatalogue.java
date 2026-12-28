package ma.autovisa.device;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;
import ma.autovisa.domain.Device;
import ma.autovisa.error.DeviceFailureException;

/** Installed drivers, discovered at start-up. */
public class DriverCatalogue {
    private final Map<String, DriverProvider> byCode = new TreeMap<>();

    public DriverCatalogue() { ServiceLoader.load(DriverProvider.class).forEach(this::add); }

    public final void add(DriverProvider provider) { byCode.put(provider.code(), provider); }
    public Collection<DriverProvider> all() { return Collections.unmodifiableCollection(byCode.values()); }

    public boolean measures(Device device, String measurementType) {
        DriverProvider provider = byCode.get(device.driverCode());
        return provider != null && provider.measurementType().equals(measurementType);
    }

    public MeasuringDevice connect(Device device, LocalDate day) {
        DriverProvider provider = byCode.get(device.driverCode());
        if (provider == null) throw new DeviceFailureException("No driver installed for " + device.description() + ".", null);
        return provider.connect(device, day);
    }
}
