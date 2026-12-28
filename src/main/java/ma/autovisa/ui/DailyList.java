package ma.autovisa.ui;

import static ma.autovisa.ui.Forms.badgeColumn;
import static ma.autovisa.ui.Forms.button;
import static ma.autovisa.ui.Forms.column;
import static ma.autovisa.ui.Forms.line;
import static ma.autovisa.ui.Forms.spacer;
import static ma.autovisa.ui.Forms.title;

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
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.persistence.InspectionSummary;
import ma.autovisa.service.DailyInspections;
import ma.autovisa.service.InspectionSort;

/** Today's inspections: choice of sort order, direct access by number, printing. Shared by all screens. */
class DailyList {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm"), DATE = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private final MainWindow window;
    private final Predicate<InspectionSummary> filter;
    private final TableView<InspectionSummary> table = Forms.table("No inspections today.");
    private final ComboBox<InspectionSort> sort = new ComboBox<>();
    private final HBox actions = line();
    private final VBox root;
    private DailyInspections dailyInspections = new DailyInspections(List.of());

    DailyList(MainWindow window, String title, Predicate<InspectionSummary> filter) {
        this.window = window;
        this.filter = filter;
        sort.getItems().setAll(InspectionSort.values());
        sort.setValue(InspectionSort.TIME);
        sort.setOnAction(e -> show());
        TextField number = new TextField();
        number.setPromptText("No. then Enter");
        number.setPrefWidth(120);
        number.setOnAction(e -> goTo(number.getText()));
        column(table, "No.", 45, InspectionSummary::number);
        column(table, "Arrival", 100, r -> (r.openingTime().toLocalDate().equals(LocalDate.now()) ? TIME : DATE).format(r.openingTime()));
        column(table, "Plate number", 120, InspectionSummary::plateNumber);
        column(table, "Cat.", 42, InspectionSummary::category);
        column(table, "Inspector", 135, InspectionSummary::inspector);
        column(table, "Lane", 45, InspectionSummary::lane);
        badgeColumn(table, "Status", 170, InspectionSummary::state, MainWindow::stateStyles);
        Button print = new Button("Prin_t…");
        print.setOnAction(e -> selected().ifPresent(r -> window.offerPrinting(r.number(), print)));
        actions.getChildren().add(print);
        root = Forms.card(line(title(title), spacer(), new Label("Sort by"), sort, number), table, actions);
    }

    Node root() { return root; }
    TableView<InspectionSummary> table() { return table; }
    void addAction(String text, Runnable action) { actions.getChildren().add(actions.getChildren().size() - 1, button(text, action)); }

    /** Selected row; if there is none, says what is missing. */
    Optional<InspectionSummary> selected() {
        InspectionSummary r = table.getSelectionModel().getSelectedItem();
        if (r == null) window.error(new InvalidInputException("First choose an inspection in the list."));
        return Optional.ofNullable(r);
    }

    void refresh() { window.execute(() -> window.session().queries().todaysInspections(), j -> { dailyInspections = j; show(); }); }

    private void show() { Forms.fill(table, dailyInspections.sortBy(sort.getValue()).stream().filter(filter).toList(), InspectionSummary::number); }

    private void goTo(String input) {
        Optional<InspectionSummary> r = input.strip().matches("\\d{1,18}") ? dailyInspections.find(Long.parseLong(input.strip())) : Optional.empty();
        if (r.isEmpty() || !table.getItems().contains(r.get())) {
            window.error(new InvalidInputException("No inspection “" + input.strip() + "” in this list."));
            return;
        }
        table.getSelectionModel().select(r.get());
        table.scrollTo(r.get());
        table.requestFocus();
    }
}
