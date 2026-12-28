package ma.autovisa.domaine.categorie;

import java.math.BigDecimal;
import java.util.List;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.RegleVerdict;
import ma.autovisa.domaine.SeuilMesure;
import ma.autovisa.domaine.Vehicule;

/** Poids lourd : freinage pneumatique et suspension s'ajoutent au tronc commun. */
public class PoidsLourd extends Vehicule {
    public static final String CODE = "PL";
    private static final RegleVerdict REGLE = new ReglePoidsLourd();
    private static final List<PointControle> POINTS = List.of(
            new PointControle("FREINAGE_PNEU", "Freinage pneumatique", true,
                    new SeuilMesure("FREINAGE", "%", true, 50, 45, 35)),
            PointControle.visuel("SUSPENSION", "Suspension"));

    public PoidsLourd(DonneesVehicule d) { super(d); }

    @Override public String categorie() { return CODE; }
    @Override public RegleVerdict regleVerdict() { return REGLE; }
    @Override public BigDecimal tarifVisite() { return new BigDecimal("500.00"); }
    @Override protected int validiteEnMois() { return 6; }
    @Override protected List<PointControle> pointsSpecifiques() { return POINTS; }

    public static class Fournisseur implements FournisseurCategorie {
        @Override public String code() { return CODE; }
        @Override public String libelle() { return "Poids lourd"; }
        @Override public Vehicule creer(DonneesVehicule d) { return new PoidsLourd(d); }
    }
}
