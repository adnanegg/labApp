package ma.autovisa.persistance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.ProcesVerbal;

public interface DossierDao {
    Optional<Dossier> trouver(long numero);
    /** Comme {@link #trouver}, en réservant le dossier jusqu'à la fin de la transaction. */
    Optional<Dossier> verrouiller(long numero);
    void inserer(Dossier dossier);
    void mettreAJour(Dossier dossier);
    void insererProcesVerbal(ProcesVerbal pv);
    void insererLigne(ProcesVerbal pv, LigneControle ligne);
    void enregistrerVerdict(ProcesVerbal pv);
    /** Dossier encore vivant (ouvert, en cours ou en attente de contre-visite) pour ce véhicule. */
    Optional<Long> dossierActif(Immatriculation immatriculation);
    /** Dossiers ouverts ce jour-là, plus ceux d'un autre jour encore sur les pistes. */
    List<ResumeDossier> duJour(LocalDate jour);
    List<ResumeDossier> enAttenteDeContreVisite();
    List<ResumeDossier> historique(Immatriculation immatriculation);
    /** Rend caducs les dossiers dont la visite a été clôturée avant la limite ; retourne leur nombre. */
    int rendreCaducs(LocalDateTime clotureAvant);
}
