package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.application.Application;
import javafx.beans.InvalidationListener;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Minimal {@link RXFileUploadView} demo: an import dialog that takes one CSV file by drag
 * and drop, from the file dialog or by paste. There is no upload handler, so the
 * control only takes the file; the application would read it on Import. The full
 * property panel lives in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXFileUploadViewShowcase}.
 */
public class RXFileUploadViewDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setMaxFiles(1);
        upload.setMaxFileSize(10_000_000L);
        upload.getAcceptedExtensions().add("csv");

        Label status = new Label("Choose the file with your contacts.");
        status.setWrapText(true);
        Button importButton = new Button("Import");
        importButton.setDisable(true);
        importButton.setOnAction(event ->
                status.setText("Your application would read " + upload.getItems().get(0).getName() + " now."));
        upload.getItems().addListener((InvalidationListener) observable -> {
            boolean empty = upload.getItems().isEmpty();
            importButton.setDisable(empty);
            if (empty) {
                status.setText("Choose the file with your contacts.");
            } else {
                RXFileItem item = upload.getItems().get(0);
                status.setText(item.getName() + ", " + RXFormat.fileSize(item.getSize()));
            }
        });

        Label note = new Label("This demo does not read or send the file.");

        VBox root = new VBox(16.0, upload, status, importButton, note);
        root.setPadding(new Insets(24.0));
        primaryStage.setScene(new Scene(root, 420.0, 340.0));
        primaryStage.setTitle("RXFileUploadView Demo");
        primaryStage.show();
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
