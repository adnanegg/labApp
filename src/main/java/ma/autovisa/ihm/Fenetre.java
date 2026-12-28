package ma.autovisa.ihm;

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
import ma.autovisa.domaine.Imprimable;
import ma.autovisa.erreur.AutoVisaException;
import ma.autovisa.erreur.BaseInjoignableException;
import ma.autovisa.erreur.MesureInterrompueException;
import ma.autovisa.erreur.PanneTechniqueException;
import ma.autovisa.erreur.RegleMetierException;
import ma.autovisa.service.Centre;
import ma.autovisa.service.Centre.Session;

/**
 * Cadre commun : bandeau de message, barre d'état, et surtout {@link #executer}, par où passe
 * tout travail. Rien n'est donc exécuté sur le fil de l'interface, et toute erreur aboutit au bandeau.
 */
class Fenetre {
    private final Centre centre;
    private final HostServices systeme;
    private final BorderPane racine = new BorderPane();
    private final HBox bandeau = new HBox(12);
    private final Label message = new Label();
    private final Label etatBase = new Label();
    private final ExecutorService fils = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "travail");
        t.setDaemon(true);
        return t;
    });
    private final Timeline surveillance = new Timeline(new KeyFrame(Duration.seconds(10), e -> surveiller()));
    private Session session;
    private Ecran ecran;
    private Boolean enLigne;

    Fenetre(Centre centre, HostServices systeme) {
        this.centre = centre;
        this.systeme = systeme;
        Button fermer = new Button("Masquer");
        fermer.getStyleClass().add("lien");
        fermer.setOnAction(e -> effacerMessage());
        HBox.setHgrow(message, Priority.ALWAYS);
        message.setMaxWidth(Double.MAX_VALUE);
        message.setWrapText(true);
        bandeau.getChildren().addAll(message, fermer);
        effacerMessage();
        racine.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.F5 && ecran != null) { ecran.actualiser(); e.consume(); }
            if (e.getCode() == KeyCode.ESCAPE) effacerMessage();
        });
        surveillance.setCycleCount(Animation.INDEFINITE);
    }

    Parent racine() { return racine; }
    Session session() { return session; }
    Centre centre() { return centre; }

    void demarrer() {
        afficherConnexion();
        surveiller();
        surveillance.play();
    }

    void arreter() {
        surveillance.stop();
        fils.shutdownNow();
    }

    private void afficherConnexion() {
        session = null;
        ecran = null;
        effacerMessage();
        racine.setTop(null);
        racine.setCenter(new EcranConnexion(this).racine());
        racine.setBottom(barreEtat());
    }

    void ouvrirSession(Session s) {
        session = s;
        effacerMessage();
        ecran = switch (s.utilisateur().role()) {
            case ACCUEIL -> new EcranAccueil(this);
            case INSPECTEUR -> new EcranControle(this);
            case CHEF -> new EcranDirection(this);
        };
        racine.setTop(new VBox(entete(), bandeau));
        racine.setCenter(ecran.racine());
        ecran.actualiser();
    }

    private HBox entete() {
        Label marque = new Label("AUTO-VISA");
        marque.getStyleClass().add("marque");
        Label qui = new Label(session.utilisateur().nomComplet() + "  ·  " + session.utilisateur().role());
        qui.getStyleClass().add("qui");
        Region vide = new Region();
        HBox.setHgrow(vide, Priority.ALWAYS);
        Button actualiser = new Button("Actualiser (F5)");
        actualiser.setOnAction(e -> ecran.actualiser());
        Button quitter = new Button("_Déconnexion");
        quitter.setOnAction(e -> afficherConnexion());
        HBox h = new HBox(14, marque, vide, qui, actualiser, quitter);
        h.getStyleClass().add("entete");
        return h;
    }

    private HBox barreEtat() {
        HBox h = new HBox(etatBase);
        h.getStyleClass().add("barre-etat");
        return h;
    }

    // ----- travail en arrière-plan

    /** Exécute le travail hors du fil de l'interface, puis la suite dessus. En cas d'échec, le bandeau l'explique. */
    <T> void executer(Supplier<T> travail, Consumer<T> suite) { executer(travail, suite, () -> { }); }

    /** Variante dont {@code enfin} s'exécute dans tous les cas, par exemple pour réactiver un bouton. */
    <T> void executer(Supplier<T> travail, Consumer<T> suite, Runnable enfin) {
        Task<T> tache = new Task<>() {
            @Override protected T call() { return travail.get(); }
        };
        tache.setOnSucceeded(e -> { enfin.run(); suite.accept(tache.getValue()); });
        tache.setOnFailed(e -> { enfin.run(); erreur(tache.getException()); });
        fils.execute(tache);
    }

    /** Toutes les dix secondes : état de la base, puis relecture des listes pour voir le travail des autres postes. */
    private void surveiller() {
        executer(centre::baseJoignable, joignable -> {
            boolean change = enLigne != null && enLigne != joignable;
            enLigne = joignable;
            etatBase.setText(joignable ? "Base de données : connectée" : "Base de données : injoignable, nouvelle tentative dans 10 s");
            etatBase.getStyleClass().setAll(joignable ? "base-ok" : "base-ko");
            if (joignable && change) succes("La base de données répond de nouveau.");
            if (!joignable && change) erreur(new BaseInjoignableException(null));
            if (joignable && ecran != null) ecran.actualiser();
        });
    }

    // ----- messages

    void succes(String texte) { afficher(texte, "succes"); }

    void erreur(Throwable e) {
        if (e instanceof MesureInterrompueException) afficher(e.getMessage(), "succes");
        else if (e instanceof RegleMetierException) afficher(e.getMessage(), "regle");
        else if (e instanceof AutoVisaException) afficher(e.getMessage(), "panne");
        else imprevu(e);
    }

    void imprevu(Throwable e) {
        centre.journal().echec(session == null ? "—" : session.utilisateur().nomComplet(), "Interface", e);
        afficher(new PanneTechniqueException("Une erreur inattendue est survenue. Elle est consignée au journal ; vous pouvez continuer.", e).getMessage(), "panne");
    }

    private void afficher(String texte, String style) {
        message.setText(switch (style) { case "regle" -> "Refusé : " + texte; case "panne" -> "Panne : " + texte; default -> texte; });
        bandeau.getStyleClass().setAll("bandeau", style);
        bandeau.getChildren().get(1).setVisible(true);
    }

    void effacerMessage() {
        message.setText("");
        bandeau.getStyleClass().setAll("bandeau");
        bandeau.getChildren().get(1).setVisible(false);
    }

    // ----- impression : le même bouton pour tous les documents

    void proposerImpression(long numeroDossier, Button bouton) {
        executer(() -> session.consultation().documents(numeroDossier), documents -> {
            ContextMenu menu = new ContextMenu();
            for (Imprimable d : documents) {
                var contenu = d.versDocument();
                MenuItem item = new MenuItem(contenu.titre() + " (" + contenu.reference() + ")");
                item.setOnAction(e -> imprimer(d));
                menu.getItems().add(item);
            }
            menu.show(bouton, Side.TOP, 0, 0);
        });
    }

    void imprimer(Imprimable document) {
        executer(() -> session.consultation().imprimer(document), (Path fichier) -> {
            succes("Document produit : " + fichier.toAbsolutePath());
            systeme.showDocument(fichier.toUri().toString());
        });
    }

    static void plusTard(Runnable r) { Platform.runLater(r); }
    static List<String> stylesEtat(ma.autovisa.domaine.EtatDossier e) {
        return List.of("pastille", switch (e) {
            case OUVERT -> "neutre";
            case EN_COURS -> "actif";
            case ATTENTE_CONTRE_VISITE -> "attente";
            case CLOTURE_FAVORABLE -> "bon";
            case CLOTURE_DEFAVORABLE -> "mauvais";
            case CADUC, ANNULE, ABANDONNE -> "eteint";
        });
    }
}
