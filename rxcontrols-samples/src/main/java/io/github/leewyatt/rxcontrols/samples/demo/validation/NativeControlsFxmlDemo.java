package io.github.leewyatt.rxcontrols.samples.demo.validation;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Loads an FXML form built with standard JavaFX controls: a text field, combo box,
 * date picker, spinner and check box. The root of the FXML document is an {@code RXOverlayPane}.
 *
 * <p>{@link ProjectFormController} installs the checks in its {@code initialize()} method.
 * This application loads the FXML and asks the controller to release the validator
 * when the window closes.</p>
 *
 * <p>The overlay pane hosts the hint card and field icons. It also supplies the library
 * stylesheet so that standard JavaFX controls can display their validation borders.</p>
 */
public class NativeControlsFxmlDemo extends Application {

    private ProjectFormController controller;

    @Override
    public void start(Stage primaryStage) throws IOException {
        // FXMLLoader creates the controller, injects its @FXML fields and then calls
        // initialize(), where the controller sets up the validator.
        FXMLLoader loader = new FXMLLoader(getClass().getResource("project-form.fxml"));
        Parent root = loader.load();
        controller = loader.getController();

        primaryStage.setScene(new Scene(root, 420.0, 560.0));
        primaryStage.setTitle("RXValidator - JavaFX Controls and FXML");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // Release the feedback and validator when the window closes.
        controller.dispose();
    }
}
