package ma.autovisa.ihm;

import static ma.autovisa.ihm.Formulaires.bouton;
import static ma.autovisa.ihm.Formulaires.carte;
import static ma.autovisa.ihm.Formulaires.champs;
import static ma.autovisa.ihm.Formulaires.colonne;
import static ma.autovisa.ihm.Formulaires.colonnePastille;
import static ma.autovisa.ihm.Formulaires.ligne;
import static ma.autovisa.ihm.Formulaires.note;
import static ma.autovisa.ihm.Formulaires.ressort;
import static ma.autovisa.ihm.Formulaires.table;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import ma.autovisa.appareil.SuiviMesure;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.EtatDossier;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.ResultatVerdict;
import ma.autovisa.erreur.SaisieInvalideException;

/** Ligne de contrôle : points à vérifier, saisie manuelle, relevé sur appareil, clôture. */
class EcranControle implements Ecran {
    /** Un point à vérifier, avec sa ligne s'il est déjà fait. */
    private record Etape(PointControle point, LigneControle ligne) { }

    private final Fenetre fenetre;
    private final ListeDuJour liste;
    private final Label titre = Formulaires.titre("Choisissez un dossier");
    private final Label sousTitre = note("La liste de gauche montre les véhicules présents sur les lignes.");
    private final Label verdict = new Label();
    private final TableView<Etape> points = table("Aucun dossier à l'écran.");
    private final Label pointChoisi = Formulaires.titre("Point à vérifier");
    private final ComboBox<Gravite> gravite = new ComboBox<>();
    private final TextField observation = new TextField();
    private final ComboBox<Appareil> appareil = new ComboBox<>();
    private final Button lancer = bouton("_Lancer le relevé", this::relever, "principal");
    private final Button interrompre = bouton("_Interrompre", this::interrompre, "danger");
    private final ProgressBar progression = new ProgressBar(0);
    private final Label avancement = new Label();
    private final VBox panneauAppareil;
    private final HBox racine;
    private Dossier dossier;
    private AtomicBoolean arret; // non nul tant qu'un relevé est en cours

    EcranControle(Fenetre fenetre) {
        this.fenetre = fenetre;
        this.liste = new ListeDuJour(fenetre, "Sur les lignes", r -> true);
        liste.table().getSelectionModel().selectedItemProperty().addListener((o, avant, r) -> {
            if (r != null && (dossier == null || dossier.numero() != r.numero())) ouvrir(r.numero());
        });
        colonne(points, "Point", 170, e -> e.point().libelle());
        colonnePastille(points, "Constat", 140, e -> e.ligne() == null ? null : e.ligne().constat().gravite(), EcranControle::stylesGravite);
        colonne(points, "Valeur", 100, e -> e.ligne() == null ? "" : e.ligne().valeurAffichee());
        colonne(points, "Relevé par", 140, e -> e.ligne() == null ? "" : e.ligne().inspecteur().nomComplet());
        points.getSelectionModel().selectedItemProperty().addListener((o, avant, e) -> choisirPoint(e));
        points.addEventFilter(KeyEvent.KEY_TYPED, e -> { // 1 à 4 au clavier, sans quitter le tableau
            int i = e.getCharacter().isEmpty() ? -1 : e.getCharacter().charAt(0) - '1';
            if (i >= 0 && i < Gravite.values().length) { gravite.setValue(Gravite.values()[i]); saisir(); }
        });
        gravite.getItems().setAll(Gravite.values());
        observation.setPromptText("Facultative, sauf si un appareil devait servir");
        observation.setOnAction(e -> saisir());
        progression.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(progression, Priority.ALWAYS);
        avancement.setMinWidth(60);
        interrompre.setDisable(true);
        panneauAppareil = new VBox(10, champs("A_ppareil", appareil), ligne(lancer, interrompre, progression, avancement));
        verdict.setWrapText(true);
        verdict.setVisible(false);
        verdict.setManaged(false);

        Button enregistrer = bouton("_Enregistrer le constat", this::saisir);
        enregistrer.setMinWidth(Region.USE_PREF_SIZE);
        points.getStyleClass().add("compacte");
        points.setMinHeight(255);
        VBox saisie = new VBox(12, pointChoisi, panneauAppareil, champs("_Constat", gravite, "_Observation", observation),
                ligne(enregistrer, note("Clavier : touches 1 à 4 dans le tableau.")));
        saisie.getStyleClass().add("sous-carte");
        Button imprimer = new Button("_Documents…");
        imprimer.setOnAction(e -> { if (exigerDossier()) fenetre.proposerImpression(dossier.numero(), imprimer); });
        VBox detail = carte(titre, sousTitre, verdict, points, saisie,
                ligne(bouton("Clô_turer le dossier", this::cloturer, "principal"), bouton("A_bandonner…", this::abandonner), ressort(), imprimer));
        HBox.setHgrow(detail, Priority.ALWAYS);
        detail.setPrefWidth(620);
        HBox.setHgrow(liste.racine(), Priority.ALWAYS);
        ((VBox) liste.racine()).setPrefWidth(560);
        racine = new HBox(16, liste.racine(), detail);
        racine.getStyleClass().add("page");
        choisirPoint(null);
    }

