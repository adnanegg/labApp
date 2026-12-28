package ma.autovisa.appareil;

import java.time.LocalDate;
import ma.autovisa.domaine.Appareil;

/** Point d'extension pour un nouvel appareil : un adaptateur, son fournisseur, une ligne dans META-INF/services. */
public interface FournisseurPilote {
    String code();
    String libelle();
    /** Grandeur relevée, à rapprocher de celle qu'attend un point de contrôle. */
    String typeMesure();
    AppareilMesure brancher(Appareil fiche, LocalDate jour);
}
