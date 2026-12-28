package ma.autovisa.appareil.fournisseur;

import java.util.Locale;
import java.util.Random;

/**
 * Simulation du banc de freinage tel que son constructeur le livre : un dialogue par trames de texte.
 * « START » lance un cycle, « STAT » rend « RUN;avancement » ou « END;efficacité », « STOP » l'arrête.
 */
public class BancFreinageSerie {
    private final Random hasard = new Random();
    private long debut;
    private long duree;
    private double efficacite;
    private boolean enMarche;

    public synchronized String envoyer(String trame) {
        switch (trame) {
            case "START" -> {
                debut = System.nanoTime();
                duree = (8_000L + hasard.nextInt(12_001)) * 1_000_000L; // de 8 à 20 secondes
                efficacite = Math.max(20, Math.min(80, 60 + hasard.nextGaussian() * 9));
                enMarche = true;
                return "ACK";
            }
            case "STAT" -> {
                if (!enMarche) return "ERR;IDLE";
                double part = (System.nanoTime() - debut) / (double) duree;
                return part < 1 ? String.format(Locale.ROOT, "RUN;%.3f", part) : String.format(Locale.ROOT, "END;%.2f", efficacite);
            }
            case "STOP" -> { enMarche = false; return "ACK"; }
            default -> { return "ERR;UNKNOWN"; }
        }
    }
}
