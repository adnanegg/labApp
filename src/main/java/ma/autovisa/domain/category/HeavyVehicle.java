package ma.autovisa.domain.category;

import java.math.BigDecimal;
import java.util.List;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.MeasurementThreshold;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.VerdictRule;

/** Heavy vehicle: air brakes and suspension are added to the common core. */
public class HeavyVehicle extends Vehicle {
    public static final String CODE = "HV";
    private static final VerdictRule RULE = new HeavyVehicleRule();
    private static final List<Checkpoint> POINTS = List.of(
            new Checkpoint("AIR_BRAKES", "Air brakes", true,
                    new MeasurementThreshold("BRAKING", "%", true, 50, 45, 35)),
            Checkpoint.visual("SUSPENSION", "Suspension"));

    public HeavyVehicle(VehicleData d) { super(d); }

    @Override public String category() { return CODE; }
    @Override public VerdictRule verdictRule() { return RULE; }
    @Override public BigDecimal inspectionFee() { return new BigDecimal("500.00"); }
    @Override protected int validityInMonths() { return 6; }
    @Override protected List<Checkpoint> specificPoints() { return POINTS; }

    public static class Provider implements CategoryProvider {
        @Override public String code() { return CODE; }
        @Override public String label() { return "Heavy vehicle"; }
        @Override public Vehicle create(VehicleData d) { return new HeavyVehicle(d); }
    }
}
