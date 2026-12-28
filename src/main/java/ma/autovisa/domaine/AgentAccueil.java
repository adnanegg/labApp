package ma.autovisa.domaine;

/** Agent d'accueil : véhicules, ouverture et impression des dossiers. */
public class AgentAccueil extends Utilisateur {
    public AgentAccueil(int id, String identifiant, String nom, String prenom) { super(id, identifiant, nom, prenom); }
    @Override public Role role() { return Role.ACCUEIL; }
}
