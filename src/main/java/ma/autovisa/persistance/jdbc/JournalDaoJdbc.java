package ma.autovisa.persistance.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import ma.autovisa.persistance.JournalDao;

public class JournalDaoJdbc extends DaoJdbc implements JournalDao {
    private static final String SELECTION = "SELECT horodatage, nature, utilisateur, operation, detail FROM journal ";
    private static final String FIN = "ORDER BY id DESC LIMIT ?";

    public JournalDaoJdbc(SourceConnexions source) { super(source); }

    @Override public void inserer(Entree e) {
        modifier("INSERT INTO journal (horodatage, nature, utilisateur, operation, detail) VALUES (?, ?, ?, ?, ?)",
                e.horodatage(), e.nature(), couper(e.utilisateur(), 100), couper(e.operation(), 150), couper(e.detail(), 500));
    }

    @Override public List<Entree> dernieres(Nature nature, int maximum) {
        return nature == null ? lister(SELECTION + FIN, JournalDaoJdbc::lire, maximum)
                : lister(SELECTION + "WHERE nature = ? " + FIN, JournalDaoJdbc::lire, nature, maximum);
    }

    private static Entree lire(ResultSet rs) throws SQLException {
        return new Entree(rs.getObject("horodatage", LocalDateTime.class), Nature.valueOf(rs.getString("nature")),
                rs.getString("utilisateur"), rs.getString("operation"), rs.getString("detail"));
    }

    private static String couper(String s, int longueur) { return s.length() <= longueur ? s : s.substring(0, longueur - 1) + "…"; }
}
