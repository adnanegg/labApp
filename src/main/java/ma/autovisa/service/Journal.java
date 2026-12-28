package ma.autovisa.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import ma.autovisa.erreur.AutoVisaException;
import ma.autovisa.erreur.MesureInterrompueException;
import ma.autovisa.erreur.RegleMetierException;
import ma.autovisa.persistance.JournalDao;
import ma.autovisa.persistance.JournalDao.Entree;
import ma.autovisa.persistance.JournalDao.Nature;

/**
 * Journal du centre. Chaque entrée va d'abord dans un fichier local, puis en base. Si la base est
 * arrêtée, l'entrée attend en mémoire et part avec la suivante : une panne de base reste donc visible
 * dans le journal du chef de centre. L'écriture a son propre fil et sa propre connexion, hors de
 * la transaction en cours : l'annulation d'une opération n'efface pas la trace de son échec.
 */
public class Journal implements AutoCloseable {
    private static final int ATTENTE_MAXIMALE = 1000;
    private final JournalDao dao;
    private final Path fichier;
    private final Clock horloge;
    private final Deque<Entree> enAttente = new ArrayDeque<>();
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "journal");
        t.setDaemon(true);
        return t;
    });

    public Journal(JournalDao dao, Path fichier, Clock horloge) {
        this.dao = dao;
        this.fichier = fichier;
        this.horloge = horloge;
    }

    public void action(String utilisateur, String operation, String detail) { ecrire(Nature.ACTION, utilisateur, operation, detail); }

    /** Le type de l'exception suffit à distinguer la règle enfreinte de la panne. */
    public void echec(String utilisateur, String operation, Throwable e) {
        if (e instanceof MesureInterrompueException) { action(utilisateur, operation, e.getMessage()); return; }
        boolean regle = e instanceof RegleMetierException;
        String detail = e instanceof AutoVisaException ? e.getMessage() : "Erreur inattendue : " + e;
        Throwable cause = e.getCause();
        if (!regle && cause != null) detail += " [" + String.valueOf(cause.getMessage()).lines().findFirst().orElse("") + "]";
        ecrire(regle ? Nature.REGLE : Nature.PANNE, utilisateur, operation, detail);
    }

    public List<Entree> dernieres(Nature nature) { return dao.dernieres(nature, 500); }

    private void ecrire(Nature nature, String utilisateur, String operation, String detail) {
        Entree e = new Entree(LocalDateTime.now(horloge).truncatedTo(ChronoUnit.SECONDS), nature, utilisateur, operation, detail);
        fil.execute(() -> {
            versFichier(e);
            if (enAttente.size() < ATTENTE_MAXIMALE) enAttente.add(e);
            versBase();
        });
    }

    private void versBase() {
        try {
            while (!enAttente.isEmpty()) {
                dao.inserer(enAttente.peek());
                enAttente.remove();
            }
        } catch (RuntimeException baseArretee) {
            // Déjà écrit dans le fichier ; nouvel essai avec la prochaine entrée.
        }
    }

    private void versFichier(Entree e) {
        String ligne = String.join("\t", e.horodatage().toString(), e.nature().name(), e.utilisateur(), e.operation(),
                e.detail().replaceAll("\\s+", " ")) + System.lineSeparator();
        try {
            if (fichier.getParent() != null) Files.createDirectories(fichier.getParent());
            Files.writeString(fichier, ligne, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException disque) {
            System.err.print("Journal inaccessible : " + ligne);
        }
    }

    /** Attend que les entrées déjà déposées soient écrites. */
    @Override public void close() {
        fil.shutdown();
        try {
            fil.awaitTermination(4, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
