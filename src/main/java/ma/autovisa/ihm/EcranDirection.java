package ma.autovisa.ihm;

import static ma.autovisa.ihm.Formulaires.bouton;
import static ma.autovisa.ihm.Formulaires.carte;
import static ma.autovisa.ihm.Formulaires.champs;
import static ma.autovisa.ihm.Formulaires.colonne;
import static ma.autovisa.ihm.Formulaires.colonnePastille;
import static ma.autovisa.ihm.Formulaires.ligne;
import static ma.autovisa.ihm.Formulaires.note;
import static ma.autovisa.ihm.Formulaires.remplir;
import static ma.autovisa.ihm.Formulaires.table;
import static ma.autovisa.ihm.Formulaires.titre;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import ma.autovisa.appareil.FournisseurPilote;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Habilitation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.ReglesCentre;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.persistance.JournalDao.Entree;
import ma.autovisa.persistance.JournalDao.Nature;
import ma.autovisa.persistance.ResumeDossier;
import ma.autovisa.persistance.StatistiqueDao;
import ma.autovisa.service.ReleveMensuel;
import ma.autovisa.service.ServiceDirection;

/** Bureau du chef de centre : un onglet par responsabilité. */
class EcranDirection implements Ecran {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy"), INSTANT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private final Fenetre fenetre;
    private final ServiceDirection service;
    private final TabPane racine = new TabPane();
    private final ListeDuJour liste;
    private final TableView<ResumeDossier> contreVisites = table("Aucune contre-visite en attente.");
    private final TableView<Inspecteur> inspecteurs = table("Aucun inspecteur.");
    private final TableView<Habilitation> habilitations = table("Choisissez un inspecteur, ou ajoutez-lui une habilitation.");
    private final TableView<Appareil> appareils = table("Inventaire vide.");
    private final TableView<Entree> journal = table("Rien à signaler.");
    private final ComboBox<Object> nature = new ComboBox<>();
    private final TableView<StatistiqueDao.Ligne> statistiques = table("Aucune visite clôturée ce mois-là.");
    private final ComboBox<YearMonth> mois = new ComboBox<>();
    private final Label total = new Label("—"), taux = new Label("—");
    private ReleveMensuel releve;

