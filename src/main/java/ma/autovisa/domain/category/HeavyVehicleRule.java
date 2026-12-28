package ma.autovisa.domain.category;

import java.util.List;
import ma.autovisa.domain.ReportLine;
import ma.autovisa.domain.Verdict;
import ma.autovisa.domain.VerdictResult;
import ma.autovisa.domain.VerdictRule;

/** A single braking defect, even minor, immobilises; the general rule applies to the rest. */
public class HeavyVehicleRule implements VerdictRule {
    private final VerdictRule generalRule = new ThresholdRule(2);

    @Override public VerdictResult apply(List<ReportLine> lines) {
        boolean brakingDefective = lines.stream()
                .anyMatch(l -> l.point().braking() && l.finding().severity().isDefect());
        if (brakingDefective)
            return new VerdictResult(Verdict.FAIL, true, "Braking defect on a heavy vehicle");
        return generalRule.apply(lines);
    }
}
