package ma.autovisa.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.error.InvalidInputException;

/**
 * Vehicle presented to the centre. The common core is fixed here; each category only brings
 * its own points, its verdict rule, its fee and its validity period.
 */
public abstract class Vehicle {
    private static final List<Checkpoint> COMMON_CORE = List.of(
            Checkpoint.visual("LIGHTING", "Lighting"),
            Checkpoint.visual("TYRES", "Tyres"),
            Checkpoint.visual("BODYWORK", "Bodywork"),
            Checkpoint.visual("STEERING", "Steering"),
            new Checkpoint("OPACITY", "Smoke opacity", false,
                    new MeasurementThreshold("OPACITY", "m⁻¹", false, 1.5, 2.0, 3.0)));

    private final PlateNumber plateNumber;
    private final String make;
    private final String model;
    private String colour;
    private String owner;
    private LocalDate validUntil;

    protected Vehicle(VehicleData d) {
        this.plateNumber = d.plateNumber();
        this.make = require(d.make(), "the make");
        this.model = require(d.model(), "the model");
        this.validUntil = d.validUntil();
        updateDetails(d.colour(), d.owner());
    }

    private static String require(String value, String name) {
        if (value == null || value.isBlank()) throw new InvalidInputException("Enter " + name + ".");
        return value.strip();
    }

    /** Full list of checks. Final: no category can cut into the common core. */
    public final List<Checkpoint> pointsToCheck() {
        List<Checkpoint> points = new ArrayList<>(COMMON_CORE);
        points.addAll(specificPoints());
        return List.copyOf(points);
    }

    public abstract String category();
    public abstract VerdictRule verdictRule();
    public abstract BigDecimal inspectionFee();
    protected abstract int validityInMonths();
    protected List<Checkpoint> specificPoints() { return List.of(); }

    /** Validity extended after a pass, ended the same day otherwise. */
    void updateValidity(Verdict verdict, LocalDate day) {
        validUntil = verdict == Verdict.PASS ? day.plusMonths(validityInMonths()) : day;
    }

    /** Only the colour and the owner change during a vehicle's life. */
    public void updateDetails(String colour, String owner) {
        this.colour = require(colour, "the colour");
        this.owner = require(owner, "the owner");
    }

    public PlateNumber plateNumber() { return plateNumber; }
    public String make() { return make; }
    public String model() { return model; }
    public String colour() { return colour; }
    public String owner() { return owner; }
    public LocalDate validUntil() { return validUntil; }

    /** Same plate, same vehicle: neither the colour nor the owner counts. */
    @Override public final boolean equals(Object o) {
        return o instanceof Vehicle v && plateNumber.equals(v.plateNumber);
    }
    @Override public final int hashCode() { return plateNumber.hashCode(); }
}
