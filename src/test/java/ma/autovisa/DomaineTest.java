package ma.autovisa;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import ma.autovisa.appareil.AdaptateurOpacimetre;
import ma.autovisa.appareil.SuiviMesure;
import ma.autovisa.appareil.fournisseur.OpacimetreRegistres;
import ma.autovisa.domaine.Appareil;
import ma.autovisa.domaine.Constat;
import ma.autovisa.domaine.DonneesVehicule;
import ma.autovisa.domaine.Dossier;
import ma.autovisa.domaine.EtatDossier;
import ma.autovisa.domaine.Facture;
import ma.autovisa.domaine.Gravite;
import ma.autovisa.domaine.Habilitation;
import ma.autovisa.domaine.Immatriculation;
import ma.autovisa.domaine.Inspecteur;
import ma.autovisa.domaine.Piste;
import ma.autovisa.domaine.PointControle;
import ma.autovisa.domaine.Vehicule;
import ma.autovisa.domaine.Verdict;
import ma.autovisa.domaine.categorie.CatalogueCategories;
import ma.autovisa.erreur.HabilitationInvalideException;
import ma.autovisa.erreur.MesureInterrompueException;
import ma.autovisa.erreur.SaisieInvalideException;
import ma.autovisa.erreur.TransitionInterditeException;
import org.junit.jupiter.api.Test;

class DomaineTest {
    private static final LocalDateTime J = LocalDateTime.of(2027, 1, 4, 9, 0);
    private final Inspecteur inspecteur = new Inspecteur(1, "i", "Tazi", "Mehdi", 0);

    private static Vehicule vehicule(String categorie, String immat, String couleur) {
        return CatalogueCategories.creer(categorie, new DonneesVehicule(new Immatriculation(immat), "M", "X", couleur, "P", null));
    }

    private Dossier dossier(String categorie) { return Dossier.ouvrir(1, vehicule(categorie, "1-A-1", "Gris"), inspecteur, new Piste(1, "Ligne 1"), J); }

    private void controler(Dossier d, Map<String, Gravite> defauts) {
        for (PointControle p : d.pointsRestants())
            d.enregistrer(p, new Constat(defauts.getOrDefault(p.code(), Gravite.AUCUN), null, null), inspecteur, null, J);
    }

    private Verdict verdict(String categorie, Map<String, Gravite> defauts) {
        Dossier d = dossier(categorie);
        controler(d, defauts);
        d.cloturer(1, J);
        return d.procesVerbalCourant().resultat().verdict();
    }

    @Test void memePlaqueMemeVehicule() {
        assertEquals(vehicule("VL", "123 a 6", "Gris"), vehicule("VL", "123-A-6", "Rouge"));
        assertEquals(vehicule("VL", "123 a 6", "Gris").hashCode(), vehicule("VL", "123-A-6", "Rouge").hashCode());
        assertNotEquals(vehicule("VL", "123-A-6", "Gris"), vehicule("VL", "124-A-6", "Gris"));
    }

    @Test void leFreinagePneumatiqueNeConcernePasLeVehiculeLeger() {
        assertEquals(5, vehicule("VL", "1", "x").pointsAControler().size());
        assertEquals(7, vehicule("PL", "1", "x").pointsAControler().size());
    }

    @Test void troisMineursSurVehiculeLegerRestentFavorables() {
        var trois = Map.of("ECLAIRAGE", Gravite.MINEUR, "DIRECTION", Gravite.MINEUR, "CARROSSERIE", Gravite.MINEUR);
        assertEquals(Verdict.FAVORABLE, verdict("VL", trois));
        var quatre = Map.of("ECLAIRAGE", Gravite.MINEUR, "DIRECTION", Gravite.MINEUR, "CARROSSERIE", Gravite.MINEUR, "PNEUMATIQUES", Gravite.MINEUR);
        assertEquals(Verdict.CONTRE_VISITE, verdict("VL", quatre));
        assertEquals(Verdict.DEFAVORABLE, verdict("VL", Map.of("DIRECTION", Gravite.CRITIQUE)));
    }

    @Test void unDefautDeFreinageImmobiliseLePoidsLourd() {
        Dossier d = dossier("PL");
        controler(d, Map.of("FREINAGE_PNEU", Gravite.MINEUR));
        d.cloturer(1, J);
        assertEquals(EtatDossier.CLOTURE_DEFAVORABLE, d.etat());
        assertTrue(d.procesVerbalCourant().resultat().immobilisation());
    }

    @Test void nouvelleCategorieSansToucherAuCode() {
        assertEquals(Verdict.FAVORABLE, verdict("MOTO", Map.of("BEQUILLE", Gravite.MINEUR)));
        assertEquals(Verdict.CONTRE_VISITE, verdict("MOTO", Map.of("BEQUILLE", Gravite.MINEUR, "DIRECTION", Gravite.MINEUR)));
    }

