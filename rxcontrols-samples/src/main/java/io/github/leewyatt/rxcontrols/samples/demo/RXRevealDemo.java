package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXReveal;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Minimal {@link RXReveal} demo: the cards of a plain {@code HBox} enter one after the other
 * when the window opens, and a button hides and shows them.
 */
public class RXRevealDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        HBox cards = new HBox(16.0, card("Revenue", "$12,480"), card("Orders", "318"),
                card("Customers", "1,204"), card("Refunds", "3"));
        cards.setAlignment(Pos.CENTER);

        RXReveal reveal = new RXReveal(cards.getChildren());
        reveal.playEntrance();

        Button button = new Button();
        button.textProperty().bind(Bindings.when(reveal.showingProperty()).then("Hide").otherwise("Show"));
        button.setOnAction(event -> reveal.toggle());

        VBox root = new VBox(24.0, cards, button);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24.0));
        primaryStage.setScene(new Scene(root, 720.0, 300.0));
        primaryStage.setTitle("RXReveal Demo");
        primaryStage.show();
    }

    private static Node card(String title, String value) {
        Label number = new Label(value);
        number.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        VBox card = new VBox(6.0, new Label(title), number);
        card.setPrefWidth(140.0);
        card.setStyle("-fx-padding: 16px; -fx-background-radius: 10px;"
                + "-fx-background-color: -fx-control-inner-background;"
                + "-fx-border-color: -fx-box-border; -fx-border-radius: 10px;");
        return card;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
