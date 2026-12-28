package ma.autovisa.appareil;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.erreur.PanneAppareilException;

/** Pilotes installés, découverts au démarrage. */
public class CataloguePilotes {
    private final Map<String, FournisseurPilote> parCode = new TreeMap<>();

    public CataloguePilotes() { ServiceLoader.load(FournisseurPilote.class).forEach(this::ajouter); }

    public final void ajouter(FournisseurPilote f) { parCode.put(f.code(), f); }
    public Collection<FournisseurPilote> tous() { return Collections.unmodifiableCollection(parCode.values()); }

    public boolean mesure(Appareil fiche, String typeMesure) {
        FournisseurPilote f = parCode.get(fiche.codePilote());
        return f != null && f.typeMesure().equals(typeMesure);
    }

    public AppareilMesure brancher(Appareil fiche, LocalDate jour) {
        FournisseurPilote f = parCode.get(fiche.codePilote());
        if (f == null) throw new PanneAppareilException("Aucun pilote installé pour " + fiche.designation() + ".", null);
        return f.brancher(fiche, jour);
    }
}
