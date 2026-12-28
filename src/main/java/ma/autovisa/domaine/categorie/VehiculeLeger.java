package ma.autovisa.domaine.categorie;

import java.math.BigDecimal;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.RegleVerdict;
import ma.autovisa.domaine.Vehicule;

/** Véhicule léger : tronc commun seul, trois défauts mineurs tolérés. */
public class VehiculeLeger extends Vehicule {
    public static final String CODE = "VL";
    private static final RegleVerdict REGLE = new ReglesParSeuil(3);

    public VehiculeLeger(DonneesVehicule d) { super(d); }

    @Override public String categorie() { return CODE; }
    @Override public RegleVerdict regleVerdict() { return REGLE; }
    @Override public BigDecimal tarifVisite() { return new BigDecimal("300.00"); }
    @Override protected int validiteEnMois() { return 12; }

    public static class Fournisseur implements FournisseurCategorie {
        @Override public String code() { return CODE; }
        @Override public String libelle() { return "Véhicule léger"; }
        @Override public Vehicule creer(DonneesVehicule d) { return new VehiculeLeger(d); }
    }
}
