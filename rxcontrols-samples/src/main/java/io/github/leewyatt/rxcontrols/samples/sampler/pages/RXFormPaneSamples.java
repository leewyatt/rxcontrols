package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXDateRangePicker;
import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.widthFrame;

/**
 * The RXFormPane page: a search form in a resizable frame, a booking form with its messages
 * under the inputs, and a buyer form whose fields come and go.
 */
public final class RXFormPaneSamples {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int MAX_GUESTS = 4;

    private enum Buyer {
        PERSON, COMPANY
    }

    private RXFormPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXFormPane.description"),
                List.of(example("RXFormPane.usage1"),
                        example("RXFormPane.usage2")),
                List.of(
                        SampleCard.canvas(example("RXFormPane.search.title"),
                                example("RXFormPane.search.hint"),
                                search()),
                        SampleCard.large(example("RXFormPane.booking.title"),
                                example("RXFormPane.booking.hint"),
                                booking(life)),
                        SampleCard.large(example("RXFormPane.buyer.title"),
                                example("RXFormPane.buyer.hint"),
                                buyer(life))),
                LayoutKit.STYLESHEET);
    }

    // ==================== Search ====================

    private static Node search() {
        RXTextField customer = new RXTextField();
        RXSelectBox<String> status = new RXSelectBox<>();
        status.getItems().setAll(ui("common.all"), ui("common.open"), ui("common.paid"));
        status.getSelectionModel().select(0);
        RXDateRangePicker issued = new RXDateRangePicker();
        // Holds two whole dates: the form gives up a column before they are cut off.
        issued.setMinWidth(220.0);
        RXTextField department = new RXTextField();
        RXFormItem buttons = new RXFormItem(null,
                new HBox(8.0, solid(ui("common.search")), plain(ui("RXFormPane.clear"))));
        // A row of their own.
        RXFormPane.setColumnSpan(buttons, 2);

        RXFormPane form = new RXFormPane(
                new RXFormItem(ui("RXFormPane.customer"), customer),
                new RXFormItem(ui("RXFormPane.status"), status),
                new RXFormItem(ui("RXFormPane.issuedBetween"), issued),
                new RXFormItem(ui("RXFormPane.responsibleDepartment"), department),
                buttons);
        form.setMaxColumns(2);
        return widthFrame(form, 270.0);
    }

    /** Two date fields that share a label. */
    private static HBox dates(RXDatePicker from, RXDatePicker to) {
        Label dash = text("\u2013", "copy");
        dash.setMinWidth(Region.USE_PREF_SIZE);
        HBox dates = new HBox(8.0, from, dash, to);
        dates.setAlignment(Pos.CENTER_LEFT);
        for (RXDatePicker picker : List.of(from, to)) {
            picker.setPrefWidth(140.0);
            picker.setMinWidth(60.0);
            picker.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(picker, Priority.ALWAYS);
        }
        return dates;
    }

    // ==================== Booking ====================

    private static Node booking(SampleLifecycle life) {
        RXTextField name = new RXTextField();
        RXTextField email = new RXTextField();
        RXDatePicker arrival = new RXDatePicker();
        RXDatePicker departure = new RXDatePicker();
        RXIntegerField guests = new RXIntegerField(2);
        guests.setMaxWidth(70.0);
        RXFormItem nameItem = required(ui("common.name"), name);
        RXFormItem emailItem = required(ui("common.email"), email);
        emailItem.setHelpText(ui("RXFormPane.theConfirmationGoesHere"));
        RXFormItem stayItem = required(ui("RXFormPane.stay"), dates(arrival, departure));
        RXFormItem guestsItem = new RXFormItem(ui("RXFormPane.guests"), guests);

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, ui("RXFormPane.enterYourName"));
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(value -> !EMAIL.matcher(value.strip()).matches(), ui("common.enterAnAddressSuchAsAnn"));
        RXCheck stayCheck = validator.check(arrival.valueProperty(), departure.valueProperty())
                .errorIf(() -> arrival.getValue() == null || departure.getValue() == null,
                        ui("RXFormPane.chooseBothDates"))
                .errorIf(() -> !arrival.getValue().isBefore(departure.getValue()),
                        ui("RXFormPane.departureAfterArrival"));
        RXCheck guestsCheck = validator.check(guests.valueProperty())
                .errorIf(value -> value == null || value < 1, ui("RXFormPane.enterTheNumberOfGuests"))
                .warnIf(value -> value > MAX_GUESTS, ui("RXFormPane.extraBeds").formatted(MAX_GUESTS));
        // The check of the stay marks both date fields. Its message comes once.
        RXValidationFeedback feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameItem)
                .show(emailCheck, email, emailItem)
                .show(stayCheck, arrival, stayItem)
                .show(stayCheck, departure, stayItem)
                .show(guestsCheck, guests, guestsItem);
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        RXButton book = solid(ui("RXFormPane.book"));
        book.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(book, ui("RXFormPane.booked"));
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        RXButton example = plain(ui("RXFormPane.fillIn"));
        example.setOnAction(event -> {
            name.setText("Ann Lee");
            email.setText("ann@example.com");
            LocalDate today = LocalDate.now();
            arrival.setValue(today.plusDays(7));
            departure.setValue(today.plusDays(5));
            guests.setValue(MAX_GUESTS + 1);
            validator.validate();
        });
        return panel(new RXFormPane(nameItem, emailItem, stayItem, guestsItem,
                new RXFormItem(null, new HBox(8.0, book, example))));
    }

    // ==================== Buyer ====================

    private static Node buyer(SampleLifecycle life) {
        RXSegmentedControl<Buyer> kind = new RXSegmentedControl<>(
                RXSegmentedItem.of(Buyer.PERSON, ui("RXFormPane.person")),
                RXSegmentedItem.of(Buyer.COMPANY, ui("common.company")));
        kind.setValue(Buyer.PERSON);
        BooleanBinding forCompany = Bindings.equal(kind.valueProperty(), Buyer.COMPANY);
        RXTextField name = new RXTextField("Ann Lee");
        RXTextField company = new RXTextField();
        RXTextField taxNumber = new RXTextField();
        RXTextField city = new RXTextField();
        RXFormItem nameItem = required(ui("common.name"), name);
        RXFormItem companyItem = required(ui("RXFormPane.companyName"), company);
        RXFormItem taxItem = required(ui("RXFormPane.taxNumber"), taxNumber);
        RXFormItem cityItem = required(ui("common.city"), city);
        for (RXFormItem item : List.of(companyItem, taxItem)) {
            item.visibleProperty().bind(forCompany);
            item.managedProperty().bind(forCompany);
        }

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, ui("RXFormPane.enterYourName"));
        RXCheck companyCheck = validator.check(company.textProperty())
                .errorIf(String::isBlank, ui("RXFormPane.enterTheCompanyName"))
                .when(forCompany);
        RXCheck taxCheck = validator.check(taxNumber.textProperty())
                .errorIf(String::isBlank, ui("RXFormPane.enterTheTaxNumber"))
                .when(forCompany);
        RXCheck cityCheck = validator.check(city.textProperty())
                .errorIf(String::isBlank, ui("RXFormPane.enterTheCity"));
        RXValidationFeedback feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameItem)
                .show(companyCheck, company, companyItem)
                .show(taxCheck, taxNumber, taxItem)
                .show(cityCheck, city, cityItem);
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        RXButton next = solid(ui("RXFormPane.next"));
        next.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(next, ui("RXFormPane.complete"));
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        return panel(new RXFormPane(new RXFormItem(ui("RXFormPane.buyer"), kind), nameItem, companyItem, taxItem,
                cityItem, new RXFormItem(null, next)));
    }

    // ==================== Support ====================

    private static RXFormItem required(String label, Node content) {
        RXFormItem item = new RXFormItem(label, content);
        item.setRequired(true);
        return item;
    }

    private static Node panel(RXFormPane form) {
        VBox panel = new VBox(form);
        panel.getStyleClass().add("panel");
        return panel;
    }
}
