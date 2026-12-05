package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Progress reported from a background thread. The download loop calls {@code RXSubject.post} for every chunk,
 * hundreds of thousands of times; {@code post} keeps only the latest value for the FX thread, so the indicator is
 * updated at the pace of the FX thread and never floods it. The busy callback of {@code exhaustMapAsync} disables
 * the button for as long as the download runs.
 */
public class DownloadProgressDemo extends Application {

    private static final int TOTAL_CHUNKS = 200_000;
    private static final int CHUNKS_PER_PAUSE = 100;

    private RXSubscription subscription = RXSubscription.EMPTY;
    private int uiUpdates;

    @Override
    public void start(Stage primaryStage) {
        RXButton downloadButton = new RXButton("Download");
        RXCircularProgressIndicator progressIndicator = new RXCircularProgressIndicator(0.0);
        progressIndicator.setPrefSize(140.0, 140.0);
        // Updates arrive many times a second; a tween per update would only lag behind.
        progressIndicator.setProgressTransitionDuration(Duration.ZERO);
        Label statusLabel = new Label(String.format(Locale.US,
                "The background thread will report progress %,d times.", TOTAL_CHUNKS));
        statusLabel.setWrapText(true);

        RXSubject<Double> progress = RXStreams.subject();

        RXSubscription progressUpdates = progress.subscribe(fraction -> {
            progressIndicator.setProgress(fraction);
            uiUpdates++;
        });

        RXSubscription downloads = RXStreams.events(downloadButton, ActionEvent.ACTION)
                // The mapper only runs for a click that starts a download; the button is disabled while one runs.
                .exhaustMapAsync(event -> {
                    uiUpdates = 0;
                    statusLabel.setText("Downloading...");
                    return CompletableFuture.runAsync(() -> download(progress));
                }, downloadButton::setDisable)
                .subscribe(
                        done -> statusLabel.setText(String.format(Locale.US,
                                "Done. The background thread reported %,d times; the indicator was updated %,d "
                                        + "times.", TOTAL_CHUNKS, uiUpdates)),
                        error -> statusLabel.setText("Download failed: " + error.getMessage()));

        subscription = progressUpdates.and(downloads);

        VBox body = new VBox(16.0, progressIndicator, downloadButton, statusLabel);
        body.setAlignment(Pos.CENTER);
        VBox root = new VBox(DemoSupport.header("Background progress",
                "Click Download and compare the two counts when it ends."), body);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 440.0, 400.0));
        primaryStage.setTitle("RXStreams - Background Progress");
        primaryStage.show();
    }

    // Runs on a background thread.
    private static void download(RXSubject<Double> progress) {
        for (int chunk = 1; chunk <= TOTAL_CHUNKS; chunk++) {
            if (chunk % CHUNKS_PER_PAUSE == 0) {
                DemoSupport.sleep(1, 1);
            }
            progress.post((double) chunk / TOTAL_CHUNKS);
        }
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
