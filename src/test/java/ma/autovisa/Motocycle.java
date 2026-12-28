package ma.autovisa;

import java.math.BigDecimal;
import java.util.List;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.RegleVerdict;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.categorie.FournisseurCategorie;
import ma.autovisa.domaine.categorie.ReglesParSeuil;

/** L'agrément de l'an prochain, ajouté sans modifier une seule ligne de l'application : ce fichier et sa déclaration suffisent. */
public class Motocycle extends Vehicule {
    public Motocycle(DonneesVehicule d) { super(d); }
    @Override public String categorie() { return "MOTO"; }
    @Override public RegleVerdict regleVerdict() { return new ReglesParSeuil(1); }
    @Override public BigDecimal tarifVisite() { return new BigDecimal("150.00"); }
    @Override protected int validiteEnMois() { return 12; }
    @Override protected List<PointControle> pointsSpecifiques() { return List.of(PointControle.visuel("BEQUILLE", "Béquille")); }

    public static class Fournisseur implements FournisseurCategorie {
        @Override public String code() { return "MOTO"; }
        @Override public String libelle() { return "Motocycle"; }
        @Override public Vehicule creer(DonneesVehicule d) { return new Motocycle(d); }
    }
}
