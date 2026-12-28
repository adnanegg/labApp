package ma.autovisa.domain.category;

import java.math.BigDecimal;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.VerdictRule;

/** Light vehicle: common core only, three minor defects tolerated. */
public class LightVehicle extends Vehicle {
    public static final String CODE = "LV";
    private static final VerdictRule RULE = new ThresholdRule(3);

    public LightVehicle(VehicleData d) { super(d); }

    @Override public String category() { return CODE; }
    @Override public VerdictRule verdictRule() { return RULE; }
    @Override public BigDecimal inspectionFee() { return new BigDecimal("300.00"); }
    @Override protected int validityInMonths() { return 12; }

    public static class Provider implements CategoryProvider {
        @Override public String code() { return CODE; }
        @Override public String label() { return "Light vehicle"; }
        @Override public Vehicle create(VehicleData d) { return new LightVehicle(d); }
    }
}
