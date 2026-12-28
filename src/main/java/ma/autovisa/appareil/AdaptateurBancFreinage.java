package ma.autovisa.appareil;

import java.time.LocalDate;
import ma.autovisa.appareil.fournisseur.BancFreinageSerie;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.erreur.PanneAppareilException;

/** Traduit le dialogue par trames du banc de freinage vers {@link AppareilMesure}. */
public class AdaptateurBancFreinage implements AppareilMesure {
    private final BancFreinageSerie banc;
    private final boolean etalonne;
    private double valeur = Double.NaN;

    public AdaptateurBancFreinage(BancFreinageSerie banc, boolean etalonne) {
        this.banc = banc;
        this.etalonne = etalonne;
    }

    @Override public void lancerMesure(SuiviMesure suivi) {
        if (!"ACK".equals(banc.envoyer("START"))) throw new PanneAppareilException("Le banc de freinage refuse de démarrer.", null);
        try {
            while (true) {
                Attente.pause(suivi);
                String[] reponse = banc.envoyer("STAT").split(";");
                switch (reponse[0]) {
                    case "RUN" -> suivi.progression(Double.parseDouble(reponse[1]));
                    case "END" -> { valeur = Double.parseDouble(reponse[1]); suivi.progression(1); return; }
                    default -> throw new PanneAppareilException("Réponse inattendue du banc de freinage.", null);
                }
            }
        } finally {
            banc.envoyer("STOP"); // jamais de rouleaux laissés en marche, même après interruption
        }
    }

    @Override public double lireValeur() { return valeur; }
    @Override public boolean estEtalonne() { return etalonne; }

    public static class Fournisseur implements FournisseurPilote {
        @Override public String code() { return "BANC_SERIE"; }
        @Override public String libelle() { return "Banc de freinage (liaison série)"; }
        @Override public String typeMesure() { return "FREINAGE"; }
        @Override public AppareilMesure brancher(Appareil fiche, LocalDate jour) {
            return new AdaptateurBancFreinage(new BancFreinageSerie(), fiche.etalonnageValide(jour));
        }
    }
}
