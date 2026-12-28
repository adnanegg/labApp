package ma.autovisa.ui;

import javafx.scene.Node;

/** Main screen of a role. */
interface RoleScreen {
    Node root();
    /** Reloads the displayed data. Called on opening, on F5 and periodically. */
    void refresh();
}
