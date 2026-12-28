package ma.autovisa.service;

import java.time.Clock;
import java.util.List;
import java.util.function.Function;
import ma.autovisa.appareil.AppareilMesure;
import ma.autovisa.appareil.CataloguePilotes;
import ma.autovisa.appareil.SuiviMesure;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Constat;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.Facture;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.Operation;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.erreur.AccesRefuseException;
import ma.autovisa.erreur.AppareilNonEtalonneException;
import ma.autovisa.erreur.MesureInterrompueException;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.TransitionInterditeException;
import ma.autovisa.persistance.AppareilDao;
import ma.autovisa.persistance.CompteurDao;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.FactureDao;
import ma.autovisa.persistance.Transactions;
import ma.autovisa.persistance.UtilisateurDao;
import ma.autovisa.persistance.VehiculeDao;

/** Opérations de la ligne de contrôle : saisie, relevé sur appareil, clôture, abandon. */
public class ServiceControle extends ServiceProtege {
    private static final List<Role> INSPECTEUR = List.of(Role.INSPECTEUR);

    private final Transactions transactions;
    private final DossierDao dossiers;
    private final VehiculeDao vehicules;
    private final UtilisateurDao utilisateurs;
    private final AppareilDao equipement;
    private final FactureDao factures;
    private final CompteurDao compteurs;
    private final CataloguePilotes pilotes;

    public ServiceControle(Utilisateur utilisateur, Journal journal, Clock horloge, Transactions transactions, DossierDao dossiers,
                           VehiculeDao vehicules, UtilisateurDao utilisateurs, AppareilDao equipement, FactureDao factures,
                           CompteurDao compteurs, CataloguePilotes pilotes) {
        super(utilisateur, journal, horloge);
        this.transactions = transactions;
        this.dossiers = dossiers;
        this.vehicules = vehicules;
        this.utilisateurs = utilisateurs;
        this.equipement = equipement;
        this.factures = factures;
        this.compteurs = compteurs;
        this.pilotes = pilotes;
    }

    /** Résultat saisi à la main. Un point qui relève d'un appareil exige alors une justification. */
    public Dossier saisirResultat(long numero, PointControle point, Gravite gravite, String observation) {
        return proteger("Saisie sur le dossier n° " + numero, INSPECTEUR, () -> {
            if (gravite == null) throw new SaisieInvalideException("Choisissez un constat.");
            String note = observation == null || observation.isBlank() ? null : observation.strip();
            if (point.estMesurable() && note == null)
                throw new SaisieInvalideException("« " + point.libelle() + " » se relève sur un appareil : justifiez la saisie manuelle en observation.");
            return enregistrer(numero, point, new Constat(gravite, null, note), moi(), null);
        });
    }

    /** Relevé sur appareil. Tout est vérifié avant de lancer la mesure, qui dure plusieurs secondes. */
    public Dossier releverMesure(long numero, PointControle point, int appareilId, SuiviMesure suivi) {
        return proteger("Relevé « " + point.libelle() + " » sur le dossier n° " + numero, INSPECTEUR, () -> {
            Inspecteur moi = moi();
            Appareil fiche = equipement.trouver(appareilId).orElseThrow(() -> new SaisieInvalideException("Cet appareil n'est plus à l'inventaire."));
            verifierAvantMesure(numero, point, fiche, moi);
            AppareilMesure appareil = pilotes.brancher(fiche, aujourdhui());
            if (!appareil.estEtalonne())
                throw new AppareilNonEtalonneException("L'étalonnage de « " + fiche.designation() + " » est échu : mesure refusée.");
            appareil.lancerMesure(suivi);
            if (suivi.interruptionDemandee())
                throw new MesureInterrompueException("Relevé interrompu : aucune valeur n'a été enregistrée.");
            double valeur = appareil.lireValeur();
            return enregistrer(numero, point, new Constat(point.seuil().evaluer(valeur), valeur, null), moi, fiche);
        });
    }

