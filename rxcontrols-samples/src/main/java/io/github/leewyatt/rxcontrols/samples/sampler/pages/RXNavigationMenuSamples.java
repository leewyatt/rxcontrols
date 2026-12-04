package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;

/**
 * The RXNavigationMenu page: a site header whose menus share one morphing
 * panel, a menu that opens only on a click, and a menu without the arrow.
 * The panels show in the sampler's overlay pane, above the page.
 */
public final class RXNavigationMenuSamples {

    private static final double FRAME_HEIGHT = 200.0;

    private RXNavigationMenuSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A horizontal site navigation whose items share one panel: moving between items slides and "
                        + "resizes the panel instead of closing and opening it.",
                List.of("The top navigation of a site or app with a few sections, each with a panel of links.",
                        "For a list of commands use RXMenuButton; to switch pages in place use RXTabPane."),
                List.of(
                        SampleCard.canvas("Site header",
                                "Each link's onAction shows where it leads; Pricing has no panel, so the "
                                        + "item's own onAction runs on a click. Choosing a link closes the panel.",
                                siteHeader()),
                        SampleCard.large("Open on a click",
                                "showTrigger CLICK opens a panel only on a click or the keyboard; while it is "
                                        + "open, the pointer switches between the items.",
                                clickMenu()),
                        SampleCard.large("Without the arrow",
                                "-rx-arrow-visible: false on the menu; the panel then sits right below the bar.",
                                noArrow())),
                NavKit.STYLESHEET);
    }

    // ==================== Site header ====================

    private static Node siteHeader() {
        Label location = text("Location: Home", "page-title");
        RXNavigationMenuItem pricing = RXNavigationMenuItem.of("Pricing");
        pricing.setOnAction(event -> location.setText("Location: Pricing"));
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Products", links(180.0, 2,
                        title -> location.setText("Location: Products / " + title),
                        "Analytics", "Live reports and charts",
                        "Automation", "Run tasks on a schedule",
                        "Storage", "Files and backups",
                        "Messaging", "Email, chat and push",
                        "Identity", "Sign-in and accounts",
                        "Monitoring", "Alerts when things break")),
                RXNavigationMenuItem.of("Resources", links(165.0, 2,
                        title -> location.setText("Location: Resources / " + title),
                        "Documentation", "Guides and API reference",
                        "Tutorials", "Learn step by step",
                        "Blog", "News and stories",
                        "Community", "Ask and share ideas")),
                pricing);
        HBox bar = new HBox(menu);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(8.0, 16.0, 8.0, 16.0));
        VBox body = new VBox(6.0, location,
                text("Rest the pointer on Products to open its panel.", "muted"),
                text("Move to Resources: the panel slides over instead of closing.", "muted"),
                text("Choose a link, or click Pricing, to go there.", "muted"));
        body.setPadding(new Insets(24.0));
        BorderPane page = new BorderPane(body);
        page.setTop(bar);
        return wideFrame(FRAME_HEIGHT, page);
    }

    // ==================== Open on a click ====================

    private static Node clickMenu() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("File", links(180.0, 1,
                        "New project", "Start from a template",
                        "Open", "Recent projects")),
                RXNavigationMenuItem.of("Share", links(190.0, 1,
                        "Invite", "Add people by email",
                        "Copy link", "Anyone with it can view")),
                RXNavigationMenuItem.of("Help", links(200.0, 1,
                        "Docs", "How it works",
                        "Shortcuts", "Work faster",
                        "Support", "Talk to us")));
        menu.setShowTrigger(RXNavigationMenu.ShowTrigger.CLICK);
        return bar(menu);
    }

    // ==================== Without the arrow ====================

    private static Node noArrow() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Explore", links(190.0, 1,
                        "Trending", "What people read today",
                        "Topics", "Browse by subject")),
                RXNavigationMenuItem.of("Learn", links(200.0, 1,
                        "Courses", "Guided paths",
                        "Articles", "Short reads",
                        "Videos", "Watch and follow")),
                RXNavigationMenuItem.of("About"));
        menu.setStyle("-rx-arrow-visible: false;");
        return bar(menu);
    }

    // ==================== Helpers ====================

    private static Node bar(RXNavigationMenu menu) {
        HBox bar = new HBox(menu);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(6.0, 12.0, 6.0, 12.0));
        BorderPane window = new BorderPane();
        window.setTop(bar);
        return frame(380.0, 150.0, window);
    }

    private static Node links(double width, int columns, String... titlesAndDescriptions) {
        return links(width, columns, title -> {
        }, titlesAndDescriptions);
    }

    // A grid of links, each a title over a one-line description; every column
    // is at least the given width. Choosing a link passes its title on. The
    // panel shows above the page, out of reach of the page's style sheet, so
    // the grid carries it itself.
    private static Node links(double width, int columns, Consumer<String> onChoose,
                              String... titlesAndDescriptions) {
        GridPane grid = new GridPane();
        grid.getStylesheets().add(NavKit.STYLESHEET);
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
}
