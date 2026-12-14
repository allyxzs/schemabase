package com.schemabase;

import com.schemabase.cli.Cli;
import javafx.application.Application;

/**
 * Ponto de entrada do SchemaBase. Fica separado de {@link App} porque o
 * lançador do JavaFX intercepta classes que estendem {@code Application}
 * e tentaria abrir a janela mesmo para comandos de CLI.
 */
public final class Launcher {

    private Launcher() { }

    public static void main(String[] args) {
        if (args.length > 0) {
            System.exit(Cli.run(args, System.out, System.err));
        }
        Application.launch(App.class, args);
    }
}
