package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * The two kinds of throttling. {@code throttle} passes the first event of a window and drops the rest, which
 * suits a button. {@code throttleLatest} also delivers the last value of a window, which suits a slider: the
 * handler runs at a limited rate, yet always ends up with the final position.
 */
public class ThrottleDemo extends Application {

    private RXSubscription subscription = RXSubscription.EMPTY;
    private int clicks;
    private int handledClicks;
    private int sliderChanges;
    private int handledChanges;

    @Override
    public void start(Stage primaryStage) {
        Label buttonTitle = new Label("throttle: at most one refresh per second");
        buttonTitle.getStyleClass().add("title");
        RXButton refreshButton = new RXButton("Refresh");
        Label clickLabel = new Label("Clicks: 0 · Refreshes: 0");

        Label sliderTitle = new Label("throttleLatest: at most one update per 200 ms, never missing the last");
        sliderTitle.getStyleClass().add("title");
        sliderTitle.setWrapText(true);
        RXSlider slider = new RXSlider(0.0, 100.0, 50.0);
        Label sliderLabel = new Label("Slider changes: 0 · Updates: 0 · Value: 50");

        RXSubscription refreshes = RXStreams.events(refreshButton, ActionEvent.ACTION)
                .doOnNext(event -> clickLabel.setText(clickText(++clicks, handledClicks)))
                .throttle(Duration.seconds(1))
                .subscribe(event -> clickLabel.setText(clickText(clicks, ++handledClicks)));

        RXSubscription updates = RXStreams.values(slider.valueProperty())
                .doOnNext(value -> sliderChanges++)
                .throttleLatest(Duration.millis(200))
                .subscribe(value -> sliderLabel.setText("Slider changes: " + sliderChanges + " · Updates: "
                        + ++handledChanges + " · Value: " + Math.round(value.doubleValue())));

        subscription = refreshes.and(updates);

        VBox root = new VBox(DemoSupport.header("Throttling",
                "Click Refresh rapidly, then drag the slider quickly and compare the counts."),
                buttonTitle, refreshButton, clickLabel, new Separator(), sliderTitle, slider, sliderLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 480.0, 400.0));
        primaryStage.setTitle("RXStreams - Throttling");
        primaryStage.show();
    }

    private static String clickText(int clicks, int refreshes) {
        return "Clicks: " + clicks + " · Refreshes: " + refreshes;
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
