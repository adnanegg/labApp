package ma.autovisa.appareil;

import ma.autovisa.erreur.MesureInterrompueException;

/** Pause courte entre deux interrogations d'un appareil, attentive à une demande d'interruption. */
final class Attente {
    private Attente() { }

    static void pause(SuiviMesure suivi) {
        try {
            if (suivi.interruptionDemandee()) throw new InterruptedException();
            Thread.sleep(100);
        } catch (InterruptedException e) {
            throw new MesureInterrompueException("Relevé interrompu : aucune valeur n'a été enregistrée.");
        }
    }
}
