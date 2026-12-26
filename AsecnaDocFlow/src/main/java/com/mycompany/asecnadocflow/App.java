package com.mycompany.asecnadocflow;

import com.mycompany.asecnadocflow.util.Task.MemoryManager;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import com.mycompany.asecnadocflow.util.Task.SingleInstanceManager;
import com.mycompany.asecnadocflow.service.ocr.OcrSubprocessRunner;
import io.github.palexdev.materialfx.theming.JavaFXThemes;
import io.github.palexdev.materialfx.theming.MaterialFXStylesheets;
import io.github.palexdev.materialfx.theming.UserAgentBuilder;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class App extends Application {

    private static Scene scene;

    @Override
    public void start(Stage stage) throws IOException {
        if (!SingleInstanceManager.acquerirVerrou(stage)) {
            javafx.application.Platform.exit();
            System.exit(0);
            return;
        }
        UserAgentBuilder.builder()
                .themes(JavaFXThemes.MODENA)
                .themes(MaterialFXStylesheets.forAssemble(true))
                .setDeploy(true)
                .setResolveAssets(true)
                .build()
                .setGlobal();

        scene = new Scene(loadFXML("main-layout"), 1280, 664);
        stage.setTitle("Asecna DocFlow");
        stage.setMinWidth(1024.0);
        stage.setMinHeight(664.0);
        stage.setScene(scene);
        stage.show();

        Thread.ofVirtual()
                .name("ASECNA-TempCleanup")
                .start(MemoryManager::nettoyerFichiersTemporairesAnciens);
    }

    static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(
                App.class.getResource("/com/mycompany/asecnadocflow/views/" + fxml + ".fxml")
        );
        return fxmlLoader.load();
    }

    public static void main(String[] args) {
        launch();
    }

   @Override
    public void stop() {
        OcrSubprocessRunner.annulerEnCours();
        TaskExecutorManager.shutdownAll();
        MemoryManager.libererApresTacheLourde();
        SingleInstanceManager.libererVerrou();
    }
}