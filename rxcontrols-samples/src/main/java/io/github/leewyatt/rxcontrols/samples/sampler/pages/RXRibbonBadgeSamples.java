package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.RXRibbonBadge.Position;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXRibbonBadge page: a pricing table, color classes on both sides, a long ribbon
 * text and a flat ribbon.
 */
public final class RXRibbonBadgeSamples {

    private static final List<String> COLORS = List.of("primary", "success", "warning", "danger");

    private RXRibbonBadgeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXRibbonBadge.description"),
                List.of(example("RXRibbonBadge.usage1"),
                        example("RXRibbonBadge.usage2")),
                List.of(
                        SampleCard.wide(example("RXRibbonBadge.pricingTable.title"),
                                example("RXRibbonBadge.pricingTable.hint"),
                                plan(ui("common.basic"), 0, ui("RXRibbonBadge.forPersonalNotes"),
                                        ui("common.free"), "info", false),
                                plan(ui("common.pro"), 12, ui("RXRibbonBadge.unlimitedProjects"),
                                        ui("RXRibbonBadge.mostPopular"), "primary", true),
                                plan(ui("common.team"), 29, ui("RXRibbonBadge.sharedWorkspaces"),
                                        ui("RXRibbonBadge.discount"), "danger", true)),
                        SampleCard.large(example("RXRibbonBadge.startSide.title"),
                                example("RXRibbonBadge.startSide.hint"),
                                colorRibbons(Position.START)),
                        SampleCard.large(example("RXRibbonBadge.endSide.title"),
                                example("RXRibbonBadge.endSide.hint"),
                                colorRibbons(Position.END)),
                        SampleCard.large(example("RXRibbonBadge.longText.title"),
                                example("RXRibbonBadge.longText.hint"),
                                ribbon(note(ui("RXRibbonBadge.springSale"), ui("RXRibbonBadge.endsOnSunday")),
                                        ui("RXRibbonBadge.freeShippingOnEveryOrderOver"), "success", Position.END)),
                        SampleCard.large(example("RXRibbonBadge.flatRibbon.title"),
                                example("RXRibbonBadge.flatRibbon.hint"),
                                flatRibbon())),
                SampleContent.class.getResource("rx-ribbon-badge-samples.css").toExternalForm());
    }

    private static Node colorRibbons(Position position) {
        List<String> plans = List.of(ui("common.starter"), ui("common.team"), ui("RXRibbonBadge.trial"), ui("common.archive"));
        List<String> notes = List.of(ui("RXRibbonBadge.oneSeat"), ui("RXRibbonBadge.upTo10Seats"),
                ui("RXRibbonBadge.14DaysLeft"), ui("RXRibbonBadge.readOnly"));
        GridPane grid = new GridPane();
        grid.setHgap(20.0);
        grid.setVgap(20.0);
        for (int i = 0; i < COLORS.size(); i++) {
            String color = COLORS.get(i);
            String text = Character.toUpperCase(color.charAt(0)) + color.substring(1);
            grid.add(ribbon(tile(plans.get(i), notes.get(i)), text, color, position), i % 2, i / 2);
        }
        return grid;
    }

    private static RXRibbonBadge ribbon(Node content, String text, String color, Position position) {
        RXRibbonBadge ribbon = new RXRibbonBadge(content, text);
        ribbon.getStyleClass().add(color);
        ribbon.setPosition(position);
        return ribbon;
    }

    private static Node flatRibbon() {
        RXRibbonBadge ribbon = ribbon(note(ui("RXRibbonBadge.weeklyReport"), ui("RXRibbonBadge.generatedEveryMondayAt0900")),
                ui("common.draft"), "warning", Position.END);
        ribbon.setOverhang(0.0);
        ribbon.setRibbonOffset(14.0);
        return ribbon;
    }

    private static Node tile(String name, String text) {
        Label title = new Label(name);
        title.getStyleClass().add("name");
        Label body = new Label(text);
        body.getStyleClass().add("note");
        VBox tile = new VBox(4.0, title, body);
        tile.getStyleClass().addAll("plan", "tile");
        return fixed(tile, 180.0);
    }

    private static Node note(String name, String text) {
        Label title = new Label(name);
        title.getStyleClass().add("name");
        Label body = new Label(text);
        body.getStyleClass().add("note");
        body.setWrapText(true);
        VBox note = new VBox(6.0, title, body);
        note.getStyleClass().addAll("plan", "sheet");
        return fixed(note, 280.0);
    }

    private static Node plan(String name, int price, String text, String ribbonText, String color,
                             boolean featured) {
        Label title = new Label(name);
        title.getStyleClass().add("name");
        Label amount = new Label(ui("common.dollarAmount").formatted(price));
        amount.getStyleClass().add("price");
        Label body = new Label(text);
        body.getStyleClass().add("note");
        body.setWrapText(true);
        VBox card = new VBox(6.0, title, amount, body);
        card.getStyleClass().add("plan");
        fixed(card, 160.0);
        if (featured) {
            card.getStyleClass().add("featured");
        }
        return ribbon(card, ribbonText, color, Position.END);
    }

    private static Region fixed(Region region, double width) {
        region.setPrefWidth(width);
        region.setMaxWidth(Region.USE_PREF_SIZE);
        return region;
    }
}
