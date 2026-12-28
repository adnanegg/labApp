package ma.autovisa.domaine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import ma.autovisa.domaine.DocumentImprimable.Champ;

/** Facture émise à la clôture. Elle recopie le client : une vente ultérieure du véhicule ne doit pas la réécrire. */
public record Facture(long numero, long numeroDossier, int rang, LocalDateTime date, String client,
                      String immatriculation, String designation, BigDecimal montantHt) implements Imprimable {

    public static final BigDecimal TAUX_TVA = new BigDecimal("0.20");

    public BigDecimal montantTva() { return montantHt.multiply(TAUX_TVA).setScale(2, RoundingMode.HALF_UP); }
    public BigDecimal montantTtc() { return montantHt.add(montantTva()).setScale(2, RoundingMode.HALF_UP); }

    @Override public String nomFichier() { return "Facture-" + numero; }

    @Override public DocumentImprimable versDocument() {
        return new DocumentImprimable("Facture", "Facture n° " + numero,
                List.of(new Champ("Client", client),
                        new Champ("Immatriculation", immatriculation),
                        new Champ("Dossier", "n° " + numeroDossier),
                        new Champ("Date", DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").format(date))),
                List.of("Désignation", "Quantité", "Montant HT"),
                List.of(List.of(designation, "1", montantHt.setScale(2, RoundingMode.HALF_UP) + " DH")),
                List.of(new Champ("TVA (20 %)", montantTva() + " DH"), new Champ("Total TTC", montantTtc() + " DH")));
    }
}
