package ma.autovisa.service;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import ma.autovisa.domaine.DocumentImprimable;
import ma.autovisa.domaine.DocumentImprimable.Champ;
import ma.autovisa.domaine.Imprimable;
import ma.autovisa.persistance.StatistiqueDao.Ligne;

/** Relevé statistique d'un mois. Il s'imprime par le même bouton que les autres documents. */
public record ReleveMensuel(YearMonth mois, List<Ligne> lignes) implements Imprimable {

    public int totalVisites() { return lignes.stream().mapToInt(Ligne::visites).sum(); }

    /** Part des visites closes par une prescription de contre-visite, entre 0 et 1. */
    public double tauxContreVisite() {
        int total = totalVisites();
        return total == 0 ? 0 : lignes.stream().mapToInt(Ligne::contreVisitesPrescrites).sum() / (double) total;
    }

    public static String pourcentage(double taux) { return String.format(Locale.FRANCE, "%.1f %%", taux * 100); }

    @Override public String nomFichier() { return "Releve-" + mois; }

    @Override public DocumentImprimable versDocument() {
        List<List<String>> tableau = new ArrayList<>();
        for (Ligne l : lignes)
            tableau.add(List.of(l.categorie(), l.inspecteur(), String.valueOf(l.visites()), String.valueOf(l.contreVisitesPrescrites()),
                    pourcentage(l.contreVisitesPrescrites() / (double) l.visites())));
        String libelle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE).format(mois);
        return new DocumentImprimable("Relevé statistique mensuel", libelle, List.of(new Champ("Période", libelle)),
                List.of("Catégorie", "Inspecteur", "Visites", "Contre-visites", "Taux"), tableau,
                List.of(new Champ("Total des visites", String.valueOf(totalVisites())), new Champ("Taux de contre-visite", pourcentage(tauxContreVisite()))));
    }
}
