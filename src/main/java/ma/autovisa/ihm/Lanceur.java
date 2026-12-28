package ma.autovisa.ihm;

import javafx.application.Application;

/** Point d'entrée distinct de la classe Application, pour pouvoir lancer un jar unique. */
public final class Lanceur {
    private Lanceur() { }
    public static void main(String[] args) { Application.launch(AutoVisaApp.class, args); }
}
