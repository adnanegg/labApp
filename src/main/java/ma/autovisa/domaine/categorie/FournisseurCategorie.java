package ma.autovisa.domaine.categorie;

import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Vehicule;

/**
 * Point d'extension pour un nouvel agrément. Ajouter une catégorie revient à écrire une sous-classe
 * de Vehicule et son fournisseur, puis à déclarer ce dernier dans META-INF/services.
 */
public interface FournisseurCategorie {
    String code();
    String libelle();
    Vehicule creer(DonneesVehicule donnees);
}
