package ma.autovisa;

import java.time.LocalDate;
import ma.autovisa.appareil.AppareilMesure;
import ma.autovisa.appareil.FournisseurPilote;
import ma.autovisa.appareil.SuiviMesure;
import ma.autovisa.domaine.Appareil;

/** Troisième constructeur : répond aussitôt, avec une valeur choisie par le test. */
class AppareilDeTest implements AppareilMesure {
    static double valeur = 1.0;
    private final boolean etalonne;

    AppareilDeTest(boolean etalonne) { this.etalonne = etalonne; }

    @Override public void lancerMesure(SuiviMesure suivi) { suivi.progression(1); }
    @Override public double lireValeur() { return valeur; }
    @Override public boolean estEtalonne() { return etalonne; }

    record Fournisseur(String code, String typeMesure) implements FournisseurPilote {
        @Override public String libelle() { return "Appareil de test"; }
        @Override public AppareilMesure brancher(Appareil fiche, LocalDate jour) { return new AppareilDeTest(fiche.etalonnageValide(jour)); }
    }
}
