package ma.autovisa.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.autovisa.persistance.ResumeDossier;

/** Dossiers du jour, indexés par numéro : en retrouver un ne demande pas de parcourir la journée. */
public class JourneeDossiers {
    private final Map<Long, ResumeDossier> parNumero = new HashMap<>();

    public JourneeDossiers(List<ResumeDossier> dossiers) { dossiers.forEach(d -> parNumero.put(d.numero(), d)); }

    public Optional<ResumeDossier> trouver(long numero) { return Optional.ofNullable(parNumero.get(numero)); }
    public List<ResumeDossier> trier(TriDossiers tri) { return parNumero.values().stream().sorted(tri.ordre()).toList(); }
}
