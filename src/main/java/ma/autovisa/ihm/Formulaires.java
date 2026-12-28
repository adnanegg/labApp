package ma.autovisa.ihm;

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

/** Petites fabriques de composants, pour que les écrans se lisent comme leur mise en page. */
final class Formulaires {
    private Formulaires() { }

    static Label titre(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().add("titre");
        return l;
    }

    static Label note(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().add("note");
        l.setWrapText(true);
        return l;
    }

    static VBox carte(Node... contenu) {
        VBox v = new VBox(12, contenu);
        v.getStyleClass().add("carte");
        return v;
    }

    static Button bouton(String texte, Runnable action, String... styles) {
        Button b = new Button(texte);
        b.setOnAction(e -> action.run());
        b.getStyleClass().addAll(styles);
        return b;
    }

    static HBox ligne(Node... contenu) {
        HBox h = new HBox(10, contenu);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    static Region ressort() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Grille « libellé, champ » : couples alternés chaîne puis composant. Le mnémonique du libellé mène au champ. */
    static GridPane champs(Object... couples) {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        ColumnConstraints c1 = new ColumnConstraints(), c2 = new ColumnConstraints();
        c1.setMinWidth(105);
        c2.setHgrow(Priority.ALWAYS);
        g.getColumnConstraints().addAll(c1, c2);
        for (int i = 0; i < couples.length; i += 2) {
            Label l = new Label((String) couples[i]);
            Node champ = (Node) couples[i + 1];
            l.setMnemonicParsing(true);
            l.setLabelFor(champ);
            if (champ instanceof Region r && !(champ instanceof Labeled)) r.setMaxWidth(Double.MAX_VALUE);
            g.addRow(i / 2, l, champ);
        }
        return g;
    }

    static <T> TableView<T> table(String vide) {
        TableView<T> t = new TableView<>();
        t.setPlaceholder(new Label(vide));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(t, Priority.ALWAYS);
        return t;
    }

    static <T> void colonne(TableView<T> t, String titre, double largeur, Function<T, Object> valeur) {
        TableColumn<T, Object> c = new TableColumn<>(titre);
        c.setCellValueFactory(x -> new SimpleObjectProperty<>(valeur.apply(x.getValue())));
        c.setPrefWidth(largeur);
        c.setSortable(false);
        t.getColumns().add(c);
    }

    /** Colonne affichée en pastille colorée. */
    static <T, V> void colonnePastille(TableView<T> t, String titre, double largeur, Function<T, V> valeur, Function<V, List<String>> styles) {
        TableColumn<T, V> c = new TableColumn<>(titre);
        c.setCellValueFactory(x -> new SimpleObjectProperty<>(valeur.apply(x.getValue())));
        c.setCellFactory(x -> new TableCell<>() {
            @Override protected void updateItem(V v, boolean vide) {
                super.updateItem(v, vide);
                if (vide || v == null) { setGraphic(null); return; }
                Label l = new Label(v.toString());
                l.getStyleClass().addAll(styles.apply(v));
                setGraphic(l);
            }
        });
        c.setPrefWidth(largeur);
        c.setSortable(false);
        t.getColumns().add(c);
    }

    /** Remplace le contenu sans perdre la sélection : la relecture périodique ne doit pas gêner. */
    static <T, K> void remplir(TableView<T> t, List<T> contenu, Function<T, K> cle) {
        T choisi = t.getSelectionModel().getSelectedItem();
        t.getItems().setAll(contenu);
        if (choisi == null) return;
        for (T x : contenu)
            if (cle.apply(x).equals(cle.apply(choisi))) { t.getSelectionModel().select(x); return; }
    }

    static Optional<String> demander(String titre, String question) {
        TextInputDialog d = new TextInputDialog();
        d.setTitle("AUTO-VISA");
        d.setHeaderText(titre);
        d.setContentText(question);
        return d.showAndWait();
    }

    static boolean confirmer(String titre, String consequence) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, consequence, ButtonType.OK, ButtonType.CANCEL);
        a.setTitle("AUTO-VISA");
        a.setHeaderText(titre);
        return a.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}
