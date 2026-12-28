package ma.autovisa.persistance.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Constat;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.EtatDossier;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.LigneControle;
import ma.autovisa.domaine.Piste;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.ProcesVerbal;
import ma.autovisa.domaine.ResultatVerdict;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.Verdict;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.ResumeDossier;
import ma.autovisa.persistance.VehiculeDao;

public class DossierDaoJdbc extends DaoJdbc implements DossierDao {
    private static final String RESUME =
            "SELECT d.numero, d.date_ouverture, d.immatriculation, v.categorie, d.inspecteur_id, u.prenom, u.nom, d.piste_numero, d.etat, pv.date_cloture "
            + "FROM dossier d JOIN vehicule v ON v.immatriculation = d.immatriculation JOIN utilisateur u ON u.id = d.inspecteur_id "
            + "JOIN proces_verbal pv ON pv.numero_dossier = d.numero AND pv.rang = 1 ";

    private final VehiculeDao vehicules;

    public DossierDaoJdbc(SourceConnexions source, VehiculeDao vehicules) {
        super(source);
        this.vehicules = vehicules;
    }

    @Override public Optional<Dossier> trouver(long numero) { return charger(numero, ""); }
    @Override public Optional<Dossier> verrouiller(long numero) { return charger(numero, " FOR UPDATE"); }

    /** Colonnes de la table dossier, le temps de rassembler le reste. */
    private record Entete(String immatriculation, int inspecteurId, Piste piste, LocalDateTime ouverture, EtatDossier etat, String motif) { }

    private Optional<Dossier> charger(long numero, String verrou) {
        return source.executer(() -> chercher(
                "SELECT immatriculation, inspecteur_id, piste_numero, date_ouverture, etat, motif_fin FROM dossier WHERE numero = ?" + verrou,
                rs -> new Entete(rs.getString(1), rs.getInt(2), new Piste(rs.getInt(3), "Ligne " + rs.getInt(3)),
                        rs.getObject(4, LocalDateTime.class), EtatDossier.valueOf(rs.getString(5)), rs.getString(6)), numero)
                .map(e -> assembler(numero, e)));
    }

    private Dossier assembler(long numero, Entete e) {
        Vehicule vehicule = vehicules.trouver(new Immatriculation(e.immatriculation())).orElseThrow();
        Map<String, PointControle> points = vehicule.pointsAControler().stream()
                .collect(Collectors.toMap(PointControle::code, Function.identity()));
        Map<Integer, List<Dossier.Releve>> relevesParRang = new TreeMap<>();
        lister("SELECT l.rang, l.code_point, l.gravite, l.valeur, l.observation, l.horodatage, l.appareil_id, "
                + "a.numero_serie, a.designation, a.code_pilote, a.fin_etalonnage, u.id AS uid, u.identifiant, u.nom, u.prenom, u.compteur_visites "
                + "FROM ligne_controle l JOIN utilisateur u ON u.id = l.inspecteur_id LEFT JOIN appareil a ON a.id = l.appareil_id "
                + "WHERE l.numero_dossier = ? ORDER BY l.rang, l.ordre",
                rs -> relevesParRang.computeIfAbsent(rs.getInt("rang"), r -> new ArrayList<>()).add(lireReleve(rs, points)), numero);
        List<Dossier.Passage> passages = lister(
                "SELECT rang, verdict, immobilisation, motif, date_cloture FROM proces_verbal WHERE numero_dossier = ? ORDER BY rang",
                rs -> new Dossier.Passage(relevesParRang.getOrDefault(rs.getInt("rang"), List.of()), lireResultat(rs),
                        rs.getObject("date_cloture", LocalDateTime.class)), numero);
        // L'inspecteur est relu même s'il a quitté le centre depuis : le dossier passé garde son nom.
        Inspecteur inspecteur = chercher("SELECT id AS uid, identifiant, nom, prenom, compteur_visites FROM utilisateur WHERE id = ?",
                DossierDaoJdbc::lireInspecteur, e.inspecteurId()).orElseThrow();
        return Dossier.reconstituer(numero, vehicule, inspecteur, e.piste(), e.ouverture(), e.etat(), e.motif(), passages);
    }

    private static Dossier.Releve lireReleve(ResultSet rs, Map<String, PointControle> points) throws SQLException {
        String code = rs.getString("code_point");
        PointControle point = points.getOrDefault(code, PointControle.visuel(code, code)); // point retiré du référentiel depuis
        double v = rs.getDouble("valeur");
        Double valeur = rs.wasNull() ? null : v;
        int idAppareil = rs.getInt("appareil_id");
        Appareil appareil = rs.wasNull() ? null : new Appareil(idAppareil, rs.getString("numero_serie"), rs.getString("designation"),
                rs.getString("code_pilote"), rs.getObject("fin_etalonnage", LocalDate.class));
        return new Dossier.Releve(point, new Constat(Gravite.valueOf(rs.getString("gravite")), valeur, rs.getString("observation")),
                lireInspecteur(rs), appareil, rs.getObject("horodatage", LocalDateTime.class));
    }

