package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Why "latest wins" matters. Three requests with random response times are sent in quick succession.
 * {@code flatMapAsync} shows every answer as it arrives, so it ends on whichever answer arrives last;
 * {@code switchMapAsync} drops the answers to replaced requests and always ends on the answer to the last request.
 * Both pipelines wait for the same responses, so any difference comes from the operator alone.
 */
public class RaceConditionDemo extends Application {

    private static final List<String> QUERIES = List.of("A", "B", "C");

    private record Answer(String query, long millis) {

        @Override
        public String toString() {
            return "Answer for " + query + " (" + millis + " ms)";
        }
    }

    // One response per request, shared by both pipelines.
    private record Request(String query, CompletableFuture<Answer> response) {

        // switchMapAsync cancels the future of a replaced request; a copy keeps that from reaching the other
        // pipeline.
        CompletableFuture<Answer> copy() {
            return response.thenApply(answer -> answer);
        }
    }

    private RXSubscription subscription = RXSubscription.EMPTY;
    private String latestQuery;

    @Override
    public void start(Stage primaryStage) {
        RXButton sendButton = new RXButton("Send A, B and C in quick succession");

        Label everyAnswer = new Label("Waiting...");
        Label latestAnswer = new Label("Waiting...");
        HBox results = new HBox(12.0,
                resultCard("flatMapAsync", "shows every answer as it arrives", everyAnswer),
                resultCard("switchMapAsync", "shows the answer to the last request only", latestAnswer));

        RXListView<String> arrivals = new RXListView<>();
        VBox.setVgrow(arrivals, Priority.ALWAYS);

        RXSubject<Request> requests = RXStreams.subject();
        RXSubscription all = requests
                .flatMapAsync(Request::copy)
                .subscribe(answer -> {
                    everyAnswer.setText(answer.query().equals(latestQuery)
                            ? answer.toString()
                            : answer + ", outdated");
                    log(arrivals, "Arrived: " + answer);
                });
        RXSubscription latest = requests
                .switchMapAsync(Request::copy)
                .subscribe(answer -> latestAnswer.setText(answer.toString()));
        subscription = all.and(latest);

        sendButton.setOnAction(event -> {
            log(arrivals, "Sent A, B and C");
            for (String query : QUERIES) {
                latestQuery = query;
                requests.emit(new Request(query, search(query)));
            }
        });

        Label arrivalsTitle = new Label("Order of arrival");
        arrivalsTitle.getStyleClass().add("hint");
        VBox root = new VBox(DemoSupport.header("Race condition",
                "Click a few times and compare where the two cards end up."),
                sendButton, results, arrivalsTitle, arrivals);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 560.0, 520.0));
        primaryStage.setTitle("RXStreams - Race Condition");
        primaryStage.show();
    }

    private static VBox resultCard(String operator, String description, Label answer) {
        Label title = new Label(operator);
        title.getStyleClass().add("title");
        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("hint");
        descriptionLabel.setWrapText(true);
        VBox card = new VBox(title, descriptionLabel, answer);
        card.getStyleClass().add("result-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private static void log(RXListView<String> arrivals, String line) {
        arrivals.getItems().add(line);
        arrivals.scrollTo(arrivals.getItems().size() - 1);
    }

    private static CompletableFuture<Answer> search(String query) {
        return CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            DemoSupport.sleep(100, 800);
            return new Answer(query, (System.nanoTime() - start) / 1_000_000);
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
