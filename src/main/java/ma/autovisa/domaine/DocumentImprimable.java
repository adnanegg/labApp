package ma.autovisa.domaine;

import java.util.List;

/** Contenu neutre d'un document : ce qu'il dit, sans décider de sa mise en page. */
public record DocumentImprimable(String titre, String reference, List<Champ> entete,
                                 List<String> colonnes, List<List<String>> lignes, List<Champ> pied) {
    public record Champ(String libelle, String valeur) { }
}
