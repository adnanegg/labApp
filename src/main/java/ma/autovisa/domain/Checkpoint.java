package ma.autovisa.domain;

/** Regulatory point to check. The threshold is null when the point is judged by eye. */
public record Checkpoint(String code, String label, boolean braking, MeasurementThreshold threshold) {

    public static Checkpoint visual(String code, String label) {
        return new Checkpoint(code, label, false, null);
    }

    public boolean isMeasurable() { return threshold != null; }
}
