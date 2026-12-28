package ma.autovisa.appareil;

/** Lien entre un relevé en cours et celui qui l'observe : progression dans un sens, interruption dans l'autre. */
public interface SuiviMesure {
    void progression(double fraction);
    boolean interruptionDemandee();
}
