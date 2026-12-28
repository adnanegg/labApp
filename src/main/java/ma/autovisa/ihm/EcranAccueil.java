package ma.autovisa.ihm;

import static ma.autovisa.ihm.Formulaires.bouton;
import static ma.autovisa.ihm.Formulaires.carte;
import static ma.autovisa.ihm.Formulaires.champs;
import static ma.autovisa.ihm.Formulaires.ligne;
import static ma.autovisa.ihm.Formulaires.note;
import static ma.autovisa.ihm.Formulaires.titre;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Piste;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.categorie.CatalogueCategories;
import ma.autovisa.domaine.categorie.FournisseurCategorie;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.VehiculeInconnuException;

/** Poste d'accueil : rechercher ou enregistrer un véhicule, ouvrir et annuler un dossier, imprimer. */
class EcranAccueil implements Ecran {
    private final Fenetre fenetre;
    private final ListeDuJour liste;
    private final TextField recherche = new TextField();
    private final VBox resultat = new VBox(16);
    private final ComboBox<Inspecteur> inspecteur = new ComboBox<>();
    private final ComboBox<Piste> piste = new ComboBox<>();
    private final HBox racine;

    EcranAccueil(Fenetre fenetre) {
        this.fenetre = fenetre;
        this.liste = new ListeDuJour(fenetre, "Dossiers du jour", r -> true);
        liste.ajouterAction("_Annuler le dossier…", this::annuler);
        recherche.setPromptText("Ex. 12345-A-6");
        recherche.setOnAction(e -> rechercher());
        HBox.setHgrow(recherche, Priority.ALWAYS);
        resultat.getChildren().setAll(note("Recherchez la plaque lue sur la carte grise. Si le véhicule est inconnu, sa fiche s'ouvre ici."));
        VBox colonne = new VBox(16, carte(titre("Véhicule"), ligne(recherche, bouton("_Rechercher", this::rechercher, "principal"))), resultat);
        ScrollPane defilement = new ScrollPane(colonne);
        defilement.setFitToWidth(true);
        defilement.setMinWidth(400);
        defilement.setPrefWidth(420);
        HBox.setHgrow(liste.racine(), Priority.ALWAYS);
        racine = new HBox(16, defilement, liste.racine());
        racine.getStyleClass().add("page");
        racine.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN).match(e)) { recherche.requestFocus(); recherche.selectAll(); }
        });
        Fenetre.plusTard(recherche::requestFocus);
    }

    @Override public Node racine() { return racine; }

    @Override public void actualiser() {
        liste.actualiser();
        fenetre.executer(() -> fenetre.session().accueil().inspecteurs(), l -> remplacer(inspecteur, l));
        if (piste.getItems().isEmpty()) fenetre.executer(() -> fenetre.session().accueil().pistes(), l -> remplacer(piste, l));
    }

    private static <T> void remplacer(ComboBox<T> choix, List<T> valeurs) {
        if (choix.isShowing()) return; // l'agent est en train de choisir
        T avant = choix.getValue();
        choix.getItems().setAll(valeurs);
        choix.setValue(valeurs.contains(avant) ? avant : null);
    }

    private void rechercher() {
        String saisie = recherche.getText();
        fenetre.effacerMessage();
        fenetre.executer(() -> {
            try {
                return fenetre.session().accueil().rechercherVehicule(saisie);
            } catch (VehiculeInconnuException inconnu) {
                return null; // cas prévu du parcours : on propose l'enregistrement
            }
        }, v -> { if (v != null) afficherVehicule(v); else afficherEnregistrement(saisie); });
    }

    private void afficherVehicule(Vehicule v) {
        TextField couleur = new TextField(v.couleur()), proprietaire = new TextField(v.proprietaire());
        LocalDate fin = v.dateValidite();
        String validite = fin == null ? "Jamais contrôlé" : (fin.isAfter(LocalDate.now()) ? "Valide jusqu'au " : "Expirée depuis le ")
                + DateTimeFormatter.ofPattern("dd/MM/yyyy").format(fin);
        String immat = v.immatriculation().valeur();
        Button enregistrer = bouton("_Mettre à jour la fiche", () -> fenetre.executer(
                () -> fenetre.session().accueil().actualiserVehicule(immat, couleur.getText(), proprietaire.getText()),
                x -> { fenetre.succes("Fiche de " + immat + " mise à jour."); afficherVehicule(x); }));
        VBox fiche = carte(titre(immat + "  ·  " + v.categorie()), note(v.marque() + " " + v.modele() + ". " + validite + "."),
                champs("C_ouleur", couleur, "_Propriétaire", proprietaire), enregistrer);
        Button ouvrir = bouton("Ouvrir le _dossier", () -> { }, "principal");
        ouvrir.setOnAction(e -> ouvrirDossier(immat, ouvrir));
        VBox dossier = carte(titre("Nouveau dossier"), champs("_Inspecteur", inspecteur, "_Ligne", piste), ouvrir);
        resultat.getChildren().setAll(fiche, dossier);
        inspecteur.requestFocus();
    }

    private void ouvrirDossier(String immat, Button bouton) {
        if (inspecteur.getValue() == null || piste.getValue() == null) {
            fenetre.erreur(new SaisieInvalideException("Choisissez un inspecteur et une ligne."));
            return;
        }
        int id = inspecteur.getValue().id();
        Piste p = piste.getValue();
        bouton.setDisable(true); // un double clic n'ouvre pas deux dossiers
        fenetre.executer(() -> fenetre.session().accueil().ouvrirDossier(immat, id, p), d -> {
            fenetre.succes("Dossier n° " + d.numero() + " ouvert pour " + immat + ".");
            resultat.getChildren().clear();
            recherche.clear();
            recherche.requestFocus();
            liste.actualiser();
        }, () -> bouton.setDisable(false));
    }

    private void afficherEnregistrement(String saisie) {
        TextField immat = new TextField(new Immatriculation(saisie).valeur()), marque = new TextField(), modele = new TextField(),
                couleur = new TextField(), proprietaire = new TextField();
        ComboBox<FournisseurCategorie> categorie = new ComboBox<>();
        categorie.getItems().setAll(CatalogueCategories.toutes()); // une catégorie nouvelle apparaît ici d'elle-même
        categorie.setConverter(new StringConverter<>() {
            @Override public String toString(FournisseurCategorie f) { return f == null ? "" : f.libelle(); }
            @Override public FournisseurCategorie fromString(String s) { return null; }
        });
        categorie.getSelectionModel().selectFirst();
        Button enregistrer = bouton("_Enregistrer le véhicule", () -> fenetre.executer(
                () -> fenetre.session().accueil().enregistrerVehicule(categorie.getValue().code(), new DonneesVehicule(
                        new Immatriculation(immat.getText()), marque.getText(), modele.getText(), couleur.getText(), proprietaire.getText(), null)),
                v -> { fenetre.succes("Véhicule " + v.immatriculation() + " enregistré."); afficherVehicule(v); }), "principal");
        enregistrer.setDefaultButton(true);
        resultat.getChildren().setAll(carte(titre("Véhicule inconnu"), note("Recopiez la carte grise pour l'enregistrer."),
                champs("_Immatriculation", immat, "Ca_tégorie", categorie, "_Marque", marque, "M_odèle", modele, "_Couleur", couleur, "_Propriétaire", proprietaire),
                enregistrer));
        marque.requestFocus();
    }

    private void annuler() {
        liste.choisi().ifPresent(r -> Formulaires.demander("Annuler le dossier n° " + r.numero(), "Motif :").ifPresent(motif ->
                fenetre.executer(() -> { fenetre.session().accueil().annulerDossier(r.numero(), motif); return null; },
                        x -> { fenetre.succes("Dossier n° " + r.numero() + " annulé."); liste.actualiser(); })));
    }
}
