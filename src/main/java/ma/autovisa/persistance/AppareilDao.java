package ma.autovisa.persistance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Piste;

/** Équipement du centre : appareils et pistes. */
public interface AppareilDao {
    List<Appareil> inventaire();
    Optional<Appareil> trouver(int id);
    void inserer(String numeroSerie, String designation, String codePilote, LocalDate finEtalonnage);
    void majEtalonnage(int id, LocalDate finEtalonnage);
    void retirer(int id);
    List<Piste> pistes();
}
