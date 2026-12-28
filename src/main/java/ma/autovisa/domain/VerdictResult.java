package ma.autovisa.domain;

/** What a rule produces: the verdict, the possible immobilisation and the reason to print. */
public record VerdictResult(Verdict verdict, boolean immobilised, String reason) { }
