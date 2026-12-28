package ma.autovisa.appareil;

import java.time.LocalDate;
import ma.autovisa.appareil.fournisseur.OpacimetreRegistres;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.erreur.PanneAppareilException;

/** Traduit les registres de l'opacimètre vers {@link AppareilMesure}. */
public class AdaptateurOpacimetre implements AppareilMesure {
    private final OpacimetreRegistres opacimetre;
    private final boolean etalonne;
    private double valeur = Double.NaN;

    public AdaptateurOpacimetre(OpacimetreRegistres opacimetre, boolean etalonne) {
        this.opacimetre = opacimetre;
        this.etalonne = etalonne;
    }

    @Override public void lancerMesure(SuiviMesure suivi) {
        opacimetre.ecrire(OpacimetreRegistres.COMMANDE, 1);
        try {
            int etat;
            do {
                Attente.pause(suivi);
                etat = opacimetre.lire(OpacimetreRegistres.ETAT);
                if (etat < 0) throw new PanneAppareilException("L'opacimètre s'est arrêté en cours de mesure.", null);
                suivi.progression(etat / 100.0);
            } while (etat < 100);
            valeur = opacimetre.lire(OpacimetreRegistres.VALEUR) / 100.0;
        } finally {
            opacimetre.ecrire(OpacimetreRegistres.COMMANDE, 0);
        }
    }

    @Override public double lireValeur() { return valeur; }
    @Override public boolean estEtalonne() { return etalonne; }

    public static class Fournisseur implements FournisseurPilote {
        @Override public String code() { return "OPACI_REG"; }
        @Override public String libelle() { return "Opacimètre (registres)"; }
        @Override public String typeMesure() { return "OPACITE"; }
        @Override public AppareilMesure brancher(Appareil fiche, LocalDate jour) {
            return new AdaptateurOpacimetre(new OpacimetreRegistres(), fiche.etalonnageValide(jour));
        }
    }
}
