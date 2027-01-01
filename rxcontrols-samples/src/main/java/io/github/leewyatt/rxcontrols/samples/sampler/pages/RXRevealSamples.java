package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXReveal.Pose;
import io.github.leewyatt.rxcontrols.RXReveal.ShowTrigger;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Separator;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.iconBadge;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.text;

/**
 * Demonstrates groups of cards that enter when the page is shown or scrolled to them, each in its
 * own way.
 */
public final class RXRevealSamples {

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
                        SampleCard.canvas(example("RXReveal.onScroll.title"),
                                example("RXReveal.onScroll.hint"), entrances())),
                MotionKit.STYLESHEET);
    }

    // ==================== On scroll ====================

    private static Node entrances() {
        VBox groups = new VBox(80.0,
                entrance(ui("RXReveal.rise"), Pose.below(48.0),
                        tile("palette-icon", "sky", ui("common.design")),
                        tile("code-icon", "sky", ui("common.code")),
                        tile("check-icon", "sky", ui("common.review")),
                        tile("bolt-icon", "sky", ui("common.deploy")),
                        tile("calendar-icon", "sky", ui("common.calendar")),
                        tile("task-icon", "sky", ui("common.toDo")),
                        tile("file-icon", "sky", ui("common.docs"))),
                entrance(ui("RXReveal.fromTheSide"), Pose.offset(-64.0, 0.0),
                        tile("mail-icon", "violet", ui("common.mail")),
                        tile("chat-icon", "violet", ui("common.chat")),
                        tile("bell-icon", "violet", ui("common.alerts")),
                        tile("search-icon", "violet", ui("common.search")),
                        tile("settings-icon", "violet", ui("common.settings"))),
                entrance(ui("RXReveal.grow"), Pose.FADE.withScale(0.5),
                        tile("cloud-icon", "teal", ui("common.files")),
                        tile("upload-icon", "teal", ui("common.upload")),
                        tile("download-icon", "teal", ui("common.download")),
                        tile("lock-icon", "teal", ui("common.security")),
                        tile("share-icon", "teal", ui("common.share")),
                        tile("copy-icon", "teal", ui("common.copy")),
                        tile("archive-icon", "teal", ui("common.archive")),
                        tile("delete-icon", "teal", ui("common.delete"))),
                entrance(ui("RXReveal.turn"), Pose.below(32.0).withRotate(-20.0),
                        tile("bag-icon", "amber", ui("common.order")),
                        tile("card-icon", "amber", ui("common.payment")),
                        tile("truck-icon", "amber", ui("common.shipping")),
                        tile("gift-icon", "amber", ui("common.delivered")),
                        tile("tag-icon", "amber", ui("common.onSale")),
                        tile("swap-icon", "amber", ui("common.refunded"))),
                entrance(ui("RXReveal.drop"), Pose.above(64.0),
                        tile("play-icon", "rose", ui("common.videos")),
                        tile("photo-icon", "rose", ui("common.photos")),
                        tile("music-icon", "rose", ui("common.music")),
                        tile("star-icon", "rose", ui("common.starred")),
                        tile("volume-up-icon", "rose", ui("common.sounds")),
                        tile("heart-icon", "rose", ui("common.following")),
                        tile("airplane-icon", "rose", ui("common.travel"))));
        VBox rows = new VBox(40.0, defaults(), new Separator(), groups);
        clipToCard(rows);
        return rows;
    }

    // Keeps the cards that come from the side inside the border of the example card.
    private static void clipToCard(Region rows) {
        final double outset = 15.0;
        Rectangle clip = new Rectangle(-outset, -outset, 0.0, 0.0);
        clip.widthProperty().bind(rows.widthProperty().add(2.0 * outset));
        clip.heightProperty().bind(rows.heightProperty().add(2.0 * outset));
        rows.setClip(clip);
    }

    private static Node defaults() {
        RXTilePane cards = grid(
                figure("bag-icon", "rose", ui("common.revenue"), "$12,480"),
                figure("star-icon", "amber", ui("common.customers"), "1,204"),
                figure("code-icon", "teal", ui("common.projects"), "18"),
                figure("mail-icon", "violet", ui("common.reports"), "96"));
        RXReveal reveal = reveal(cards);
        // Lets the page fade in first, which would hide most of the motion.
        reveal.setEnterDelay(Duration.millis(200.0));
        return section(ui("common.default"), cards);
    }

    private static Node entrance(String name, Pose from, Node... tiles) {
        RXTilePane cards = grid(tiles);
        RXReveal reveal = reveal(cards);
        reveal.setEnterFrom(from);
        reveal.setEnterDuration(Duration.millis(500.0));
        reveal.setStaggerDelay(Duration.millis(80.0));
        return section(name, cards);
    }

    // The scroll pane of the sampler page is the view that triggers it.
    private static RXReveal reveal(Pane cards) {
        RXReveal reveal = new RXReveal(cards.getChildren());
        reveal.setShowTrigger(ShowTrigger.EACH_TIME_IN_VIEW);
        return reveal;
    }

    private static Node section(String name, Node cards) {
        return new VBox(10.0, text(name, "headline"), cards);
    }

    private static RXTilePane grid(Node... cards) {
        RXTilePane grid = new RXTilePane(cards);
        grid.setPrefTileWidth(100.0);
        grid.setMaxColumns(4);
        grid.setItemsJustify(RXItemsJustify.STRETCH);
        grid.setHgap(12.0);
        grid.setVgap(12.0);
        grid.setAnimated(false);
        return grid;
    }

    private static Node figure(String iconClass, String color, String title, String value) {
        return panel(Pos.TOP_LEFT, iconBadge(iconClass, color), text(title, "muted"), text(value, "price"));
    }

    private static Node tile(String iconClass, String color, String title) {
        Region tile = panel(Pos.CENTER, iconBadge(iconClass, color), text(title, "copy-strong"));
        tile.getStyleClass().add("tile");
        return tile;
    }

    private static Region panel(Pos alignment, Node... content) {
        VBox panel = new VBox(6.0, content);
        panel.setAlignment(alignment);
        panel.getStyleClass().add("feature-panel");
        return panel;
    }
}
