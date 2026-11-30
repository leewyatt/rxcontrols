package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Minimal {@link RXNavigationMenu} demo: the header of a web site whose three
 * menus share one panel. Rest the pointer on Products, then move to Solutions
 * and Developers: the panel slides and resizes to each menu's links instead
 * of closing and opening again, and the arrow follows. Pricing is a plain
 * link, and choosing a link in the panel closes it. The full property panel
 * lives in {@link io.github.leewyatt.rxcontrols.samples.showcase.RXNavigationMenuShowcase}.
 */
public class RXNavigationMenuDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Products", links(2,
                        "Payments", "Accept payments online",
                        "Billing", "Subscriptions and invoices",
                        "Connect", "Payments for platforms",
                        "Terminal", "In-person payments",
                        "Radar", "Fraud prevention",
                        "Issuing", "Physical and virtual cards")),
                RXNavigationMenuItem.of("Solutions", links(1,
                        "Startups", "Launch in days",
                        "Enterprises", "Scale across the world",
                        "Marketplaces", "Pay out many sellers",
                        "SaaS", "Recurring revenue")),
                RXNavigationMenuItem.of("Developers", links(3,
                        "Documentation", "Guides and tutorials",
                        "API reference", "Every endpoint",
                        "Libraries", "SDKs for each language",
                        "Status", "Uptime and incidents",
                        "Changelog", "What is new",
                        "Samples", "Code to start from")),
                RXNavigationMenuItem.of("Pricing"));

        Label logo = new Label("Northwind");
        logo.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(28.0, logo, menu, spacer, new Button("Sign in"));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12.0, 24.0, 12.0, 24.0));
        header.setStyle("-fx-background-color: -fx-control-inner-background;"
                + " -fx-border-color: transparent transparent derive(-fx-background, -12%) transparent;");

        Label title = new Label("Financial infrastructure for the internet");
        title.setStyle("-fx-font-size: 26px; -fx-font-weight: bold;");
        Label text = new Label("Point at the menus in the header above.");
        VBox hero = new VBox(10.0, title, text);
        hero.setPadding(new Insets(72.0, 48.0, 48.0, 48.0));

        BorderPane page = new BorderPane(hero);
        page.setTop(header);
        primaryStage.setScene(new Scene(new RXOverlayPane(page), 960.0, 560.0));
        primaryStage.setTitle("RXNavigationMenu Demo");
        primaryStage.show();
    }

    // A grid of links, each a title over a one-line description. The panel
    // is not below the page's style sheets, so the text is styled inline.
    private static Node links(int columns, String... titlesAndDescriptions) {
        GridPane grid = new GridPane();
        grid.setHgap(8.0);
        grid.setVgap(4.0);
        for (int i = 0; i < titlesAndDescriptions.length / 2; i++) {
            Label title = new Label(titlesAndDescriptions[2 * i]);
            title.setStyle("-fx-font-weight: bold; -fx-text-fill: -rx-on-surface;");
            Label description = new Label(titlesAndDescriptions[2 * i + 1]);
            description.setStyle("-fx-text-fill: -rx-on-surface-secondary;");
            Hyperlink link = new Hyperlink();
            link.setGraphic(new VBox(2.0, title, description));
            link.setPrefWidth(200.0);
            link.setStyle("-fx-padding: 6 8;");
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
