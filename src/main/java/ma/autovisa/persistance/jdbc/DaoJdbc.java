package ma.autovisa.persistance.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ma.autovisa.erreur.SaisieInvalideException;

/**
 * Base des DAO. Toute requête passe par ici : paramètres toujours liés par PreparedStatement,
 * ordres et résultats toujours fermés, y compris en cas d'erreur.
 */
abstract class DaoJdbc {
    @FunctionalInterface
    interface Lecture<T> { T lire(ResultSet rs) throws SQLException; }

    protected final SourceConnexions source;

    DaoJdbc(SourceConnexions source) { this.source = source; }

    protected <T> List<T> lister(String sql, Lecture<T> lecture, Object... parametres) {
        return source.avecConnexion(c -> {
            try (PreparedStatement ps = preparer(c, sql, parametres); ResultSet rs = ps.executeQuery()) {
                List<T> resultat = new ArrayList<>();
                while (rs.next()) resultat.add(lecture.lire(rs));
                return resultat;
            }
        });
    }

    protected <T> Optional<T> chercher(String sql, Lecture<T> lecture, Object... parametres) {
        return lister(sql, lecture, parametres).stream().findFirst();
    }

    protected int modifier(String sql, Object... parametres) {
        return source.avecConnexion(c -> {
            try (PreparedStatement ps = preparer(c, sql, parametres)) {
                return ps.executeUpdate();
            }
        });
    }

    /** Insertion dont un doublon s'explique à l'utilisateur. */
    protected void inserer(String messageDoublon, String sql, Object... parametres) {
        try {
            modifier(sql, parametres);
        } catch (SourceConnexions.DoublonException e) {
            throw new SaisieInvalideException(messageDoublon);
        }
    }

    private static PreparedStatement preparer(Connection c, String sql, Object... parametres) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        try {
            for (int i = 0; i < parametres.length; i++)
                ps.setObject(i + 1, parametres[i] instanceof Enum<?> e ? e.name() : parametres[i]);
            return ps;
        } catch (SQLException e) {
            ps.close();
            throw e;
        }
    }
}
