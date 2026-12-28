package ma.autovisa.domaine;

/** Point réglementaire à vérifier. Le seuil est nul lorsque le point s'apprécie à l'œil. */
public record PointControle(String code, String libelle, boolean freinage, SeuilMesure seuil) {

    public static PointControle visuel(String code, String libelle) {
        return new PointControle(code, libelle, false, null);
    }

    public boolean estMesurable() { return seuil != null; }
}
