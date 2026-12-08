package io.github.leewyatt.rxcontrols.samples.demo.validation;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * A form of JavaFX controls (text field, combo box, date picker, spinner,
 * check box) declared in FXML, with an {@code RXOverlayPane} as the FXML root.
 * The controller adds the checks in {@code initialize()}; the controls get
 * the validation frames, the hint card and the icons because they are inside
 * the pane.
 */
public class NativeControlsFxmlDemo extends Application {

    private ProjectFormController controller;

    @Override
    public void start(Stage primaryStage) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("project-form.fxml"));
        Parent root = loader.load();
        controller = loader.getController();

        primaryStage.setScene(new Scene(root, 420.0, 560.0));
        primaryStage.setTitle("RXValidator - JavaFX Controls and FXML");
        primaryStage.show();
    }

    @Override
    public void stop() {
        controller.dispose();
    }
}
