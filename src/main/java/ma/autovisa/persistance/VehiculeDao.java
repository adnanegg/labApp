package ma.autovisa.persistance;

import java.util.Optional;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Vehicule;

public interface VehiculeDao {
    Optional<Vehicule> trouver(Immatriculation immatriculation);
    /** Comme {@link #trouver}, en réservant le véhicule jusqu'à la fin de la transaction. */
    Optional<Vehicule> verrouiller(Immatriculation immatriculation);
    void inserer(Vehicule vehicule);
    void mettreAJour(Vehicule vehicule);
}
