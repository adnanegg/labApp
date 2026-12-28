package ma.autovisa.persistance.jdbc;

import ma.autovisa.persistance.CompteurDao;

public class CompteurDaoJdbc extends DaoJdbc implements CompteurDao {
    public CompteurDaoJdbc(SourceConnexions source) { super(source); }

    /** L'UPDATE verrouille la ligne : un second poste attend la fin de la transaction du premier. */
    @Override public long suivant(String nom) {
        return source.executer(() -> {
            modifier("UPDATE compteur SET valeur = valeur + 1 WHERE nom = ?", nom);
            return chercher("SELECT valeur FROM compteur WHERE nom = ?", rs -> rs.getLong(1), nom).orElseThrow();
        });
    }
}
