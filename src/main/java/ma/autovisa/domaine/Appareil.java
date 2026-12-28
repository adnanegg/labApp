package ma.autovisa.domaine;

import java.time.LocalDate;

/** Fiche d'inventaire d'un appareil. Elle vit indépendamment des dossiers où il a servi. */
public record Appareil(int id, String numeroSerie, String designation, String codePilote, LocalDate finEtalonnage) {

    public boolean etalonnageValide(LocalDate jour) { return !jour.isAfter(finEtalonnage); }

    @Override public boolean equals(Object o) { return o instanceof Appareil a && a.id == id; }
    @Override public int hashCode() { return Integer.hashCode(id); }
    @Override public String toString() { return designation; }
}
