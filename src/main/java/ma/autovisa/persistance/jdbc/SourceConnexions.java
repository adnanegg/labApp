package ma.autovisa.persistance.jdbc;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.function.Supplier;
import ma.autovisa.erreur.BaseInjoignableException;
import ma.autovisa.erreur.PanneTechniqueException;
import ma.autovisa.persistance.Transactions;

/**
 * Seul endroit où une connexion s'ouvre et se ferme. Pendant une transaction, la connexion est
 * attachée au fil d'exécution : tous les DAO appelés par ce fil écrivent dans la même.
 */
public class SourceConnexions implements Transactions {
    /** Travail confié à une connexion que l'appelant n'a ni à ouvrir ni à fermer. */
    @FunctionalInterface
    interface Travail<T> { T executer(Connection connexion) throws SQLException; }

    private final String url;
    private final String utilisateur;
    private final String motDePasse;
    private final ThreadLocal<Connection> enTransaction = new ThreadLocal<>();

    public SourceConnexions(String url, String utilisateur, String motDePasse) {
        this.url = url;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
    }

    /** Lit les paramètres dans l'environnement, à défaut dans autovisa.properties. */
    public static SourceConnexions depuisConfiguration() {
        Properties p = new Properties();
        Path fichier = Path.of(System.getProperty("autovisa.config", "autovisa.properties"));
        if (Files.exists(fichier)) {
            try (Reader r = Files.newBufferedReader(fichier)) {
                p.load(r);
            } catch (IOException e) {
                throw new PanneTechniqueException("Le fichier " + fichier.toAbsolutePath() + " est illisible.", e);
            }
        }
        String url = parametre("AUTOVISA_DB_URL", p, "db.url");
        if (url == null)
            throw new PanneTechniqueException("Connexion non configurée : créez " + fichier.toAbsolutePath()
                    + " à partir de autovisa.properties.exemple.", null);
        return new SourceConnexions(url, parametre("AUTOVISA_DB_USER", p, "db.user"), parametre("AUTOVISA_DB_PASSWORD", p, "db.password"));
    }

    private static String parametre(String variable, Properties p, String cle) {
        String v = System.getenv(variable);
        return v != null ? v : p.getProperty(cle);
    }

    @Override public <T> T executer(Supplier<T> travail) {
        if (enTransaction.get() != null) return travail.get(); // déjà dans une transaction : on la rejoint
        try (Connection c = ouvrir()) {
            c.setAutoCommit(false);
            enTransaction.set(c);
            try {
                T resultat = travail.get();
                c.commit();
                return resultat;
            } catch (RuntimeException | Error | SQLException e) {
                annuler(c, e);
                throw e;
            } finally {
                enTransaction.remove();
            }
        } catch (SQLException e) {
            throw traduire(e);
        }
    }

    /** Si l'annulation elle-même échoue (serveur arrêté), le serveur annule de son côté : on garde l'erreur d'origine. */
    private static void annuler(Connection c, Throwable origine) {
        try {
            c.rollback();
        } catch (SQLException e) {
            origine.addSuppressed(e);
        }
    }

    /** Interrogation légère, pour l'indicateur de la barre d'état. */
    public boolean estJoignable() {
        try (Connection c = ouvrir()) {
            return c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    <T> T avecConnexion(Travail<T> travail) {
        try {
            Connection courante = enTransaction.get();
            if (courante != null) return travail.executer(courante);
            try (Connection c = ouvrir()) {
                return travail.executer(c);
            }
        } catch (SQLException e) {
            throw traduire(e);
        }
    }

    private Connection ouvrir() throws SQLException { return DriverManager.getConnection(url, utilisateur, motDePasse); }

    /** Les codes SQLSTATE sont normalisés : cette traduction vaut pour tous les serveurs. */
    private static PanneTechniqueException traduire(SQLException e) {
        String etat = e.getSQLState() == null ? "" : e.getSQLState();
        if (etat.startsWith("08") || etat.startsWith("57P")) return new BaseInjoignableException(e);
        if (etat.startsWith("28")) return new PanneTechniqueException("La base refuse la connexion : vérifiez le compte dans autovisa.properties.", e);
        if (etat.startsWith("23")) return new DoublonException(e);
        if (etat.startsWith("40")) return new PanneTechniqueException("Un autre poste travaillait sur les mêmes données. Rien n'a été enregistré ; réessayez.", e);
        return new PanneTechniqueException("La base de données a refusé l'opération. Rien n'a été enregistré.", e);
    }

    /** Contrainte d'intégrité violée. Interne à ce paquet : chaque DAO la traduit en message métier. */
    static class DoublonException extends PanneTechniqueException {
        DoublonException(SQLException e) { super("Une contrainte de la base interdit cet enregistrement. Rien n'a été enregistré.", e); }
    }
}
