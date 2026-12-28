package ma.autovisa.erreur;

/** Inspecteur non habilité, ou habilitation périmée, sur l'appareil demandé. */
public class HabilitationInvalideException extends RegleMetierException {
    public HabilitationInvalideException(String message) { super(message); }
}
