package ma.autovisa.domaine;

import java.time.LocalDate;

/** Données de carte grise, communes à toutes les catégories. */
public record DonneesVehicule(Immatriculation immatriculation, String marque, String modele,
                              String couleur, String proprietaire, LocalDate dateValidite) { }
