package ma.autovisa.ui;

import static ma.autovisa.ui.Forms.badgeColumn;
import static ma.autovisa.ui.Forms.button;
import static ma.autovisa.ui.Forms.card;
import static ma.autovisa.ui.Forms.column;
import static ma.autovisa.ui.Forms.fields;
import static ma.autovisa.ui.Forms.line;
import static ma.autovisa.ui.Forms.note;
import static ma.autovisa.ui.Forms.spacer;
import static ma.autovisa.ui.Forms.table;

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
import ma.autovisa.device.MeasurementMonitor;
import ma.autovisa.domain.Checkpoint;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Inspection;
import ma.autovisa.domain.InspectionState;
import ma.autovisa.domain.ReportLine;
import ma.autovisa.domain.Severity;
import ma.autovisa.domain.VerdictResult;
import ma.autovisa.error.InvalidInputException;

/** Inspection lane: points to check, manual entry, device reading, closing. */
class LaneScreen implements RoleScreen {
    /** A point to check, with its line if already done. */
    private record Step(Checkpoint point, ReportLine line) { }

    private final MainWindow window;
    private final DailyList list;
    private final Label title = Forms.title("Choose an inspection");
    private final Label subtitle = note("The list on the left shows the vehicles currently on the lanes.");
    private final Label verdict = new Label();
    private final TableView<Step> points = table("No inspection on screen.");
    private final Label selectedPoint = Forms.title("Point to check");
    private final ComboBox<Severity> severity = new ComboBox<>();
    private final TextField notes = new TextField();
    private final ComboBox<Device> device = new ComboBox<>();
    private final Button startButton = button("_Start reading", this::takeReading, "primary");
    private final Button interrupt = button("Interr_upt", this::interrupt, "danger");
    private final ProgressBar progress = new ProgressBar(0);
    private final Label progressText = new Label();
    private final VBox devicePanel;
    private final HBox root;
    private Inspection inspection;
    private AtomicBoolean stopFlag; // non-null while a reading is in progress

    LaneScreen(MainWindow window) {
        this.window = window;
        this.list = new DailyList(window, "On the lanes", r -> true);
        list.table().getSelectionModel().selectedItemProperty().addListener((o, before, r) -> {
            if (r != null && (inspection == null || inspection.number() != r.number())) open(r.number());
        });
        column(points, "Point", 170, e -> e.point().label());
        badgeColumn(points, "Finding", 140, e -> e.line() == null ? null : e.line().finding().severity(), LaneScreen::severityStyles);
        column(points, "Value", 100, e -> e.line() == null ? "" : e.line().displayedValue());
        column(points, "Recorded by", 140, e -> e.line() == null ? "" : e.line().inspector().fullName());
        points.getSelectionModel().selectedItemProperty().addListener((o, before, e) -> selectPoint(e));
        points.addEventFilter(KeyEvent.KEY_TYPED, e -> { // keys 1 to 4, without leaving the table
            int i = e.getCharacter().isEmpty() ? -1 : e.getCharacter().charAt(0) - '1';
            if (i >= 0 && i < Severity.values().length) { severity.setValue(Severity.values()[i]); enterFinding(); }
        });
        severity.getItems().setAll(Severity.values());
        notes.setPromptText("Optional, unless a device should have been used");
        notes.setOnAction(e -> enterFinding());
        progress.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(progress, Priority.ALWAYS);
        progressText.setMinWidth(60);
        interrupt.setDisable(true);
        devicePanel = new VBox(10, fields("_Device", device), line(startButton, interrupt, progress, progressText));
        verdict.setWrapText(true);
        verdict.setVisible(false);
        verdict.setManaged(false);

        Button record = button("_Record finding", this::enterFinding);
        record.setMinWidth(Region.USE_PREF_SIZE);
        points.getStyleClass().add("compact");
        points.setMinHeight(255);
        VBox input = new VBox(12, selectedPoint, devicePanel, fields("_Finding", severity, "_Notes", notes),
                line(record, note("Keyboard: keys 1 to 4 in the table.")));
        input.getStyleClass().add("subcard");
        Button print = new Button("Docu_ments…");
        print.setOnAction(e -> { if (requireInspection()) window.offerPrinting(inspection.number(), print); });
        VBox detail = card(title, subtitle, verdict, points, input,
                line(button("_Close inspection", this::close, "primary"), button("_Abandon…", this::abandon), spacer(), print));
        HBox.setHgrow(detail, Priority.ALWAYS);
        detail.setPrefWidth(620);
        HBox.setHgrow(list.root(), Priority.ALWAYS);
        ((VBox) list.root()).setPrefWidth(560);
        root = new HBox(16, list.root(), detail);
        root.getStyleClass().add("page");
        selectPoint(null);
    }

    @Override public Node root() { return root; }

    @Override public void refresh() {
        list.refresh();
        if (inspection != null && stopFlag == null) open(inspection.number());
    }

    private static List<String> severityStyles(Severity s) {
        return List.of("badge", switch (s) { case NONE -> "good"; case MINOR -> "waiting"; case MAJOR, CRITICAL -> "bad"; });
    }

    private void open(long number) { window.execute(() -> window.session().queries().inspection(number), this::show); }

