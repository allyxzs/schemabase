package com.schemabase;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Classe principal do SchemaBase. Sem argumentos abre a janela JavaFX;
 * com argumentos roda a CLI (demo, ddl, migrate, er, html, validate, import).
 */
public class App extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        Parent root = new FXMLLoader(App.class.getResource("/main.fxml")).load();
        Scene scene = new Scene(root, 1400, 900);
        stage.setTitle("SchemaBase — planta do banco de dados");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        Launcher.main(args);
    }
}