    EcranDirection(Fenetre fenetre) {
        this.fenetre = fenetre;
        this.service = fenetre.session().direction();
        this.liste = new ListeDuJour(fenetre, "Dossiers du jour", r -> true);
        liste.ajouterAction("_Réaffecter…", () -> liste.choisi().ifPresent(r -> choisirInspecteur("Réaffecter le dossier n° " + r.numero(),
                i -> agir(() -> service.reaffecter(r.numero(), i.id()), "Dossier n° " + r.numero() + " réaffecté à " + i + "."))));
        racine.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        racine.getTabs().addAll(onglet("Dossiers du jour", liste.racine()), onglet("Contre-visites", ongletContreVisites()),
                onglet("Inspecteurs et habilitations", ongletInspecteurs()), onglet("Appareils", ongletAppareils()),
                onglet("Journal", ongletJournal()), onglet("Statistiques", ongletStatistiques()));
        racine.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> actualiser());
    }

    @Override public Node racine() { return racine; }

    /** Seul l'onglet visible est relu. */
    @Override public void actualiser() {
        switch (racine.getSelectionModel().getSelectedIndex()) {
            case 0 -> liste.actualiser();
            case 1 -> fenetre.executer(service::contreVisitesEnAttente, l -> remplir(contreVisites, l, ResumeDossier::numero));
            case 2 -> fenetre.executer(service::inspecteurs, l -> { remplir(inspecteurs, l, Inspecteur::id); afficherHabilitations(); });
            case 3 -> fenetre.executer(service::appareils, l -> remplir(appareils, l, Appareil::id));
            case 4 -> {
                Nature n = nature.getValue() instanceof Nature x ? x : null;
                fenetre.executer(() -> service.journal(n), l -> remplir(journal, l, e -> e));
            }
            default -> {
                YearMonth m = mois.getValue();
                fenetre.executer(() -> service.releveMensuel(m), this::afficherReleve);
            }
        }
    }

    private static Tab onglet(String nom, Node contenu) {
        VBox v = new VBox(contenu);
        VBox.setVgrow(contenu, Priority.ALWAYS);
        v.getStyleClass().add("page");
        return new Tab(nom, v);
    }

    // ----- onglets

    private Node ongletContreVisites() {
        colonne(contreVisites, "Dossier", 70, ResumeDossier::numero);
        colonne(contreVisites, "Immatriculation", 140, ResumeDossier::immatriculation);
        colonne(contreVisites, "Cat.", 50, ResumeDossier::categorie);
        colonne(contreVisites, "Inspecteur", 160, ResumeDossier::inspecteur);
        colonne(contreVisites, "Visite clôturée le", 140, r -> DATE.format(r.clotureVisite()));
        colonne(contreVisites, "À représenter avant le", 160, r -> DATE.format(limite(r)));
        colonnePastille(contreVisites, "Reste", 110, r -> ChronoUnit.DAYS.between(LocalDate.now(), limite(r)),
                j -> List.of("pastille", j <= 7 ? "mauvais" : j <= 20 ? "attente" : "bon", "jours"));
        return carte(titre("Contre-visites en attente"),
                note("Un dossier se rouvre une seule fois, dans les " + ReglesCentre.DELAI_CONTRE_VISITE_JOURS + " jours. Passé ce délai il devient caduc et quitte cette liste."),
                contreVisites, ligne(bouton("_Rouvrir en contre-visite…", () -> choisi(contreVisites, "un dossier").ifPresent(r ->
                        choisirInspecteur("Rouvrir le dossier n° " + r.numero(),
                                i -> agir(() -> service.rouvrir(r.numero(), i.id()), "Dossier n° " + r.numero() + " rouvert et affecté à " + i + "."))), "principal")));
    }

    private static LocalDate limite(ResumeDossier r) { return r.clotureVisite().toLocalDate().plusDays(ReglesCentre.DELAI_CONTRE_VISITE_JOURS); }

    private Node ongletInspecteurs() {
        colonne(inspecteurs, "Nom", 180, Inspecteur::nomComplet);
        colonne(inspecteurs, "Identifiant", 110, Inspecteur::identifiant);
        colonne(inspecteurs, "Visites", 80, Inspecteur::compteurVisites);
        inspecteurs.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> afficherHabilitations());
        colonne(habilitations, "Appareil", 180, h -> h.appareil().designation());
        colonne(habilitations, "Obtenue le", 100, h -> DATE.format(h.dateObtention()));
        colonne(habilitations, "Expire le", 100, h -> DATE.format(h.dateExpiration()));
        colonnePastille(habilitations, "État", 90, h -> h.estValide(LocalDate.now()) ? "Valide" : "Périmée", EcranDirection::stylesValidite);
        VBox gauche = carte(titre("Inspecteurs"), inspecteurs, ligne(bouton("A_jouter…", this::ajouterInspecteur, "principal"),
                bouton("Re_tirer", () -> choisi(inspecteurs, "un inspecteur").ifPresent(i -> {
                    if (Formulaires.confirmer("Retirer " + i + " ?", "Son compte sera désactivé. Ses dossiers passés restent consultables."))
                        agir(() -> service.retirerInspecteur(i), i + " retiré.");
                }))));
        VBox droite = carte(titre("Habilitations"), habilitations, ligne(bouton("_Habiliter ou renouveler…", this::habiliter, "principal"),
                bouton("R_évoquer", () -> choisi(habilitations, "une habilitation").ifPresent(h ->
                        agir(() -> service.retirerHabilitation(h), "Habilitation révoquée.")))));
        HBox.setHgrow(gauche, Priority.ALWAYS);
        HBox.setHgrow(droite, Priority.ALWAYS);
        return new HBox(16, gauche, droite);
    }

    private static List<String> stylesValidite(String s) { return List.of("pastille", s.startsWith("Valide") ? "bon" : "mauvais"); }

    private void afficherHabilitations() {
        Inspecteur i = inspecteurs.getSelectionModel().getSelectedItem();
        remplir(habilitations, i == null ? List.of() : i.habilitations(), h -> h.appareil().id());
    }

    private Node ongletAppareils() {
        colonne(appareils, "Désignation", 220, Appareil::designation);
        colonne(appareils, "N° de série", 120, Appareil::numeroSerie);
        colonne(appareils, "Pilote", 120, Appareil::codePilote);
        colonne(appareils, "Étalonné jusqu'au", 140, a -> DATE.format(a.finEtalonnage()));
        colonnePastille(appareils, "Étalonnage", 110, a -> a.etalonnageValide(LocalDate.now()) ? "Valide" : "Échu", EcranDirection::stylesValidite);
        return carte(titre("Inventaire des appareils"), appareils, ligne(bouton("A_jouter…", this::ajouterAppareil, "principal"),
                bouton("_Étalonnage…", this::etalonner),
                bouton("Re_tirer", () -> choisi(appareils, "un appareil").ifPresent(a -> {
                    if (Formulaires.confirmer("Retirer « " + a + " » ?", "Il quitte l'inventaire. Les procès-verbaux passés continuent de le citer."))
                        agir(() -> service.retirerAppareil(a), a + " retiré de l'inventaire.");
                }))));
    }

    private Node ongletJournal() {
        nature.getItems().add("Tout");
        nature.getItems().addAll((Object[]) Nature.values());
        nature.setValue("Tout");
        nature.setOnAction(e -> actualiser());
        colonne(journal, "Date", 120, e -> INSTANT.format(e.horodatage()));
        colonnePastille(journal, "Nature", 130, Entree::nature,
                n -> List.of("pastille", switch (n) { case PANNE -> "mauvais"; case REGLE -> "attente"; case ACTION -> "neutre"; }));
        colonne(journal, "Utilisateur", 140, Entree::utilisateur);
        colonne(journal, "Opération", 230, Entree::operation);
        colonne(journal, "Détail", 460, Entree::detail);
        return carte(ligne(titre("Journal"), Formulaires.ressort(), new Label("Afficher"), nature), journal);
    }

    private Node ongletStatistiques() {
        for (int i = 0; i < 24; i++) mois.getItems().add(YearMonth.now().minusMonths(i));
        mois.setValue(YearMonth.now());
        mois.setConverter(new StringConverter<>() {
            private final DateTimeFormatter f = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE);
            @Override public String toString(YearMonth m) { return m == null ? "" : f.format(m); }
            @Override public YearMonth fromString(String s) { return null; }
        });
        mois.setOnAction(e -> actualiser());
        colonne(statistiques, "Catégorie", 110, StatistiqueDao.Ligne::categorie);
        colonne(statistiques, "Inspecteur", 220, StatistiqueDao.Ligne::inspecteur);
        colonne(statistiques, "Visites", 100, StatistiqueDao.Ligne::visites);
        colonne(statistiques, "Contre-visites prescrites", 200, StatistiqueDao.Ligne::contreVisitesPrescrites);
        colonne(statistiques, "Taux", 100, l -> ReleveMensuel.pourcentage(l.contreVisitesPrescrites() / (double) l.visites()));
        total.getStyleClass().add("chiffre");
        taux.getStyleClass().add("chiffre");
        return carte(ligne(titre("Relevé mensuel"), Formulaires.ressort(), new Label("Mois"), mois,
                        bouton("Im_primer…", () -> { if (releve != null) fenetre.imprimer(releve); })),
                new HBox(40, new VBox(total, note("visites clôturées")), new VBox(taux, note("taux de contre-visite"))), statistiques);
    }

    private void afficherReleve(ReleveMensuel r) {
        releve = r;
        total.setText(String.valueOf(r.totalVisites()));
        taux.setText(ReleveMensuel.pourcentage(r.tauxContreVisite()));
        statistiques.getItems().setAll(r.lignes());
    }

    // ----- dialogues

    private void ajouterInspecteur() {
        TextField prenom = new TextField(), nom = new TextField(), identifiant = new TextField();
        PasswordField mdp = new PasswordField();
        if (formulaire("Nouvel inspecteur", "_Prénom", prenom, "_Nom", nom, "_Identifiant", identifiant, "_Mot de passe", mdp))
            agir(() -> service.ajouterInspecteur(identifiant.getText(), mdp.getText(), nom.getText(), prenom.getText()), "Inspecteur ajouté.");
    }

    private void habiliter() {
        choisi(inspecteurs, "un inspecteur").ifPresent(i -> fenetre.executer(service::appareils, l -> {
            ComboBox<Appareil> appareil = new ComboBox<>();
            appareil.getItems().setAll(l);
            DatePicker debut = new DatePicker(LocalDate.now()), fin = new DatePicker(LocalDate.now().plusYears(1));
            if (formulaire("Habiliter " + i, "_Appareil", appareil, "_Obtenue le", debut, "_Expire le", fin))
                agir(() -> service.habiliter(i.id(), appareil.getValue(), debut.getValue(), fin.getValue()), "Habilitation enregistrée.");
        }));
    }

    private void ajouterAppareil() {
        TextField serie = new TextField(), designation = new TextField();
        ComboBox<FournisseurPilote> pilote = new ComboBox<>();
        pilote.getItems().setAll(new ArrayList<>(fenetre.centre().pilotes().tous()));
        pilote.setConverter(new StringConverter<>() {
            @Override public String toString(FournisseurPilote f) { return f == null ? "" : f.libelle(); }
            @Override public FournisseurPilote fromString(String s) { return null; }
        });
        pilote.getSelectionModel().selectFirst();
        DatePicker fin = new DatePicker(LocalDate.now().plusYears(1));
        if (formulaire("Nouvel appareil", "_Désignation", designation, "_N° de série", serie, "_Pilote", pilote, "_Étalonné jusqu'au", fin))
            agir(() -> service.ajouterAppareil(serie.getText(), designation.getText(), pilote.getValue().code(), fin.getValue()), "Appareil ajouté.");
    }

    private void etalonner() {
        choisi(appareils, "un appareil").ifPresent(a -> {
            DatePicker fin = new DatePicker(LocalDate.now().plusYears(1));
            if (formulaire("Étalonnage de « " + a + " »", "_Valable jusqu'au", fin)) agir(() -> service.majEtalonnage(a, fin.getValue()), "Étalonnage mis à jour.");
        });
    }

    private void choisirInspecteur(String titre, Consumer<Inspecteur> suite) {
        fenetre.executer(service::inspecteurs, l -> {
            ChoiceDialog<Inspecteur> d = new ChoiceDialog<>(l.isEmpty() ? null : l.get(0), l);
            d.setTitle("AUTO-VISA");
            d.setHeaderText(titre);
            d.setContentText("Inspecteur :");
            d.showAndWait().ifPresent(suite);
        });
    }

    private static boolean formulaire(String titre, Object... couples) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("AUTO-VISA");
        d.setHeaderText(titre);
        d.getDialogPane().setContent(champs(couples));
        d.getDialogPane().setMinWidth(420);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Fenetre.plusTard(((Node) couples[1])::requestFocus);
        return d.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    private void agir(Runnable action, String succes) {
        fenetre.executer(() -> { action.run(); return null; }, x -> { fenetre.succes(succes); actualiser(); });
    }

    private <T> Optional<T> choisi(TableView<T> t, String quoi) {
        T x = t.getSelectionModel().getSelectedItem();
        if (x == null) fenetre.erreur(new SaisieInvalideException("Choisissez d'abord " + quoi + "."));
        return Optional.ofNullable(x);
    }
}
