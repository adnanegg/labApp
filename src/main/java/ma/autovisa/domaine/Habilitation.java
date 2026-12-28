package ma.autovisa.domaine;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import ma.autovisa.erreur.SaisieInvalideException;

/** Classe d'association entre un inspecteur et un appareil : elle seule porte les deux dates. */
public class Habilitation {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final Inspecteur inspecteur;
    private final Appareil appareil;
    private final LocalDate dateObtention;
    private final LocalDate dateExpiration;

    public Habilitation(Inspecteur inspecteur, Appareil appareil, LocalDate dateObtention, LocalDate dateExpiration) {
        if (dateObtention == null || dateExpiration == null || !dateExpiration.isAfter(dateObtention))
            throw new SaisieInvalideException("L'expiration doit être postérieure à l'obtention.");
        this.inspecteur = inspecteur;
        this.appareil = appareil;
        this.dateObtention = dateObtention;
        this.dateExpiration = dateExpiration;
        inspecteur.ajouterHabilitation(this);
    }

    /** Valide du jour d'obtention au jour d'expiration, tous deux inclus. */
    public boolean estValide(LocalDate jour) { return !jour.isBefore(dateObtention) && !jour.isAfter(dateExpiration); }

    String periode() { return "du " + FORMAT.format(dateObtention) + " au " + FORMAT.format(dateExpiration); }
    public Inspecteur inspecteur() { return inspecteur; }
    public Appareil appareil() { return appareil; }
    public LocalDate dateObtention() { return dateObtention; }
    public LocalDate dateExpiration() { return dateExpiration; }
}
