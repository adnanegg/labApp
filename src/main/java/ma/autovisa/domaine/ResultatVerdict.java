package ma.autovisa.domaine;

/** Ce que produit une règle : le verdict, l'immobilisation éventuelle et la raison à imprimer. */
public record ResultatVerdict(Verdict verdict, boolean immobilisation, String motif) { }
