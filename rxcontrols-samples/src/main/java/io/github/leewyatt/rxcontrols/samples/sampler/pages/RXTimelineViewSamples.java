package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXTimelineItem;
import io.github.leewyatt.rxcontrols.RXTimelineItem.Type;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.RXTimelineView.Position;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.avatar;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorOf;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorValue;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.initials;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.paint;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTimelineView page: project milestones laid out horizontally, order tracking
 * with done, current and upcoming steps, an activity feed with times on the opposite
 * side, a release history on alternating sides, and a comment thread with custom
 * content.
 */
public final class RXTimelineViewSamples {

    private static final double VIEW_WIDTH = 400.0;

    private RXTimelineViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTimelineView.description"),
                List.of(example("RXTimelineView.usage1"),
                        example("RXTimelineView.usage2")),
                List.of(
                        SampleCard.wide(example("RXTimelineView.projectMilestones.title"),
                                example("RXTimelineView.projectMilestones.hint"),
                                milestones()),
                        SampleCard.large(example("RXTimelineView.orderTracking.title"),
                                example("RXTimelineView.orderTracking.hint"),
                                order()),
                        SampleCard.large(example("RXTimelineView.activityFeed.title"),
                                example("RXTimelineView.activityFeed.hint"),
                                activity()),
                        SampleCard.large(example("RXTimelineView.releaseHistory.title"),
                                example("RXTimelineView.releaseHistory.hint"),
                                releases()),
                        SampleCard.large(example("RXTimelineView.commentThread.title"),
                                example("RXTimelineView.commentThread.hint"),
                                comments())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Order tracking ====================

    private static Node order() {
        RXTimelineView timeline = new RXTimelineView(
                done(ui("common.orderPlaced"), ui("RXTimelineView.monJun80924"), ui("RXTimelineView.order20480With3Items")),
                done(ui("RXTimelineView.paymentConfirmed"), ui("RXTimelineView.monJun80931"),
                        ui("RXTimelineView.paidByCardEndingIn4242")),
                done(ui("common.shipped"), ui("RXTimelineView.tueJun91405"), ui("RXTimelineView.handedToTheCourierTrackingNumber")),
                step(ui("RXTimelineView.outForDelivery"), ui("RXTimelineView.today0840"),
                        ui("RXTimelineView.theCourierExpectsToArriveBetween"),
                        Type.PRIMARY, false),
                step(ui("common.delivered"), ui("RXTimelineView.expectedToday"), null, null, true));
        timeline.setDotSize(18.0);
        timeline.setItemSpacing(14.0);
        return fixed(timeline);
    }

    private static RXTimelineItem done(String title, String time, String description) {
        RXTimelineItem item = step(title, time, description, Type.SUCCESS, false);
        Region check = icon("check-icon");
        item.setDotGraphic(check);
        return item;
    }

    private static RXTimelineItem step(String title, String time, String description, Type type, boolean hollow) {
        RXTimelineItem item = new RXTimelineItem(title, time);
        if (description != null) {
            item.setDescription(description);
        }
        item.setType(type);
        item.setHollow(hollow);
        return item;
    }

    // ==================== Activity feed ====================

    private static Node activity() {
        RXTimelineView timeline = new RXTimelineView(
                feed("09:12", ui("RXTimelineView.leeWyattOpenedThePullRequest"),
                        ui("RXTimelineView.addStickyHeadersToTheList"), Type.PRIMARY),
                feed("09:40", ui("RXTimelineView.ciPassed"), ui("RXTimelineView.2930TestsIn34S"), Type.SUCCESS),
                feed("10:05", ui("RXTimelineView.miaChenAskedForChanges"), ui("RXTimelineView.pleaseKeepTheOldMethodFor"), Type.WARNING),
                feed("11:30", ui("RXTimelineView.leeWyattPushed2Commits"), null, Type.INFO),
                feed("12:02", ui("RXTimelineView.miaChenApproved"), null, Type.SUCCESS),
                feed("12:10", ui("RXTimelineView.mergedIntoDevelop"), null, Type.PRIMARY));
        timeline.setOppositeContentVisible(true);
        timeline.setPrefWidth(440.0);
        return timeline;
    }

    private static RXTimelineItem feed(String time, String title, String description, Type type) {
        RXTimelineItem item = new RXTimelineItem(title);
        if (description != null) {
            item.setDescription(description);
        }
        item.setType(type);
        item.setOppositeContent(new Label(time));
        return item;
    }

    // ==================== Release history ====================

    private static Node releases() {
        RXTimelineView timeline = new RXTimelineView(
                release("2.4", ui("RXTimelineView.nov2026"), ui("RXTimelineView.collapsibleListGroups")),
                release("2.3", ui("RXTimelineView.sep2026"), ui("RXTimelineView.kanbanBoardAndMasonryView")),
                release("2.2", ui("RXTimelineView.jun2026"), ui("RXTimelineView.dateAndTimePickers")),
                release("2.1", ui("RXTimelineView.mar2026"), ui("RXTimelineView.darkTheme")),
                release("2.0", ui("RXTimelineView.jan2026"), ui("RXTimelineView.newSkinsForEveryControl")));
        timeline.setPosition(Position.ALTERNATE);
        timeline.getItems().get(0).setType(Type.SUCCESS);

        Label status = text(ui("RXTimelineView.clickAReleaseToReadIts"), "hint");
        timeline.setOnItemClicked(event -> status.setText(ui("RXTimelineView.releaseNotesFor")
                .formatted(event.getItem().getTitle(), event.getItem().getDescription())));
        status.setWrapText(true);
        VBox box = new VBox(14.0, timeline, status);
        box.setAlignment(Pos.TOP_CENTER);
        box.setPrefWidth(VIEW_WIDTH);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXTimelineItem release(String version, String date, String text) {
        RXTimelineItem item = new RXTimelineItem(ui("RXTimelineView.version").formatted(version), date);
        item.setDescription(text);
        return item;
    }

    // ==================== Comment thread ====================

    private static Node comments() {
        RXTimelineView timeline = new RXTimelineView(
                comment("Lee Wyatt", ui("common.2H"), ui("RXTimelineView.theNewListHeadersLookGreat")),
                comment("Mia Chen", ui("common.1H"), ui("RXTimelineView.theyAreStickyByDefaultTry")),
                comment("Lee Wyatt", ui("RXTimelineView.45Min"), ui("RXTimelineView.ohNiceIMissedThatMerging")),
                comment("Sam Ortega", ui("RXTimelineView.5Min"), ui("RXTimelineView.releasedIn24")));
        timeline.setDotSize(10.0);
        timeline.setAxisSpacing(14.0);
        return fixed(timeline);
    }

    private static RXTimelineItem comment(String author, String elapsed, String message) {
        Label avatar = avatar(30.0);
        avatar.setText(initials(author));
        paint(avatar, colorOf(author));
        Label name = text(author, "name");
        Label time = text(ui("RXTimelineView.ago").formatted(elapsed), "note");
        HBox meta = new HBox(8.0, name, time);
        meta.setAlignment(Pos.BASELINE_LEFT);
        Label body = text(message, "body");
        body.setWrapText(true);
        VBox bubble = new VBox(3.0, meta, body);
        bubble.getStyleClass().add("bubble");
        HBox row = new HBox(10.0, avatar, bubble);
        row.setAlignment(Pos.TOP_LEFT);

        RXTimelineItem item = new RXTimelineItem();
        item.setContent(row);
        item.setDotFill(colorValue(colorOf(author)));
        return item;
    }

    // ==================== Project milestones ====================

    private static Node milestones() {
        RXTimelineItem kickoff = milestone(ui("RXTimelineView.kickoff"), ui("RXTimelineView.jan12"), Type.SUCCESS);
        RXTimelineItem research = milestone(ui("common.research"), ui("RXTimelineView.feb3"), Type.SUCCESS);
        RXTimelineItem design = milestone(ui("common.design"), ui("RXTimelineView.mar16"), Type.SUCCESS);
        RXTimelineItem beta = milestone(ui("common.beta"), ui("RXTimelineView.may4"), Type.PRIMARY);
        beta.setDescription(ui("common.inProgress"));
        RXTimelineItem launch = milestone(ui("RXTimelineView.launch"), ui("RXTimelineView.jun22"), null);
        launch.setHollow(true);
        launch.setDotFill(Color.web("#f97316"));
        launch.setLineFill(Color.web("#f97316"));
        RXTimelineItem review = milestone(ui("common.review"), ui("RXTimelineView.aug1"), null);
        review.setHollow(true);

        RXTimelineView timeline = new RXTimelineView(kickoff, research, design, beta, launch, review);
        timeline.setOrientation(Orientation.HORIZONTAL);
        timeline.setItemSpacing(36.0);
        ScrollPane scroll = new ScrollPane(timeline);
        scroll.getStyleClass().add("plain-scroll");
        scroll.setFitToHeight(true);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(540.0);
        scroll.setMaxWidth(Region.USE_PREF_SIZE);
        return scroll;
    }

    private static RXTimelineItem milestone(String title, String date, Type type) {
        RXTimelineItem item = new RXTimelineItem(title, date);
        item.setType(type);
        return item;
    }

    // ==================== Helpers ====================

    private static Node fixed(RXTimelineView timeline) {
        timeline.setPrefWidth(VIEW_WIDTH);
        return timeline;
    }
}
