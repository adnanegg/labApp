package ma.autovisa.ui;

import static ma.autovisa.ui.Forms.button;
import static ma.autovisa.ui.Forms.card;
import static ma.autovisa.ui.Forms.fields;
import static ma.autovisa.ui.Forms.line;
import static ma.autovisa.ui.Forms.note;
import static ma.autovisa.ui.Forms.title;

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
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.Lane;
import ma.autovisa.domain.PlateNumber;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.domain.category.CategoryCatalogue;
import ma.autovisa.domain.category.CategoryProvider;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.error.UnknownVehicleException;

/** Reception desk: search for or register a vehicle, open and cancel an inspection, print. */
class ReceptionScreen implements RoleScreen {
    private final MainWindow window;
    private final DailyList list;
    private final TextField searchField = new TextField();
    private final VBox result = new VBox(16);
    private final ComboBox<Inspector> inspector = new ComboBox<>();
    private final ComboBox<Lane> lane = new ComboBox<>();
    private final HBox root;

    ReceptionScreen(MainWindow window) {
        this.window = window;
        this.list = new DailyList(window, "Today's inspections", r -> true);
        list.addAction("Canc_el inspection…", this::cancel);
        searchField.setPromptText("E.g. 12345-A-6");
        searchField.setOnAction(e -> search());
        HBox.setHgrow(searchField, Priority.ALWAYS);
        result.getChildren().setAll(note("Search for the plate shown on the registration card. If the vehicle is unknown, its form opens here."));
        VBox column = new VBox(16, card(title("Vehicle"), line(searchField, button("_Search", this::search, "primary"))), result);
        ScrollPane scrollPane = new ScrollPane(column);
        scrollPane.setFitToWidth(true);
        scrollPane.setMinWidth(400);
        scrollPane.setPrefWidth(420);
        HBox.setHgrow(list.root(), Priority.ALWAYS);
        root = new HBox(16, scrollPane, list.root());
        root.getStyleClass().add("page");
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN).match(e)) { searchField.requestFocus(); searchField.selectAll(); }
        });
        MainWindow.later(searchField::requestFocus);
    }

    @Override public Node root() { return root; }

    @Override public void refresh() {
        list.refresh();
        window.execute(() -> window.session().reception().inspectors(), l -> replaceMissing(inspector, l));
        if (lane.getItems().isEmpty()) window.execute(() -> window.session().reception().lanes(), l -> replaceMissing(lane, l));
    }

    private static <T> void replaceMissing(ComboBox<T> choice, List<T> values) {
        if (choice.isShowing()) return; // the receptionist is making a choice
        T before = choice.getValue();
        choice.getItems().setAll(values);
        choice.setValue(values.contains(before) ? before : null);
    }

    private void search() {
        String input = searchField.getText();
        window.clearMessage();
        window.execute(() -> {
            try {
                return window.session().reception().findVehicle(input);
            } catch (UnknownVehicleException unknown) {
                return null; // expected case: offer to register the vehicle
            }
        }, v -> { if (v != null) showVehicle(v); else showRegistration(input); });
    }

    private void showVehicle(Vehicle v) {
        TextField colour = new TextField(v.colour()), owner = new TextField(v.owner());
        LocalDate end = v.validUntil();
        String validity = end == null ? "Never inspected" : (end.isAfter(LocalDate.now()) ? "Valid until " : "Expired since ")
                + DateTimeFormatter.ofPattern("dd/MM/yyyy").format(end);
        String plate = v.plateNumber().value();
        Button save = button("_Update details", () -> window.execute(
                () -> window.session().reception().updateVehicle(plate, colour.getText(), owner.getText()),
                x -> { window.success("Details of " + plate + " updated."); showVehicle(x); }));
        VBox details = card(title(plate + "  ·  " + v.category()), note(v.make() + " " + v.model() + ". " + validity + "."),
                fields("Colou_r", colour, "O_wner", owner), save);
        Button open = button("Open i_nspection", () -> { }, "primary");
        open.setOnAction(e -> openInspection(plate, open));
        VBox inspection = card(title("New inspection"), fields("_Inspector", inspector, "_Lane", lane), open);
        result.getChildren().setAll(details, inspection);
        inspector.requestFocus();
    }

    private void openInspection(String plate, Button button) {
        if (inspector.getValue() == null || lane.getValue() == null) {
            window.error(new InvalidInputException("Choose an inspector and a lane."));
            return;
        }
        int id = inspector.getValue().id();
        Lane p = lane.getValue();
        button.setDisable(true); // a double click does not open two inspections
        window.execute(() -> window.session().reception().openInspection(plate, id, p), d -> {
            window.success("Inspection no. " + d.number() + " opened for " + plate + ".");
            result.getChildren().clear();
            searchField.clear();
            searchField.requestFocus();
            list.refresh();
        }, () -> button.setDisable(false));
    }

    private void showRegistration(String input) {
        TextField plate = new TextField(new PlateNumber(input).value()), make = new TextField(), model = new TextField(),
                colour = new TextField(), owner = new TextField();
        ComboBox<CategoryProvider> category = new ComboBox<>();
        category.getItems().setAll(CategoryCatalogue.all()); // a new category shows up here by itself
        category.setConverter(new StringConverter<>() {
            @Override public String toString(CategoryProvider f) { return f == null ? "" : f.label(); }
            @Override public CategoryProvider fromString(String s) { return null; }
        });
        category.getSelectionModel().selectFirst();
        Button save = button("Register _vehicle", () -> window.execute(
                () -> window.session().reception().registerVehicle(category.getValue().code(), new VehicleData(
                        new PlateNumber(plate.getText()), make.getText(), model.getText(), colour.getText(), owner.getText(), null)),
                v -> { window.success("Vehicle " + v.plateNumber() + " recorded."); showVehicle(v); }), "primary");
        save.setDefaultButton(true);
        result.getChildren().setAll(card(title("Unknown vehicle"), note("Copy the registration card to register it."),
                fields("_Plate number", plate, "Cate_gory", category, "_Make", make, "Mo_del", model, "Colou_r", colour, "O_wner", owner),
                save));
        make.requestFocus();
    }

    private void cancel() {
        list.selected().ifPresent(r -> Forms.ask("Cancel inspection no. " + r.number(), "Reason:").ifPresent(reason ->
                window.execute(() -> { window.session().reception().cancelInspection(r.number(), reason); return null; },
                        x -> { window.success("Inspection no. " + r.number() + " cancelled."); list.refresh(); })));
    }
}
