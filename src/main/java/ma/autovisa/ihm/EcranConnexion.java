package ma.autovisa.ihm;

import static ma.autovisa.ihm.Formulaires.champs;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ma.autovisa.domaine.ReglesCentre;
import ma.autovisa.erreur.AutoVisaException;

class EcranConnexion {
    private final StackPane racine = new StackPane();

    EcranConnexion(Fenetre fenetre) {
        Label marque = new Label("AUTO-VISA");
        marque.getStyleClass().add("marque-grande");
        Label sous = Formulaires.note("Centre de contrôle technique agréé n° " + ReglesCentre.NUMERO_AGREMENT);
        TextField identifiant = new TextField();
        PasswordField motDePasse = new PasswordField();
        Label probleme = new Label();
        probleme.getStyleClass().add("probleme");
        probleme.setWrapText(true);
        probleme.setMinHeight(40);
        Button entrer = new Button("Se connecter");
        entrer.setDefaultButton(true);
        entrer.getStyleClass().add("principal");
        entrer.setMaxWidth(Double.MAX_VALUE);
        entrer.setOnAction(e -> {
            entrer.setDisable(true);
            probleme.setText("");
            String id = identifiant.getText(), mdp = motDePasse.getText();
            fenetre.executer(() -> {
                try {
                    return fenetre.centre().connecter(id, mdp);
                } catch (AutoVisaException x) {
                    return x; // affiché ici même : le bandeau n'existe pas encore
                }
            }, r -> {
                if (r instanceof AutoVisaException x) { probleme.setText(x.getMessage()); motDePasse.clear(); }
                else fenetre.ouvrirSession((ma.autovisa.service.Centre.Session) r);
            }, () -> entrer.setDisable(false));
        });
        VBox carte = Formulaires.carte(marque, sous, champs("_Identifiant", identifiant, "_Mot de passe", motDePasse), entrer, probleme);
        carte.setMaxSize(400, Region.USE_PREF_SIZE);
        racine.getChildren().add(carte);
        racine.getStyleClass().add("fond");
        Fenetre.plusTard(identifiant::requestFocus);
    }

    Node racine() { return racine; }
}
