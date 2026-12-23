package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAccordion;
import io.github.leewyatt.rxcontrols.RXAccordion.ExpandMode;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.RXTitledPane.IndicatorPosition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.area;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXAccordion page: a FAQ that keeps one answer open, shop filters that stay open
 * together with expand-all and collapse-all buttons, checkout steps as separate cards
 * that can stay open together, and notifications grouped by app with counts in the
 * headers.
 */
public final class RXAccordionSamples {

    private static final double AREA_WIDTH = 420.0;
    private static final double AREA_HEIGHT = 290.0;

    private RXAccordionSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXAccordion.description"),
                List.of(example("RXAccordion.usage1"),
                        example("RXAccordion.usage2")),
                List.of(
                        SampleCard.large(example("RXAccordion.fAQ.title"),
                                example("RXAccordion.fAQ.hint"),
                                faq()),
                        SampleCard.large(example("RXAccordion.shopFilters.title"),
                                example("RXAccordion.shopFilters.hint"),
                                filters()),
                        SampleCard.large(example("RXAccordion.checkoutSteps.title"),
                                example("RXAccordion.checkoutSteps.hint"),
                                checkout()),
                        SampleCard.large(example("RXAccordion.notificationsByApp.title"),
                                example("RXAccordion.notificationsByApp.hint"),
                                notifications())),
                NavKit.STYLESHEET);
    }

    // ==================== FAQ ====================

    private static Node faq() {
        String[][] faqData = {
                {ui("common.howDoIResetMyPassword"),
                        ui("RXAccordion.openSettingsChooseSecurityAndClick")},
                {ui("RXAccordion.canIChangeMyPlanLater"),
                        ui("RXAccordion.yesUpgradesApplyRightAwayA")},
                {ui("RXAccordion.whereIsMyDataStored"),
                        ui("RXAccordion.inTwoDataCentersInThe")},
                {ui("RXAccordion.doYouOfferAStudentDiscount"),
                        ui("RXAccordion.studentsAndTeachersGetHalfOff")},
                {ui("RXAccordion.howDoIDeleteMyAccount"),
                        ui("RXAccordion.goToSettingsAccountDeleteAccount")}};
        RXAccordion accordion = new RXAccordion();
        for (String[] entry : faqData) {
            Label answer = wrapped(entry[1], "copy");
            accordion.getPanes().add(new RXTitledPane(entry[0], answer));
        }
        accordion.getPanes().get(0).setExpanded(true);
        accordion.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, accordion);
    }

    // ==================== Shop filters ====================

    // One choice per pane keeps two or three open panes inside the card at once.
    private static Node filters() {
        RXTitledPane price = new RXTitledPane(ui("common.price"), new RXCheckBox(ui("RXAccordion.under50")));
        RXTitledPane brand = new RXTitledPane(ui("common.brand"), new RXCheckBox(ui("RXAccordion.northwindOnly")));
        RXTitledPane rating = new RXTitledPane(ui("RXAccordion.rating"), new RXCheckBox(ui("RXAccordion.4StarsAndUp")));
        RXAccordion accordion = new RXAccordion(price, brand, rating);
        accordion.setExpandMode(ExpandMode.MULTIPLE);
        price.setExpanded(true);
        rating.setExpanded(true);

        RXButton open = plain(ui("common.expandAll"));
        open.setOnAction(event -> accordion.expandAll());
        RXButton close = plain(ui("common.collapseAll"));
        close.setOnAction(event -> accordion.collapseAll());
        HBox buttons = new HBox(8.0, text(ui("common.filters"), "headline"), spacer(), open, close);
        buttons.setAlignment(Pos.CENTER_LEFT);
        ScrollPane scroll = new ScrollPane(accordion);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("plain");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox box = new VBox(10.0, buttons, scroll);
        box.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, box);
    }

    // ==================== Checkout steps ====================

    private static Node checkout() {
        RXTitledPane address = step(ui("RXAccordion.shippingAddress"), "truck-icon", "sky",
                wrapped("Ada Brooks, 12 Harbor Road, Bristol BS1 4RW", "copy"), pill(ui("common.done"), "lime"));
        ToggleGroup methods = new ToggleGroup();
        RXRadioButton card = new RXRadioButton(ui("RXAccordion.cardEnding4242"));
        RXRadioButton later = new RXRadioButton(ui("RXAccordion.payLater"));
        card.setToggleGroup(methods);
        later.setToggleGroup(methods);
        card.setSelected(true);
        RXTitledPane payment = step(ui("common.payment"), "card-icon", "violet", new VBox(8.0, card, later),
                pill(ui("common.toDo"), "amber"));
        RXTitledPane review = step(ui("RXAccordion.reviewOrder"), "cart-icon", "orange", new VBox(6.0,
                line(ui("common.deskLamp"), "$39.00"), line(ui("RXAccordion.shippingCost"), "$4.90"), line(ui("common.total"), "$43.90")), null);
        payment.setExpanded(true);
        RXAccordion accordion = new RXAccordion(address, payment, review);
        accordion.setExpandMode(ExpandMode.MULTIPLE);
        accordion.setExpandedSpacing(12.0);
        // All three steps open are taller than the card.
        ScrollPane scroll = new ScrollPane(accordion);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("plain");
        scroll.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, scroll);
    }

    private static RXTitledPane step(String title, String iconClass, String color, Node content, Node status) {
        RXTitledPane pane = new RXTitledPane(title, content);
        pane.setGraphic(icon(iconClass, color));
        pane.setHeaderTrailing(status);
        return pane;
    }

    private static Node line(String name, String amount) {
        HBox row = new HBox(text(name, "copy"), spacer(), text(amount, "copy"));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Notifications ====================

    private static Node notifications() {
        RXTitledPane mail = group(ui("common.mail"), "mail-icon", "sky", "3",
                ui("RXAccordion.invoiceForNovember"), ui("RXAccordion.lunchOnFriday"), ui("RXAccordion.yourOrderHasShipped"));
        RXTitledPane calendar = group(ui("common.calendar"), "calendar-icon", "rose", "2",
                ui("RXAccordion.designReviewAt1000"), ui("RXAccordion.dentistTomorrowAt1530"));
        RXTitledPane chat = group(ui("common.chat"), "chat-icon", "teal", "5",
                ui("RXAccordion.leeWyattTheBuildIsGreen"), ui("RXAccordion.anaSharedAFile"), ui("RXAccordion.3MoreMessages"));
        mail.setExpanded(true);
        RXAccordion accordion = new RXAccordion(mail, calendar, chat);
        accordion.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, accordion);
    }

    private static RXTitledPane group(String app, String iconClass, String color, String count, String... items) {
        VBox list = new VBox(8.0);
        for (String item : items) {
            HBox row = new HBox(8.0, icon("dot-icon", color, "tiny"), text(item, "copy"));
            row.setAlignment(Pos.CENTER_LEFT);
            list.getChildren().add(row);
        }
        RXTitledPane pane = new RXTitledPane(app, list);
        pane.setGraphic(icon(iconClass, color));
        pane.setHeaderTrailing(pill(count, color));
        pane.setIndicatorPosition(IndicatorPosition.END);
        return pane;
    }
}
