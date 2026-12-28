package ma.autovisa.appareil.fournisseur;

import java.util.Random;

/**
 * Simulation de l'opacimètre d'un autre constructeur : pas de trames, mais des registres numériques.
 * Écrire 1 dans COMMANDE démarre, 0 arrête ; ETAT vaut 0 à 100 ; VALEUR est en centièmes de m⁻¹.
 */
public class OpacimetreRegistres {
    public static final int COMMANDE = 0x10, ETAT = 0x20, VALEUR = 0x21;
    private final Random hasard = new Random();
    private long debut;
    private boolean actif;
    private int centiemes;

    public synchronized void ecrire(int registre, int valeur) {
        if (registre != COMMANDE) throw new IllegalArgumentException("Registre en lecture seule");
        actif = valeur == 1;
        if (actif) {
            debut = System.nanoTime();
            centiemes = (int) Math.max(20, 110 + hasard.nextGaussian() * 45);
        }
    }

    public synchronized int lire(int registre) {
        return switch (registre) {
            case ETAT -> actif ? (int) Math.min(100, (System.nanoTime() - debut) / 40_000_000L) : -1; // 4 secondes
            case VALEUR -> centiemes;
            default -> throw new IllegalArgumentException("Registre inconnu");
        };
    }
}
