package ma.autovisa.service;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Imprimable;
import ma.autovisa.domaine.ProcesVerbal;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.erreur.RegleMetierException;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.FactureDao;
import ma.autovisa.persistance.ResumeDossier;

/** Lecture et impression, ouvertes à tous les rôles. */
public class ServiceConsultation extends ServiceProtege {
    private static final List<Role> TOUS = List.of(Role.values());

    private final DossierDao dossiers;
    private final FactureDao factures;
    private final GenerateurPdf generateur;

    public ServiceConsultation(Utilisateur utilisateur, Journal journal, Clock horloge, DossierDao dossiers, FactureDao factures, GenerateurPdf generateur) {
        super(utilisateur, journal, horloge);
        this.dossiers = dossiers;
        this.factures = factures;
        this.generateur = generateur;
    }

    public JourneeDossiers duJour() { return proteger("Dossiers du jour", TOUS, () -> new JourneeDossiers(dossiers.duJour(aujourdhui()))); }

    public Dossier dossier(long numero) {
        return proteger("Consultation d'un dossier", TOUS,
                () -> dossiers.trouver(numero).orElseThrow(() -> new SaisieInvalideException("Le dossier n° " + numero + " n'existe pas.")));
    }

    public List<ResumeDossier> historique(String immatriculation) {
        return proteger("Historique d'un véhicule", TOUS, () -> dossiers.historique(new Immatriculation(immatriculation)));
    }

    /** Procès-verbaux arrêtés et factures du dossier, prêts pour le même bouton d'impression. */
    public List<Imprimable> documents(long numero) {
        return proteger("Documents du dossier n° " + numero, TOUS, () -> {
            List<Imprimable> documents = new ArrayList<>();
            dossier(numero).procesVerbaux().stream().filter(ProcesVerbal::estArrete).forEach(documents::add);
            documents.addAll(factures.duDossier(numero));
            if (documents.isEmpty()) throw new RegleMetierException("Le dossier n° " + numero + " n'est pas clôturé : rien à imprimer.");
            return documents;
        });
    }

    public Path imprimer(Imprimable document) { return proteger("Impression", TOUS, () -> generateur.generer(document)); }
}
