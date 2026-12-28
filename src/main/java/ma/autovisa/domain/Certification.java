package ma.autovisa.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import ma.autovisa.error.InvalidInputException;

/** Association class between an inspector and a device: it alone carries the two dates. */
public class Certification {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final Inspector inspector;
    private final Device device;
    private final LocalDate obtainedOn;
    private final LocalDate expiresOn;

    public Certification(Inspector inspector, Device device, LocalDate obtainedOn, LocalDate expiresOn) {
        if (obtainedOn == null || expiresOn == null || !expiresOn.isAfter(obtainedOn))
            throw new InvalidInputException("The expiry date must be after the date obtained.");
        this.inspector = inspector;
        this.device = device;
        this.obtainedOn = obtainedOn;
        this.expiresOn = expiresOn;
        inspector.addCertification(this);
    }

    /** Valid from the day obtained to the day of expiry, both included. */
    public boolean isValid(LocalDate day) { return !day.isBefore(obtainedOn) && !day.isAfter(expiresOn); }

    String period() { return "from " + FORMAT.format(obtainedOn) + " to " + FORMAT.format(expiresOn); }
    public Inspector inspector() { return inspector; }
    public Device device() { return device; }
    public LocalDate obtainedOn() { return obtainedOn; }
    public LocalDate expiresOn() { return expiresOn; }
}