    @Override public Node racine() { return racine; }

    @Override public void actualiser() {
        liste.actualiser();
        if (dossier != null && arret == null) ouvrir(dossier.numero());
    }

    private static List<String> stylesGravite(Gravite g) {
        return List.of("pastille", switch (g) { case AUCUN -> "bon"; case MINEUR -> "attente"; case MAJEUR, CRITIQUE -> "mauvais"; });
    }

    private void ouvrir(long numero) { fenetre.executer(() -> fenetre.session().consultation().dossier(numero), this::afficher); }

    private void afficher(Dossier d) {
        if (inchange(d)) return; // la relecture périodique ne doit pas effacer une saisie en cours
        boolean autre = dossier == null || dossier.numero() != d.numero();
        dossier = d;
        titre.setText("Dossier n° " + d.numero() + "  ·  " + d.vehicule().immatriculation() + "  ·  " + d.vehicule().categorie());
        sousTitre.setText(d.vehicule().marque() + " " + d.vehicule().modele() + ". " + d.etat() + ". Affecté à " + d.inspecteur().nomComplet()
                + (d.procesVerbaux().size() > 1 ? ". Contre-visite : seuls les points défectueux sont revus." : "."));
        var pv = d.procesVerbalCourant();
        String choisi = points.getSelectionModel().getSelectedItem() == null || autre ? null : points.getSelectionModel().getSelectedItem().point().code();
        List<Etape> etapes = d.pointsAControler().stream()
                .map(p -> new Etape(p, pv.lignes().stream().filter(l -> l.point().equals(p)).findFirst().orElse(null))).toList();
        points.getItems().setAll(etapes);
        etapes.stream().filter(e -> choisi != null && e.point().code().equals(choisi)).findFirst()
                .or(() -> etapes.stream().filter(e -> e.ligne() == null).findFirst())
                .ifPresent(e -> points.getSelectionModel().select(e));
        ResultatVerdict r = pv.resultat();
        verdict.setVisible(r != null);
        verdict.setManaged(r != null);
        if (r != null) {
            verdict.setText(r.verdict() + (r.immobilisation() ? ", véhicule immobilisé" : "") + ". " + r.motif() + ".");
            verdict.getStyleClass().setAll("verdict", switch (r.verdict()) { case FAVORABLE -> "bon"; case CONTRE_VISITE -> "attente"; case DEFAVORABLE -> "mauvais"; });
        }
    }

    private boolean inchange(Dossier d) {
        return dossier != null && dossier.numero() == d.numero() && dossier.etat() == d.etat() && dossier.inspecteur().equals(d.inspecteur())
                && dossier.procesVerbaux().size() == d.procesVerbaux().size()
                && dossier.procesVerbalCourant().lignes().size() == d.procesVerbalCourant().lignes().size();
    }

