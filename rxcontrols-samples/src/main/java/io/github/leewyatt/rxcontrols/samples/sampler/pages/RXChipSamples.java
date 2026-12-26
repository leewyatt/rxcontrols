package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXChip page: filter chips with a live count, removable tags, chips with icons and
 * avatars, status colors, quick-reply suggestion chips and font-driven sizes.
 */
public final class RXChipSamples {

    private RXChipSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXChip.description"),
                List.of(example("RXChip.usage1"),
                        example("RXChip.usage2")),
                List.of(
                        SampleCard.large(example("RXChip.filterChips.title"),
                                example("RXChip.filterChips.hint"),
                                filters()),
                        SampleCard.large(example("RXChip.removableTags.title"),
                                example("RXChip.removableTags.hint"),
                                tags()),
                        SampleCard.large(example("RXChip.iconsAndAvatars.title"),
                                example("RXChip.iconsAndAvatars.hint"),
                                graphics()),
                        SampleCard.large(example("RXChip.statusColors.title"),
                                example("RXChip.statusColors.hint"),
                                statuses()),
                        SampleCard.large(example("RXChip.suggestedReplies.title"),
                                example("RXChip.suggestedReplies.hint"),
                                replies()),
                        SampleCard.large(example("RXChip.sizes.title"),
                                example("RXChip.sizes.hint"),
                                sizes())),
                SelectionIcons.STYLESHEET);
    }

    private static Node filters() {
        RXFlowPane row = flow(
                filter(ui("RXChip.vegetarian"), true), filter(ui("RXChip.glutenFree"), false), filter(ui("RXChip.spicy"), false),
                filter(ui("RXChip.under30Min"), true), filter(ui("RXChip.kids"), false));
        Label count = text("", "hint");
        Runnable update = () -> {
            long on = row.getChildren().stream().filter(n -> ((RXChip) n).isSelected()).count();
            count.setText(on == 0 ? ui("RXChip.showingAll124Recipes")
                    : ui("RXChip.recipes").formatted(124 / (on * 3)));
        };
        row.getChildren().forEach(n -> ((RXChip) n).selectedProperty().addListener((obs, was, now) -> update.run()));
        update.run();
        return column(row, count);
    }

    private static RXChip filter(String text, boolean selected) {
        RXChip chip = new RXChip(text);
        chip.setSelectable(true);
        chip.setSelected(selected);
        return chip;
    }

    private static Node tags() {
        RXFlowPane row = flow();
        RXButton reset = new RXButton(ui("RXChip.restoreTags"));
        reset.setOnAction(event -> fillTags(row));
        fillTags(row);
        return column(row, reset);
    }

    private static void fillTags(RXFlowPane row) {
        row.getChildren().clear();
        for (String tag : List.of("javafx", ui("common.desktopTag"), ui("common.uiTag"),
                ui("RXChip.openSourceTag"), "java17")) {
            RXChip chip = new RXChip(tag);
            chip.setRemovable(true);
            chip.setOnRemoveRequest(event -> row.getChildren().remove(chip));
            row.getChildren().add(chip);
        }
    }

    private static Node graphics() {
        RXAvatar avatar = new RXAvatar();
        avatar.setText("LW");
        avatar.setPrefSize(22.0, 22.0);
        avatar.getStyleClass().add("chip-avatar");
        RXChip person = new RXChip("Lee Wyatt", avatar);
        person.getStyleClass().add("person");
        return flow(
                new RXChip(ui("RXChip.addToCalendar"), icon("calendar-icon")),
                new RXChip(ui("RXChip.directions"), icon("directions-icon")),
                new RXChip(ui("common.share"), icon("share-icon")),
                person);
    }

    private static Node statuses() {
        return flow(status(ui("RXChip.paid"), "lime"), status(ui("RXChip.pending"), "amber"), status(ui("RXChip.overdue"), "rose"),
                status(ui("common.draft"), "sky"), status(ui("common.refunded"), "violet"));
    }

    private static RXChip status(String text, String color) {
        RXChip chip = new RXChip(text);
        chip.getStyleClass().addAll("status", color);
        return chip;
    }

    private static Node replies() {
        Label reply = text(ui("RXChip.reply").formatted("—"), "reply");
        RXFlowPane row = flow();
        for (String text : List.of(ui("RXChip.soundsGood"), ui("RXChip.onMyWay"), ui("RXChip.canWeTalkLater"), ui("RXChip.thanksALot"))) {
            RXChip chip = new RXChip(text);
            chip.setOnAction(event -> reply.setText(ui("RXChip.reply").formatted(text)));
            row.getChildren().add(chip);
        }
        return column(row, reply);
    }

    private static Node sizes() {
        RXFlowPane row = flow(sized(ui("common.small"), "chip-small"), sized(ui("common.default"), null),
                sized(ui("common.large"), "chip-large"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXChip sized(String text, String styleClass) {
        RXChip chip = new RXChip(text);
        chip.setSelectable(true);
        chip.setSelected(true);
        if (styleClass != null) {
            chip.getStyleClass().add(styleClass);
        }
        return chip;
    }

    private static RXFlowPane flow(Node... chips) {
        RXFlowPane flow = new RXFlowPane(8.0, 8.0, chips);
        flow.setPrefWrapLength(420.0);
        flow.setMaxWidth(440.0);
        return flow;
    }

    private static Node column(Node... nodes) {
        VBox box = new VBox(12.0, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(440.0);
        return box;
    }
}
