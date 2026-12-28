package ma.autovisa.domaine;

/** Chef de centre : inventaire, habilitations, contre-visites, journal et statistiques. */
public class ChefCentre extends Utilisateur {
    public ChefCentre(int id, String identifiant, String nom, String prenom) { super(id, identifiant, nom, prenom); }
    @Override public Role role() { return Role.CHEF; }
}
