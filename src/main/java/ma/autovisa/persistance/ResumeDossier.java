package ma.autovisa.persistance;

import java.time.LocalDateTime;
import ma.autovisa.domaine.EtatDossier;

/** Une ligne de liste : ce qu'il faut afficher, sans charger le dossier entier. */
public record ResumeDossier(long numero, LocalDateTime ouverture, String immatriculation, String categorie,
                            int inspecteurId, String inspecteur, int piste, EtatDossier etat, LocalDateTime clotureVisite) { }
