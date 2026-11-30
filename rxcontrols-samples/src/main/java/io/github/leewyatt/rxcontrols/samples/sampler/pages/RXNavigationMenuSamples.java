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

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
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
                                "Rest the pointer on Products, then move along the menus; Pricing is a plain "
                                        + "link. A link in the panel closes it.",
                                siteHeader()),
                        SampleCard.large("Open on a click",
                                "openTrigger CLICK opens a panel only on a click or the keyboard; while it is "
                                        + "open, the pointer switches between the items.",
                                clickMenu()),
                        SampleCard.large("Without the arrow",
                                "-rx-arrow-visible: false on the menu; the panel then sits right below the bar.",
                                noArrow())),
                NavKit.STYLESHEET);
    }

    // ==================== Site header ====================

    private static Node siteHeader() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Products", links(2,
                        "Payments", "Accept payments online",
                        "Billing", "Subscriptions and invoices",
                        "Connect", "Payments for platforms",
                        "Terminal", "In-person payments")),
                RXNavigationMenuItem.of("Solutions", links(1,
                        "Startups", "Launch in days",
                        "Enterprises", "Scale across the world",
                        "Marketplaces", "Pay out many sellers")),
                RXNavigationMenuItem.of("Developers", links(3,
                        "Documentation", "Guides and tutorials",
                        "API reference", "Every endpoint",
                        "Libraries", "SDKs for each language")),
                RXNavigationMenuItem.of("Pricing"));
        HBox bar = new HBox(20.0, text("Northwind", "headline"), menu, spacer());
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(8.0, 16.0, 8.0, 16.0));
        VBox body = new VBox(6.0, text("Financial infrastructure for the internet", "page-title"),
                text("The panel floats above the page and the card's edge.", "muted"));
        body.setPadding(new Insets(24.0));
        BorderPane page = new BorderPane(body);
        page.setTop(bar);
        return wideFrame(FRAME_HEIGHT, page);
    }

    // ==================== Open on a click ====================

    private static Node clickMenu() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("File", links(1,
                        "New project", "Start from a template",
                        "Open", "Recent projects")),
                RXNavigationMenuItem.of("Share", links(1,
                        "Invite", "Add people by email",
                        "Copy link", "Anyone with the link can view")),
                RXNavigationMenuItem.of("Help", links(2,
                        "Docs", "How it works",
                        "Shortcuts", "Work faster",
                        "Support", "Talk to us",
                        "Status", "All systems normal")));
        menu.setOpenTrigger(RXNavigationMenu.OpenTrigger.CLICK);
        return bar(menu);
    }

    // ==================== Without the arrow ====================

    private static Node noArrow() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of("Explore", links(1,
                        "Trending", "What people read today",
                        "Topics", "Browse by subject")),
                RXNavigationMenuItem.of("Learn", links(2,
                        "Courses", "Guided paths",
                        "Articles", "Short reads",
                        "Videos", "Watch and follow",
                        "Events", "Meet online")),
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

    // A grid of links, each a title over a one-line description. The panel is
    // not below the page's style sheet, so the text is styled inline with the
    // tokens the panel defines.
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
            link.setPrefWidth(180.0);
            link.setStyle("-fx-padding: 6 8;");
            grid.add(link, i % columns, i / columns);
        }
        return grid;
    }
}
