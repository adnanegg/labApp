package ma.autovisa.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import ma.autovisa.domaine.ReglesCentre;

/** Traduction du délai légal en borne pour la base. */
final class Echeances {
    private Echeances() { }

    /** Une visite clôturée avant cet instant ne peut plus donner lieu à contre-visite. */
    static LocalDateTime clotureLaPlusAncienne(LocalDate jour) {
        return jour.minusDays(ReglesCentre.DELAI_CONTRE_VISITE_JOURS).atStartOfDay();
    }
}
