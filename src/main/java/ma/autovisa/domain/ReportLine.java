package ma.autovisa.domain;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Line of a report. No setter: a recorded value never changes.
 * The constructor is visible only in the package; only {@link Report} creates lines.
 */
public final class ReportLine {
    private final Checkpoint point;
    private final Finding finding;
    private final Inspector inspector;
    private final Device device;
    private final LocalDateTime recordedAt;

    ReportLine(Checkpoint point, Finding finding, Inspector inspector, Device device, LocalDateTime recordedAt) {
        this.point = point;
        this.finding = finding;
        this.inspector = inspector;
        this.device = device;
        this.recordedAt = recordedAt;
    }

    public Checkpoint point() { return point; }
    public Finding finding() { return finding; }
    public Inspector inspector() { return inspector; }
    /** Device used, or {@code null} if the result was entered by hand. */
    public Device device() { return device; }
    public LocalDateTime recordedAt() { return recordedAt; }

    public String displayedValue() {
        if (finding.value() == null) return "—";
        String unit = !point.isMeasurable() ? "" : point.threshold().unit().equals("%") ? "%" : " " + point.threshold().unit();
        return String.format(Locale.UK, "%.2f%s", finding.value(), unit);
    }
}
