package ma.autovisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import ma.autovisa.appareil.CataloguePilotes;
import ma.autovisa.appareil.SuiviMesure;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.EtatDossier;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Piste;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.erreur.AccesRefuseException;
import ma.autovisa.erreur.AppareilNonEtalonneException;
import ma.autovisa.erreur.AutoVisaException;
import ma.autovisa.erreur.BaseInjoignableException;
import ma.autovisa.erreur.HabilitationInvalideException;
import ma.autovisa.erreur.MesureInterrompueException;
import ma.autovisa.erreur.PanneTechniqueException;
import ma.autovisa.erreur.RegleMetierException;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.TransitionInterditeException;
import ma.autovisa.erreur.VehiculeInconnuException;
import ma.autovisa.persistance.JournalDao.Nature;
import ma.autovisa.persistance.jdbc.SourceConnexions;
import ma.autovisa.service.Centre;
import ma.autovisa.service.Centre.Session;
import ma.autovisa.service.JourneeDossiers;
import ma.autovisa.service.TriDossiers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/**
 * Essais sur une vraie base chargée avec donnees-demo.sql. Ils y écrivent : réservez-leur une base à part.
 * AUTOVISA_TEST_URL, AUTOVISA_TEST_USER et AUTOVISA_TEST_PASSWORD la désignent ; sans elles, ils sont ignorés.
 */
@EnabledIfEnvironmentVariable(named = "AUTOVISA_TEST_URL", matches = ".+")
class IntegrationTest {
    private static final String URL = System.getenv("AUTOVISA_TEST_URL"), COMPTE = System.getenv("AUTOVISA_TEST_USER"),
            SECRET = System.getenv("AUTOVISA_TEST_PASSWORD");
    private static final SuiviMesure SANS_SUIVI = new SuiviMesure() {
        @Override public void progression(double fraction) { }
        @Override public boolean interruptionDemandee() { return false; }
    };
    private static int suite = 0;

