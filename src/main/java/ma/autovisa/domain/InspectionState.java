package ma.autovisa.domain;

import java.util.Set;

/** Life cycle of the inspection. Each state lists what it allows; everything else is refused. */
public enum InspectionState {
    OPEN("Open", Operation.RECORD, Operation.CANCEL, Operation.REASSIGN),
    IN_PROGRESS("In progress", Operation.RECORD, Operation.CLOSE, Operation.ABANDON, Operation.REASSIGN),
    AWAITING_RETEST("Awaiting retest", Operation.REOPEN),
    CLOSED_PASS("Closed, passed"),
    CLOSED_FAIL("Closed, failed"),
    LAPSED("Lapsed"),
    CANCELLED("Cancelled"),
    ABANDONED("Abandoned");

    private final String label;
    private final Set<Operation> allowed;

    InspectionState(String label, Operation... allowed) {
        this.label = label;
        this.allowed = Set.of(allowed);
    }

    public boolean allows(Operation operation) { return allowed.contains(operation); }

    static InspectionState after(Verdict verdict) {
        return switch (verdict) {
            case PASS -> CLOSED_PASS;
            case FAIL -> CLOSED_FAIL;
            case RETEST -> AWAITING_RETEST;
        };
    }

    @Override public String toString() { return label; }
}
