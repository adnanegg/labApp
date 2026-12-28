package ma.autovisa.persistence;

/** Gapless numbering: the number is given back if the transaction fails, which a sequence does not guarantee. */
public interface CounterDao {
    String INSPECTION = "INSPECTION", INVOICE = "INVOICE";
    long next(String name);
}
