package ma.autovisa.domain;

/**
 * Translates a measured value into a severity. Depending on the quantity, the right side is the high one
 * (braking efficiency) or the low one (smoke opacity).
 */
public record MeasurementThreshold(String measurementType, String unit, boolean higherIsBetter,
                          double compliantLimit, double minorLimit, double majorLimit) {

    public Severity evaluate(double value) {
        if (respects(value, compliantLimit)) return Severity.NONE;
        if (respects(value, minorLimit)) return Severity.MINOR;
        if (respects(value, majorLimit)) return Severity.MAJOR;
        return Severity.CRITICAL;
    }

    private boolean respects(double value, double limit) {
        return higherIsBetter ? value >= limit : value <= limit;
    }
}
