package ma.autovisa.domain;

import java.util.List;

/** Verdict strategy. Each vehicle category supplies its own; the closing screen knows nothing about it. */
@FunctionalInterface
public interface VerdictRule {
    VerdictResult apply(List<ReportLine> lines);
}
