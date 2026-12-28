package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipSet;
import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import io.github.leewyatt.rxcontrols.layout.RXCol;
import io.github.leewyatt.rxcontrols.layout.RXColSpec;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.glyph;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.iconButton;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.wrapped;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * The panel beside the home page title: a few components working together on cards
 * about the library itself, its author and a star on GitHub.
 */
final class HomeSpotlight {

    // The panel is half the hero at most, so it pairs its cards up at a smaller width.
    private static final RXBreakpointProfile PROFILE = RXBreakpointProfile.builder()
            .columnCount(24)
            .breakpoint(RXBreakpoint.XS, 0.0)
            .breakpoint(RXBreakpoint.SM, 360.0)
            .build();


    private HomeSpotlight() {
    }

    /**
     * Builds the panel.
     *
     * @param controls    the number of controls in the sampler
     * @param transitions the number of page transition presets
     * @param browse      opens the first component page
     * @param openLink    opens a web address in the browser
     * @return the panel
     */
    static Node create(int controls, int transitions, Runnable browse, Consumer<String> openLink) {
        RXRow row = new RXRow();
        row.setBreakpointProfile(PROFILE);
        row.setHgap(14.0);
        row.setVgap(14.0);
        row.setAlign(RXRow.Align.STRETCH);

        VBox side = new VBox(14.0, starCard(openLink), authorCard(openLink));
        VBox.setVgrow(side.getChildren().get(0), Priority.ALWAYS);
        row.getChildren().addAll(
                half(libraryCard(controls, transitions, browse)),
                half(side));
        row.getStyleClass().add("home-spotlight");
        return row;
    }

    private static RXCol half(Node content) {
        RXCol col = new RXCol(content);
        col.setXs(RXColSpec.of(24));
        col.setSm(RXColSpec.of(12));
        return col;
    }

    // ==================== Library ====================

    private static Node libraryCard(int controls, int transitions, Runnable browse) {
        HBox count = new HBox(6.0, text(String.valueOf(controls), "big-number"), text(msg("home.components"), "caption"));
        count.setAlignment(Pos.BASELINE_LEFT);
        RXButton all = new RXButton(msg("home.all"));
        all.getStyleClass().add("violet-button");
        all.setMaxWidth(Double.MAX_VALUE);
        all.setOnAction(event -> browse.run());

        Region gap = new Region();
        VBox.setVgrow(gap, Priority.ALWAYS);
        VBox card = new VBox(10.0,
                text("RXControls", "brand"),
                count,
                text(msg("home.license"), "caption"),
                check(msg("home.transitions", transitions)),
                check(msg("home.virtual")),
                check(msg("home.responsive")),
                gap,
                all);
        card.getStyleClass().addAll("spotlight-card", "library-card");

        RXBorderBeam beam = new RXBorderBeam(card);
        beam.getStyleClass().add("violet-beam");
        beam.setLineWidth(2.0);
        beam.setBeamSize(120.0);
        beam.setCycleDuration(Duration.seconds(4.0));

        // The ribbon sits over the beam, so the beam runs round the card under it.
        RXRibbonBadge ribbon = new RXRibbonBadge(beam, msg("home.openSource"));
        ribbon.getStyleClass().add("violet-ribbon");
        ribbon.setRibbonOffset(16.0);
        return ribbon;
    }

    private static Node check(String value) {
        HBox line = new HBox(8.0, glyph("check-glyph"), wrapped(value, "copy"));
        line.setAlignment(Pos.TOP_LEFT);
        return line;
    }

    // ==================== Star ====================

    private static Node starCard(Consumer<String> openLink) {
        VBox card = new VBox(10.0, wrapped(msg("home.like"), "strong"),
                starButton(openLink), wrapped(msg("home.starHint"), "caption"));
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("spotlight-card");
        return card;
    }

    private static RXButton starButton(Consumer<String> openLink) {
        RXButton starButton = new RXButton(msg("home.star"), glyph("star-glyph"));
        starButton.setMinWidth(Region.USE_PREF_SIZE);
        starButton.setOnAction(event -> openLink.accept(SamplerHome.REPO_URL));
        return starButton;
    }

    // ==================== Author ====================

    private static RXButton emailButton(Consumer<String> openLink) {
        return iconButton("mail-glyph", msg("home.email", SampleAuthor.EMAIL),
                () -> openLink.accept("mailto:" + SampleAuthor.EMAIL));
    }

    private static Node authorCard(Consumer<String> openLink) {
        HBox head = new HBox(6.0, text(SampleAuthor.NAME, "name-pill"), text(msg("home.author"), "caption"), spacer(),
                emailButton(openLink));
        head.setAlignment(Pos.CENTER_LEFT);
        RXChipSet roles = new RXChipSet(new RXChip(msg("home.freelancer")), new RXChip(msg("home.consultant")));
        roles.setHgap(6.0);
        roles.setVgap(6.0);
        VBox card = new VBox(10.0, head, roles);
        card.getStyleClass().addAll("spotlight-card", "author-card");
        return card;
    }

    // ==================== Compact strip ====================

    /**
     * Builds the one-line strip that stands in for the panel where the hero is too narrow
     * for it: the star on the leading side, the author and contact on the trailing side.
     *
     * @param openLink opens a web address in the browser
     * @return the strip
     */
    static Node strip(Consumer<String> openLink) {
        FlowPane starHead = new FlowPane(8.0, 4.0, text(msg("home.like"), "strong"),
                text(msg("home.apache"), "caption"));
        HBox starLine = new HBox(12.0, starButton(openLink), wrapped(msg("home.starHint"), "caption"));
        starLine.setAlignment(Pos.CENTER_LEFT);
        VBox starSide = new VBox(10.0, starHead, starLine);

        Label name = text(SampleAuthor.NAME, "name-pill");
        name.setMinWidth(Region.USE_PREF_SIZE);
        HBox authorHead = new HBox(8.0, name, text(msg("home.author"), "caption"), spacer(), emailButton(openLink));
        authorHead.setAlignment(Pos.CENTER_LEFT);
        Hyperlink available = new Hyperlink(msg("home.available"));
        available.getStyleClass().add("available");
        available.setOnAction(event -> openLink.accept("mailto:" + SampleAuthor.EMAIL));
        FlowPane roles = new FlowPane(6.0, 6.0, new RXChip(msg("home.freelancer")), new RXChip(msg("home.consultant")),
                available);
        roles.setAlignment(Pos.CENTER_LEFT);
        VBox authorSide = new VBox(10.0, authorHead, roles);
        // The divider is the author side's leading border, dropped once the halves stack.
        authorSide.getStyleClass().add("author-side");

        RXRow row = HomeKit.row(24.0, 12.0);
        row.setAlign(RXRow.Align.CENTER);
        row.getChildren().addAll(HomeKit.col(starSide, 24, 11, 11), HomeKit.col(authorSide, 24, 13, 13));
        row.getStyleClass().addAll("spotlight-card", "spotlight-strip");
        return row;
    }
}
