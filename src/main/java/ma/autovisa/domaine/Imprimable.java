package ma.autovisa.domaine;

/** Tout ce qu'un même bouton « Imprimer » sait produire, quelle que soit son origine. */
public interface Imprimable {
    String nomFichier();
    DocumentImprimable versDocument();
}
