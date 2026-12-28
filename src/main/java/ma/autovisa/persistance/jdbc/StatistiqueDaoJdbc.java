package ma.autovisa.persistance.jdbc;

import java.time.YearMonth;
import java.util.List;
import ma.autovisa.persistance.StatistiqueDao;

public class StatistiqueDaoJdbc extends DaoJdbc implements StatistiqueDao {
    public StatistiqueDaoJdbc(SourceConnexions source) { super(source); }

    @Override public List<Ligne> duMois(YearMonth mois) {
        return lister("SELECT v.categorie, u.prenom, u.nom, COUNT(*) AS visites, "
                + "SUM(CASE WHEN pv.verdict = 'CONTRE_VISITE' THEN 1 ELSE 0 END) AS prescrites "
                + "FROM proces_verbal pv JOIN dossier d ON d.numero = pv.numero_dossier "
                + "JOIN vehicule v ON v.immatriculation = d.immatriculation JOIN utilisateur u ON u.id = d.inspecteur_id "
                + "WHERE pv.rang = 1 AND pv.date_cloture >= ? AND pv.date_cloture < ? "
                + "GROUP BY v.categorie, u.id, u.prenom, u.nom ORDER BY v.categorie, u.nom",
                rs -> new Ligne(rs.getString("categorie"), rs.getString("prenom") + " " + rs.getString("nom"), rs.getInt("visites"), rs.getInt("prescrites")),
                mois.atDay(1).atStartOfDay(), mois.plusMonths(1).atDay(1).atStartOfDay());
    }
}
