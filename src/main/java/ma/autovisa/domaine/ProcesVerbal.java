package ma.autovisa.domaine;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ma.autovisa.domaine.DocumentImprimable.Champ;
import ma.autovisa.erreur.TransitionInterditeException;

/**
 * Procès-verbal d'un passage : rang 1 pour la visite, rang 2 pour la contre-visite.
 * Il compose ses lignes, qui n'existent pas sans lui.
 */
public class ProcesVerbal implements Imprimable {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Dossier dossier;
    private final int rang;
    private final Map<String, LigneControle> lignes = new LinkedHashMap<>();
    private ResultatVerdict resultat;
    private LocalDateTime dateCloture;

    ProcesVerbal(Dossier dossier, int rang) {
        this.dossier = dossier;
        this.rang = rang;
    }

    /** Crée la ligne du point donné. Un point déjà relevé ne peut pas l'être une seconde fois. */
    LigneControle ajouterLigne(PointControle point, Constat constat, Inspecteur inspecteur, Appareil appareil, LocalDateTime quand) {
        if (lignes.containsKey(point.code()))
            throw new TransitionInterditeException("« " + point.libelle() + " » est déjà enregistré : une valeur relevée ne se modifie plus.");
        LigneControle ligne = new LigneControle(point, constat, inspecteur, appareil, quand);
        lignes.put(point.code(), ligne);
        return ligne;
    }

    /** Seul {@link Dossier#cloturer} appelle cette méthode, avec le résultat calculé par la règle. */
    void arreter(ResultatVerdict resultat, LocalDateTime quand) {
        if (this.resultat != null) throw new TransitionInterditeException("Ce procès-verbal est déjà arrêté.");
        this.resultat = resultat;
        this.dateCloture = quand;
    }

    public Dossier dossier() { return dossier; }
    public int rang() { return rang; }
    public boolean estArrete() { return resultat != null; }
    public ResultatVerdict resultat() { return resultat; }
    public LocalDateTime dateCloture() { return dateCloture; }
    public boolean contient(PointControle point) { return lignes.containsKey(point.code()); }
    public List<LigneControle> lignes() { return Collections.unmodifiableList(new ArrayList<>(lignes.values())); }

    @Override public String nomFichier() { return "PV-" + dossier.numero() + "-" + rang; }

    @Override public DocumentImprimable versDocument() {
        Vehicule v = dossier.vehicule();
        List<List<String>> tableau = new ArrayList<>();
        for (LigneControle l : lignes.values())
            tableau.add(List.of(l.point().libelle(), l.constat().gravite().toString(), l.valeurAffichee(),
                    l.appareil() == null ? "Visuel" : l.appareil().designation(),
                    l.constat().observation() == null ? "" : l.constat().observation()));
        List<Champ> pied = new ArrayList<>();
        if (resultat != null) {
            pied.add(new Champ("Verdict", resultat.verdict().toString().toUpperCase()));
            pied.add(new Champ("Motif", resultat.motif()));
            if (resultat.immobilisation()) pied.add(new Champ("Mesure immédiate", "VÉHICULE IMMOBILISÉ"));
            if (resultat.verdict() == Verdict.CONTRE_VISITE)
                pied.add(new Champ("Contre-visite avant le", DateTimeFormatter.ofPattern("dd/MM/yyyy").format(dossier.dateLimiteContreVisite())));
        }
        return new DocumentImprimable(
                rang == 1 ? "Procès-verbal de visite technique" : "Procès-verbal de contre-visite",
                "Dossier n° " + dossier.numero(),
                List.of(new Champ("Immatriculation", v.immatriculation().toString()),
                        new Champ("Catégorie", v.categorie()),
                        new Champ("Véhicule", v.marque() + " " + v.modele() + ", " + v.couleur()),
                        new Champ("Propriétaire", v.proprietaire()),
                        new Champ("Inspecteur", dossier.inspecteur().nomComplet()),
                        new Champ("Clôturé le", dateCloture == null ? "—" : FORMAT.format(dateCloture))),
                List.of("Point vérifié", "Constat", "Valeur", "Moyen", "Observation"), tableau, pied);
    }
}