    private void verifierAvantMesure(long numero, PointControle point, Appareil fiche, Inspecteur moi) {
        if (!point.estMesurable() || !pilotes.mesure(fiche, point.seuil().typeMesure()))
            throw new SaisieInvalideException("« " + fiche.designation() + " » ne mesure pas « " + point.libelle() + " ».");
        moi.exigerHabilitation(fiche, aujourdhui());
        Dossier d = dossiers.trouver(numero).orElseThrow(() -> inexistant(numero));
        d.exiger(Operation.SAISIR);
        if (d.procesVerbalCourant().contient(point))
            throw new TransitionInterditeException("« " + point.libelle() + " » est déjà enregistré : une valeur relevée ne se modifie plus.");
    }

    private Dossier enregistrer(long numero, PointControle point, Constat constat, Inspecteur auteur, Appareil appareil) {
        return surDossier(numero, d -> {
            LigneControle ligne = d.enregistrer(point, constat, auteur, appareil, maintenant());
            dossiers.insererLigne(d.procesVerbalCourant(), ligne);
            dossiers.mettreAJour(d);
            return d;
        });
    }

    /**
     * Clôture. Verdict, état, validité du véhicule, compteur de l'inspecteur et facture sont écrits
     * dans une seule transaction : une coupure à n'importe quel moment n'en laisse aucun.
     */
    public Dossier cloturer(long numero) {
        return proteger("Clôture du dossier n° " + numero, INSPECTEUR, () -> {
            Dossier clos = surDossier(numero, d -> {
                exigerAffectation(d);
                d.exiger(Operation.CLOTURER);
                Facture facture = d.cloturer(compteurs.suivant(CompteurDao.FACTURE), maintenant());
                dossiers.enregistrerVerdict(d.procesVerbalCourant());
                dossiers.mettreAJour(d);
                vehicules.mettreAJour(d.vehicule());
                utilisateurs.incrementerCompteur(d.inspecteur());
                factures.inserer(facture);
                return d;
            });
            tracer("Clôture du dossier n° " + numero, clos.procesVerbalCourant().resultat().verdict().toString());
            return clos;
        });
    }

    public Dossier abandonner(long numero, String motif) {
        return proteger("Abandon du dossier n° " + numero, INSPECTEUR, () -> {
            Dossier d = surDossier(numero, x -> {
                exigerAffectation(x);
                x.abandonner(motif);
                dossiers.mettreAJour(x);
                return x;
            });
            tracer("Abandon du dossier n° " + numero, motif);
            return d;
        });
    }

    /** Appareils capables de relever ce point, étalonnés ou non : le refus éventuel sera expliqué. */
    public List<Appareil> appareilsPour(PointControle point) {
        return proteger("Liste des appareils", INSPECTEUR, () -> !point.estMesurable() ? List.of()
                : equipement.inventaire().stream().filter(a -> pilotes.mesure(a, point.seuil().typeMesure())).toList());
    }

    /** Relit le dossier sous verrou, puis applique le travail dans la même transaction. */
    private Dossier surDossier(long numero, Function<Dossier, Dossier> travail) {
        return transactions.executer(() -> travail.apply(dossiers.verrouiller(numero).orElseThrow(() -> inexistant(numero))));
    }

    private void exigerAffectation(Dossier d) {
        if (!d.inspecteur().equals(utilisateur))
            throw new AccesRefuseException("Le dossier n° " + d.numero() + " est affecté à " + d.inspecteur().nomComplet() + ".");
    }

    private Inspecteur moi() {
        return utilisateurs.inspecteur(utilisateur.id()).orElseThrow(() -> new AccesRefuseException("Votre compte a été désactivé."));
    }

    private static SaisieInvalideException inexistant(long numero) {
        return new SaisieInvalideException("Le dossier n° " + numero + " n'existe pas.");
    }
}
