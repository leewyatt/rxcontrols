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

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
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
                example("RXNavigationMenu.description"),
                List.of(example("RXNavigationMenu.usage1"),
                        example("RXNavigationMenu.usage2")),
                List.of(
                        SampleCard.canvas(example("RXNavigationMenu.siteHeader.title"),
                                example("RXNavigationMenu.siteHeader.hint"),
                                siteHeader()),
                        SampleCard.large(example("RXNavigationMenu.openOnAClick.title"),
                                example("RXNavigationMenu.openOnAClick.hint"),
                                clickMenu()),
                        SampleCard.large(example("RXNavigationMenu.withoutTheArrow.title"),
                                example("RXNavigationMenu.withoutTheArrow.hint"),
                                noArrow())),
                NavKit.STYLESHEET);
    }

    // ==================== Site header ====================

    private static Node siteHeader() {
        Label location = text(ui("RXNavigationMenu.locationHome"), "page-title");
        RXNavigationMenuItem pricing = RXNavigationMenuItem.of(ui("common.pricing"));
        pricing.setOnAction(event -> location.setText(ui("RXNavigationMenu.locationPricing")));
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of(ui("RXNavigationMenu.products"), links(180.0, 2,
                        title -> location.setText(ui("RXNavigationMenu.locationProducts").formatted(title)),
                        ui("common.analytics"), ui("RXNavigationMenu.liveReportsAndCharts"),
                        ui("RXNavigationMenu.automation"), ui("RXNavigationMenu.runTasksOnASchedule"),
                        ui("common.storage"), ui("RXNavigationMenu.filesAndBackups"),
                        ui("RXNavigationMenu.messaging"), ui("RXNavigationMenu.emailChatAndPush"),
                        ui("RXNavigationMenu.identity"), ui("RXNavigationMenu.signInAndAccounts"),
                        ui("RXNavigationMenu.monitoring"), ui("RXNavigationMenu.alertsWhenThingsBreak"))),
                RXNavigationMenuItem.of(ui("RXNavigationMenu.resources"), links(165.0, 2,
                        title -> location.setText(ui("RXNavigationMenu.locationResources").formatted(title)),
                        ui("common.documentation"), ui("RXNavigationMenu.guidesAndApiReference"),
                        ui("RXNavigationMenu.tutorials"), ui("RXNavigationMenu.learnStepByStep"),
                        ui("RXNavigationMenu.blog"), ui("RXNavigationMenu.newsAndStories"),
                        ui("common.community"), ui("RXNavigationMenu.askAndShareIdeas"))),
                pricing);
        HBox bar = new HBox(menu);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(8.0, 16.0, 8.0, 16.0));
        VBox body = new VBox(6.0, location,
                text(ui("RXNavigationMenu.restThePointerOnProductsTo"), "muted"),
                text(ui("RXNavigationMenu.moveToResourcesThePanelSlides"), "muted"),
                text(ui("RXNavigationMenu.chooseALinkOrClickPricing"), "muted"));
        body.setPadding(new Insets(24.0));
        BorderPane page = new BorderPane(body);
        page.setTop(bar);
        return wideFrame(FRAME_HEIGHT, page);
    }

    // ==================== Open on a click ====================

    private static Node clickMenu() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of(ui("RXNavigationMenu.file"), links(180.0, 1,
                        ui("common.newProject"), ui("RXNavigationMenu.startFromATemplate"),
                        ui("common.open"), ui("RXNavigationMenu.recentProjects"))),
                RXNavigationMenuItem.of(ui("common.share"), links(190.0, 1,
                        ui("common.invite"), ui("RXNavigationMenu.addPeopleByEmail"),
                        ui("common.copyLink"), ui("RXNavigationMenu.anyoneWithItCanView"))),
                RXNavigationMenuItem.of(ui("common.help"), links(200.0, 1,
                        ui("common.docs"), ui("RXNavigationMenu.howItWorks"),
                        ui("common.shortcuts"), ui("RXNavigationMenu.workFaster"),
                        ui("common.support"), ui("RXNavigationMenu.talkToUs"))));
        menu.setShowTrigger(RXNavigationMenu.ShowTrigger.CLICK);
        return bar(menu);
    }

    // ==================== Without the arrow ====================

    private static Node noArrow() {
        RXNavigationMenu menu = new RXNavigationMenu(
                RXNavigationMenuItem.of(ui("RXNavigationMenu.explore"), links(190.0, 1,
                        ui("RXNavigationMenu.trending"), ui("RXNavigationMenu.whatPeopleReadToday"),
                        ui("RXNavigationMenu.topics"), ui("RXNavigationMenu.browseBySubject"))),
                RXNavigationMenuItem.of(ui("RXNavigationMenu.learn"), links(200.0, 1,
                        ui("RXNavigationMenu.courses"), ui("RXNavigationMenu.guidedPaths"),
                        ui("RXNavigationMenu.articles"), ui("RXNavigationMenu.shortReads"),
                        ui("common.videos"), ui("RXNavigationMenu.watchAndFollow"))),
                RXNavigationMenuItem.of(ui("common.about")));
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
