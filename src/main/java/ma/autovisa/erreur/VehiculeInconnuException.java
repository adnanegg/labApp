package ma.autovisa.erreur;

/** Aucun véhicule enregistré sous cette immatriculation. */
public class VehiculeInconnuException extends RegleMetierException {
    public VehiculeInconnuException(String message) { super(message); }
}
