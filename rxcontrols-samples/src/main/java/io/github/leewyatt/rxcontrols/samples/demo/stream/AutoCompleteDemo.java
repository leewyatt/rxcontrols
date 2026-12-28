package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXAutoCompletion;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.event.RXAutoCompleteEvent;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Suggestions fetched from a slow directory while typing. {@code switchMapAsync} waits for a typing pause and
 * drops the answer to an outdated text; {@code cancelOn} drops the lookup in progress when Esc is pressed or a
 * suggestion is chosen. Turn the switch off to see why that matters: the lookup started by the chosen text then
 * comes back and opens the popup again.
 */
public class AutoCompleteDemo extends Application {

    private static final Duration TYPING_PAUSE = Duration.millis(300);
    private static final String HINT = "Type a few letters, then press Esc or choose a suggestion.";
    private static final List<String> DIRECTORY = List.of(
            "Ann Smith", "Anna Li", "Annette Brown", "Andrew Wang", "Bob Chen", "Bonnie Zhang", "Carl Jones",
            "Carla Diaz", "Li Wei", "Lisa Wong", "Wang Fang", "Wendy Liu");

    private RXSubscription subscription = RXSubscription.EMPTY;
    private RXAutoCompletion<String> completion;
    private int lookupsSent;

    @Override
    public void start(Stage primaryStage) {
        RXCircularProgressIndicator busyIndicator = new RXCircularProgressIndicator(-1);
        busyIndicator.getStyleClass().add("busy-indicator");
        RXSizing.lockToPrefSize(busyIndicator);
        busyIndicator.setVisible(false);

        RXTextField recipientField = new RXTextField();
        recipientField.setPromptText("Recipient, for example an, li or w");
        recipientField.setTrailing(busyIndicator);

        completion = RXAutoCompletion.bind(recipientField);
        // The directory has already filtered the names; show them as they come.
        completion.setFilterFactory(RXAutoCompletion.acceptAll());

        RXSwitchButton cancelSwitch = new RXSwitchButton("Cancel the lookup on Esc or when a suggestion is chosen");
        cancelSwitch.setSelected(true);

        Label lookupLabel = new Label("Lookups sent: 0");
        Label statusLabel = new Label(HINT);
        statusLabel.getStyleClass().add("hint");

        RXObservableStream<String> escapes = RXStreams.events(recipientField, KeyEvent.KEY_PRESSED)
                .filter(event -> event.getCode() == KeyCode.ESCAPE)
                .map(event -> "Esc pressed");
        // The chosen text is written into the field before this event, so the lookup that text starts is
        // already waiting and the signal drops it.
        RXObservableStream<String> choices = RXStreams.events(recipientField, RXAutoCompleteEvent.COMPLETED)
                .map(event -> "Chose " + event.getCompletion());
        RXObservableStream<String> dismissals = RXStreams.merge(escapes, choices);

        RXSubscription lookups = RXStreams.values(recipientField.textProperty())
                // The suggestions on screen belong to the previous text; clearing them also closes the popup.
                .doOnNext(text -> completion.getSuggestions().clear())
                .switchMapAsync(TYPING_PAUSE, text -> {
                    if (text.isBlank()) {
                        return CompletableFuture.completedFuture(List.<String>of());
                    }
                    lookupLabel.setText("Lookups sent: " + ++lookupsSent);
                    return findRecipients(text);
                }, busyIndicator::setVisible)
                // A signal is an ordinary stream: this one passes only while the switch is on.
                .cancelOn(dismissals.filter(reason -> cancelSwitch.isSelected()))
                .subscribe(
                        names -> {
                            completion.getSuggestions().setAll(names);
                            completion.showSuggestions();
                            statusLabel.setText(recipientField.getText().isBlank()
                                    ? HINT : names.size() + " suggestions");
                        },
                        error -> statusLabel.setText("Lookup failed: " + error.getMessage()));

        RXSubscription reasons = dismissals.subscribe(reason -> statusLabel.setText(cancelSwitch.isSelected()
                ? reason + ": a lookup in progress is dropped"
                : reason + ": cancelOn is off, a lookup in progress carries on"));
        subscription = lookups.and(reasons);

        VBox root = new VBox(DemoSupport.header("Auto-complete with cancellation",
                "Each pause in typing sends one lookup to a slow directory; typing on drops the outdated answer."),
                recipientField, cancelSwitch, lookupLabel, statusLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 480.0, 360.0));
        primaryStage.setTitle("RXStreams - Auto-complete");
        primaryStage.show();
    }

    private static CompletableFuture<List<String>> findRecipients(String text) {
        String query = text.trim().toLowerCase(Locale.ROOT);
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(400, 900);
            return DIRECTORY.stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).contains(query))
                    .toList();
        });
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
        completion.dispose();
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
