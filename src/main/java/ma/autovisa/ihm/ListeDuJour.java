package ma.autovisa.ihm;

import static ma.autovisa.ihm.Formulaires.bouton;
import static ma.autovisa.ihm.Formulaires.colonne;
import static ma.autovisa.ihm.Formulaires.colonnePastille;
import static ma.autovisa.ihm.Formulaires.ligne;
import static ma.autovisa.ihm.Formulaires.ressort;
import static ma.autovisa.ihm.Formulaires.titre;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.persistance.ResumeDossier;
import ma.autovisa.service.JourneeDossiers;
import ma.autovisa.service.TriDossiers;

/** Dossiers du jour : tri au choix, accès direct par numéro, impression. Partagée par tous les écrans. */
class ListeDuJour {
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm"), DATE = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private final Fenetre fenetre;
    private final Predicate<ResumeDossier> filtre;
    private final TableView<ResumeDossier> table = Formulaires.table("Aucun dossier aujourd'hui.");
    private final ComboBox<TriDossiers> tri = new ComboBox<>();
    private final HBox actions = ligne();
    private final VBox racine;
    private JourneeDossiers journee = new JourneeDossiers(List.of());

    ListeDuJour(Fenetre fenetre, String titre, Predicate<ResumeDossier> filtre) {
        this.fenetre = fenetre;
        this.filtre = filtre;
        tri.getItems().setAll(TriDossiers.values());
        tri.setValue(TriDossiers.HEURE);
        tri.setOnAction(e -> afficher());
        TextField numero = new TextField();
        numero.setPromptText("N° puis Entrée");
        numero.setPrefWidth(120);
        numero.setOnAction(e -> aller(numero.getText()));
        colonne(table, "N°", 55, ResumeDossier::numero);
        colonne(table, "Arrivée", 85, r -> (r.ouverture().toLocalDate().equals(LocalDate.now()) ? HEURE : DATE).format(r.ouverture()));
        colonne(table, "Immatriculation", 120, ResumeDossier::immatriculation);
        colonne(table, "Cat.", 45, ResumeDossier::categorie);
        colonne(table, "Inspecteur", 125, ResumeDossier::inspecteur);
        colonne(table, "Ligne", 50, ResumeDossier::piste);
        colonnePastille(table, "État", 185, ResumeDossier::etat, Fenetre::stylesEtat);
        Button imprimer = new Button("Im_primer…");
        imprimer.setOnAction(e -> choisi().ifPresent(r -> fenetre.proposerImpression(r.numero(), imprimer)));
        actions.getChildren().add(imprimer);
        racine = Formulaires.carte(ligne(titre(titre), ressort(), new Label("Trier par"), tri, numero), table, actions);
    }

    Node racine() { return racine; }
    TableView<ResumeDossier> table() { return table; }
    void ajouterAction(String texte, Runnable action) { actions.getChildren().add(actions.getChildren().size() - 1, bouton(texte, action)); }

    /** Ligne choisie ; à défaut, dit ce qu'il manque. */
    Optional<ResumeDossier> choisi() {
        ResumeDossier r = table.getSelectionModel().getSelectedItem();
        if (r == null) fenetre.erreur(new SaisieInvalideException("Choisissez d'abord un dossier dans la liste."));
        return Optional.ofNullable(r);
    }

    void actualiser() { fenetre.executer(() -> fenetre.session().consultation().duJour(), j -> { journee = j; afficher(); }); }

    private void afficher() { Formulaires.remplir(table, journee.trier(tri.getValue()).stream().filter(filtre).toList(), ResumeDossier::numero); }

    private void aller(String saisie) {
        Optional<ResumeDossier> r = saisie.strip().matches("\\d{1,18}") ? journee.trouver(Long.parseLong(saisie.strip())) : Optional.empty();
        if (r.isEmpty() || !table.getItems().contains(r.get())) {
            fenetre.erreur(new SaisieInvalideException("Aucun dossier « " + saisie.strip() + " » dans cette liste."));
            return;
        }
        table.getSelectionModel().select(r.get());
        table.scrollTo(r.get());
        table.requestFocus();
    }
}
