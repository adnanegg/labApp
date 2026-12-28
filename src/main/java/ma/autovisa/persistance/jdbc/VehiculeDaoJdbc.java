package ma.autovisa.persistance.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.categorie.CatalogueCategories;
import ma.autovisa.persistance.VehiculeDao;

public class VehiculeDaoJdbc extends DaoJdbc implements VehiculeDao {
    private static final String SELECTION =
            "SELECT immatriculation, categorie, marque, modele, couleur, proprietaire, date_validite FROM vehicule WHERE immatriculation = ?";

    public VehiculeDaoJdbc(SourceConnexions source) { super(source); }

    @Override public Optional<Vehicule> trouver(Immatriculation i) { return chercher(SELECTION, VehiculeDaoJdbc::lire, i.valeur()); }
    @Override public Optional<Vehicule> verrouiller(Immatriculation i) { return chercher(SELECTION + " FOR UPDATE", VehiculeDaoJdbc::lire, i.valeur()); }

    @Override public void inserer(Vehicule v) {
        inserer("Le véhicule " + v.immatriculation() + " vient d'être enregistré depuis un autre poste : relancez la recherche.",
                "INSERT INTO vehicule (immatriculation, categorie, marque, modele, couleur, proprietaire, date_validite) VALUES (?, ?, ?, ?, ?, ?, ?)",
                v.immatriculation().valeur(), v.categorie(), v.marque(), v.modele(), v.couleur(), v.proprietaire(), v.dateValidite());
    }

    @Override public void mettreAJour(Vehicule v) {
        modifier("UPDATE vehicule SET couleur = ?, proprietaire = ?, date_validite = ? WHERE immatriculation = ?",
                v.couleur(), v.proprietaire(), v.dateValidite(), v.immatriculation().valeur());
    }

    private static Vehicule lire(ResultSet rs) throws SQLException {
        return CatalogueCategories.creer(rs.getString("categorie"), new DonneesVehicule(
                new Immatriculation(rs.getString("immatriculation")), rs.getString("marque"), rs.getString("modele"),
                rs.getString("couleur"), rs.getString("proprietaire"), rs.getObject("date_validite", LocalDate.class)));
    }
}
