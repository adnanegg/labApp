package ma.autovisa.ihm;

import javafx.scene.Node;

/** Écran principal d'un rôle. */
interface Ecran {
    Node racine();
    /** Relit les données affichées. Appelée à l'ouverture, sur F5 et périodiquement. */
    void actualiser();
}
