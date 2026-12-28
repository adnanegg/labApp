package ma.autovisa.domaine;

import java.time.LocalDateTime;

/**
 * Ligne d'un procès-verbal. Aucun mutateur : une valeur enregistrée ne change plus.
 * Le constructeur n'est visible que du paquet, seul {@link ProcesVerbal} crée des lignes.
 */
public final class LigneControle {
    private final PointControle point;
    private final Constat constat;
    private final Inspecteur inspecteur;
    private final Appareil appareil;
    private final LocalDateTime horodatage;

    LigneControle(PointControle point, Constat constat, Inspecteur inspecteur, Appareil appareil, LocalDateTime horodatage) {
        this.point = point;
        this.constat = constat;
        this.inspecteur = inspecteur;
        this.appareil = appareil;
        this.horodatage = horodatage;
    }

    public PointControle point() { return point; }
    public Constat constat() { return constat; }
    public Inspecteur inspecteur() { return inspecteur; }
    /** Appareil utilisé, ou {@code null} si le résultat a été saisi à la main. */
    public Appareil appareil() { return appareil; }
    public LocalDateTime horodatage() { return horodatage; }

    public String valeurAffichee() {
        if (constat.valeur() == null) return "—";
        String unite = point.estMesurable() ? " " + point.seuil().unite() : "";
        return String.format(java.util.Locale.FRANCE, "%.2f%s", constat.valeur(), unite);
    }
}
