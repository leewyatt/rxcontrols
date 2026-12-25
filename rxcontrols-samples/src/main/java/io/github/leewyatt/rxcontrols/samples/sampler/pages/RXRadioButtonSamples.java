package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXRadioButton;
import javafx.css.PseudoClass;
import javafx.geometry.HorizontalDirection;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXRadioButton page: plan cards that highlight the picked plan, a shipping method
 * with a live total, the three sizes, colored priorities and radios after their labels.
 */
public final class RXRadioButtonSamples {

    private static final PseudoClass CHOSEN = PseudoClass.getPseudoClass("chosen");

    private RXRadioButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXRadioButton.description"),
                List.of(example("RXRadioButton.usage1"),
                        example("RXRadioButton.usage2")),
                List.of(
                        SampleCard.wide(example("RXRadioButton.planCards.title"),
                                example("RXRadioButton.planCards.hint"),
                                plans()),
                        SampleCard.large(example("RXRadioButton.shippingMethod.title"),
                                example("RXRadioButton.shippingMethod.hint"),
                                shipping()),
                        SampleCard.large(example("RXRadioButton.sizes.title"),
                                example("RXRadioButton.sizes.hint"),
                                sizes()),
                        SampleCard.large(example("RXRadioButton.priorityColors.title"),
                                example("RXRadioButton.priorityColors.hint"),
                                priorities()),
                        SampleCard.large(example("RXRadioButton.radioOnTheRight.title"),
                                example("RXRadioButton.radioOnTheRight.hint"),
                                payment())),
                SelectionIcons.STYLESHEET);
    }

    private static Node plans() {
        ToggleGroup group = new ToggleGroup();
        HBox row = new HBox(14.0,
                plan(group, ui("RXRadioButton.hobby"), 0, ui("RXRadioButton.1ProjectCommunitySupport")),
                plan(group, ui("common.pro"), 12, ui("RXRadioButton.unlimitedProjectsEmailSupport")),
                plan(group, ui("common.business"), 39, ui("RXRadioButton.ssoAuditLogPrioritySupport")));
        group.selectToggle(group.getToggles().get(1));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node plan(ToggleGroup group, String name, int price, String note) {
        RXRadioButton radio = new RXRadioButton(name);
        radio.setToggleGroup(group);
        Label amount = text(ui("common.dollarAmount").formatted(price), "price");
        Label per = text(ui("common.perMonth"), "hint");
        HBox priceRow = new HBox(4.0, amount, per);
        priceRow.setAlignment(Pos.BASELINE_LEFT);
        Label body = text(note, "hint");
        body.setWrapText(true);
        priceRow.getStyleClass().add("indent");
        body.getStyleClass().add("indent");
        VBox card = new VBox(4.0, radio, priceRow, body);
        card.getStyleClass().add("plan-card");
        card.setPrefWidth(180.0);
        card.setOnMouseClicked(event -> radio.setSelected(true));
        radio.selectedProperty().addListener((obs, was, now) -> card.pseudoClassStateChanged(CHOSEN, now));
        return card;
    }

    private static Node shipping() {
        ToggleGroup group = new ToggleGroup();
        VBox options = new VBox(0.0,
                method(group, ui("RXRadioButton.standard"), ui("RXRadioButton.5To7Days"), 0),
                method(group, ui("RXRadioButton.express"), ui("RXRadioButton.2BusinessDays"), 9),
                method(group, ui("RXRadioButton.overnight"), ui("RXRadioButton.nextMorning"), 24));
        Label total = text("", "total");
        total.setMaxWidth(Double.MAX_VALUE);
        group.selectedToggleProperty().addListener((obs, old, now) -> total.setText(total(now)));
        group.selectToggle(group.getToggles().get(0));
        VBox box = new VBox(8.0, options, total);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node method(ToggleGroup group, String name, String time, int price) {
        RXRadioButton radio = new RXRadioButton(name);
        radio.setToggleGroup(group);
        radio.setUserData(price);
        Label when = text(time, "hint");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label cost = text(price == 0 ? ui("common.free") : ui("common.dollarAmount").formatted(price), "body");
        HBox row = new HBox(8.0, radio, when, spacer, cost);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static String total(Toggle toggle) {
        int shipping = toggle == null ? 0 : (Integer) toggle.getUserData();
        return ui("RXRadioButton.orderTotal").formatted(58.0 + shipping);
    }

    private static Node sizes() {
        HBox row = new HBox(16.0,
                sized(ui("common.small"), "small"),
                sized(ui("common.default"), null),
                sized(ui("common.large"), "large"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node sized(String name, String styleClass) {
        ToggleGroup group = new ToggleGroup();
        RXRadioButton first = new RXRadioButton(ui("RXRadioButton.yes"));
        RXRadioButton other = new RXRadioButton(ui("RXRadioButton.no"));
        for (RXRadioButton radio : List.of(first, other)) {
            radio.setToggleGroup(group);
            if (styleClass != null) {
                radio.getStyleClass().add(styleClass);
            }
        }
        first.setSelected(true);
        return new VBox(0.0, text(name, "hint"), first, other);
    }

    private static Node priorities() {
        ToggleGroup group = new ToggleGroup();
        HBox row = new HBox(10.0,
                colored(group, ui("common.low"), "lime"),
                colored(group, ui("RXRadioButton.medium"), "amber"),
                colored(group, ui("common.high"), "rose"));
        group.selectToggle(group.getToggles().get(2));
        Label caption = text(ui("RXRadioButton.priorityOfTheBugReport"), "hint");
        VBox box = new VBox(6.0, caption, row);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXRadioButton colored(ToggleGroup group, String text, String color) {
        RXRadioButton radio = new RXRadioButton(text);
        radio.setToggleGroup(group);
        radio.getStyleClass().add(color);
        return radio;
    }

    private static Node payment() {
        ToggleGroup group = new ToggleGroup();
        VBox list = new VBox(0.0,
                trailing(group, ui("RXRadioButton.creditCard"), "card-icon"),
                trailing(group, ui("RXRadioButton.bankTransfer"), "bank-icon"),
                trailing(group, ui("RXRadioButton.payOnDelivery"), "truck-icon"));
        list.getStyleClass().add("option-list");
        group.selectToggle(group.getToggles().get(0));
        list.setPrefWidth(280.0);
        list.setMaxWidth(Region.USE_PREF_SIZE);
        return list;
    }

    private static RXRadioButton trailing(ToggleGroup group, String text, String iconClass) {
        RXRadioButton radio = new RXRadioButton(text, icon(iconClass));
        radio.setToggleGroup(group);
        radio.setRadioPosition(HorizontalDirection.RIGHT);
        radio.setMaxWidth(Double.MAX_VALUE);
        radio.getStyleClass().add("trailing");
        return radio;
    }
}
