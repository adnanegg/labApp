package ma.autovisa.error;

/** The database server is not responding. */
public class DatabaseUnreachableException extends TechnicalFailureException {
    public DatabaseUnreachableException(Throwable cause) { super("The database is unreachable. Nothing was recorded; try again once the server is back.", cause); }
}
