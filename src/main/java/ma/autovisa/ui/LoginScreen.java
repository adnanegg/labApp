package ma.autovisa.ui;

import static ma.autovisa.ui.Forms.fields;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ma.autovisa.domain.CentreRules;
import ma.autovisa.error.AutoVisaException;

class LoginScreen {
    private final StackPane root = new StackPane();

    LoginScreen(MainWindow window) {
        Label brand = new Label("AUTO-VISA");
        brand.getStyleClass().add("brand-large");
        Label subtitle = Forms.note("Approved inspection centre no. " + CentreRules.APPROVAL_NUMBER);
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        Label problem = new Label();
        problem.getStyleClass().add("problem");
        problem.setWrapText(true);
        problem.setMinHeight(40);
        Button signIn = new Button("Sign in");
        signIn.setDefaultButton(true);
        signIn.getStyleClass().add("primary");
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> {
            signIn.setDisable(true);
            problem.setText("");
            String id = username.getText(), pwd = password.getText();
            window.execute(() -> {
                try {
                    return window.centre().signIn(id, pwd);
                } catch (AutoVisaException x) {
                    return x; // shown right here: the banner does not exist yet
                }
            }, r -> {
                if (r instanceof AutoVisaException x) { problem.setText(x.getMessage()); password.clear(); }
                else window.openSession((ma.autovisa.service.Centre.Session) r);
            }, () -> signIn.setDisable(false));
        });
        VBox card = Forms.card(brand, subtitle, fields("_Username", username, "_Password", password), signIn, problem);
        card.setMaxSize(400, Region.USE_PREF_SIZE);
        root.getChildren().add(card);
        root.getStyleClass().add("backdrop");
        MainWindow.later(username::requestFocus);
    }

    Node root() { return root; }
}
