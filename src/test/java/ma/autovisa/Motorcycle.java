package ma.autovisa;

import java.math.BigDecimal;
import java.util.List;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.VerdictRule;
import ma.autovisa.domain.category.CategoryProvider;
import ma.autovisa.domain.category.ThresholdRule;

/** Next year's approval, added without changing a single line of the application: this file and its declaration are enough. */
public class Motorcycle extends Vehicle {
    public Motorcycle(VehicleData d) { super(d); }
    @Override public String category() { return "MOTO"; }
    @Override public VerdictRule verdictRule() { return new ThresholdRule(1); }
    @Override public BigDecimal inspectionFee() { return new BigDecimal("150.00"); }
    @Override protected int validityInMonths() { return 12; }
    @Override protected List<Checkpoint> specificPoints() { return List.of(Checkpoint.visual("STAND", "Stand")); }

    public static class Provider implements CategoryProvider {
        @Override public String code() { return "MOTO"; }
        @Override public String label() { return "Motorcycle"; }
        @Override public Vehicle create(VehicleData d) { return new Motorcycle(d); }
    }
}
