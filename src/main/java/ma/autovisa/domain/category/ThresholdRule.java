package ma.autovisa.domain.category;

import java.util.List;
import ma.autovisa.domain.ReportLine;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.Verdict;
import ma.autovisa.domain.VerdictResult;
import ma.autovisa.domain.VerdictRule;

/** General rule: defects are counted by severity and a given number of minor ones is tolerated. */
public class ThresholdRule implements VerdictRule {
    private final int toleratedMinors;

    public ThresholdRule(int toleratedMinors) { this.toleratedMinors = toleratedMinors; }

    @Override public VerdictResult apply(List<ReportLine> lines) {
        long criticals = count(lines, Severity.CRITICAL);
        long majors = count(lines, Severity.MAJOR);
        long minors = count(lines, Severity.MINOR);
        if (criticals > 0) return new VerdictResult(Verdict.FAIL, false, defects(criticals, "critical"));
        if (majors > 0) return new VerdictResult(Verdict.RETEST, false, defects(majors, "major") + " to fix");
        if (minors > toleratedMinors)
            return new VerdictResult(Verdict.RETEST, false, defects(minors, "minor") + ", " + toleratedMinors + " allowed");
        return new VerdictResult(Verdict.PASS, false, minors == 0 ? "No defects" : defects(minors, "minor") + ", within the allowed limit");
    }

    private static String defects(long number, String severity) {
        return number + " " + severity + " defect" + (number > 1 ? "s" : "");
    }

    private static long count(List<ReportLine> lines, Severity severity) {
        return lines.stream().filter(l -> l.finding().severity() == severity).count();
    }
}
