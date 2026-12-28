package ma.autovisa.persistance;

import java.util.List;
import ma.autovisa.domaine.Facture;

public interface FactureDao {
    void inserer(Facture facture);
    List<Facture> duDossier(long numeroDossier);
}
