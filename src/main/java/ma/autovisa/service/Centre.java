package ma.autovisa.service;

import java.nio.file.Path;
import java.time.Clock;
import ma.autovisa.appareil.CataloguePilotes;
import ma.autovisa.domaine.Utilisateur;
import ma.autovisa.erreur.AutoVisaException;
import ma.autovisa.erreur.AccesRefuseException;
import ma.autovisa.persistance.AppareilDao;
import ma.autovisa.persistance.CompteurDao;
import ma.autovisa.persistance.DossierDao;
import ma.autovisa.persistance.FactureDao;
import ma.autovisa.persistance.UtilisateurDao;
import ma.autovisa.persistance.UtilisateurDao.Compte;
import ma.autovisa.persistance.VehiculeDao;
import ma.autovisa.persistance.jdbc.AppareilDaoJdbc;
import ma.autovisa.persistance.jdbc.CompteurDaoJdbc;
import ma.autovisa.persistance.jdbc.DossierDaoJdbc;
import ma.autovisa.persistance.jdbc.FactureDaoJdbc;
import ma.autovisa.persistance.jdbc.JournalDaoJdbc;
import ma.autovisa.persistance.jdbc.SourceConnexions;
import ma.autovisa.persistance.jdbc.StatistiqueDaoJdbc;
import ma.autovisa.persistance.jdbc.UtilisateurDaoJdbc;
import ma.autovisa.persistance.jdbc.VehiculeDaoJdbc;

/**
 * Point d'assemblage : seule classe, hors du paquet jdbc, à connaître l'implémentation de la persistance.
 * Elle ouvre une session à la connexion d'un utilisateur.
 */
public class Centre implements AutoCloseable {
    private final SourceConnexions source;
    private final Clock horloge;
    private final CataloguePilotes pilotes;
    private final GenerateurPdf generateur;
    private final Journal journal;
    private final VehiculeDao vehicules;
    private final DossierDao dossiers;
    private final UtilisateurDao utilisateurs;
    private final AppareilDao equipement;
    private final FactureDao factures;
    private final CompteurDao compteurs;

    public Centre(SourceConnexions source, Clock horloge, CataloguePilotes pilotes, Path repertoire) {
        this.source = source;
        this.horloge = horloge;
        this.pilotes = pilotes;
        this.generateur = new GenerateurPdf(repertoire.resolve("documents"));
        this.journal = new Journal(new JournalDaoJdbc(source), repertoire.resolve("journal").resolve("autovisa.log"), horloge);
        this.vehicules = new VehiculeDaoJdbc(source);
        this.dossiers = new DossierDaoJdbc(source, vehicules);
        this.utilisateurs = new UtilisateurDaoJdbc(source);
        this.equipement = new AppareilDaoJdbc(source);
        this.factures = new FactureDaoJdbc(source);
        this.compteurs = new CompteurDaoJdbc(source);
    }

    /** Services de l'utilisateur connecté. */
    public record Session(Utilisateur utilisateur, ServiceAccueil accueil, ServiceControle controle,
                          ServiceDirection direction, ServiceConsultation consultation) { }

    public Session connecter(String identifiant, String motDePasse) {
        try {
            Compte compte = utilisateurs.trouverCompte(identifiant.strip())
                    .filter(c -> MotDePasse.verifier(motDePasse, c.empreinte()))
                    .orElseThrow(() -> new AccesRefuseException("Identifiant ou mot de passe incorrect."));
            Utilisateur u = compte.utilisateur();
            journal.action(u.nomComplet(), "Connexion", u.role().toString());
            return new Session(u,
                    new ServiceAccueil(u, journal, horloge, source, vehicules, dossiers, utilisateurs, equipement, compteurs),
                    new ServiceControle(u, journal, horloge, source, dossiers, vehicules, utilisateurs, equipement, factures, compteurs, pilotes),
                    new ServiceDirection(u, journal, horloge, source, dossiers, utilisateurs, equipement, new StatistiqueDaoJdbc(source)),
                    new ServiceConsultation(u, journal, horloge, dossiers, factures, generateur));
        } catch (AutoVisaException e) {
            journal.echec(identifiant, "Connexion", e);
            throw e;
        }
    }

    public boolean baseJoignable() { return source.estJoignable(); }
    public CataloguePilotes pilotes() { return pilotes; }
    public Journal journal() { return journal; }
    @Override public void close() { journal.close(); }
}
