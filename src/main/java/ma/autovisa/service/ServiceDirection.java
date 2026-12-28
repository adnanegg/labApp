package ma.autovisa.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.BiConsumer;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.Habilitation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.persistance.AppareilDao;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.JournalDao;
import ma.autovisa.persistance.ResumeDossier;
import ma.autovisa.persistance.StatistiqueDao;
import ma.autovisa.persistance.Transactions;
import ma.autovisa.persistance.UtilisateurDao;

/** Opérations réservées au chef de centre. */
public class ServiceDirection extends ServiceProtege {
    private static final List<Role> CHEF = List.of(Role.CHEF);

    private final Transactions transactions;
    private final DossierDao dossiers;
    private final UtilisateurDao utilisateurs;
    private final AppareilDao equipement;
    private final StatistiqueDao statistiques;

    public ServiceDirection(Utilisateur utilisateur, Journal journal, Clock horloge, Transactions transactions, DossierDao dossiers,
                            UtilisateurDao utilisateurs, AppareilDao equipement, StatistiqueDao statistiques) {
        super(utilisateur, journal, horloge);
        this.transactions = transactions;
        this.dossiers = dossiers;
        this.utilisateurs = utilisateurs;
        this.equipement = equipement;
        this.statistiques = statistiques;
    }

    // ----- dossiers

    public List<ResumeDossier> contreVisitesEnAttente() {
        return proteger("Liste des contre-visites", CHEF, () -> {
            dossiers.rendreCaducs(Echeances.clotureLaPlusAncienne(aujourdhui()));
            return dossiers.enAttenteDeContreVisite();
        });
    }

    public Dossier rouvrir(long numero, int inspecteurId) {
        return modifierDossier("Réouverture du dossier n° " + numero, numero, inspecteurId, (d, i) -> {
            d.rouvrir(i, aujourdhui());
            dossiers.insererProcesVerbal(d.procesVerbalCourant());
        });
    }

    public Dossier reaffecter(long numero, int inspecteurId) {
        return modifierDossier("Réaffectation du dossier n° " + numero, numero, inspecteurId, Dossier::reaffecter);
    }

    private Dossier modifierDossier(String operation, long numero, int inspecteurId, BiConsumer<Dossier, Inspecteur> travail) {
        return proteger(operation, CHEF, () -> {
            Dossier modifie = transactions.executer(() -> {
                Dossier d = dossiers.verrouiller(numero).orElseThrow(() -> new SaisieInvalideException("Le dossier n° " + numero + " n'existe pas."));
                travail.accept(d, exigerInspecteur(inspecteurId));
                dossiers.mettreAJour(d);
                return d;
            });
            tracer(operation, "Inspecteur : " + modifie.inspecteur().nomComplet());
            return modifie;
        });
    }

    // ----- inspecteurs et habilitations

    public List<Inspecteur> inspecteurs() { return proteger("Liste des inspecteurs", CHEF, utilisateurs::inspecteurs); }

    public void ajouterInspecteur(String identifiant, String motDePasse, String nom, String prenom) {
        gerer("Ajout d'un inspecteur", prenom + " " + nom, () -> {
            exigerRempli(identifiant, nom, prenom);
            if (motDePasse == null || motDePasse.length() < 8) throw new SaisieInvalideException("Le mot de passe compte au moins 8 caractères.");
            utilisateurs.insererInspecteur(identifiant.strip(), MotDePasse.empreinte(motDePasse), nom.strip(), prenom.strip());
        });
    }

    public void retirerInspecteur(Inspecteur i) { gerer("Retrait d'un inspecteur", i.nomComplet(), () -> utilisateurs.desactiver(i.id())); }

    public void habiliter(int inspecteurId, Appareil appareil, LocalDate obtention, LocalDate expiration) {
        gerer("Habilitation", "Inspecteur n° " + inspecteurId + " sur " + appareil, () -> {
            if (appareil == null) throw new SaisieInvalideException("Choisissez un appareil.");
            // Une habilitation renouvelée remplace l'ancienne en base ; l'objet inspecteur, lui, est relu ensuite.
            utilisateurs.enregistrerHabilitation(new Habilitation(exigerInspecteur(inspecteurId), appareil, obtention, expiration));
        });
    }

    public void retirerHabilitation(Habilitation h) {
        gerer("Retrait d'une habilitation", h.inspecteur().nomComplet() + " sur " + h.appareil(), () -> utilisateurs.retirerHabilitation(h));
    }

    // ----- appareils

    public List<Appareil> appareils() { return proteger("Inventaire", CHEF, equipement::inventaire); }

    public void ajouterAppareil(String numeroSerie, String designation, String codePilote, LocalDate finEtalonnage) {
        gerer("Ajout d'un appareil", designation, () -> {
            exigerRempli(numeroSerie, designation, codePilote);
            if (finEtalonnage == null) throw new SaisieInvalideException("Indiquez la fin de validité de l'étalonnage.");
            equipement.inserer(numeroSerie.strip(), designation.strip(), codePilote, finEtalonnage);
        });
    }

    public void majEtalonnage(Appareil a, LocalDate fin) {
        gerer("Étalonnage", a.designation() + " jusqu'au " + fin, () -> {
            if (fin == null) throw new SaisieInvalideException("Indiquez la fin de validité de l'étalonnage.");
            equipement.majEtalonnage(a.id(), fin);
        });
    }

    public void retirerAppareil(Appareil a) { gerer("Retrait d'un appareil", a.designation(), () -> equipement.retirer(a.id())); }

    // ----- journal et statistiques

    public List<JournalDao.Entree> journal(JournalDao.Nature nature) { return proteger("Consultation du journal", CHEF, () -> journal.dernieres(nature)); }
    public ReleveMensuel releveMensuel(YearMonth mois) { return proteger("Relevé mensuel", CHEF, () -> new ReleveMensuel(mois, statistiques.duMois(mois))); }

    private void gerer(String operation, String detail, Runnable travail) {
        proteger(operation, CHEF, () -> { travail.run(); return null; });
        tracer(operation, detail);
    }

    private Inspecteur exigerInspecteur(int id) {
        return utilisateurs.inspecteur(id).orElseThrow(() -> new SaisieInvalideException("Choisissez un inspecteur en activité."));
    }

    private static void exigerRempli(String... valeurs) {
        for (String v : valeurs) if (v == null || v.isBlank()) throw new SaisieInvalideException("Tous les champs sont obligatoires.");
    }
}
