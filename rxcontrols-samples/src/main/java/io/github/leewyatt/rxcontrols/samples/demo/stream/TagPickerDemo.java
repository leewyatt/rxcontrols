package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXSkeleton;
import io.github.leewyatt.rxcontrols.RXSkeletonPane;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import javafx.collections.SetChangeListener;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/**
 * Tags loaded from a server and picked as chips. {@code fromFuture} turns the load into a stream; skeletons stand
 * in for the chips until it delivers. The picked tags live in an {@code ObservableSet}, for which RXStreams has no
 * ready-made source: {@code create} adapts its {@code SetChangeListener}, and the summary below the chips is
 * debounced from that stream.
 */
public class TagPickerDemo extends Application {

    private static final double[] SKELETON_WIDTHS = {64.0, 88.0, 72.0, 96.0, 60.0, 80.0, 70.0};

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        ObservableSet<String> selectedTags = FXCollections.observableSet();

        RXFlowPane skeletons = new RXFlowPane(8.0, 8.0);
        for (double width : SKELETON_WIDTHS) {
            RXSkeleton skeleton = new RXSkeleton();
            skeleton.setPrefSize(width, 32.0);
            skeleton.setMaxSize(width, 32.0);
            skeleton.setRectangleRadius(16.0);
            skeletons.getChildren().add(skeleton);
        }
        RXFlowPane chips = new RXFlowPane(8.0, 8.0);
        RXSkeletonPane tagPane = new RXSkeletonPane(skeletons, chips, true);

        Label summaryLabel = new Label("No tags selected");
        summaryLabel.setWrapText(true);

        RXSubscription load = RXStreams.fromFuture(loadTags()).subscribe(tags -> {
            for (String tag : tags) {
                chips.getChildren().add(createChip(tag, selectedTags));
            }
            tagPane.setLoading(false);
        });

        RXSubscription summary = selectionsOf(selectedTags)
                .debounce(Duration.millis(300))
                .map(selection -> selection.isEmpty()
                        ? "No tags selected"
                        : selection.size() + " selected: " + String.join(", ", selection))
                .subscribe(summaryLabel::setText);

        subscription = load.and(summary);

        VBox root = new VBox(DemoSupport.header("Tag picker",
                "Pick a few tags. The summary updates once you pause for a moment."),
                tagPane, summaryLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 440.0, 280.0));
        primaryStage.setTitle("RXStreams - Tag Picker");
        primaryStage.show();
    }

    private static RXObservableStream<Set<String>> selectionsOf(ObservableSet<String> tags) {
        return RXStreams.create(emitter -> {
            SetChangeListener<String> listener = change -> emitter.emit(new TreeSet<>(tags));
            tags.addListener(listener);
            return () -> tags.removeListener(listener);
        });
    }

    private static RXChip createChip(String tag, ObservableSet<String> selectedTags) {
        RXChip chip = new RXChip(tag);
        chip.setSelectable(true);
        chip.selectedProperty().addListener((observable, wasSelected, selected) -> {
            if (selected) {
                selectedTags.add(tag);
            } else {
                selectedTags.remove(tag);
            }
        });
        return chip;
    }

    private static CompletableFuture<List<String>> loadTags() {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(800, 1200);
            return List.of("Work", "Study", "Family", "Travel", "Reading", "Sports", "Music", "Cooking");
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
