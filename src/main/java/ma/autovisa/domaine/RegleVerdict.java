package ma.autovisa.domaine;

import java.util.List;

/** Stratégie de verdict. Chaque catégorie de véhicule fournit la sienne ; l'écran de clôture n'en sait rien. */
@FunctionalInterface
public interface RegleVerdict {
    ResultatVerdict appliquer(List<LigneControle> lignes);
}
