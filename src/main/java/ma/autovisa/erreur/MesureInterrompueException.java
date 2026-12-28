package ma.autovisa.erreur;

/** Relevé arrêté à la demande de l'inspecteur : rien n'est enregistré. */
public class MesureInterrompueException extends RegleMetierException {
    public MesureInterrompueException(String message) { super(message); }
}
