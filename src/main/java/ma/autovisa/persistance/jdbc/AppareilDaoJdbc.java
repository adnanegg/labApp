package ma.autovisa.persistance.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Piste;
import ma.autovisa.persistance.AppareilDao;

public class AppareilDaoJdbc extends DaoJdbc implements AppareilDao {
    private static final String SELECTION =
            "SELECT id, numero_serie, designation, code_pilote, fin_etalonnage FROM appareil WHERE actif = TRUE ";

    public AppareilDaoJdbc(SourceConnexions source) { super(source); }

    @Override public List<Appareil> inventaire() { return lister(SELECTION + "ORDER BY designation", AppareilDaoJdbc::lire); }
    @Override public Optional<Appareil> trouver(int id) { return chercher(SELECTION + "AND id = ?", AppareilDaoJdbc::lire, id); }

    @Override public void inserer(String numeroSerie, String designation, String codePilote, LocalDate finEtalonnage) {
        inserer("Un appareil porte déjà le numéro de série « " + numeroSerie + " ».",
                "INSERT INTO appareil (numero_serie, designation, code_pilote, fin_etalonnage) VALUES (?, ?, ?, ?)",
                numeroSerie, designation, codePilote, finEtalonnage);
    }

    @Override public void majEtalonnage(int id, LocalDate fin) { modifier("UPDATE appareil SET fin_etalonnage = ? WHERE id = ?", fin, id); }
    /** Retrait logique : les procès-verbaux passés citent encore l'appareil. */
    @Override public void retirer(int id) { modifier("UPDATE appareil SET actif = FALSE WHERE id = ?", id); }

    @Override public List<Piste> pistes() {
        return lister("SELECT numero, libelle FROM piste ORDER BY numero", rs -> new Piste(rs.getInt(1), rs.getString(2)));
    }

    static Appareil lire(ResultSet rs) throws SQLException {
        return new Appareil(rs.getInt("id"), rs.getString("numero_serie"), rs.getString("designation"),
                rs.getString("code_pilote"), rs.getObject("fin_etalonnage", LocalDate.class));
    }
}
