package ma.autovisa.persistence;

import java.util.function.Supplier;

/** Runs a piece of work all or nothing: if one write fails, none remains. */
public interface Transactions {
    <T> T execute(Supplier<T> work);
}
