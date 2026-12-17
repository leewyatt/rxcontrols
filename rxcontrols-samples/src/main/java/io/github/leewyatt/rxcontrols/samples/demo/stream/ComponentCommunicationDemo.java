package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.utils.stream.RXEmitter;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The file browser sends a {@code FileOpened} event through an {@link RXSubject} local to this window.
 * The preview and history subscribe independently, so pausing history leaves the preview running.
 * All files live in memory.
 */
public class ComponentCommunicationDemo extends Application {

    private record FileOpened(int number, String name, String content) {

        String caption() {
            return "#" + number + "   " + name;
        }
    }

    @Override
    public void start(Stage primaryStage) {
        RXSubject<FileOpened> opened = RXStreams.subject();
        FileBrowser browser = new FileBrowser(opened);
        FilePreview preview = new FilePreview();
        OpenHistory history = new OpenHistory(opened);

        RXSubscription previewing = opened.subscribe(preview::showFile);
        primaryStage.setOnHidden(event -> {
            previewing.unsubscribe();
            history.stopRecording();
        });

        HBox.setHgrow(preview, Priority.ALWAYS);
        VBox.setVgrow(history, Priority.ALWAYS);
        VBox root = new VBox(DemoSupport.header("Component communication",
                "Opening a file sends one event through RXSubject to the preview and history. Turn off Record history"
                        + " for one click, then turn it back on. The next history entry skips a number."),
                new HBox(16.0, browser, preview), history);
        root.getStyleClass().add("stream-demo");
        primaryStage.setScene(DemoSupport.scene(root, 580.0, 440.0));
        primaryStage.setTitle("RXStreams - Component Communication");
        primaryStage.show();
    }

    // ==================== Publisher ====================

    private static final class FileBrowser extends VBox {

        private int number;

        FileBrowser(RXEmitter<FileOpened> opened) {
            super(8.0);
            getChildren().addAll(
                    fileButton(opened, "Route.txt",
                            "Start at Pine Lake.\nFollow the blue trail to the ridge.\nReturn along the river."),
                    fileButton(opened, "Kit.txt", "Water and lunch\nRain jacket\nMap and compass"),
                    fileButton(opened, "Plan.txt",
                            "08:00   Meet at the station\n09:30   Reach the lake\n12:00   Lunch on the ridge"));
        }

        private RXButton fileButton(RXEmitter<FileOpened> opened, String name, String content) {
            RXButton button = new RXButton(name);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(event -> opened.emit(new FileOpened(++number, name, content)));
            return button;
        }
    }

    // ==================== Subscribers ====================

    private static final class FilePreview extends VBox {

        private final Label title = new Label("File preview");
        private final Label content = new Label("Choose a file to read it here.");

        FilePreview() {
            getStyleClass().add("result-card");
            title.getStyleClass().add("title");
            content.setWrapText(true);
            content.setMinHeight(Region.USE_PREF_SIZE);
            getChildren().addAll(title, content);
        }

        void showFile(FileOpened file) {
            title.setText(file.caption());
            content.setText(file.content());
        }
    }

    private static final class OpenHistory extends VBox {

        private final RXListView<String> entries = new RXListView<>();
        private RXSubscription recording;

        OpenHistory(RXObservableStream<FileOpened> opened) {
            super(8.0);
            RXCheckBox recordHistory = new RXCheckBox("Record history");
            recordHistory.setSelected(true);
            recording = opened.subscribe(this::addEntry);
            recordHistory.setOnAction(event -> {
                if (recordHistory.isSelected()) {
                    recording = opened.subscribe(this::addEntry);
                } else {
                    stopRecording();
                }
            });

            entries.setPlaceholder(new Label("No files recorded yet"));
            VBox.setVgrow(entries, Priority.ALWAYS);
            getChildren().addAll(recordHistory, entries);
        }

        private void addEntry(FileOpened file) {
            entries.getItems().add(0, file.caption());
            entries.scrollTo(0);
        }

        void stopRecording() {
            recording.unsubscribe();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