    private void show(Inspection loaded) {
        if (unchanged(loaded)) return; // the periodic refresh must not erase an entry in progress
        boolean other = inspection == null || inspection.number() != loaded.number();
        inspection = loaded;
        title.setText("Inspection no. " + loaded.number() + "  ·  " + loaded.vehicle().plateNumber() + "  ·  " + loaded.vehicle().category());
        subtitle.setText(loaded.vehicle().make() + " " + loaded.vehicle().model() + ". " + loaded.state() + ". Assigned to " + loaded.inspector().fullName()
                + (loaded.reports().size() > 1 ? ". Retest: only the defective points are checked again." : "."));
        var report = loaded.currentReport();
        String selected = points.getSelectionModel().getSelectedItem() == null || other ? null : points.getSelectionModel().getSelectedItem().point().code();
        List<Step> steps = loaded.pointsToCheck().stream()
                .map(p -> new Step(p, report.lines().stream().filter(l -> l.point().equals(p)).findFirst().orElse(null))).toList();
        points.getItems().setAll(steps);
        steps.stream().filter(e -> selected != null && e.point().code().equals(selected)).findFirst()
                .or(() -> steps.stream().filter(e -> e.line() == null).findFirst())
                .ifPresent(e -> points.getSelectionModel().select(e));
        VerdictResult r = report.result();
        verdict.setVisible(r != null);
        verdict.setManaged(r != null);
        if (r != null) {
            verdict.setText(r.verdict() + (r.immobilised() ? ", vehicle immobilised" : "") + ". " + r.reason() + ".");
            verdict.getStyleClass().setAll("verdict", switch (r.verdict()) { case PASS -> "good"; case RETEST -> "waiting"; case FAIL -> "bad"; });
        }
    }

    private boolean unchanged(Inspection loaded) {
        return inspection != null && inspection.number() == loaded.number() && inspection.state() == loaded.state() && inspection.inspector().equals(loaded.inspector())
                && inspection.reports().size() == loaded.reports().size()
                && inspection.currentReport().lines().size() == loaded.currentReport().lines().size();
    }

    private void selectPoint(Step e) {
        boolean measurable = e != null && e.point().isMeasurable();
        selectedPoint.setText(e == null ? "Point to check" : e.point().label());
        if (stopFlag == null) { // during a reading, its panel stays visible whichever point is viewed
            devicePanel.setVisible(measurable);
            devicePanel.setManaged(measurable);
            progress.setProgress(0);
            progressText.setText("");
        }
        severity.setValue(null);
        notes.clear();
        if (measurable && stopFlag == null)
            window.execute(() -> window.session().inspections().devicesFor(e.point()), l -> {
                device.getItems().setAll(l);
                device.getSelectionModel().selectFirst();
            });
    }

    private void enterFinding() {
        Step e = points.getSelectionModel().getSelectedItem();
        if (!requireInspection() || !requirePoint(e)) return;
        long number = inspection.number();
        Severity chosen = severity.getValue();
        String note = notes.getText();
        window.execute(() -> window.session().inspections().recordResult(number, e.point(), chosen, note), loaded -> next(loaded, e.point().label() + " recorded."));
    }

    private void takeReading() {
        Step e = points.getSelectionModel().getSelectedItem();
        if (!requireInspection() || !requirePoint(e)) return;
        if (device.getValue() == null) { window.error(new InvalidInputException("Choose a device.")); return; }
        long number = inspection.number();
        int id = device.getValue().id();
        AtomicBoolean stop = new AtomicBoolean();
        MeasurementMonitor monitor = new MeasurementMonitor() {
            @Override public void progress(double fraction) {
                MainWindow.later(() -> {
                    progress.setProgress(fraction);
                    progressText.setText(Math.round(fraction * 100) + "%");
                });
            }
            @Override public boolean interruptionRequested() { return stop.get(); }
        };
        setReading(stop);
        window.success("Reading “" + e.point().label() + "” in progress on " + device.getValue() + ".");
        window.execute(() -> window.session().inspections().takeMeasurement(number, e.point(), id, monitor),
                loaded -> next(loaded, e.point().label() + " recorded: " + value(loaded, e.point()) + "."), () -> setReading(null));
    }

    private static String value(Inspection loaded, Checkpoint p) {
        return loaded.currentReport().lines().stream().filter(l -> l.point().equals(p)).findFirst()
                .map(l -> l.displayedValue() + ", " + l.finding().severity().toString().toLowerCase()).orElse("");
    }

    private void setReading(AtomicBoolean stop) {
        stopFlag = stop;
        startButton.setDisable(stop != null);
        device.setDisable(stop != null);
        interrupt.setDisable(stop == null);
        progress.setProgress(0);
        progressText.setText("");
    }

    private void interrupt() { if (stopFlag != null) stopFlag.set(true); }

    /** Shows the updated inspection and moves on to the next unchecked point. */
    private void next(Inspection loaded, String message) {
        window.success(message);
        points.getSelectionModel().clearSelection();
        show(loaded);
        points.requestFocus();
        if (loaded.state() != InspectionState.OPEN) list.refresh();
    }

    private void close() {
        if (!requireInspection()) return;
        long number = inspection.number();
        if (!Forms.confirm("Close inspection no. " + number + "?", "The verdict will be computed and the invoice issued. This cannot be undone.")) return;
        window.execute(() -> window.session().inspections().close(number), loaded -> next(loaded, "Inspection no. " + number + " closed."));
    }

    private void abandon() {
        if (!requireInspection()) return;
        long number = inspection.number();
        Forms.ask("Abandon inspection no. " + number, "Reason:").ifPresent(reason ->
                window.execute(() -> window.session().inspections().abandon(number, reason), loaded -> next(loaded, "Inspection no. " + number + " abandoned.")));
    }

    private boolean requireInspection() {
        if (inspection == null) window.error(new InvalidInputException("First choose an inspection in the list."));
        return inspection != null;
    }

    private boolean requirePoint(Step e) {
        if (e == null) window.error(new InvalidInputException("First choose a point to check."));
        return e != null;
    }
}
