package ma.autovisa.persistance;

import java.time.YearMonth;
import java.util.List;

public interface StatistiqueDao {
    /** Visites et contre-visites prescrites sur le mois, pour un couple catégorie / inspecteur. */
    record Ligne(String categorie, String inspecteur, int visites, int contreVisitesPrescrites) { }

    List<Ligne> duMois(YearMonth mois);
}
