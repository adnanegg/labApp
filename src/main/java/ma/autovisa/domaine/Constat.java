package ma.autovisa.domaine;

/** Résultat d'une vérification, avant qu'il ne devienne une ligne du procès-verbal. */
public record Constat(Gravite gravite, Double valeur, String observation) { }
