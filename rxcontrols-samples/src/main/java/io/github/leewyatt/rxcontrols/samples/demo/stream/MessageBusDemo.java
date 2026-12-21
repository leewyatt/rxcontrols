package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * A small message bus: one {@code RXSubject} with two independent subscribers. One logs every message; the other
 * keeps only the urgent ones, debounces a burst of them into one alert and shows it as a snackbar.
 * {@code emitError} sends a failure to both. The subject stays usable afterwards, because an error does not end a
 * stream.
 */
public class MessageBusDemo extends Application {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private record Message(String text, boolean urgent) {
    }

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        RXSubject<Message> messages = RXStreams.subject();

        RXTextField messageField = new RXTextField();
        messageField.setPromptText("Message");
        HBox.setHgrow(messageField, Priority.ALWAYS);
        RXButton sendButton = new RXButton("Send");
        RXButton urgentButton = new RXButton("Send as urgent");
        RXButton failButton = new RXButton("Simulate failure");
        HBox composer = new HBox(8.0, messageField, sendButton, urgentButton, failButton);
        composer.setAlignment(Pos.CENTER_LEFT);

        RXListView<String> logView = new RXListView<>();
        VBox.setVgrow(logView, Priority.ALWAYS);
        Label logTitle = new Label("Message log");
        logTitle.getStyleClass().add("hint");

        VBox root = new VBox(DemoSupport.header("Message bus",
                "Send a few messages, some of them urgent. Several urgent messages sent in quick succession "
                        + "raise one alert."),
                composer, logTitle, logView);
        root.getStyleClass().add("stream-demo");

        RXSubscription log = messages.subscribe(
                message -> log(logView, (message.urgent() ? "URGENT  " : "") + message.text()),
                error -> log(logView, "Failure: " + error.getMessage()));
        RXSubscription alerts = messages
                .filter(Message::urgent)
                .debounce(Duration.millis(100))
                .subscribe(
                        message -> RXSnackbars.warning(root, message.text()),
                        error -> RXSnackbars.error(root, "The message channel failed: " + error.getMessage()));
        subscription = log.and(alerts);

        messageField.setOnAction(event -> send(messages, messageField, false));
        sendButton.setOnAction(event -> send(messages, messageField, false));
        urgentButton.setOnAction(event -> send(messages, messageField, true));
        failButton.setOnAction(event -> messages.emitError(new IllegalStateException("Connection lost")));

        primaryStage.setScene(DemoSupport.scene(new RXOverlayPane(root), 620.0, 440.0));
        primaryStage.setTitle("RXStreams - Message Bus");
        primaryStage.show();
    }

    private static void send(RXSubject<Message> messages, RXTextField field, boolean urgent) {
        String text = field.getText().trim();
        if (!text.isEmpty()) {
            messages.emit(new Message(text, urgent));
            field.clear();
        }
    }

    private static void log(RXListView<String> logView, String line) {
        logView.getItems().add(LocalTime.now().format(TIME_FORMAT) + "  " + line);
        logView.scrollTo(logView.getItems().size() - 1);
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
