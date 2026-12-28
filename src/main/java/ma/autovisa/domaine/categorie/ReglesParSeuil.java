package ma.autovisa.domaine.categorie;

import java.util.List;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.RegleVerdict;
import ma.autovisa.domaine.ResultatVerdict;
import ma.autovisa.domaine.Verdict;

/** Règle générale : on compte les défauts par gravité et on tolère un nombre donné de défauts mineurs. */
public class ReglesParSeuil implements RegleVerdict {
    private final int mineursToleres;

    public ReglesParSeuil(int mineursToleres) { this.mineursToleres = mineursToleres; }

    @Override public ResultatVerdict appliquer(List<LigneControle> lignes) {
        long critiques = compter(lignes, Gravite.CRITIQUE);
        long majeurs = compter(lignes, Gravite.MAJEUR);
        long mineurs = compter(lignes, Gravite.MINEUR);
        if (critiques > 0) return new ResultatVerdict(Verdict.DEFAVORABLE, false, defauts(critiques, "critique"));
        if (majeurs > 0) return new ResultatVerdict(Verdict.CONTRE_VISITE, false, defauts(majeurs, "majeur") + " à corriger");
        if (mineurs > mineursToleres)
            return new ResultatVerdict(Verdict.CONTRE_VISITE, false, defauts(mineurs, "mineur") + " pour " + mineursToleres + " admis");
        return new ResultatVerdict(Verdict.FAVORABLE, false, mineurs == 0 ? "Aucun défaut" : defauts(mineurs, "mineur") + ", dans la limite admise");
    }

    private static String defauts(long nombre, String gravite) {
        String s = nombre > 1 ? "s" : "";
        return nombre + " défaut" + s + " " + gravite + s;
    }

    private static long compter(List<LigneControle> lignes, Gravite gravite) {
        return lignes.stream().filter(l -> l.constat().gravite() == gravite).count();
    }
}
