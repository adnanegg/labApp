package ma.autovisa.ui;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Side;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import ma.autovisa.domain.Printable;
import ma.autovisa.error.AutoVisaException;
import ma.autovisa.error.BusinessRuleException;
import ma.autovisa.error.DatabaseUnreachableException;
import ma.autovisa.error.MeasurementInterruptedException;
import ma.autovisa.error.TechnicalFailureException;
import ma.autovisa.service.Centre;
import ma.autovisa.service.Centre.Session;

/**
 * Common frame: message banner, status bar, and above all {@link #execute}, through which all work
 * goes. So nothing runs on the interface thread, and every error ends up in the banner.
 */
class MainWindow {
    private final Centre centre;
    private final HostServices hostServices;
    private final BorderPane root = new BorderPane();
    private final HBox banner = new HBox(12);
    private final Label message = new Label();
    private final Label databaseStatus = new Label();
    private final ExecutorService threads = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "worker");
        t.setDaemon(true);
        return t;
    });
    private final Timeline monitoring = new Timeline(new KeyFrame(Duration.seconds(10), e -> poll()));
    private Session session;
    private RoleScreen screen;
    private Boolean online;

    MainWindow(Centre centre, HostServices hostServices) {
        this.centre = centre;
        this.hostServices = hostServices;
        Button hide = new Button("Hide");
        hide.getStyleClass().add("link");
        hide.setOnAction(e -> clearMessage());
        HBox.setHgrow(message, Priority.ALWAYS);
        message.setMaxWidth(Double.MAX_VALUE);
        message.setWrapText(true);
        banner.getChildren().addAll(message, hide);
        clearMessage();
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.F5 && screen != null) { screen.refresh(); e.consume(); }
            if (e.getCode() == KeyCode.ESCAPE) clearMessage();
        });
        monitoring.setCycleCount(Animation.INDEFINITE);
    }

    Parent root() { return root; }
    Session session() { return session; }
    Centre centre() { return centre; }

    void start() {
        showLogin();
        poll();
        monitoring.play();
    }

    void stop() {
        monitoring.stop();
        threads.shutdownNow();
    }

    private void showLogin() {
        session = null;
        screen = null;
        clearMessage();
        root.setTop(null);
        root.setCenter(new LoginScreen(this).root());
        root.setBottom(statusBar());
    }

    void openSession(Session s) {
        session = s;
        clearMessage();
        screen = switch (s.user().role()) {
            case RECEPTION -> new ReceptionScreen(this);
            case INSPECTOR -> new LaneScreen(this);
            case MANAGER -> new ManagementScreen(this);
        };
        root.setTop(new VBox(header(), banner));
        root.setCenter(screen.root());
        screen.refresh();
    }

    private HBox header() {
        Label brand = new Label("AUTO-VISA");
        brand.getStyleClass().add("brand");
        Label who = new Label(session.user().fullName() + "  ·  " + session.user().role());
        who.getStyleClass().add("who");
        Region filler = new Region();
        HBox.setHgrow(filler, Priority.ALWAYS);
        Button refresh = new Button("Refresh (F5)");
        refresh.setOnAction(e -> screen.refresh());
        Button signOut = new Button("Sign _out");
        signOut.setOnAction(e -> showLogin());
        HBox h = new HBox(14, brand, filler, who, refresh, signOut);
        h.getStyleClass().add("header");
        return h;
    }

    private HBox statusBar() {
        HBox h = new HBox(databaseStatus);
        h.getStyleClass().add("status-bar");
        return h;
    }

    // ----- background work

    /** Runs the work off the interface thread, then the follow-up on it. On failure, the banner explains it. */
    <T> void execute(Supplier<T> work, Consumer<T> followUp) { execute(work, followUp, () -> { }); }

    /** Variant whose {@code lastly} runs in every case, for instance to re-enable a button. */
    <T> void execute(Supplier<T> work, Consumer<T> followUp, Runnable lastly) {
        Task<T> task = new Task<>() {
            @Override protected T call() { return work.get(); }
        };
        task.setOnSucceeded(e -> { lastly.run(); followUp.accept(task.getValue()); });
        task.setOnFailed(e -> { lastly.run(); error(task.getException()); });
        threads.execute(task);
    }

    /** Every ten seconds: database status, then a reload of the lists to see the other workstations' work. */
    private void poll() {
        execute(centre::databaseReachable, reachable -> {
            boolean change = online != null && online != reachable;
            online = reachable;
            databaseStatus.setText(reachable ? "Database: connected" : "Database: unreachable, trying again in 10 s");
            databaseStatus.getStyleClass().setAll(reachable ? "db-ok" : "db-down");
            if (reachable && change) success("The database is responding again.");
            if (!reachable && change) error(new DatabaseUnreachableException(null));
            if (reachable && screen != null) screen.refresh();
        });
    }

    // ----- messages

    void success(String text) { show(text, "success"); }

    void error(Throwable e) {
        if (e instanceof MeasurementInterruptedException) show(e.getMessage(), "success");
        else if (e instanceof BusinessRuleException) show(e.getMessage(), "rule");
        else if (e instanceof AutoVisaException) show(e.getMessage(), "failure");
        else unexpected(e);
    }

    void unexpected(Throwable e) {
        centre.log().failure(session == null ? "—" : session.user().fullName(), "User interface", e);
        show(new TechnicalFailureException("An unexpected error occurred. It has been logged; you can carry on.", e).getMessage(), "failure");
    }

    private void show(String text, String style) {
        message.setText(switch (style) { case "rule" -> "Refused: " + text; case "failure" -> "Failure: " + text; default -> text; });
        banner.getStyleClass().setAll("banner", style);
        banner.getChildren().get(1).setVisible(true);
    }

    void clearMessage() {
        message.setText("");
        banner.getStyleClass().setAll("banner");
        banner.getChildren().get(1).setVisible(false);
    }

    // ----- printing: the same button for all documents

    void offerPrinting(long inspectionNumber, Button button) {
        execute(() -> session.queries().documents(inspectionNumber), documents -> {
            ContextMenu menu = new ContextMenu();
            for (Printable document : documents) {
                var content = document.toDocument();
                MenuItem item = new MenuItem(content.title() + " (" + content.reference() + ")");
                item.setOnAction(e -> print(document));
                menu.getItems().add(item);
            }
            menu.show(button, Side.TOP, 0, 0);
        });
    }

    void print(Printable document) {
        execute(() -> session.queries().print(document), (Path file) -> {
            success("Document created: " + file.toAbsolutePath());
            hostServices.showDocument(file.toUri().toString());
        });
    }

    static void later(Runnable r) { Platform.runLater(r); }
    static List<String> stateStyles(ma.autovisa.domain.InspectionState e) {
        return List.of("badge", switch (e) {
            case OPEN -> "neutral";
            case IN_PROGRESS -> "active";
            case AWAITING_RETEST -> "waiting";
            case CLOSED_PASS -> "good";
            case CLOSED_FAIL -> "bad";
            case LAPSED, CANCELLED, ABANDONED -> "muted";
        });
    }
}
