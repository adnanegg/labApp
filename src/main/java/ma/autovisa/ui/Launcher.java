package ma.autovisa.ui;

import javafx.application.Application;

/** Entry point separate from the Application class, so that a single jar can be launched. */
public final class Launcher {
    private Launcher() { }
    public static void main(String[] args) { Application.launch(AutoVisaApp.class, args); }
}