    private static Inspecteur lireInspecteur(ResultSet rs) throws SQLException {
        return new Inspecteur(rs.getInt("uid"), rs.getString("identifiant"), rs.getString("nom"), rs.getString("prenom"), rs.getInt("compteur_visites"));
    }

    private static ResultatVerdict lireResultat(ResultSet rs) throws SQLException {
        String verdict = rs.getString("verdict");
        return verdict == null ? null : new ResultatVerdict(Verdict.valueOf(verdict), rs.getBoolean("immobilisation"), rs.getString("motif"));
    }

    @Override public void inserer(Dossier d) {
        modifier("INSERT INTO dossier (numero, immatriculation, inspecteur_id, piste_numero, date_ouverture, etat) VALUES (?, ?, ?, ?, ?, ?)",
                d.numero(), d.vehicule().immatriculation().valeur(), d.inspecteur().id(), d.piste().numero(), d.dateOuverture(), d.etat());
        insererProcesVerbal(d.procesVerbalCourant());
    }

    @Override public void mettreAJour(Dossier d) {
        modifier("UPDATE dossier SET etat = ?, inspecteur_id = ?, motif_fin = ? WHERE numero = ?",
                d.etat(), d.inspecteur().id(), d.motifFin(), d.numero());
    }

    @Override public void insererProcesVerbal(ProcesVerbal pv) {
        modifier("INSERT INTO proces_verbal (numero_dossier, rang) VALUES (?, ?)", pv.dossier().numero(), pv.rang());
    }

    @Override public void insererLigne(ProcesVerbal pv, LigneControle l) {
        inserer("« " + l.point().libelle() + " » vient d'être enregistré depuis un autre poste.",
                "INSERT INTO ligne_controle (numero_dossier, rang, code_point, ordre, gravite, valeur, observation, inspecteur_id, appareil_id, horodatage) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                pv.dossier().numero(), pv.rang(), l.point().code(), pv.lignes().size(), l.constat().gravite(), l.constat().valeur(),
                l.constat().observation(), l.inspecteur().id(), l.appareil() == null ? null : l.appareil().id(), l.horodatage());
    }

    @Override public void enregistrerVerdict(ProcesVerbal pv) {
        ResultatVerdict r = pv.resultat();
        modifier("UPDATE proces_verbal SET verdict = ?, immobilisation = ?, motif = ?, date_cloture = ? WHERE numero_dossier = ? AND rang = ? AND verdict IS NULL",
                r.verdict(), r.immobilisation(), r.motif(), pv.dateCloture(), pv.dossier().numero(), pv.rang());
    }

    @Override public Optional<Long> dossierActif(Immatriculation i) {
        return chercher("SELECT numero FROM dossier WHERE immatriculation = ? AND etat IN ('OUVERT', 'EN_COURS', 'ATTENTE_CONTRE_VISITE')",
                rs -> rs.getLong(1), i.valeur());
    }

    @Override public List<ResumeDossier> duJour(LocalDate jour) {
        return lister(RESUME + "WHERE (d.date_ouverture >= ? AND d.date_ouverture < ?) OR d.etat IN ('OUVERT', 'EN_COURS') ORDER BY d.date_ouverture, d.numero",
                DossierDaoJdbc::lireResume, jour.atStartOfDay(), jour.plusDays(1).atStartOfDay());
    }

    @Override public List<ResumeDossier> enAttenteDeContreVisite() {
        return lister(RESUME + "WHERE d.etat = 'ATTENTE_CONTRE_VISITE' ORDER BY pv.date_cloture", DossierDaoJdbc::lireResume);
    }

    @Override public List<ResumeDossier> historique(Immatriculation i) {
        return lister(RESUME + "WHERE d.immatriculation = ? ORDER BY d.date_ouverture DESC", DossierDaoJdbc::lireResume, i.valeur());
    }

    @Override public int rendreCaducs(LocalDateTime clotureAvant) {
        return modifier("UPDATE dossier SET etat = 'CADUC' WHERE etat = 'ATTENTE_CONTRE_VISITE' AND numero IN "
                + "(SELECT numero_dossier FROM proces_verbal WHERE rang = 1 AND date_cloture < ?)", clotureAvant);
    }

    private static ResumeDossier lireResume(ResultSet rs) throws SQLException {
        return new ResumeDossier(rs.getLong("numero"), rs.getObject("date_ouverture", LocalDateTime.class), rs.getString("immatriculation"),
                rs.getString("categorie"), rs.getInt("inspecteur_id"), rs.getString("prenom") + " " + rs.getString("nom"), rs.getInt("piste_numero"),
                EtatDossier.valueOf(rs.getString("etat")), rs.getObject("date_cloture", LocalDateTime.class));
    }
}