    private void choisirPoint(Etape e) {
        boolean mesurable = e != null && e.point().estMesurable();
        pointChoisi.setText(e == null ? "Point à vérifier" : e.point().libelle());
        if (arret == null) { // pendant un relevé, son panneau reste visible quel que soit le point consulté
            panneauAppareil.setVisible(mesurable);
            panneauAppareil.setManaged(mesurable);
            progression.setProgress(0);
            avancement.setText("");
        }
        gravite.setValue(null);
        observation.clear();
        if (mesurable && arret == null)
            fenetre.executer(() -> fenetre.session().controle().appareilsPour(e.point()), l -> {
                appareil.getItems().setAll(l);
                appareil.getSelectionModel().selectFirst();
            });
    }

    private void saisir() {
        Etape e = points.getSelectionModel().getSelectedItem();
        if (!exigerDossier() || !exigerPoint(e)) return;
        long numero = dossier.numero();
        Gravite g = gravite.getValue();
        String note = observation.getText();
        fenetre.executer(() -> fenetre.session().controle().saisirResultat(numero, e.point(), g, note), d -> suivant(d, e.point().libelle() + " enregistré."));
    }

    private void relever() {
        Etape e = points.getSelectionModel().getSelectedItem();
        if (!exigerDossier() || !exigerPoint(e)) return;
        if (appareil.getValue() == null) { fenetre.erreur(new SaisieInvalideException("Choisissez un appareil.")); return; }
        long numero = dossier.numero();
        int id = appareil.getValue().id();
        AtomicBoolean stop = new AtomicBoolean();
        SuiviMesure suivi = new SuiviMesure() {
            @Override public void progression(double fraction) {
                Fenetre.plusTard(() -> {
                    progression.setProgress(fraction);
                    avancement.setText(Math.round(fraction * 100) + " %");
                });
            }
            @Override public boolean interruptionDemandee() { return stop.get(); }
        };
        enReleve(stop);
        fenetre.succes("Relevé « " + e.point().libelle() + " » en cours sur " + appareil.getValue() + ".");
        fenetre.executer(() -> fenetre.session().controle().releverMesure(numero, e.point(), id, suivi),
                d -> suivant(d, e.point().libelle() + " relevé : " + valeur(d, e.point()) + "."), () -> enReleve(null));
    }

    private static String valeur(Dossier d, PointControle p) {
        return d.procesVerbalCourant().lignes().stream().filter(l -> l.point().equals(p)).findFirst()
                .map(l -> l.valeurAffichee() + ", " + l.constat().gravite().toString().toLowerCase()).orElse("");
    }

    private void enReleve(AtomicBoolean stop) {
        arret = stop;
        lancer.setDisable(stop != null);
        appareil.setDisable(stop != null);
        interrompre.setDisable(stop == null);
        progression.setProgress(0);
        avancement.setText("");
    }

    private void interrompre() { if (arret != null) arret.set(true); }

    /** Affiche le dossier mis à jour et avance au prochain point non vérifié. */
    private void suivant(Dossier d, String message) {
        fenetre.succes(message);
        points.getSelectionModel().clearSelection();
        afficher(d);
        points.requestFocus();
        if (d.etat() != EtatDossier.OUVERT) liste.actualiser();
    }

    private void cloturer() {
        if (!exigerDossier()) return;
        long numero = dossier.numero();
        if (!Formulaires.confirmer("Clôturer le dossier n° " + numero + " ?", "Le verdict sera calculé et la facture émise. L'opération est définitive.")) return;
        fenetre.executer(() -> fenetre.session().controle().cloturer(numero), d -> suivant(d, "Dossier n° " + numero + " clôturé."));
    }

    private void abandonner() {
        if (!exigerDossier()) return;
        long numero = dossier.numero();
        Formulaires.demander("Abandonner le dossier n° " + numero, "Motif :").ifPresent(motif ->
                fenetre.executer(() -> fenetre.session().controle().abandonner(numero, motif), d -> suivant(d, "Dossier n° " + numero + " abandonné.")));
    }

    private boolean exigerDossier() {
        if (dossier == null) fenetre.erreur(new SaisieInvalideException("Choisissez d'abord un dossier dans la liste."));
        return dossier != null;
    }

    private boolean exigerPoint(Etape e) {
        if (e == null) fenetre.erreur(new SaisieInvalideException("Choisissez d'abord un point à vérifier."));
        return e != null;
    }
}
