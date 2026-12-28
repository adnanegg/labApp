package ma.autovisa.ui;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Small component factories, so that the screens read like their layout. */
final class Forms {
    private Forms() { }

    static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("title");
        return l;
    }

    static Label note(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("note");
        l.setWrapText(true);
        return l;
    }

    static VBox card(Node... content) {
        VBox v = new VBox(12, content);
        v.getStyleClass().add("card");
        return v;
    }

    static Button button(String text, Runnable action, String... styles) {
        Button b = new Button(text);
        b.setOnAction(e -> action.run());
        b.getStyleClass().addAll(styles);
        return b;
    }

    static HBox line(Node... content) {
        HBox h = new HBox(10, content);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** "Label, field" grid: alternating string and component. The label's mnemonic leads to the field. */
    static GridPane fields(Object... pairs) {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        ColumnConstraints c1 = new ColumnConstraints(), c2 = new ColumnConstraints();
        c1.setMinWidth(105);
        c2.setHgrow(Priority.ALWAYS);
        g.getColumnConstraints().addAll(c1, c2);
        for (int i = 0; i < pairs.length; i += 2) {
            Label l = new Label((String) pairs[i]);
            Node field = (Node) pairs[i + 1];
            l.setMnemonicParsing(true);
            l.setLabelFor(field);
            if (field instanceof Region r && !(field instanceof Labeled)) r.setMaxWidth(Double.MAX_VALUE);
            g.addRow(i / 2, l, field);
        }
        return g;
    }

    static <T> TableView<T> table(String empty) {
        TableView<T> t = new TableView<>();
        t.setPlaceholder(new Label(empty));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(t, Priority.ALWAYS);
        return t;
    }

    static <T> void column(TableView<T> t, String title, double width, Function<T, Object> value) {
        TableColumn<T, Object> c = new TableColumn<>(title);
        c.setCellValueFactory(x -> new SimpleObjectProperty<>(value.apply(x.getValue())));
        c.setPrefWidth(width);
        c.setSortable(false);
        t.getColumns().add(c);
    }

    /** Column shown as a coloured badge. */
    static <T, V> void badgeColumn(TableView<T> t, String title, double width, Function<T, V> value, Function<V, List<String>> styles) {
        TableColumn<T, V> c = new TableColumn<>(title);
        c.setCellValueFactory(x -> new SimpleObjectProperty<>(value.apply(x.getValue())));
        c.setCellFactory(x -> new TableCell<>() {
            @Override protected void updateItem(V v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setGraphic(null); return; }
                Label l = new Label(v.toString());
                l.getStyleClass().addAll(styles.apply(v));
                setGraphic(l);
            }
        });
        c.setPrefWidth(width);
        c.setSortable(false);
        t.getColumns().add(c);
    }

    /** Replaces the content without losing the selection: the periodic refresh must not get in the way. */
    static <T, K> void fill(TableView<T> t, List<T> content, Function<T, K> key) {
        T selected = t.getSelectionModel().getSelectedItem();
        t.getItems().setAll(content);
        if (selected == null) return;
        for (T x : content)
            if (key.apply(x).equals(key.apply(selected))) { t.getSelectionModel().select(x); return; }
    }

    static Optional<String> ask(String title, String question) {
        TextInputDialog d = new TextInputDialog();
        d.setTitle("AUTO-VISA");
        d.setHeaderText(title);
        d.setContentText(question);
        return d.showAndWait();
    }

    static boolean confirm(String title, String consequence) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, consequence, ButtonType.OK, ButtonType.CANCEL);
        a.setTitle("AUTO-VISA");
        a.setHeaderText(title);
        return a.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}
