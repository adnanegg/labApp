package ma.autovisa.persistance;

import java.util.function.Supplier;

/** Exécute un travail en tout ou rien : si une écriture échoue, aucune ne subsiste. */
public interface Transactions {
    <T> T executer(Supplier<T> travail);
}
