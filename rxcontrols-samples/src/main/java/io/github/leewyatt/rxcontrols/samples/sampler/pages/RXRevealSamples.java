package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXReveal.Pose;
import io.github.leewyatt.rxcontrols.RXReveal.ShowTrigger;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleCard.Size;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.iconBadge;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.wrapped;

/**
 * Demonstrates nodes that enter when their page is shown, when they are scrolled into view,
 * and that leave again while they scroll out.
 */
public final class RXRevealSamples {

    private static final double VIEW_HEIGHT = 340.0;
    private static final String[] PEOPLE = {"Mia Chen", "Sam Ortega", "Ada Brooks", "Lee Wyatt", "Nora Patel",
        "Ben Fischer", "Ivy Laurent", "Omar Haddad", "Lena Novak", "Kai Tanaka", "Ruth Okafor", "Hugo Silva",
        "Zoe Martin", "Eli Berg"};
    private static final String[] TEAMS = {"common.design", "common.engineering", "common.marketing",
        "common.support", "common.sales", "common.research", "common.logistics"};
    private static final String[] COLORS = {"rose", "sky", "amber", "teal", "violet", "orange", "indigo"};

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
                                example("RXReveal.oneAfterTheOther.hint"), figures(life)),
                        SampleCard.canvas(Size.LARGE, example("RXReveal.onScroll.title"),
                                example("RXReveal.onScroll.hint"), entrances()),
                        SampleCard.canvas(Size.LARGE, example("RXReveal.inAndOut.title"),
                                example("RXReveal.inAndOut.hint"), people())),
                MotionKit.STYLESHEET);
    }

    // ==================== One after the other ====================

    private static Node figures(SampleLifecycle life) {
        HBox cards = new HBox(12.0,
                figure("bag-icon", "rose", ui("common.revenue"), "$12,480"),
                figure("star-icon", "amber", ui("common.customers"), "1,204"),
                figure("code-icon", "teal", ui("common.projects"), "18"),
                figure("mail-icon", "violet", ui("common.reports"), "96"));

        RXReveal reveal = new RXReveal(cards.getChildren());
        reveal.setStaggerDelay(Duration.millis(120.0));
        life.whenShown(reveal::playEntrance);
        return cards;
    }

    private static Node figure(String iconClass, String color, String title, String value) {
        return panel(Pos.TOP_LEFT, iconBadge(iconClass, color), text(title, "muted"), text(value, "price"));
    }

    // ==================== On scroll ====================

    private static Node entrances() {
        return view(new VBox(28.0,
                entrance(ui("RXReveal.rise"), Pose.below(48.0),
                        tile("palette-icon", "sky", ui("common.design")),
                        tile("code-icon", "sky", ui("common.code")),
                        tile("check-icon", "sky", ui("common.review"))),
                entrance(ui("RXReveal.fromTheSide"), Pose.offset(-64.0, 0.0),
                        tile("mail-icon", "violet", ui("common.mail")),
                        tile("bell-icon", "violet", ui("common.alerts")),
                        tile("search-icon", "violet", ui("common.search"))),
                entrance(ui("RXReveal.grow"), Pose.FADE.withScale(0.5),
                        tile("cloud-icon", "teal", ui("common.storage")),
                        tile("upload-icon", "teal", ui("common.upload")),
                        tile("lock-icon", "teal", ui("common.security"))),
                entrance(ui("RXReveal.turn"), Pose.below(32.0).withRotate(-20.0),
                        tile("bag-icon", "amber", ui("common.order")),
                        tile("card-icon", "amber", ui("common.payment")),
                        tile("gift-icon", "amber", ui("common.shipping"))),
                entrance(ui("RXReveal.drop"), Pose.above(64.0),
                        tile("play-icon", "rose", ui("common.videos")),
                        tile("star-icon", "rose", ui("common.starred")),
                        tile("phone-icon", "rose", ui("common.phones")))));
    }

    private static Node entrance(String name, Pose from, Node... tiles) {
        HBox row = new HBox(12.0, tiles);
        RXReveal reveal = new RXReveal(row.getChildren());
        reveal.setShowTrigger(ShowTrigger.EACH_TIME_IN_VIEW);
        reveal.setEnterFrom(from);
        reveal.setEnterDuration(Duration.millis(500.0));
        reveal.setStaggerDelay(Duration.millis(120.0));
        return new VBox(10.0, text(name, "headline"), row);
    }

    private static Node tile(String iconClass, String color, String title) {
        Label name = wrapped(title, "copy-strong");
        name.setTextAlignment(TextAlignment.CENTER);
        Region tile = panel(Pos.CENTER, iconBadge(iconClass, color), name);
        tile.getStyleClass().add("tile");
        return tile;
    }

    // ==================== In and out ====================

    private static Node people() {
        VBox list = new VBox(10.0);
        for (int i = 0; i < PEOPLE.length; i++) {
            list.getChildren().add(person(PEOPLE[i], ui(TEAMS[i % TEAMS.length]), COLORS[i % COLORS.length]));
        }
        RXReveal reveal = new RXReveal(list.getChildren());
        reveal.setShowTrigger(ShowTrigger.WHILE_IN_VIEW);
        reveal.setViewThreshold(0.5);
        reveal.setEnterFrom(Pose.offset(64.0, 0.0));
        return view(list);
    }

    private static Node person(String name, String team, String color) {
        RXAvatar avatar = new RXAvatar();
        avatar.setText(DataViewKit.initials(name));
        avatar.getStyleClass().add(color);
        avatar.setPrefSize(40.0, 40.0);
        VBox details = new VBox(2.0, text(name, "copy-strong"), text(team, "muted"));
        details.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(12.0, avatar, details);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("feature-panel");
        return row;
    }

    // ==================== Helpers ====================

    // Shares the width of a row evenly.
    private static Region panel(Pos alignment, Node... content) {
        VBox panel = new VBox(6.0, content);
        panel.setAlignment(alignment);
        panel.getStyleClass().add("feature-panel");
        panel.setMinWidth(0.0);
        panel.setPrefWidth(0.0);
        HBox.setHgrow(panel, Priority.ALWAYS);
        return panel;
    }

    private static Node view(Region content) {
        content.setPadding(new Insets(16.0));
        ScrollPane view = new ScrollPane(content);
        view.getStyleClass().add("reveal-view");
        view.setFitToWidth(true);
        view.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        view.setPrefHeight(VIEW_HEIGHT);
        return view;
    }
}