    @Test void clotureMetAJourVehiculeCompteurEtFacture() {
        Dossier d = dossier("VL");
        controler(d, Map.of());
        Facture f = d.cloturer(42, J);
        assertEquals(LocalDate.of(2028, 1, 4), d.vehicule().dateValidite());
        assertEquals(1, inspecteur.compteurVisites());
        assertEquals("360.00", f.montantTtc().toString());
    }

    @Test void annulationPossibleSeulementAvantLaPremiereMesure() {
        Dossier d = dossier("VL");
        assertThrows(TransitionInterditeException.class, () -> d.abandonner("motif"));
        d.enregistrer(d.pointsRestants().get(0), new Constat(Gravite.AUCUN, null, null), inspecteur, null, J);
        assertEquals(EtatDossier.EN_COURS, d.etat());
        assertThrows(TransitionInterditeException.class, () -> d.annuler("erreur"));
        assertThrows(SaisieInvalideException.class, () -> d.abandonner(" "));
        d.abandonner("Client parti");
        assertEquals(EtatDossier.ABANDONNE, d.etat());
    }

    @Test void clotureRefuseeSiUnPointManque() {
        Dossier d = dossier("VL");
        d.enregistrer(d.pointsRestants().get(0), new Constat(Gravite.AUCUN, null, null), inspecteur, null, J);
        assertThrows(TransitionInterditeException.class, () -> d.cloturer(1, J));
        assertEquals(EtatDossier.EN_COURS, d.etat());
    }

    @Test void uneValeurEnregistreeNeSeRemplacePas() {
        Dossier d = dossier("VL");
        PointControle p = d.pointsRestants().get(0);
        d.enregistrer(p, new Constat(Gravite.AUCUN, null, null), inspecteur, null, J);
        assertThrows(TransitionInterditeException.class, () -> d.enregistrer(p, new Constat(Gravite.MAJEUR, null, null), inspecteur, null, J));
    }

    @Test void unDossierFavorableEstFige() {
        Dossier d = dossier("VL");
        controler(d, Map.of());
        d.cloturer(1, J);
        assertThrows(TransitionInterditeException.class, () -> d.cloturer(2, J));
        assertThrows(TransitionInterditeException.class, () -> d.rouvrir(inspecteur, J.toLocalDate()));
        assertThrows(TransitionInterditeException.class, () -> d.annuler("x"));
        assertThrows(TransitionInterditeException.class, () -> d.reaffecter(inspecteur));
    }

    @Test void contreVisiteUneSeuleFoisEtDansLeDelai() {
        Dossier d = dossier("VL");
        controler(d, Map.of("DIRECTION", Gravite.MAJEUR));
        d.cloturer(1, J);
        assertThrows(TransitionInterditeException.class, () -> d.rouvrir(inspecteur, J.toLocalDate().plusDays(61)));
        assertDoesNotThrow(() -> d.rouvrir(inspecteur, J.toLocalDate().plusDays(60)));
        assertEquals(1, d.pointsAControler().size());
        controler(d, Map.of("DIRECTION", Gravite.MAJEUR));
        d.cloturer(2, J.plusDays(60));
        assertEquals(EtatDossier.CLOTURE_DEFAVORABLE, d.etat()); // pas de seconde contre-visite
        assertThrows(TransitionInterditeException.class, () -> d.rouvrir(inspecteur, J.toLocalDate().plusDays(60)));
    }

    @Test void habilitationPerimeeOuAbsente() {
        Appareil a = new Appareil(1, "S", "Banc", "X", LocalDate.MAX);
        LocalDate jour = J.toLocalDate();
        assertThrows(HabilitationInvalideException.class, () -> inspecteur.exigerHabilitation(a, jour));
        new Habilitation(inspecteur, a, jour.minusYears(1), jour);
        assertDoesNotThrow(() -> inspecteur.exigerHabilitation(a, jour));
        assertThrows(HabilitationInvalideException.class, () -> inspecteur.exigerHabilitation(a, jour.plusDays(1)));
    }

    @Test void unRelevePeutEtreInterrompu() {
        AtomicInteger appels = new AtomicInteger();
        var opacimetre = new AdaptateurOpacimetre(new OpacimetreRegistres(), true);
        assertThrows(MesureInterrompueException.class, () -> opacimetre.lancerMesure(new SuiviMesure() {
            @Override public void progression(double fraction) { appels.incrementAndGet(); }
            @Override public boolean interruptionDemandee() { return appels.get() >= 3; }
        }));
        assertTrue(Double.isNaN(opacimetre.lireValeur()));
        assertFalse(appels.get() > 3);
    }
}
