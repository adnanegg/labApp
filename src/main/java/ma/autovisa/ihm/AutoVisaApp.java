package ma.autovisa.ihm;

import java.nio.file.Path;
import java.time.Clock;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import ma.autovisa.appareil.CataloguePilotes;
import ma.autovisa.erreur.PanneTechniqueException;
import ma.autovisa.persistance.jdbc.SourceConnexions;
import ma.autovisa.service.Centre;

public class AutoVisaApp extends Application {
    private Centre centre;
    private Fenetre fenetre;

    @Override public void start(Stage scene) {
        try {
            centre = new Centre(SourceConnexions.depuisConfiguration(), Clock.systemDefaultZone(), new CataloguePilotes(), Path.of(""));
        } catch (PanneTechniqueException e) {
            Alert a = new Alert(Alert.AlertType.ERROR, e.getMessage());
            a.setHeaderText("AUTO-VISA n'est pas configuré");
            a.showAndWait();
            Platform.exit();
            return;
        }
        fenetre = new Fenetre(centre, getHostServices());
        // Dernier filet : une erreur imprévue s'affiche et se consigne, elle ne ferme jamais l'application.
        Thread.setDefaultUncaughtExceptionHandler((fil, e) -> Platform.runLater(() -> fenetre.imprevu(e)));
        Scene s = new Scene(fenetre.racine(), 1280, 800);
        s.getStylesheets().add(getClass().getResource("/ihm/style.css").toExternalForm());
        scene.setTitle("AUTO-VISA");
        scene.setMinWidth(1080);
        scene.setMinHeight(680);
        scene.setScene(s);
        scene.show();
        fenetre.demarrer();
    }

    @Override public void stop() {
        if (fenetre != null) fenetre.arreter();
        if (centre != null) centre.close();
    }
}