    /** Horloge que l'essai peut avancer de soixante jours. */
    private static final class HorlogeReglable extends Clock {
        Duration avance = Duration.ZERO;
        @Override public ZoneId getZone() { return ZoneId.systemDefault(); }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return Instant.now().plus(avance); }
    }

    @TempDir Path repertoire;
    private final HorlogeReglable horloge = new HorlogeReglable();
    private Centre centre;
    private Session accueil, inspecteur, chef;

    @BeforeEach void ouvrir() {
        CataloguePilotes pilotes = new CataloguePilotes();
        pilotes.ajouter(new AppareilDeTest.Fournisseur("OPACI_REG", "OPACITE"));
        pilotes.ajouter(new AppareilDeTest.Fournisseur("BANC_SERIE", "FREINAGE"));
        AppareilDeTest.valeur = 1.0;
        centre = new Centre(new SourceConnexions(URL, COMPTE, SECRET), horloge, pilotes, repertoire);
        accueil = centre.connecter("salma", "demo1234");
        inspecteur = centre.connecter("yassine", "demo1234");
        chef = centre.connecter("chef", "demo1234");
    }

    @AfterEach void fermer() { centre.close(); }

    private String nouvelleVoiture(String categorie) {
        String immat = "T" + System.nanoTime() % 1_000_000_000L + "-" + (++suite);
        accueil.accueil().enregistrerVehicule(categorie, new DonneesVehicule(new Immatriculation(immat), "Dacia", "Duster", "Vert", "Client d'essai", null));
        return immat;
    }

    private Dossier ouvrir(String categorie) { return accueil.accueil().ouvrirDossier(nouvelleVoiture(categorie), inspecteur.utilisateur().id(), new Piste(1, "Ligne 1")); }

    private Dossier controler(Dossier d, Gravite direction) {
        for (PointControle p : d.pointsRestants()) {
            if (p.estMesurable()) inspecteur.controle().releverMesure(d.numero(), p, inspecteur.controle().appareilsPour(p).get(0).id(), SANS_SUIVI);
            else inspecteur.controle().saisirResultat(d.numero(), p, p.code().equals("DIRECTION") ? direction : Gravite.AUCUN, null);
        }
        return inspecteur.consultation().dossier(d.numero());
    }

    private static Object sql(String requete) throws SQLException {
        try (Connection c = DriverManager.getConnection(URL, COMPTE, SECRET); Statement s = c.createStatement()) {
            if (!s.execute(requete)) return s.getUpdateCount();
            try (ResultSet rs = s.getResultSet()) { return rs.next() ? rs.getObject(1) : null; }
        }
    }

    @Test void parcoursNominalJusquauxDocuments() throws Exception {
        Dossier d = controler(ouvrir("VL"), Gravite.AUCUN);
        inspecteur.controle().cloturer(d.numero());
        Dossier relu = accueil.consultation().dossier(d.numero());
        assertEquals(EtatDossier.CLOTURE_FAVORABLE, relu.etat());
        assertEquals(LocalDate.now().plusMonths(12), relu.vehicule().dateValidite());
        assertEquals(5, relu.procesVerbalCourant().lignes().size());
        var documents = accueil.consultation().documents(d.numero());
        assertEquals(2, documents.size());
        for (var doc : documents) assertTrue(Files.size(accueil.consultation().imprimer(doc)) > 1000);
        assertThrows(TransitionInterditeException.class, () -> inspecteur.controle().cloturer(d.numero()));
    }

    @Test void siUneEcritureDeLaClotureEchoueAucuneNeReste() throws Exception {
        Dossier d = controler(ouvrir("VL"), Gravite.AUCUN);
        // La facture, dernière écriture, se heurtera à celle-ci (une seule par passage).
        sql("INSERT INTO facture (numero, numero_dossier, rang, date_emission, client, immatriculation, designation, montant_ht) VALUES ("
                + (1_000_000 + d.numero()) + ", " + d.numero() + ", 1, CURRENT_TIMESTAMP, 'x', 'x', 'x', 0)");
        Object compteurAvant = sql("SELECT compteur_visites FROM utilisateur WHERE identifiant = 'yassine'");
        Object factureAvant = sql("SELECT valeur FROM compteur WHERE nom = 'FACTURE'");

        assertThrows(PanneTechniqueException.class, () -> inspecteur.controle().cloturer(d.numero()));

        Dossier relu = accueil.consultation().dossier(d.numero());
        assertEquals(EtatDossier.EN_COURS, relu.etat());
        assertNull(relu.procesVerbalCourant().resultat());
        assertNull(relu.vehicule().dateValidite());
        assertEquals(compteurAvant, sql("SELECT compteur_visites FROM utilisateur WHERE identifiant = 'yassine'"));
        assertEquals(factureAvant, sql("SELECT valeur FROM compteur WHERE nom = 'FACTURE'"));

        sql("DELETE FROM facture WHERE numero = " + (1_000_000 + d.numero()));
        assertEquals(EtatDossier.CLOTURE_FAVORABLE, inspecteur.controle().cloturer(d.numero()).etat());
    }

    @Test void apostropheEtInjectionSontDeSimplesValeurs() {
        for (String saisie : List.of("123'A'6", "' OR '1'='1", "x'; DROP TABLE vehicule; --"))
            assertThrows(RegleMetierException.class, () -> accueil.accueil().rechercherVehicule(saisie), saisie);
        assertThrows(VehiculeInconnuException.class, () -> accueil.accueil().rechercherVehicule("' OR 1=1"));
        assertNotNull(accueil.accueil().rechercherVehicule(" 12345 a 6 "));
    }

    @Test void deuxAgentsNeCreentQuUnDossier() throws Exception {
        String immat = nouvelleVoiture("VL");
        Session autre = centre.connecter("karim", "demo1234");
        ExecutorService fils = Executors.newFixedThreadPool(2);
        try {
            Callable<Dossier> a = () -> accueil.accueil().ouvrirDossier(immat, inspecteur.utilisateur().id(), new Piste(1, ""));
            Callable<Dossier> b = () -> autre.accueil().ouvrirDossier(immat, inspecteur.utilisateur().id(), new Piste(2, ""));
            int reussites = 0;
            for (Future<Dossier> f : fils.invokeAll(List.of(a, b))) {
                try { f.get(); reussites++; } catch (java.util.concurrent.ExecutionException e) { assertInstanceOf(RegleMetierException.class, e.getCause()); }
            }
            assertEquals(1, reussites);
            assertEquals(1, accueil.consultation().historique(immat).size());
        } finally { fils.shutdown(); }
        assertThrows(SaisieInvalideException.class, () -> accueil.accueil().enregistrerVehicule("VL",
                new DonneesVehicule(new Immatriculation(immat), "Autre", "Autre", "Rouge", "Un autre nom", null)));
    }

    @Test void cinqPostesOuvrentEnMemeTempsSansTrouNiDoublon() throws Exception {
        List<String> plaques = java.util.stream.IntStream.range(0, 25).mapToObj(i -> nouvelleVoiture("VL")).toList();
        ExecutorService fils = Executors.newFixedThreadPool(5);
        try {
            List<Callable<Long>> travaux = plaques.stream().<Callable<Long>>map(p ->
                    () -> accueil.accueil().ouvrirDossier(p, inspecteur.utilisateur().id(), new Piste(1, "")).numero()).toList();
            var numeros = new java.util.TreeSet<Long>();
            for (Future<Long> f : fils.invokeAll(travaux)) numeros.add(f.get());
            assertEquals(25, numeros.size());
            assertEquals(24, numeros.last() - numeros.first());
        } finally { fils.shutdown(); }
    }

    @Test void contreVisitePuisCaducite() {
        Dossier d = controler(ouvrir("VL"), Gravite.MAJEUR);
        inspecteur.controle().cloturer(d.numero());
        assertTrue(chef.direction().contreVisitesEnAttente().stream().anyMatch(r -> r.numero() == d.numero()));
        Dossier rouvert = chef.direction().rouvrir(d.numero(), inspecteur.utilisateur().id());
        assertEquals(List.of("DIRECTION"), rouvert.pointsRestants().stream().map(PointControle::code).toList());
        controler(rouvert, Gravite.AUCUN);
        assertEquals(EtatDossier.CLOTURE_FAVORABLE, inspecteur.controle().cloturer(d.numero()).etat());
        assertEquals(4, accueil.consultation().documents(d.numero()).size());

        Dossier tardif = controler(ouvrir("VL"), Gravite.MAJEUR);
        inspecteur.controle().cloturer(tardif.numero());
        horloge.avance = Duration.ofDays(61);
        assertThrows(TransitionInterditeException.class, () -> chef.direction().rouvrir(tardif.numero(), inspecteur.utilisateur().id()));
        chef.direction().contreVisitesEnAttente();
        assertEquals(EtatDossier.CADUC, chef.consultation().dossier(tardif.numero()).etat());
        assertNotNull(accueil.accueil().ouvrirDossier(tardif.vehicule().immatriculation().valeur(), inspecteur.utilisateur().id(), new Piste(1, "")));
    }

    @Test void mesuresRefuseesOuInterrompues() {
        Dossier d = ouvrir("VL");
        PointControle opacite = d.pointsAControler().stream().filter(PointControle::estMesurable).findFirst().orElseThrow();
        List<Appareil> opacimetres = inspecteur.controle().appareilsPour(opacite);
        Appareil bon = opacimetres.stream().filter(a -> a.numeroSerie().equals("OP-1187")).findFirst().orElseThrow();
        Appareil echu = opacimetres.stream().filter(a -> a.numeroSerie().equals("OP-0412")).findFirst().orElseThrow();
        assertThrows(AppareilNonEtalonneException.class, () -> inspecteur.controle().releverMesure(d.numero(), opacite, echu.id(), SANS_SUIVI));
        Session mehdi = centre.connecter("mehdi", "demo1234"); // habilitation périmée
        assertThrows(HabilitationInvalideException.class, () -> mehdi.controle().releverMesure(d.numero(), opacite, bon.id(), SANS_SUIVI));
        AtomicBoolean stop = new AtomicBoolean();
        assertThrows(MesureInterrompueException.class, () -> inspecteur.controle().releverMesure(d.numero(), opacite, bon.id(), new SuiviMesure() {
            @Override public void progression(double f) { stop.set(true); }
            @Override public boolean interruptionDemandee() { return stop.get(); }
        }));
        assertEquals(EtatDossier.OUVERT, accueil.consultation().dossier(d.numero()).etat());
        assertThrows(SaisieInvalideException.class, () -> inspecteur.controle().saisirResultat(d.numero(), opacite, Gravite.AUCUN, ""));
    }

    @Test void uneValeurNeSeModifiePasMemeDirectementEnBase() {
        Dossier d = controler(ouvrir("VL"), Gravite.AUCUN);
        assertThrows(SQLException.class, () -> sql("UPDATE ligne_controle SET gravite = 'AUCUN' WHERE numero_dossier = " + d.numero()));
        assertThrows(TransitionInterditeException.class,
                () -> inspecteur.controle().saisirResultat(d.numero(), d.pointsAControler().get(0), Gravite.MAJEUR, null));
    }

    @Test void supprimerUnDossierNeSupprimePasLAppareil() throws Exception {
        Dossier d = controler(ouvrir("VL"), Gravite.AUCUN);
        Object appareils = sql("SELECT COUNT(*) FROM appareil");
        sql("DELETE FROM dossier WHERE numero = " + d.numero());
        assertEquals(0, ((Number) sql("SELECT COUNT(*) FROM ligne_controle WHERE numero_dossier = " + d.numero())).intValue());
        assertEquals(appareils, sql("SELECT COUNT(*) FROM appareil"));
    }

    @Test void chacunSesDroits() {
        Dossier d = ouvrir("VL");
        assertThrows(AccesRefuseException.class, () -> inspecteur.accueil().annulerDossier(d.numero(), "x"));
        assertThrows(AccesRefuseException.class, () -> accueil.direction().journal(null));
        assertThrows(AccesRefuseException.class, () -> chef.controle().cloturer(d.numero()));
        assertThrows(AccesRefuseException.class, () -> centre.connecter("chef", "mauvais"));
        controler(d, Gravite.AUCUN);
        Session hajar = centre.connecter("hajar", "demo1234");
        assertThrows(AccesRefuseException.class, () -> hajar.controle().cloturer(d.numero()));
        chef.direction().reaffecter(d.numero(), hajar.utilisateur().id());
        assertEquals(EtatDossier.CLOTURE_FAVORABLE, hajar.controle().cloturer(d.numero()).etat());
    }

    @Test void leJournalDistinguePanneEtRegle() throws Exception {
        assertThrows(VehiculeInconnuException.class, () -> accueil.accueil().rechercherVehicule("INTROUVABLE-1"));
        centre.close();
        assertTrue(chef.direction().journal(Nature.REGLE).stream().anyMatch(e -> e.detail().contains("INTROUVABLE-1")));
        assertTrue(Files.readString(repertoire.resolve("journal/autovisa.log")).contains("REGLE"));
    }

    @Test void baseArreteeDonneUneErreurClaire() throws Exception {
        String fermee = URL.replaceFirst(":(\\d+)/", ":1/");
        try (Centre horsLigne = new Centre(new SourceConnexions(fermee, COMPTE, SECRET), horloge, new CataloguePilotes(), repertoire.resolve("hl"))) {
            AutoVisaException e = assertThrows(BaseInjoignableException.class, () -> horsLigne.connecter("salma", "demo1234"));
            assertTrue(e.getMessage().contains("injoignable"));
        }
        assertTrue(Files.readString(repertoire.resolve("hl/journal/autovisa.log")).contains("PANNE"));
    }

    @Test void listeDuJourTrieeEtIndexee() {
        Dossier d = ouvrir("PL");
        JourneeDossiers jour = chef.consultation().duJour();
        assertEquals("PL", jour.trouver(d.numero()).orElseThrow().categorie());
        assertFalse(jour.trouver(-1).isPresent());
        var plaques = jour.trier(TriDossiers.IMMATRICULATION).stream().map(r -> r.immatriculation()).toList();
        assertEquals(plaques.stream().sorted().toList(), plaques);
    }

    @Test void gestionDuChefEtReleveMensuel() {
        String serie = "S" + System.nanoTime();
        chef.direction().ajouterAppareil(serie, "Opacimètre neuf", "OPACI_REG", LocalDate.now().plusYears(1));
        Appareil neuf = chef.direction().appareils().stream().filter(a -> a.numeroSerie().equals(serie)).findFirst().orElseThrow();
        chef.direction().ajouterInspecteur("i" + serie, "motdepasse", "Neuf", "Inspecteur");
        Inspecteur recrue = chef.direction().inspecteurs().stream().filter(i -> i.identifiant().equals("i" + serie)).findFirst().orElseThrow();
        chef.direction().habiliter(recrue.id(), neuf, LocalDate.now(), LocalDate.now().plusYears(1));
        chef.direction().habiliter(recrue.id(), neuf, LocalDate.now(), LocalDate.now().plusYears(2)); // renouvellement
        recrue = chef.direction().inspecteurs().stream().filter(i -> i.identifiant().equals("i" + serie)).findFirst().orElseThrow();
        assertEquals(1, recrue.habilitations().size());
        chef.direction().retirerAppareil(neuf);
        chef.direction().retirerInspecteur(recrue);
        inspecteur.controle().cloturer(controler(ouvrir("VL"), Gravite.MAJEUR).numero());
        var releve = chef.direction().releveMensuel(YearMonth.now());
        assertTrue(releve.totalVisites() > 0 && releve.tauxContreVisite() > 0 && releve.tauxContreVisite() <= 1);
    }
}
