package ma.autovisa.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.erreur.SaisieInvalideException;

/**
 * Véhicule présenté au centre. Le tronc commun est figé ici ; chaque catégorie n'apporte
 * que ses points propres, sa règle de verdict, son tarif et sa périodicité.
 */
public abstract class Vehicule {
    private static final List<PointControle> TRONC_COMMUN = List.of(
            PointControle.visuel("ECLAIRAGE", "Éclairage"),
            PointControle.visuel("PNEUMATIQUES", "Pneumatiques"),
            PointControle.visuel("CARROSSERIE", "Carrosserie"),
            PointControle.visuel("DIRECTION", "Direction"),
            new PointControle("OPACITE", "Opacité des fumées", false,
                    new SeuilMesure("OPACITE", "m⁻¹", false, 1.5, 2.0, 3.0)));

    private final Immatriculation immatriculation;
    private final String marque;
    private final String modele;
    private String couleur;
    private String proprietaire;
    private LocalDate dateValidite;

    protected Vehicule(DonneesVehicule d) {
        this.immatriculation = d.immatriculation();
        this.marque = exiger(d.marque(), "la marque");
        this.modele = exiger(d.modele(), "le modèle");
        this.dateValidite = d.dateValidite();
        actualiser(d.couleur(), d.proprietaire());
    }

    private static String exiger(String valeur, String nom) {
        if (valeur == null || valeur.isBlank()) throw new SaisieInvalideException("Renseignez " + nom + ".");
        return valeur.strip();
    }

    /** Liste complète des vérifications. Finale : aucune catégorie ne peut amputer le tronc commun. */
    public final List<PointControle> pointsAControler() {
        List<PointControle> points = new ArrayList<>(TRONC_COMMUN);
        points.addAll(pointsSpecifiques());
        return List.copyOf(points);
    }

    public abstract String categorie();
    public abstract RegleVerdict regleVerdict();
    public abstract BigDecimal tarifVisite();
    protected abstract int validiteEnMois();
    protected List<PointControle> pointsSpecifiques() { return List.of(); }

    /** Validité prolongée après un verdict favorable, éteinte le jour même sinon. */
    void majValidite(Verdict verdict, LocalDate jour) {
        dateValidite = verdict == Verdict.FAVORABLE ? jour.plusMonths(validiteEnMois()) : jour;
    }

    /** Seules la couleur et le propriétaire évoluent au cours de la vie du véhicule. */
    public void actualiser(String couleur, String proprietaire) {
        this.couleur = exiger(couleur, "la couleur");
        this.proprietaire = exiger(proprietaire, "le propriétaire");
    }

    public Immatriculation immatriculation() { return immatriculation; }
    public String marque() { return marque; }
    public String modele() { return modele; }
    public String couleur() { return couleur; }
    public String proprietaire() { return proprietaire; }
    public LocalDate dateValidite() { return dateValidite; }

    /** Même immatriculation, même véhicule : ni la couleur ni le propriétaire n'entrent en compte. */
    @Override public final boolean equals(Object o) {
        return o instanceof Vehicule v && immatriculation.equals(v.immatriculation);
    }
    @Override public final int hashCode() { return immatriculation.hashCode(); }
}
