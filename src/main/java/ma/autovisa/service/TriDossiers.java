package ma.autovisa.service;

import java.util.Comparator;
import ma.autovisa.persistance.ResumeDossier;

/** Ordres proposés pour la liste du jour. */
public enum TriDossiers {
    HEURE("Heure d'arrivée", Comparator.comparing(ResumeDossier::ouverture)),
    IMMATRICULATION("Immatriculation", Comparator.comparing(ResumeDossier::immatriculation)),
    INSPECTEUR("Inspecteur", Comparator.comparing(ResumeDossier::inspecteur));

    private final String libelle;
    private final Comparator<ResumeDossier> ordre;

    TriDossiers(String libelle, Comparator<ResumeDossier> ordre) {
        this.libelle = libelle;
        this.ordre = ordre.thenComparing(ResumeDossier::numero);
    }

    public Comparator<ResumeDossier> ordre() { return ordre; }
    @Override public String toString() { return libelle; }
}
