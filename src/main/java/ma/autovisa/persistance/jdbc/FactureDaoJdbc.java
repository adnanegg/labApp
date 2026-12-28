package ma.autovisa.persistance.jdbc;

import java.time.LocalDateTime;
import java.util.List;
import ma.autovisa.domaine.Facture;
import ma.autovisa.persistance.FactureDao;

public class FactureDaoJdbc extends DaoJdbc implements FactureDao {
    public FactureDaoJdbc(SourceConnexions source) { super(source); }

    @Override public void inserer(Facture f) {
        modifier("INSERT INTO facture (numero, numero_dossier, rang, date_emission, client, immatriculation, designation, montant_ht) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                f.numero(), f.numeroDossier(), f.rang(), f.date(), f.client(), f.immatriculation(), f.designation(), f.montantHt());
    }

    @Override public List<Facture> duDossier(long numeroDossier) {
        return lister("SELECT * FROM facture WHERE numero_dossier = ? ORDER BY rang",
                rs -> new Facture(rs.getLong("numero"), rs.getLong("numero_dossier"), rs.getInt("rang"), rs.getObject("date_emission", LocalDateTime.class),
                        rs.getString("client"), rs.getString("immatriculation"), rs.getString("designation"), rs.getBigDecimal("montant_ht")), numeroDossier);
    }
}
