package ma.autovisa.persistance;

import java.util.List;
import java.util.Optional;
import ma.autovisa.domaine.Habilitation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Utilisateur;

public interface UtilisateurDao {
    Optional<Compte> trouverCompte(String identifiant);
    List<Inspecteur> inspecteurs();
    /** Inspecteur en activité, avec ses habilitations. */
    Optional<Inspecteur> inspecteur(int id);
    void insererInspecteur(String identifiant, String empreinte, String nom, String prenom);
    void desactiver(int id);
    void incrementerCompteur(Inspecteur inspecteur);
    void enregistrerHabilitation(Habilitation habilitation);
    void retirerHabilitation(Habilitation habilitation);

    /** L'empreinte du mot de passe reste hors du domaine : elle ne sert qu'à la connexion. */
    record Compte(Utilisateur utilisateur, String empreinte) { }
}
