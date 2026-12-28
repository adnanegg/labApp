package ma.autovisa.domaine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import ma.autovisa.erreur.HabilitationInvalideException;

/** Inspecteur, avec ses habilitations et son compteur de visites. */
public class Inspecteur extends Utilisateur {
    private final List<Habilitation> habilitations = new ArrayList<>();
    private int compteurVisites;

    public Inspecteur(int id, String identifiant, String nom, String prenom, int compteurVisites) {
        super(id, identifiant, nom, prenom);
        this.compteurVisites = compteurVisites;
    }

    @Override public Role role() { return Role.INSPECTEUR; }

    /** Appelée par l'habilitation elle-même, pour que les deux bouts de l'association restent cohérents. */
    void ajouterHabilitation(Habilitation h) { habilitations.add(h); }

    public List<Habilitation> habilitations() { return Collections.unmodifiableList(habilitations); }

    /** Refuse si aucune habilitation n'est en cours de validité pour cet appareil au jour dit. */
    public void exigerHabilitation(Appareil appareil, LocalDate jour) {
        Habilitation h = habilitations.stream().filter(x -> x.appareil().equals(appareil)).findFirst()
                .orElseThrow(() -> new HabilitationInvalideException(nomComplet() + " n'est pas habilité sur " + appareil.designation() + "."));
        if (!h.estValide(jour))
            throw new HabilitationInvalideException("L'habilitation de " + nomComplet() + " sur " + appareil.designation()
                    + " n'est pas valide à cette date (" + h.periode() + ").");
    }

    void compterVisite() { compteurVisites++; }
    public int compteurVisites() { return compteurVisites; }
}
