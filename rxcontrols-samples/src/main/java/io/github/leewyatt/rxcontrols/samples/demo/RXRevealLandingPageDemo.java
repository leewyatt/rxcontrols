package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXReveal.Pose;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * A landing page whose parts enter when they are scrolled into view: the title at the top
 * one line after the other, photos and texts from opposite sides, and figures that grow.
 * Nodes that enter the same way share one {@link RXReveal}; nothing is installed on the
 * {@code ScrollPane}.
 */
public class RXRevealLandingPageDemo extends Application {

    // The photo and the text of a story share the row evenly from here on. Wrapping text in
    // an HBox needs a preferred width: its height is measured at that width.
    private static final double HALF_WIDTH = 360.0;

    @Override
    public void start(Stage primaryStage) {
        VBox page = new VBox(72.0,
                welcome(),
                story("/images/scenery/1.png", "Start on the beach",
                        "The water is warm until October, and the palms give shade all day.", true),
                story("/images/scenery/2.png", "Cross the old bridge",
                        "Ten minutes from the station, and at its best in late autumn.", false),
                figures(),
                story("/images/scenery/4.png", "Come back in spring",
                        "The cherry trees along the stream bloom for two weeks in April.", true));
        page.setPadding(new Insets(56.0, 48.0, 72.0, 48.0));

        ScrollPane view = new ScrollPane(page);
        view.setFitToWidth(true);
        view.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        primaryStage.setScene(new Scene(new StackPane(view), 900.0, 640.0));
        primaryStage.setTitle("RXReveal Landing Page Demo");
        primaryStage.show();
    }

    private static Node welcome() {
        Label title = text("Weekends by the water", "-fx-font-size: 36px; -fx-font-weight: bold;");
        Label copy = text("Short trips, two hours from the city.", "-fx-font-size: 16px;");
        RXButton button = new RXButton("Plan a trip");
        VBox welcome = new VBox(18.0, title, copy, button, photo("/images/scenery/3.png", 300.0));
        welcome.setAlignment(Pos.CENTER);
        reveal(Pose.below(32.0), welcome.getChildren().toArray(Node[]::new));
        return welcome;
    }

    private static Node story(String image, String title, String copy, boolean photoFirst) {
        Node photo = photo(image, 220.0);
        VBox words = new VBox(10.0, text(title, "-fx-font-size: 24px; -fx-font-weight: bold;"),
                text(copy, "-fx-font-size: 15px;"));
        words.setAlignment(Pos.CENTER_LEFT);
        words.setPrefWidth(HALF_WIDTH);
        HBox.setHgrow(words, Priority.ALWAYS);
        HBox.setHgrow(photo, Priority.ALWAYS);

        double side = photoFirst ? -80.0 : 80.0;
        reveal(Pose.offset(side, 0.0), photo);
        reveal(Pose.offset(-side, 0.0), words);
        return photoFirst ? new HBox(40.0, photo, words) : new HBox(40.0, words, photo);
    }

    private static Node figures() {
        HBox row = new HBox(16.0, figure("48", "places to stay"), figure("120 km", "of trails"),
                figure("4.9", "guest rating"));
        reveal(Pose.FADE.withScale(0.6), row.getChildren().toArray(Node[]::new));
        return row;
    }

    private static Node figure(String value, String name) {
        VBox card = new VBox(4.0, text(value, "-fx-font-size: 28px; -fx-font-weight: bold;"), text(name, ""));
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(200.0);
        card.setStyle("-fx-padding: 24px; -fx-background-radius: 12px;"
                + "-fx-background-color: -fx-control-inner-background;"
                + "-fx-border-color: -fx-box-border; -fx-border-radius: 12px;");
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static void reveal(Pose from, Node... nodes) {
        RXReveal reveal = new RXReveal(nodes);
        reveal.setEnterFrom(from);
        reveal.setEnterDuration(Duration.millis(600.0));
        reveal.setStaggerDelay(Duration.millis(120.0));
    }

    private static Label text(String value, String style) {
        Label label = new Label(value);
        label.setStyle(style);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static Region photo(String resource, double height) {
        RXImagePane photo = new RXImagePane(
                new Image(RXRevealLandingPageDemo.class.getResource(resource).toExternalForm(), true));
        photo.setImageRadius(16.0);
        photo.setMinHeight(height);
        photo.setPrefSize(HALF_WIDTH, height);
        photo.setMaxWidth(Double.MAX_VALUE);
        return photo;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
