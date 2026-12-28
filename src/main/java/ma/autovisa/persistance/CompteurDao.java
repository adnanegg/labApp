package ma.autovisa.persistance;

/** Numérotation continue : le numéro est rendu si la transaction échoue, ce qu'une séquence ne garantit pas. */
public interface CompteurDao {
    String DOSSIER = "DOSSIER", FACTURE = "FACTURE";
    long suivant(String nom);
}
