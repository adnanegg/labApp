package ma.autovisa.appareil;

/** Les trois seules choses que les appareils du centre ont en commun. */
public interface AppareilMesure {
    /** Lance la mesure et attend sa fin. Bloquant : à appeler hors du fil de l'interface. */
    void lancerMesure(SuiviMesure suivi);
    /** Valeur de la dernière mesure menée à son terme. */
    double lireValeur();
    boolean estEtalonne();
}
