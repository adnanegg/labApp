package ma.autovisa.domaine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.TransitionInterditeException;

/**
 * Dossier de contrôle, gardien du parcours réglementaire. Toute opération passe par
 * {@link #exiger} ; aucun mutateur ne permet de poser un état ou un verdict directement.
 */
public class Dossier {
    private final long numero;
    private final Vehicule vehicule;
    private final Piste piste;
    private final LocalDateTime dateOuverture;
    private final List<ProcesVerbal> procesVerbaux = new ArrayList<>();
    private Inspecteur inspecteur;
    private EtatDossier etat;
    private String motifFin;

    private Dossier(long numero, Vehicule vehicule, Inspecteur inspecteur, Piste piste, LocalDateTime dateOuverture,
                    EtatDossier etat, String motifFin) {
        this.numero = numero;
        this.vehicule = vehicule;
        this.inspecteur = inspecteur;
        this.piste = piste;
        this.dateOuverture = dateOuverture;
        this.etat = etat;
        this.motifFin = motifFin;
    }

    /** Ouvre un dossier neuf ; son procès-verbal naît avec lui. */
    public static Dossier ouvrir(long numero, Vehicule vehicule, Inspecteur inspecteur, Piste piste, LocalDateTime quand) {
        Dossier d = new Dossier(numero, vehicule, inspecteur, piste, quand, EtatDossier.OUVERT, null);
        d.procesVerbaux.add(new ProcesVerbal(d, 1));
        return d;
    }

    // ----- opérations du parcours

    public LigneControle enregistrer(PointControle point, Constat constat, Inspecteur auteur, Appareil appareil, LocalDateTime quand) {
        exiger(Operation.SAISIR);
        if (!pointsAControler().contains(point))
            throw new SaisieInvalideException("« " + point.libelle() + " » ne fait pas partie des points à vérifier pour ce dossier.");
        LigneControle ligne = procesVerbalCourant().ajouterLigne(point, constat, auteur, appareil, quand);
        etat = EtatDossier.EN_COURS;
        return ligne;
    }

    /**
     * Applique la règle de la catégorie, arrête le procès-verbal, met à jour le véhicule et le compteur
     * de l'inspecteur, et établit la facture. Le verdict n'est jamais un paramètre : il se calcule.
     */
    public Facture cloturer(long numeroFacture, LocalDateTime quand) {
        exiger(Operation.CLOTURER);
        List<PointControle> restants = pointsRestants();
        if (!restants.isEmpty())
            throw new TransitionInterditeException("Clôture impossible : il reste à vérifier "
                    + String.join(", ", restants.stream().map(PointControle::libelle).toList()) + ".");
        ProcesVerbal pv = procesVerbalCourant();
        ResultatVerdict resultat = vehicule.regleVerdict().appliquer(lignesConsolidees());
        if (pv.rang() > 1 && resultat.verdict() == Verdict.CONTRE_VISITE)
            resultat = new ResultatVerdict(Verdict.DEFAVORABLE, resultat.immobilisation(), resultat.motif() + " après contre-visite");
        pv.arreter(resultat, quand);
        etat = EtatDossier.apres(resultat.verdict());
        vehicule.majValidite(resultat.verdict(), quand.toLocalDate());
        inspecteur.compterVisite();
        return facturer(numeroFacture, pv, quand);
    }

    private Facture facturer(long numeroFacture, ProcesVerbal pv, LocalDateTime quand) {
        boolean visite = pv.rang() == 1;
        BigDecimal montant = visite ? vehicule.tarifVisite()
                : vehicule.tarifVisite().divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
        return new Facture(numeroFacture, numero, pv.rang(), quand, vehicule.proprietaire(),
                vehicule.immatriculation().toString(),
                (visite ? "Visite technique périodique " : "Contre-visite ") + vehicule.categorie(), montant);
    }

    public void annuler(String motif) {
        exiger(Operation.ANNULER);
        terminer(EtatDossier.ANNULE, motif);
    }

    public void abandonner(String motif) {
        exiger(Operation.ABANDONNER);
        terminer(EtatDossier.ABANDONNE, motif);
    }

    private void terminer(EtatDossier fin, String motif) {
        if (motif == null || motif.isBlank()) throw new SaisieInvalideException("Indiquez le motif.");
        etat = fin;
        motifFin = motif.strip();
    }

