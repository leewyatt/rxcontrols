package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXReveal.Pose;
import io.github.leewyatt.rxcontrols.RXReveal.ShowTrigger;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.Choice;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.menu;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.picker;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.iconBadge;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.wrapped;

/**
 * Demonstrates the entrance and exit of nodes that are already on the page: a row of cards,
 * a panel behind a button, and cards that enter when they are scrolled into view.
 */
public final class RXRevealSamples {

    private static final double VIEW_HEIGHT = 300.0;
    private static final double SCROLL_DISTANCE = 220.0;

    private RXRevealSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXReveal.description"),
                List.of(
                        SampleCard.canvas(example("RXReveal.oneAfterTheOther.title"),
                                example("RXReveal.oneAfterTheOther.hint"), dashboard(life)),
                        SampleCard.canvas(example("RXReveal.behindAButton.title"),
                                example("RXReveal.behindAButton.hint"), details()),
                        SampleCard.canvas(example("RXReveal.onScroll.title"),
                                example("RXReveal.onScroll.hint"), scrollPage()),
                        SampleCard.canvas(example("RXReveal.groupOrSingle.title"),
                                example("RXReveal.groupOrSingle.hint"), groupOrSingle())),
                MotionKit.STYLESHEET);
    }

    // ==================== One after the other ====================

    private static Node dashboard(SampleLifecycle life) {
        HBox cards = new HBox(12.0,
                figure("bag-icon", "rose", ui("common.revenue"), "$12,480"),
                figure("star-icon", "amber", ui("common.customers"), "1,204"),
                figure("code-icon", "teal", ui("common.projects"), "18"),
                figure("mail-icon", "violet", ui("common.reports"), "96"));

        RXReveal reveal = new RXReveal(cards.getChildren());
        life.whenShown(reveal::playEntrance);

        RXButton show = solid(ui("RXReveal.show"));
        show.setOnAction(event -> reveal.show());
        RXButton hide = plain(ui("RXReveal.hide"));
        hide.setOnAction(event -> reveal.hide());
        RXButton reverse = plain(ui("RXReveal.reverse"));
        reverse.setOnAction(event -> reveal.toggle());
        RXButton replay = plain(ui("RXReveal.replay"));
        replay.setOnAction(event -> reveal.playEntrance());

        RXCheckBox animation = new RXCheckBox(ui("common.animation"));
        animation.selectedProperty().bindBidirectional(reveal.animatedProperty());
        return new VBox(16.0, cards, toolbar(show, hide, reverse, replay), toolbar(
                menu(ui("RXReveal.stagger"), 1, reveal::setStaggerDelay,
                        new Choice<>(ui("RXReveal.together"), Duration.ZERO),
                        new Choice<>("60 ms", RXReveal.DEFAULT_STAGGER_DELAY),
                        new Choice<>("150 ms", Duration.millis(150.0))),
                menu(ui("RXReveal.exitOrder"), 0, reveal::setExitReversed,
                        new Choice<>(ui("RXReveal.lastFirst"), true),
                        new Choice<>(ui("RXReveal.firstFirst"), false)),
                menu(ui("common.slide"), 1, reveal::setEnterFrom,
                        new Choice<>("0 px", Pose.FADE),
                        new Choice<>("16 px", RXReveal.DEFAULT_ENTER_FROM),
                        new Choice<>("48 px", Pose.below(48.0))),
                menu(ui("RXReveal.duration"), 0, factor -> {
                    reveal.setEnterDuration(RXReveal.DEFAULT_ENTER_DURATION.multiply(factor));
                    reveal.setExitDuration(RXReveal.DEFAULT_EXIT_DURATION.multiply(factor));
                }, new Choice<>("1x", 1.0), new Choice<>("4x", 4.0)),
                animation));
    }

    private static Region figure(String iconClass, String color, String title, String value) {
        return panel(6.0, iconBadge(iconClass, color), text(title, "muted"), text(value, "price"));
    }

    // ==================== Behind a button ====================

    private static Node details() {
        RXReveal fade = new RXReveal();
        fade.setEnterFrom(Pose.FADE);
        RXReveal slide = new RXReveal();
        slide.setEnterFrom(Pose.offset(-24.0, 0.0));

        RXTitledPane unfold = new RXTitledPane(ui("common.details"), wrapped(ui("RXReveal.delivery"), "copy"));
        return new HBox(16.0, behindAButton(ui("common.fade"), fade), behindAButton(ui("common.slide"), slide),
                column("RXTitledPane", unfold));
    }

    private static Node behindAButton(String name, RXReveal reveal) {
        VBox panel = new VBox(wrapped(ui("RXReveal.delivery"), "copy"));
        panel.getStyleClass().add("feature-panel");
        reveal.setShowTrigger(ShowTrigger.MANUAL);
        reveal.getNodes().add(panel);
        RXButton button = plain(name);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> reveal.toggle());
        return column("RXReveal", button, panel);
    }

    // The last line shows whether the content below keeps its place.
    private static Node column(String type, Node... content) {
        VBox column = new VBox(10.0, text(type, "code"));
        column.getChildren().addAll(content);
        column.getChildren().add(new HBox(8.0, text(ui("common.total"), "muted"), spacer(),
                text("$86.00", "copy-strong")));
        return grow(column);
    }

    // ==================== On scroll ====================

    private static Node scrollPage() {
        List<RXReveal> reveals = new ArrayList<>();
        VBox page = page(
                new VBox(10.0, text(ui("RXReveal.fromTheSides"), "headline"), new HBox(12.0,
                        posed(reveals, "bag-icon", "sky", ui("common.free"), Pose.offset(-32.0, 0.0)),
                        posed(reveals, "star-icon", "violet", ui("common.pro"), Pose.FADE),
                        posed(reveals, "spark-icon", "teal", ui("common.team"), Pose.offset(32.0, 0.0)))),
                new VBox(10.0, text(ui("RXReveal.upAndDown"), "headline"), new HBox(12.0,
                        posed(reveals, "palette-icon", "rose", ui("common.design"), Pose.above(80.0)),
                        posed(reveals, "phone-icon", "amber", ui("common.mobileApp"), Pose.below(80.0)),
                        posed(reveals, "code-icon", "lime", ui("common.engineering"), Pose.above(80.0)))),
                new VBox(10.0, text(ui("RXReveal.turn"), "headline"), new HBox(12.0,
                        posed(reveals, "mail-icon", "orange", ui("common.mail"), Pose.above(48.0).withRotate(45.0)),
                        posed(reveals, "card-icon", "sky", ui("common.payments"), Pose.above(80.0).withScale(0.5)),
                        posed(reveals, "cloud-icon", "pink", ui("common.storage"),
                                Pose.above(64.0).withRotate(-45.0)))),
                new VBox(10.0, text(ui("RXReveal.grow"), "headline"), new HBox(12.0,
                        posed(reveals, "lock-icon", "indigo", ui("common.security"), Pose.FADE.withScale(0.5)),
                        posed(reveals, "bell-icon", "teal", ui("common.alerts"), Pose.FADE.withScale(0.75)),
                        posed(reveals, "upload-icon", "rose", ui("common.upload"), Pose.FADE.withScale(0.5)))));

        RXSegmentedControl<ShowTrigger> trigger = picker(
                value -> reveals.forEach(reveal -> reveal.setShowTrigger(value)),
                ShowTrigger.ONCE_IN_VIEW, ShowTrigger.EACH_TIME_IN_VIEW, ShowTrigger.WHILE_IN_VIEW);
        trigger.setValue(ShowTrigger.EACH_TIME_IN_VIEW);
        RXButton replay = plain(ui("RXReveal.replay"));
        replay.setOnAction(event -> reveals.forEach(RXReveal::playEntrance));
        return new VBox(12.0, toolbar(trigger, replay), view(page));
    }

    // Every card comes from its own direction, so every card has its own instance.
    private static Node posed(List<RXReveal> reveals, String iconClass, String color, String title, Pose from) {
        Region card = tile(iconClass, color, title);
        RXReveal reveal = new RXReveal(card);
        reveal.setEnterFrom(from);
        reveal.setEnterDuration(Duration.millis(700.0));
        reveal.setExitDuration(Duration.millis(400.0));
        reveals.add(reveal);
        return card;
    }

    // ==================== Group or single ====================

    private static Node groupOrSingle() {
        List<Node> single = new ArrayList<>();
        ScrollPane singleView = view(page(tiles(single), tiles(single)));
        single.forEach(card -> new RXReveal(card).setShowTrigger(ShowTrigger.EACH_TIME_IN_VIEW));

        List<Node> group = new ArrayList<>();
        ScrollPane groupView = view(page(tiles(group), tiles(group)));
        RXReveal reveal = new RXReveal(group);
        reveal.setStaggerDelay(Duration.millis(120.0));
        reveal.setShowTrigger(ShowTrigger.EACH_TIME_IN_VIEW);

        singleView.vvalueProperty().bindBidirectional(groupView.vvalueProperty());
        return new HBox(16.0, captioned(ui("RXReveal.instancePerCard"), singleView),
                captioned(ui("RXReveal.oneInstance"), groupView));
    }

    private static Node tiles(List<Node> cards) {
        HBox row = new HBox(8.0, tile("gift-icon", "rose", ui("common.design")),
                tile("search-icon", "sky", ui("common.research")), tile("check-icon", "lime", ui("common.testing")));
        cards.addAll(row.getChildren());
        return row;
    }

    private static Node captioned(String caption, Node view) {
        return grow(new VBox(8.0, wrapped(caption, "copy-strong"), view));
    }

    // ==================== Helpers ====================

    private static Region tile(String iconClass, String color, String title) {
        return panel(8.0, iconBadge(iconClass, color), wrapped(title, "copy-strong"));
    }

    private static Region panel(double spacing, Node... content) {
        VBox panel = new VBox(spacing, content);
        panel.getStyleClass().add("feature-panel");
        return grow(panel);
    }

    // Shares the width of a row evenly.
    private static Region grow(VBox column) {
        column.setMinWidth(0.0);
        column.setPrefWidth(0.0);
        HBox.setHgrow(column, Priority.ALWAYS);
        return column;
    }

    // Enough distance to scroll each row in and out.
    private static VBox page(Node... rows) {
        Region arrow = icon("chevron-icon");
        arrow.setRotate(90.0);
        HBox start = new HBox(6.0, text(ui("RXReveal.scrollDown"), "muted"), arrow);
        start.setAlignment(Pos.CENTER);
        start.setMinHeight(VIEW_HEIGHT);
        VBox distant = new VBox(SCROLL_DISTANCE, rows);
        distant.getChildren().add(new Region());
        VBox page = new VBox(start, distant);
        page.getStyleClass().add("shelf");
        return page;
    }

    private static ScrollPane view(Region content) {
        ScrollPane view = new ScrollPane(content);
        view.getStyleClass().add("smooth-view");
        view.setFitToWidth(true);
        view.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        view.setPrefHeight(VIEW_HEIGHT);
        view.setMinHeight(VIEW_HEIGHT);
        return view;
    }

    private static RXFlowPane toolbar(Node... items) {
        RXFlowPane toolbar = new RXFlowPane(8.0, 8.0, items);
        toolbar.setAnimated(false);
        toolbar.getStyleClass().add("smooth-toolbar");
        return toolbar;
    }
}
