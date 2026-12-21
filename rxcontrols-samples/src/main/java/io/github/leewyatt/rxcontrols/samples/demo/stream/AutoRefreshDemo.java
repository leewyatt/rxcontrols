package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXTransitionLabel;
import io.github.leewyatt.rxcontrols.RXWaveProgressIndicator;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A server load reading that refreshes on a schedule the user picks. {@code switchMap} swaps the trigger stream
 * whenever the mode changes: {@code empty()} for Off, an {@code interval} that starts with an immediate tick for
 * the timed modes. Refresh now is merged in. {@code exhaustMapAsync} skips a trigger that arrives while a request
 * is still running, so a slow answer is never restarted.
 */
public class AutoRefreshDemo extends Application {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private enum Mode {
        OFF, EVERY_SECOND, EVERY_THREE_SECONDS
    }

    private RXSubscription subscription = RXSubscription.EMPTY;
    private int triggers;
    private int requests;

    @Override
    public void start(Stage primaryStage) {
        RXSegmentedControl<Mode> modeControl = new RXSegmentedControl<>(
                RXSegmentedItem.of(Mode.OFF, "Off"),
                RXSegmentedItem.of(Mode.EVERY_SECOND, "Every second"),
                RXSegmentedItem.of(Mode.EVERY_THREE_SECONDS, "Every 3 seconds"));
        RXButton refreshButton = new RXButton("Refresh now");
        HBox controls = new HBox(10.0, modeControl, refreshButton);
        controls.setAlignment(Pos.CENTER_LEFT);

        RXWaveProgressIndicator loadIndicator = new RXWaveProgressIndicator(0.0);
        loadIndicator.setPrefSize(160.0, 160.0);
        Label loadCaption = new Label("Server load");

        RXTransitionLabel updatedLabel = new RXTransitionLabel("Not refreshed yet");
        RXDotPulse busyIndicator = new RXDotPulse();
        busyIndicator.setVisible(false);
        HBox updatedRow = new HBox(10.0, updatedLabel, busyIndicator);
        updatedRow.setAlignment(Pos.CENTER);

        Label countsLabel = new Label("Triggers: 0 · Requests: 0");
        countsLabel.getStyleClass().add("hint");

        VBox reading = new VBox(8.0, loadIndicator, loadCaption, updatedRow, countsLabel);
        reading.setAlignment(Pos.CENTER);

        subscription = RXStreams.values(modeControl.valueProperty(), true)
                .switchMap(AutoRefreshDemo::triggersFor)
                .mergeWith(RXStreams.events(refreshButton, ActionEvent.ACTION).map(event -> 0L))
                .doOnNext(tick -> countsLabel.setText(counts(++triggers, requests)))
                .exhaustMapAsync(tick -> {
                    countsLabel.setText(counts(triggers, ++requests));
                    return loadServerLoad();
                }, busyIndicator::setVisible)
                .subscribe(load -> {
                    loadIndicator.setProgress(load / 100.0);
                    updatedLabel.setText("Updated at " + LocalTime.now().format(TIME_FORMAT));
                });

        VBox root = new VBox(DemoSupport.header("Auto-refresh",
                "A request takes up to 1.5 seconds. With refreshes every second, some triggers arrive while a "
                        + "request is running; they are skipped, so there are fewer requests than triggers."),
                controls, reading);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 460.0, 480.0));
        primaryStage.setTitle("RXStreams - Auto-refresh");
        primaryStage.show();
    }

    private static RXObservableStream<Long> triggersFor(Mode mode) {
        if (mode == null) {
            return RXStreams.empty();
        }
        return switch (mode) {
            case OFF -> RXStreams.empty();
            case EVERY_SECOND -> RXStreams.interval(Duration.seconds(1)).startWith(0L);
            case EVERY_THREE_SECONDS -> RXStreams.interval(Duration.seconds(3)).startWith(0L);
        };
    }

    private static String counts(int triggers, int requests) {
        return "Triggers: " + triggers + " · Requests: " + requests;
    }

    private static CompletableFuture<Integer> loadServerLoad() {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(200, 1500);
            return ThreadLocalRandom.current().nextInt(5, 95);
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
