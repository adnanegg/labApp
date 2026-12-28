package ma.autovisa.domaine;

/** Les trois seuls verdicts prévus par la réglementation. */
public enum Verdict {
    FAVORABLE("Favorable"), DEFAVORABLE("Défavorable"), CONTRE_VISITE("Soumis à contre-visite");

    private final String libelle;
    Verdict(String libelle) { this.libelle = libelle; }
    @Override public String toString() { return libelle; }
}
