package ma.autovisa.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import ma.autovisa.error.InvalidCertificationException;

/** Inspector, with certifications and an inspection counter. */
public class Inspector extends User {
    private final List<Certification> certifications = new ArrayList<>();
    private int inspectionCount;

    public Inspector(int id, String username, String lastName, String firstName, int inspectionCount) {
        super(id, username, lastName, firstName);
        this.inspectionCount = inspectionCount;
    }

    @Override public Role role() { return Role.INSPECTOR; }

    /** Called by the certification itself, so that both ends of the association stay consistent. */
    void addCertification(Certification certification) { certifications.add(certification); }

    public List<Certification> certifications() { return Collections.unmodifiableList(certifications); }

    /** Refuses if no certification is valid for this device on the given day. */
    public void requireCertification(Device device, LocalDate day) {
        Certification certification = certifications.stream().filter(x -> x.device().equals(device)).findFirst()
                .orElseThrow(() -> new InvalidCertificationException(fullName() + " is not certified on " + device.description() + "."));
        if (!certification.isValid(day))
            throw new InvalidCertificationException("The certification of " + fullName() + " on " + device.description()
                    + " is not valid on this date (" + certification.period() + ").");
    }

    void countInspection() { inspectionCount++; }
    public int inspectionCount() { return inspectionCount; }
}
