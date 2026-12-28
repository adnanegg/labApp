package ma.autovisa.domaine.categorie;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.erreur.SaisieInvalideException;

/** Catégories pour lesquelles le centre est agréé, découvertes au démarrage. */
public final class CatalogueCategories {
    private static final Map<String, FournisseurCategorie> PAR_CODE = charger();

    private CatalogueCategories() { }

    private static Map<String, FournisseurCategorie> charger() {
        Map<String, FournisseurCategorie> trouvees = new TreeMap<>(Collections.reverseOrder());
        for (FournisseurCategorie f : ServiceLoader.load(FournisseurCategorie.class)) trouvees.put(f.code(), f);
        return trouvees;
    }

    public static Collection<FournisseurCategorie> toutes() { return Collections.unmodifiableCollection(PAR_CODE.values()); }

    public static Vehicule creer(String code, DonneesVehicule donnees) {
        FournisseurCategorie f = PAR_CODE.get(code);
        if (f == null) throw new SaisieInvalideException("Le centre n'est pas agréé pour la catégorie « " + code + " ».");
        return f.creer(donnees);
    }
}
