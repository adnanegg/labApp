package ma.autovisa.domaine;

import java.util.Locale;
import ma.autovisa.erreur.SaisieInvalideException;

/**
 * Immatriculation sous forme canonique : « 12345 a 6 » et « 12345-A-6 » désignent la même plaque.
 * La valeur est normalisée à la construction, l'égalité du record suffit donc à reconnaître un véhicule.
 */
public record Immatriculation(String valeur) {
    public Immatriculation {
        if (valeur == null || valeur.isBlank())
            throw new SaisieInvalideException("Saisissez une immatriculation.");
        valeur = valeur.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-|/]+", "-");
        if (valeur.length() > 20)
            throw new SaisieInvalideException("Une immatriculation ne dépasse pas 20 caractères.");
    }

    /** Contrôle exigé à l'enregistrement seulement : une recherche, elle, accepte toute saisie. */
    public void exigerFormatValide() {
        if (!valeur.matches("[\\p{L}\\p{N}]+(-[\\p{L}\\p{N}]+)*"))
            throw new SaisieInvalideException("« " + valeur + " » n'est pas une immatriculation : lettres, chiffres et tirets seulement.");
    }

    @Override public String toString() { return valeur; }
}
