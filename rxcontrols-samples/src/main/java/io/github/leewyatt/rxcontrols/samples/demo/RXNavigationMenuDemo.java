package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * Minimal {@link RXNavigationMenu} demo: the header of a web site whose two
 * menus share one panel. Rest the pointer on Products, then move to Resources:
 * the panel slides and resizes to the other menu's links instead of closing
 * and opening again, and the arrow follows. A link in the panel marks the
 * pointer with a light background; choosing it closes the panel and shows
 * where it leads below the header. The full property panel lives in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXNavigationMenuShowcase}.
 */
public class RXNavigationMenuDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        Label location = new Label("Location: Home");
        location.getStyleClass().add("location");
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Products", links(190.0, 2,
                        title -> location.setText("Location: Products / " + title),
                        "Analytics", "Live reports and charts",
                        "Automation", "Run tasks on a schedule",
                        "Storage", "Files and backups",
                        "Messaging", "Email, chat and push",
                        "Identity", "Sign-in and accounts",
                        "Monitoring", "Alerts when things break")),
                RXNavigationMenuItem.of("Resources", links(170.0, 2,
                        title -> location.setText("Location: Resources / " + title),
                        "Documentation", "Guides and API reference",
                        "Tutorials", "Learn step by step",
                        "Blog", "News and stories",
                        "Community", "Ask and share ideas")));

        HBox header = new HBox(menu);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12.0, 24.0, 12.0, 24.0));
        header.getStyleClass().add("site-header");

        VBox body = new VBox(8.0, location,
                new Label("Rest the pointer on Products to open its panel."),
                new Label("Move to Resources: the panel slides over instead of closing."),
                new Label("Choose a link to go there; the panel closes."));
        body.setAlignment(Pos.CENTER);

        BorderPane page = new BorderPane(body);
        page.setTop(header);
        // A scene style sheet also reaches the panel, which shows above the page.
        Scene scene = new Scene(new RXOverlayPane(page), 960.0, 560.0);
        scene.getStylesheets().add(getClass().getResource("rx-navigation-menu-demo.css").toExternalForm());
        primaryStage.setScene(scene);
        primaryStage.setTitle("RXNavigationMenu Demo");
        primaryStage.show();
    }

    // A grid of links, each a title over a one-line description; every column
    // is at least the given width. Choosing a link passes its title on.
    private static Node links(double width, int columns, Consumer<String> onChoose,
                              String... titlesAndDescriptions) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("menu-links");
        grid.setHgap(4.0);
        grid.setVgap(4.0);
        for (int i = 0; i < titlesAndDescriptions.length / 2; i++) {
            String text = titlesAndDescriptions[2 * i];
            Label title = new Label(text);
            title.getStyleClass().add("title");
            Label description = new Label(titlesAndDescriptions[2 * i + 1]);
            description.getStyleClass().add("description");
            Hyperlink link = new Hyperlink();
            link.getStyleClass().add("link");
            link.setGraphic(new VBox(2.0, title, description));
            link.setMinWidth(width);
            link.setMaxWidth(Double.MAX_VALUE);
            link.setOnAction(event -> onChoose.accept(text));
            grid.add(link, i % columns, i / columns);
        }
        return grid;
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
