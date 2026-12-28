package ma.autovisa.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.erreur.AccesRefuseException;
import ma.autovisa.erreur.AutoVisaException;
import ma.autovisa.erreur.PanneTechniqueException;

/**
 * Base des services. Toute opération y passe par {@link #proteger} : le droit d'accès est vérifié,
 * l'échec consigné, et rien d'autre qu'une AutoVisaException ne remonte vers l'interface.
 */
abstract class ServiceProtege {
    protected final Utilisateur utilisateur;
    protected final Journal journal;
    protected final Clock horloge;

    ServiceProtege(Utilisateur utilisateur, Journal journal, Clock horloge) {
        this.utilisateur = utilisateur;
        this.journal = journal;
        this.horloge = horloge;
    }

    protected <T> T proteger(String operation, List<Role> roles, Supplier<T> travail) {
        try {
            if (!roles.contains(utilisateur.role()))
                throw new AccesRefuseException("Cette opération n'est pas ouverte au rôle « " + utilisateur.role() + " ».");
            return travail.get();
        } catch (AutoVisaException e) {
            journal.echec(utilisateur.nomComplet(), operation, e);
            throw e;
        } catch (RuntimeException e) {
            journal.echec(utilisateur.nomComplet(), operation, e);
            throw new PanneTechniqueException("Une erreur inattendue est survenue. Elle est consignée au journal ; l'application reste utilisable.", e);
        }
    }

    protected void tracer(String operation, String detail) { journal.action(utilisateur.nomComplet(), operation, detail); }

    /** À la seconde : c'est la précision que conservent toutes les bases visées. */
    protected LocalDateTime maintenant() { return LocalDateTime.now(horloge).truncatedTo(ChronoUnit.SECONDS); }
    protected LocalDate aujourdhui() { return LocalDate.now(horloge); }
}
