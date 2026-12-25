package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTab;
import io.github.leewyatt.rxcontrols.RXTabPane;
import io.github.leewyatt.rxcontrols.RXTabPane.TabAlignment;
import io.github.leewyatt.rxcontrols.RXTabPane.TabClosingPolicy;
import io.github.leewyatt.rxcontrols.RXTabPane.Variant;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimParallax;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXTabPane page: closable editor tabs that scroll, icon tabs that share the
 * width and change pages with a parallax slide, settings tabs on the left whose pages
 * slide up and down, a phone tab bar at the bottom, pill-shaped tabs restyled from CSS,
 * and a report whose pages slide as the tab changes.
 */
public final class RXTabPaneSamples {

    private static final double FRAME_WIDTH = 440.0;
    private static final double FRAME_HEIGHT = 300.0;

    private RXTabPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTabPane.description"),
                List.of(example("RXTabPane.usage1"),
                        example("RXTabPane.usage2")),
                List.of(
                        SampleCard.large(example("RXTabPane.editorTabs.title"),
                                example("RXTabPane.editorTabs.hint"),
                                editor()),
                        SampleCard.large(example("RXTabPane.iconsAboveText.title"),
                                example("RXTabPane.iconsAboveText.hint"),
                                media()),
                        SampleCard.large(example("RXTabPane.tabsOnTheLeft.title"),
                                example("RXTabPane.tabsOnTheLeft.hint"),
                                settings()),
                        SampleCard.large(example("RXTabPane.bottomTabBar.title"),
                                example("RXTabPane.bottomTabBar.hint"),
                                phone()),
                        SampleCard.large(example("RXTabPane.pillTabs.title"),
                                example("RXTabPane.pillTabs.hint"),
                                pills()),
                        SampleCard.large(example("RXTabPane.slidingReport.title"),
                                example("RXTabPane.slidingReport.hint"),
                                report())),
                NavKit.STYLESHEET);
    }

    // ==================== Editor tabs ====================

    private static Node editor() {
        RXTabPane tabs = new RXTabPane(
                codeTab("App.java", "orange", """
                        public class App {
                            public static void main(String[] args) {
                                System.out.println("Hello!");
                            }
                        }"""),
                codeTab("Main.css", "sky", """
                        .button {
                            -fx-background-radius: 8px;
                            -fx-font-size: 14px;
                        }"""),
                codeTab("index.html", "rose", """
                        <body>
                            <h1>Welcome</h1>
                            <a href="/docs">Read the docs</a>
                        </body>"""),
                codeTab("README.md", "teal", """
                        # Hello App

                        - Run it with `gradle run`
                        - Needs Java 17"""),
                codeTab("build.gradle", "lime", """
                        plugins {
                            id 'application'
                        }"""),
                codeTab("Config.java", "orange", """
                        public record Config(String host, int port) {
                        }"""));
        tabs.setVariant(Variant.SCROLLABLE);
        tabs.setTabClosingPolicy(TabClosingPolicy.ALL_TABS);
        Label status = text("", "muted");
        status.textProperty().bind(Bindings.createStringBinding(
                () -> count("RXTabPane.filesOpen", tabs.getTabs().size()), tabs.getTabs()));
        RXButton add = plain(ui("common.newFile"));
        add.setGraphic(icon("add-icon"));
        int[] next = {1};
        add.setOnAction(event -> {
            String name = ui("RXTabPane.untitled").formatted(next[0]++);
            RXTab tab = fileTab(name, "violet",
                    text(name, "headline"), text(ui("RXTabPane.emptyFile"), "muted"));
            tabs.getTabs().add(tab);
            tabs.getSelectionModel().select(tab);
        });
        HBox bar = new HBox(10.0, status, spacer(), add);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(tabs);
        window.setBottom(bar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, window);
    }

    private static RXTab codeTab(String name, String color, String code) {
        return fileTab(name, color, text(code, "code"));
    }

    private static RXTab fileTab(String name, String color, Node... rows) {
        VBox content = new VBox(6.0, rows);
        content.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        return RXTab.of(name, icon("file-icon", color), content);
    }

    // ==================== Icons above text ====================

    private static Node media() {
        RXTabPane tabs = new RXTabPane(
                iconTab(ui("common.photos"), "photo-icon", page("photo-icon", "amber", ui("RXTabPane.1284Photos"),
                        ui("RXTabPane.lastAddedToday"))),
                iconTab(ui("common.music"), "music-icon", page("music-icon", "pink", ui("RXTabPane.312Songs"),
                        ui("RXTabPane.18HoursOfMusic"))),
                iconTab(ui("common.videos"), "play-icon", page("play-icon", "violet", ui("RXTabPane.46Videos"),
                        ui("RXTabPane.longest12Min"))),
                iconTab(ui("common.files"), "folder-icon", page("folder-icon", "sky", ui("RXTabPane.24GbUsed"), ui("RXTabPane.of15Gb"))));
        tabs.setVariant(Variant.FULL_WIDTH);
        tabs.setContentAnimation(new AnimParallax());
        return frame(FRAME_WIDTH, FRAME_HEIGHT, tabs);
    }

    private static RXTab iconTab(String name, String iconClass, Node content) {
        RXTab tab = RXTab.of(name, icon(iconClass, "nav-icon"), content);
        tab.setContentDisplay(ContentDisplay.TOP);
        return tab;
    }

    private static Node page(String iconClass, String color, String headline, String note) {
        StackPane badge = new StackPane(icon(iconClass, "on-color"));
        badge.getStyleClass().addAll("tile", color);
        badge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox box = new VBox(10.0, badge, text(headline, "headline"), text(note, "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Tabs on the left ====================

    private static Node settings() {
        RXTextField name = new RXTextField(SampleAuthor.NAME);
        RXTextField handle = new RXTextField(SampleAuthor.X_HANDLE);
        VBox profile = section(ui("common.profile"), new VBox(6.0, text(ui("common.name"), "muted"), name,
                text(ui("common.handle"), "muted"), handle));

        VBox alerts = section(ui("common.notifications"),
                switchRow(ui("RXTabPane.emailMeAboutReplies"), true),
                switchRow(ui("common.weeklySummary"), false),
                switchRow(ui("common.sounds"), true));

        VBox privacy = section(ui("common.privacy"),
                switchRow(ui("RXTabPane.publicProfile"), true),
                switchRow(ui("RXTabPane.showWhenIMOnline"), false));

        Label plan = text(ui("RXTabPane.freePlan"), "headline");
        VBox billing = section(ui("common.billing"), new HBox(10.0, plan, pill(ui("RXTabPane.active"), "lime")),
                wrapped(ui("RXTabPane.upgradeToGetMoreStorageAnd"), "copy"), solid(ui("common.upgrade"), "indigo"));

        RXTabPane tabs = new RXTabPane(
                RXTab.of(ui("common.profile"), icon("person-icon", "nav-icon"), profile),
                RXTab.of(ui("common.alerts"), icon("bell-icon", "nav-icon"), alerts),
                RXTab.of(ui("common.privacy"), icon("lock-icon", "nav-icon"), privacy),
                RXTab.of(ui("common.billing"), icon("card-icon", "nav-icon"), billing));
        tabs.setSide(Side.LEFT);
        tabs.setContentAnimation(new AnimSlide(Orientation.VERTICAL));
        return frame(FRAME_WIDTH, FRAME_HEIGHT, tabs);
    }

    private static VBox section(String title, Node... rows) {
        VBox box = new VBox(12.0);
        box.getChildren().add(text(title, "headline"));
        box.getChildren().addAll(rows);
        box.setPadding(new Insets(16.0, 18.0, 16.0, 18.0));
        return box;
    }

    private static Node switchRow(String label, boolean on) {
        RXSwitchButton toggle = new RXSwitchButton();
        toggle.setSelected(on);
        HBox row = new HBox(10.0, text(label, "copy"), spacer(), toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Bottom tab bar ====================

    private static Node phone() {
        RXTabPane tabs = new RXTabPane(
                iconTab(ui("common.home"), "home-icon", page("home-icon", "teal", ui("RXTabPane.goodMorning"),
                        ui("RXTabPane.3ThingsOnToday"))),
                iconTab(ui("common.search"), "search-icon", page("search-icon", "sky", ui("RXTabPane.findAnything"),
                        ui("RXTabPane.placesPeopleNotes"))),
                iconTab(ui("RXTabPane.inbox"), "inbox-icon", page("inbox-icon", "rose", ui("RXTabPane.2NewMessages"),
                        ui("RXTabPane.fromTheDesignTeam"))),
                iconTab(ui("common.me"), "person-icon", page("person-icon", "violet", SampleAuthor.NAME, SampleAuthor.X_HANDLE)));
        tabs.setSide(Side.BOTTOM);
        tabs.setVariant(Variant.FULL_WIDTH);
        tabs.setContentAnimation(new AnimFade());
        tabs.getStyleClass().add("phone-tabs");
        StackPane phone = frame(340.0, 380.0, tabs);
        phone.getStyleClass().add("phone");
        return phone;
    }

    // ==================== Pill tabs ====================

    private static Node pills() {
        RXTabPane tabs = new RXTabPane(
                RXTab.of(ui("RXTabPane.monthly"), plan(12, ui("RXTabPane.perMonth"), ui("RXTabPane.cancelAnyTime"))),
                RXTab.of(ui("RXTabPane.yearly"), plan(120, ui("RXTabPane.perYear"), ui("RXTabPane.twoMonthsFree"))),
                RXTab.of(ui("RXTabPane.lifetime"), plan(290, ui("RXTabPane.once"), ui("RXTabPane.everyFutureUpdate"))));
        tabs.setTabAlignment(TabAlignment.CENTER);
        tabs.getStyleClass().add("pills");
        tabs.getSelectionModel().select(1);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, tabs);
    }

    private static Node plan(int price, String period, String perk) {
        Label amount = text(ui("common.dollarAmount").formatted(price), "price");
        HBox line = new HBox(6.0, amount, text(period, "muted"));
        line.setAlignment(Pos.BASELINE_CENTER);
        HBox perkRow = new HBox(6.0, icon("check-icon", "lime"), text(perk, "copy"));
        perkRow.setAlignment(Pos.CENTER);
        RXButton choose = solid(ui("RXTabPane.choosePlan"), "indigo");
        VBox box = new VBox(12.0, line, perkRow, choose);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Sliding report ====================

    private static Node report() {
        RXTabPane tabs = new RXTabPane(
                RXTab.of(ui("common.dayLabel"), chart(ui("RXTabPane.visitorsToday"), "orange", 30, 45, 38, 60, 52, 75, 68)),
                RXTab.of(ui("common.weekLabel"), chart(ui("RXTabPane.visitorsThisWeek"), "teal", 55, 62, 48, 80, 90, 72, 40)),
                RXTab.of(ui("common.monthLabel"), chart(ui("RXTabPane.visitorsThisMonth"), "indigo", 70, 64, 82, 76, 88, 95, 84)),
                RXTab.of(ui("common.yearLabel"), chart(ui("RXTabPane.visitorsThisYear"), "pink", 40, 52, 61, 58, 73, 85, 92)));
        tabs.setContentAnimation(new AnimSlide());
        return frame(FRAME_WIDTH, FRAME_HEIGHT, tabs);
    }

    private static Node chart(String title, String color, int... values) {
        HBox bars = new HBox(10.0);
        bars.setAlignment(Pos.BOTTOM_CENTER);
        bars.setPrefHeight(150.0);
        for (int value : values) {
            Region bar = new Region();
            bar.getStyleClass().addAll("bar", color);
            bar.setPrefSize(30.0, value * 1.5);
            bar.setMaxHeight(Region.USE_PREF_SIZE);
            bars.getChildren().add(bar);
        }
        int total = 0;
        for (int value : values) {
            total += value;
        }
        HBox head = new HBox(text(title, "copy"), spacer(), text(String.format("%,d", total * 37), "headline"));
        head.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(12.0, head, bars);
        VBox.setVgrow(bars, Priority.ALWAYS);
        box.setPadding(new Insets(16.0, 18.0, 16.0, 18.0));
        return box;
    }
}
