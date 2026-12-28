package ma.autovisa.service;

import java.time.Clock;
import java.util.List;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Piste;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.categorie.CatalogueCategories;
import ma.autovisa.erreur.RegleMetierException;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.VehiculeInconnuException;
import ma.autovisa.persistance.AppareilDao;
import ma.autovisa.persistance.CompteurDao;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.Transactions;
import ma.autovisa.persistance.UtilisateurDao;
import ma.autovisa.persistance.VehiculeDao;

/** Opérations du poste d'accueil. */
public class ServiceAccueil extends ServiceProtege {
    private static final List<Role> ACCUEIL = List.of(Role.ACCUEIL);

    private final Transactions transactions;
    private final VehiculeDao vehicules;
    private final DossierDao dossiers;
    private final UtilisateurDao utilisateurs;
    private final AppareilDao equipement;
    private final CompteurDao compteurs;

    public ServiceAccueil(Utilisateur utilisateur, Journal journal, Clock horloge, Transactions transactions, VehiculeDao vehicules,
                          DossierDao dossiers, UtilisateurDao utilisateurs, AppareilDao equipement, CompteurDao compteurs) {
        super(utilisateur, journal, horloge);
        this.transactions = transactions;
        this.vehicules = vehicules;
        this.dossiers = dossiers;
        this.utilisateurs = utilisateurs;
        this.equipement = equipement;
        this.compteurs = compteurs;
    }

    public Vehicule rechercherVehicule(String saisie) {
        return proteger("Recherche d'un véhicule", List.of(Role.ACCUEIL, Role.CHEF), () -> {
            Immatriculation i = new Immatriculation(saisie);
            return vehicules.trouver(i).orElseThrow(() -> new VehiculeInconnuException("Aucun véhicule enregistré sous « " + i + " »."));
        });
    }

    public Vehicule enregistrerVehicule(String categorie, DonneesVehicule donnees) {
        return proteger("Enregistrement d'un véhicule", ACCUEIL, () -> {
            donnees.immatriculation().exigerFormatValide();
            Vehicule v = CatalogueCategories.creer(categorie, donnees);
            vehicules.inserer(v);
            tracer("Enregistrement d'un véhicule", v.immatriculation() + " (" + v.categorie() + ")");
            return v;
        });
    }

    public Vehicule actualiserVehicule(String immatriculation, String couleur, String proprietaire) {
        return proteger("Mise à jour d'un véhicule", ACCUEIL, () -> transactions.executer(() -> {
            Vehicule v = exigerVehicule(immatriculation);
            v.actualiser(couleur, proprietaire);
            vehicules.mettreAJour(v);
            return v;
        }));
    }

    /**
     * Ouvre un dossier. Le véhicule est verrouillé pendant l'opération : deux agents qui ouvrent
     * en même temps pour la même plaque passent l'un après l'autre, et le second est refusé.
     */
    public Dossier ouvrirDossier(String immatriculation, int inspecteurId, Piste piste) {
        return proteger("Ouverture d'un dossier", ACCUEIL, () -> {
            dossiers.rendreCaducs(Echeances.clotureLaPlusAncienne(aujourdhui()));
            Dossier ouvert = transactions.executer(() -> {
                Vehicule v = exigerVehicule(immatriculation);
                dossiers.dossierActif(v.immatriculation()).ifPresent(n -> {
                    throw new RegleMetierException("Le véhicule " + v.immatriculation() + " a déjà un dossier en cours : n° " + n + ".");
                });
                Inspecteur i = utilisateurs.inspecteur(inspecteurId).orElseThrow(() -> new SaisieInvalideException("Choisissez un inspecteur en activité."));
                Dossier d = Dossier.ouvrir(compteurs.suivant(CompteurDao.DOSSIER), v, i, piste, maintenant());
                dossiers.inserer(d);
                return d;
            });
            tracer("Ouverture d'un dossier", "n° " + ouvert.numero() + ", " + ouvert.vehicule().immatriculation());
            return ouvert;
        });
    }

    public void annulerDossier(long numero, String motif) {
        proteger("Annulation du dossier n° " + numero, ACCUEIL, () -> {
            transactions.executer(() -> {
                Dossier d = dossiers.verrouiller(numero).orElseThrow(() -> new SaisieInvalideException("Le dossier n° " + numero + " n'existe pas."));
                d.annuler(motif);
                dossiers.mettreAJour(d);
                return d;
            });
            tracer("Annulation du dossier n° " + numero, motif);
            return null;
        });
    }

    public List<Inspecteur> inspecteurs() { return proteger("Liste des inspecteurs", List.of(Role.ACCUEIL, Role.CHEF), utilisateurs::inspecteurs); }
    public List<Piste> pistes() { return proteger("Liste des lignes", ACCUEIL, equipement::pistes); }

    private Vehicule exigerVehicule(String immatriculation) {
        Immatriculation i = new Immatriculation(immatriculation);
        return vehicules.verrouiller(i).orElseThrow(() -> new VehiculeInconnuException("Aucun véhicule enregistré sous « " + i + " »."));
    }
}
