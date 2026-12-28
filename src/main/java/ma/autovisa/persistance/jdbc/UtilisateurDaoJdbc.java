package ma.autovisa.persistance.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import ma.autovisa.domaine.AgentAccueil;
import ma.autovisa.domaine.ChefCentre;
import ma.autovisa.domaine.Habilitation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Role;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.persistance.UtilisateurDao;

public class UtilisateurDaoJdbc extends DaoJdbc implements UtilisateurDao {
    private static final String COLONNES = "SELECT id, identifiant, empreinte, nom, prenom, role, compteur_visites FROM utilisateur ";
    private static final String HABILITATIONS =
            "SELECT h.inspecteur_id, h.date_obtention, h.date_expiration, a.id, a.numero_serie, a.designation, a.code_pilote, a.fin_etalonnage "
            + "FROM habilitation h JOIN appareil a ON a.id = h.appareil_id WHERE a.actif = TRUE ";

    public UtilisateurDaoJdbc(SourceConnexions source) { super(source); }

    @Override public Optional<Compte> trouverCompte(String identifiant) {
        return chercher(COLONNES + "WHERE identifiant = ? AND actif = TRUE",
                rs -> new Compte(lire(rs), rs.getString("empreinte")), identifiant);
    }

    @Override public List<Inspecteur> inspecteurs() {
        List<Inspecteur> liste = lister(COLONNES + "WHERE role = 'INSPECTEUR' AND actif = TRUE ORDER BY nom, prenom", rs -> (Inspecteur) lire(rs));
        Map<Integer, Inspecteur> parId = liste.stream().collect(Collectors.toMap(Inspecteur::id, Function.identity()));
        lister(HABILITATIONS + "ORDER BY a.designation", rs -> rattacher(parId.get(rs.getInt("inspecteur_id")), rs));
        return liste;
    }

    @Override public Optional<Inspecteur> inspecteur(int id) {
        Optional<Inspecteur> trouve = chercher(COLONNES + "WHERE id = ? AND role = 'INSPECTEUR' AND actif = TRUE", rs -> (Inspecteur) lire(rs), id);
        trouve.ifPresent(i -> lister(HABILITATIONS + "AND h.inspecteur_id = ?", rs -> rattacher(i, rs), id));
        return trouve;
    }

    @Override public void insererInspecteur(String identifiant, String empreinte, String nom, String prenom) {
        inserer("L'identifiant « " + identifiant + " » est déjà pris.",
                "INSERT INTO utilisateur (identifiant, empreinte, nom, prenom, role) VALUES (?, ?, ?, ?, 'INSPECTEUR')",
                identifiant, empreinte, nom, prenom);
    }

    @Override public void desactiver(int id) { modifier("UPDATE utilisateur SET actif = FALSE WHERE id = ?", id); }

    /** Incrément fait par la base : deux clôtures simultanées comptent bien pour deux. */
    @Override public void incrementerCompteur(Inspecteur i) {
        modifier("UPDATE utilisateur SET compteur_visites = compteur_visites + 1 WHERE id = ?", i.id());
    }

    /** Un renouvellement remplace les dates de l'habilitation existante. */
    @Override public void enregistrerHabilitation(Habilitation h) {
        source.executer(() -> {
            retirerHabilitation(h);
            return modifier("INSERT INTO habilitation (inspecteur_id, appareil_id, date_obtention, date_expiration) VALUES (?, ?, ?, ?)",
                    h.inspecteur().id(), h.appareil().id(), h.dateObtention(), h.dateExpiration());
        });
    }

    @Override public void retirerHabilitation(Habilitation h) {
        modifier("DELETE FROM habilitation WHERE inspecteur_id = ? AND appareil_id = ?", h.inspecteur().id(), h.appareil().id());
    }

    private static Habilitation rattacher(Inspecteur i, ResultSet rs) throws SQLException {
        return i == null ? null : new Habilitation(i, AppareilDaoJdbc.lire(rs),
                rs.getObject("date_obtention", LocalDate.class), rs.getObject("date_expiration", LocalDate.class));
    }

    private static Utilisateur lire(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String identifiant = rs.getString("identifiant"), nom = rs.getString("nom"), prenom = rs.getString("prenom");
        return switch (Role.valueOf(rs.getString("role"))) {
            case ACCUEIL -> new AgentAccueil(id, identifiant, nom, prenom);
            case INSPECTEUR -> new Inspecteur(id, identifiant, nom, prenom, rs.getInt("compteur_visites"));
            case CHEF -> new ChefCentre(id, identifiant, nom, prenom);
        };
    }
}
