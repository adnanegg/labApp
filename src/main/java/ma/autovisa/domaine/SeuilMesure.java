package ma.autovisa.domaine;

/**
 * Traduit une valeur relevée en gravité. Selon la grandeur, le bon côté est le haut
 * (efficacité de freinage) ou le bas (opacité des fumées).
 */
public record SeuilMesure(String typeMesure, String unite, boolean hautFavorable,
                          double limiteConforme, double limiteMineur, double limiteMajeur) {

    public Gravite evaluer(double valeur) {
        if (respecte(valeur, limiteConforme)) return Gravite.AUCUN;
        if (respecte(valeur, limiteMineur)) return Gravite.MINEUR;
        if (respecte(valeur, limiteMajeur)) return Gravite.MAJEUR;
        return Gravite.CRITIQUE;
    }

    private boolean respecte(double valeur, double limite) {
        return hautFavorable ? valeur >= limite : valeur <= limite;
    }
}
