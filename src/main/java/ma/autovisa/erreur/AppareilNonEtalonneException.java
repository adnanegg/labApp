package ma.autovisa.erreur;

/** L'étalonnage de l'appareil est échu : aucune mesure n'est recevable. */
public class AppareilNonEtalonneException extends RegleMetierException {
    public AppareilNonEtalonneException(String message) { super(message); }
}
