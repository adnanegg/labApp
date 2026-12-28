package ma.autovisa.ui;

import java.nio.file.Path;
import java.time.Clock;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import ma.autovisa.device.DriverCatalogue;
import ma.autovisa.error.TechnicalFailureException;
import ma.autovisa.persistence.jdbc.ConnectionSource;
import ma.autovisa.service.Centre;

public class AutoVisaApp extends Application {
    private Centre centre;
    private MainWindow window;

    @Override public void start(Stage stage) {
        try {
            centre = new Centre(ConnectionSource.fromConfiguration(), Clock.systemDefaultZone(), new DriverCatalogue(), Path.of(""));
        } catch (TechnicalFailureException e) {
            Alert a = new Alert(Alert.AlertType.ERROR, e.getMessage());
            a.setHeaderText("AUTO-VISA is not configured");
            a.showAndWait();
            Platform.exit();
            return;
        }
        window = new MainWindow(centre, getHostServices());
        // Last safety net: an unexpected error is shown and logged, it never closes the application.
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> Platform.runLater(() -> window.unexpected(e)));
        Scene scene = new Scene(window.root(), 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/ui/style.css").toExternalForm());
        stage.setTitle("AUTO-VISA");
        stage.setMinWidth(1080);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();
        window.start();
    }

    @Override public void stop() {
        if (window != null) window.stop();
        if (centre != null) centre.close();
    }
}
