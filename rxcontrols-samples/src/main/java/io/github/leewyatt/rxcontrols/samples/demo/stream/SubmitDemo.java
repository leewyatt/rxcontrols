package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.concurrent.CompletableFuture;

/**
 * A button that cannot submit twice. While an order is being placed, {@code exhaustMapAsync} ignores further
 * clicks: it goes by whether the request has finished, not by a guessed time window. Its busy callback shows the
 * dots for exactly as long as the request runs. The button stays enabled on purpose, so that the ignored clicks
 * can be counted.
 */
public class SubmitDemo extends Application {

    private static final double FAILURE_RATE = 0.3;
    private static final int FIRST_ORDER_NUMBER = 1041;

    private RXSubscription subscription = RXSubscription.EMPTY;
    private int clicks;
    private int requests;

    @Override
    public void start(Stage primaryStage) {
        Label orderTitle = new Label("2 × Coffee beans, 1 kg");
        orderTitle.getStyleClass().add("title");
        Label orderTotal = new Label("Total: $48.00");
        VBox order = new VBox(orderTitle, orderTotal);
        order.getStyleClass().add("result-card");

        RXButton placeButton = new RXButton("Place order");
        RXDotPulse busyIndicator = new RXDotPulse();
        busyIndicator.setVisible(false);
        HBox actions = new HBox(12.0, placeButton, busyIndicator);
        actions.setAlignment(Pos.CENTER_LEFT);

        Label clickLabel = new Label("Clicks: 0");
        Label requestLabel = new Label("Requests sent: 0");

        VBox root = new VBox(DemoSupport.header("Submit once",
                "Click Place order several times in a row. Placing an order takes about two seconds, and about "
                        + "one in three fails on purpose."),
                order, actions, clickLabel, requestLabel);
        root.getStyleClass().add("stream-demo");

        subscription = RXStreams.events(placeButton, ActionEvent.ACTION)
                .doOnNext(event -> clickLabel.setText("Clicks: " + ++clicks))
                .exhaustMapAsync(event -> {
                    requestLabel.setText("Requests sent: " + ++requests);
                    return placeOrder(FIRST_ORDER_NUMBER + requests);
                }, busyIndicator::setVisible)
                .subscribe(
                        orderNumber -> RXSnackbars.success(root, "Order #" + orderNumber + " placed"),
                        error -> RXSnackbars.error(root, "Could not place the order: " + error.getMessage()));

        primaryStage.setScene(DemoSupport.scene(new RXOverlayPane(root), 440.0, 380.0));
        primaryStage.setTitle("RXStreams - Submit Once");
        primaryStage.show();
    }

    private static CompletableFuture<Integer> placeOrder(int orderNumber) {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(1500, 2500);
            if (DemoSupport.fails(FAILURE_RATE)) {
                throw new IllegalStateException("the server is busy. (Simulated failure)");
            }
            return orderNumber;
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
