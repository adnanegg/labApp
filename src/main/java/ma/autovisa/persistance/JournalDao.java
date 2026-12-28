package ma.autovisa.persistance;

import java.time.LocalDateTime;
import java.util.List;

public interface JournalDao {
    enum Nature {
        PANNE("Panne"), REGLE("Règle enfreinte"), ACTION("Action");
        private final String libelle;
        Nature(String libelle) { this.libelle = libelle; }
        @Override public String toString() { return libelle; }
    }

    record Entree(LocalDateTime horodatage, Nature nature, String utilisateur, String operation, String detail) { }

    void inserer(Entree entree);
    /** Les plus récentes d'abord ; nature nulle pour toutes. */
    List<Entree> dernieres(Nature nature, int maximum);
}
