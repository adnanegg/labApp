package ma.autovisa.domaine.categorie;

import java.util.List;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.RegleVerdict;
import ma.autovisa.domaine.ResultatVerdict;
import ma.autovisa.domaine.Verdict;

/** Un seul défaut de freinage, même mineur, immobilise ; pour le reste, la règle générale s'applique. */
public class ReglePoidsLourd implements RegleVerdict {
    private final RegleVerdict regleGenerale = new ReglesParSeuil(2);

    @Override public ResultatVerdict appliquer(List<LigneControle> lignes) {
        boolean freinageDefaillant = lignes.stream()
                .anyMatch(l -> l.point().freinage() && l.constat().gravite().estDefaut());
        if (freinageDefaillant)
            return new ResultatVerdict(Verdict.DEFAVORABLE, true, "Défaut de freinage sur un poids lourd");
        return regleGenerale.appliquer(lignes);
    }
}
