package ma.autovisa.domain;

/** Information common to all inspections, constant at run time. The only place where it is written. */
public final class CentreRules {
    public static final String APPROVAL_NUMBER = "CTA-0147-MA";
    public static final int RETEST_DEADLINE_DAYS = 60;

    private CentreRules() { }
}
