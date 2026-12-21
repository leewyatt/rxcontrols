package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTimelineItem;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A to-do list that saves itself. {@code fromFuture} loads the list; {@code snapshots} turns every edit into a
 * copy of the list, {@code debounce} waits for a pause in editing, and {@code exhaustMapLatestAsync} never runs
 * two saves at once: edits made during a save are saved together, right after it, from the latest copy.
 */
public class AutoSaveDemo extends Application {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_LOG_ENTRIES = 20;

    private record SaveResult(List<String> items, RXTimelineItem logEntry) {
    }

    private final ObservableList<String> items = FXCollections.observableArrayList();
    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        RXTextField itemField = new RXTextField();
        itemField.setPromptText("New to-do");
        HBox.setHgrow(itemField, Priority.ALWAYS);
        RXButton addButton = new RXButton("Add");
        RXButton removeButton = new RXButton("Remove selected");
        HBox editor = new HBox(8.0, itemField, addButton, removeButton);
        editor.setAlignment(Pos.CENTER_LEFT);
        editor.setDisable(true);

        RXListView<String> listView = new RXListView<>(items);
        listView.setPlaceholder(new RXPlaceholder("Nothing to do"));
        RXStatePane listPane = new RXStatePane();
        listPane.setContent(listView);
        listPane.setLoadingText("Loading...");
        listPane.showLoading();
        VBox.setVgrow(listPane, Priority.ALWAYS);

        RXDotPulse savingIndicator = new RXDotPulse();
        savingIndicator.setVisible(false);
        Label saveLabel = new Label();
        HBox status = new HBox(10.0, saveLabel, savingIndicator);
        status.setAlignment(Pos.CENTER_LEFT);

        RXTimelineView saveLog = new RXTimelineView();
        saveLog.setReverse(true);
        ScrollPane logScroller = new ScrollPane(saveLog);
        logScroller.setFitToWidth(true);
        VBox.setVgrow(logScroller, Priority.ALWAYS);

        itemField.setOnAction(event -> addItem(itemField));
        addButton.setOnAction(event -> addItem(itemField));
        removeButton.setOnAction(event -> {
            int index = listView.getSelectionModel().getSelectedIndex();
            if (index >= 0) {
                items.remove(index);
            }
        });

        // Saving starts after loading: the loaded items are not an edit, and the editor stays disabled until
        // then so that the loaded items cannot overwrite an edit.
        subscription = RXStreams.fromFuture(loadItems()).subscribe(loaded -> {
            items.setAll(loaded);
            listPane.hideLoading();
            editor.setDisable(false);
            saveLabel.setText("No changes yet");
            subscription = subscription.and(RXStreams.snapshots(items)
                    .doOnNext(snapshot -> saveLabel.setText("Unsaved changes..."))
                    .debounce(Duration.millis(500))
                    .exhaustMapLatestAsync(snapshot -> {
                        RXTimelineItem entry = logEntry(saveLog, "Saving " + snapshot.size() + " items...");
                        return saveItems(snapshot).thenApply(saved -> new SaveResult(saved, entry));
                    }, savingIndicator::setVisible)
                    .subscribe(result -> {
                        result.logEntry().setTitle("Saved " + result.items().size() + " items");
                        result.logEntry().setType(RXTimelineItem.Type.SUCCESS);
                        // A newer edit may be waiting, so compare with what the list holds now.
                        saveLabel.setText(result.items().equals(items) ? "All changes saved" : "Unsaved changes...");
                    }));
        });

        VBox left = new VBox(10.0, editor, listPane, status);
        HBox.setHgrow(left, Priority.ALWAYS);
        Label logTitle = new Label("Save log");
        logTitle.getStyleClass().add("hint");
        VBox right = new VBox(10.0, logTitle, logScroller);
        right.setPrefWidth(240.0);
        HBox body = new HBox(16.0, left, right);
        VBox.setVgrow(body, Priority.ALWAYS);

        VBox root = new VBox(DemoSupport.header("Auto-save",
                "Edit the list: each pause in editing saves it. A save takes about two seconds; edits made "
                        + "meanwhile are saved together right after it."),
                body);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 760.0, 480.0));
        primaryStage.setTitle("RXStreams - Auto-save");
        primaryStage.show();
    }

    private void addItem(RXTextField itemField) {
        String text = itemField.getText().trim();
        if (!text.isEmpty()) {
            items.add(text);
            itemField.clear();
        }
    }

    private static RXTimelineItem logEntry(RXTimelineView saveLog, String title) {
        RXTimelineItem entry = new RXTimelineItem(title, LocalTime.now().format(TIME_FORMAT));
        entry.setType(RXTimelineItem.Type.INFO);
        saveLog.getItems().add(entry);
        if (saveLog.getItems().size() > MAX_LOG_ENTRIES) {
            saveLog.getItems().remove(0);
        }
        return entry;
    }

    private static CompletableFuture<List<String>> loadItems() {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(600, 1000);
            return List.of("Answer email", "Review pull request", "Prepare weekly meeting");
        });
    }

    private static CompletableFuture<List<String>> saveItems(List<String> snapshot) {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(1500, 2500);
            return snapshot;
        });
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
    }

    /**
     * Launches the demo.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