    /** Rouvre pour contre-visite, une seule fois et dans le délai légal. */
    public void rouvrir(Inspecteur inspecteur, LocalDate jour) {
        exiger(Operation.ROUVRIR);
        if (delaiDepasse(jour))
            throw new TransitionInterditeException("Le délai de " + ReglesCentre.DELAI_CONTRE_VISITE_JOURS
                    + " jours est dépassé : le dossier n° " + numero + " est caduc, une visite complète est nécessaire.");
        this.inspecteur = inspecteur;
        procesVerbaux.add(new ProcesVerbal(this, procesVerbaux.size() + 1));
        etat = EtatDossier.EN_COURS;
    }

    public void reaffecter(Inspecteur nouveau) {
        exiger(Operation.REAFFECTER);
        inspecteur = nouveau;
    }

    /** Vérifie que l'état actuel autorise l'opération, et la refuse avec un message lisible sinon. */
    public void exiger(Operation operation) {
        if (!etat.autorise(operation))
            throw new TransitionInterditeException("Impossible de " + operation + " : le dossier n° " + numero
                    + " est « " + etat.toString().toLowerCase() + " ».");
    }

    // ----- consultation

    /** Tous les points à la visite ; seulement ceux qui étaient défectueux à la contre-visite. */
    public List<PointControle> pointsAControler() {
        if (procesVerbaux.size() == 1) return vehicule.pointsAControler();
        return procesVerbaux.get(0).lignes().stream()
                .filter(l -> l.constat().gravite().estDefaut()).map(LigneControle::point).toList();
    }

    public List<PointControle> pointsRestants() {
        ProcesVerbal pv = procesVerbalCourant();
        return pointsAControler().stream().filter(p -> !pv.contient(p)).toList();
    }

    /** Dernier constat connu de chaque point : la contre-visite remplace la visite là où elle a eu lieu. */
    private List<LigneControle> lignesConsolidees() {
        Map<String, LigneControle> parPoint = new LinkedHashMap<>();
        for (ProcesVerbal pv : procesVerbaux)
            for (LigneControle l : pv.lignes()) parPoint.put(l.point().code(), l);
        return List.copyOf(parPoint.values());
    }

    public boolean delaiDepasse(LocalDate jour) { return jour.isAfter(dateLimiteContreVisite()); }

    public LocalDate dateLimiteContreVisite() {
        return procesVerbaux.get(0).dateCloture().toLocalDate().plusDays(ReglesCentre.DELAI_CONTRE_VISITE_JOURS);
    }

    public ProcesVerbal procesVerbalCourant() { return procesVerbaux.get(procesVerbaux.size() - 1); }
    public List<ProcesVerbal> procesVerbaux() { return Collections.unmodifiableList(procesVerbaux); }
    public long numero() { return numero; }
    public Vehicule vehicule() { return vehicule; }
    public Inspecteur inspecteur() { return inspecteur; }
    public Piste piste() { return piste; }
    public LocalDateTime dateOuverture() { return dateOuverture; }
    public EtatDossier etat() { return etat; }
    public String motifFin() { return motifFin; }

    // ----- relecture depuis la base

    /**
     * Reconstruit un dossier déjà enregistré. Réservé à la couche de persistance : les passages
     * fournis ont déjà franchi les contrôles ci-dessus le jour de leur saisie.
     */
    public static Dossier reconstituer(long numero, Vehicule vehicule, Inspecteur inspecteur, Piste piste, LocalDateTime ouverture,
                                       EtatDossier etat, String motifFin, List<Passage> passages) {
        Dossier d = new Dossier(numero, vehicule, inspecteur, piste, ouverture, etat, motifFin);
        for (Passage p : passages) {
            ProcesVerbal pv = new ProcesVerbal(d, d.procesVerbaux.size() + 1);
            for (Releve r : p.releves()) pv.ajouterLigne(r.point(), r.constat(), r.auteur(), r.appareil(), r.quand());
            if (p.resultat() != null) pv.arreter(p.resultat(), p.dateCloture());
            d.procesVerbaux.add(pv);
        }
        return d;
    }

    public record Passage(List<Releve> releves, ResultatVerdict resultat, LocalDateTime dateCloture) { }
    public record Releve(PointControle point, Constat constat, Inspecteur auteur, Appareil appareil, LocalDateTime quand) { }
}
