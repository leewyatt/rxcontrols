package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXSegmentedControl page: a time range driving a figure, a view switcher with
 * icons, a full-width sign-in switch, equal segment widths, colored indicators, and an
 * optional choice with a disabled segment.
 */
public final class RXSegmentedControlSamples {

    private RXSegmentedControlSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSegmentedControl.description"),
                List.of(example("RXSegmentedControl.usage1"),
                        example("RXSegmentedControl.usage2")),
                List.of(
                        SampleCard.medium(example("RXSegmentedControl.timeRange.title"),
                                example("RXSegmentedControl.timeRange.hint"),
                                timeRange()),
                        SampleCard.medium(example("RXSegmentedControl.viewSwitcher.title"),
                                example("RXSegmentedControl.viewSwitcher.hint"),
                                viewSwitcher()),
                        SampleCard.large(example("RXSegmentedControl.fullWidth.title"),
                                example("RXSegmentedControl.fullWidth.hint"),
                                signIn()),
                        SampleCard.large(example("RXSegmentedControl.equalSegmentWidths.title"),
                                example("RXSegmentedControl.equalSegmentWidths.hint"),
                                equalWidths()),
                        SampleCard.large(example("RXSegmentedControl.colors.title"),
                                example("RXSegmentedControl.colors.hint"),
                                colors()),
                        SampleCard.large(example("RXSegmentedControl.optionalAndDisabled.title"),
                                example("RXSegmentedControl.optionalAndDisabled.hint"),
                                optional())),
                SelectionIcons.STYLESHEET);
    }

    private static Node timeRange() {
        Map<String, Integer> revenue = Map.of(
                "day", 1_920, "week", 12_480, "month", 51_300, "year", 604_000);
        RXSegmentedControl<String> range = new RXSegmentedControl<>(
                RXSegmentedItem.of("day", ui("common.dayLabel")),
                RXSegmentedItem.of("week", ui("common.weekLabel")),
                RXSegmentedItem.of("month", ui("common.monthLabel")),
                RXSegmentedItem.of("year", ui("common.yearLabel")));
        range.setValue("week");
        Label caption = text("", "hint");
        caption.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXSegmentedControl." + range.getValue() + "Revenue"), range.valueProperty()));
        Label figure = text("", "figure");
        figure.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXSegmentedControl.revenue").formatted(revenue.get(range.getValue())),
                range.valueProperty()));
        VBox numbers = new VBox(2.0, caption, figure);
        numbers.setAlignment(Pos.CENTER);
        VBox box = new VBox(14.0, range, numbers);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node viewSwitcher() {
        RXSegmentedControl<String> view = new RXSegmentedControl<>(
                RXSegmentedItem.of("grid", ui("RXSegmentedControl.grid"), icon("grid-icon")),
                RXSegmentedItem.of("list", ui("RXSegmentedControl.list"), icon("list-icon")),
                RXSegmentedItem.of("board", ui("RXSegmentedControl.board"), icon("board-icon")));
        view.getStyleClass().add("with-icons");
        view.setValue("list");
        RXSegmentedControl<String> compact = new RXSegmentedControl<>(
                iconOnly("grid", "grid-icon", ui("RXSegmentedControl.grid")),
                iconOnly("list", "list-icon", ui("RXSegmentedControl.list")),
                iconOnly("board", "board-icon", ui("RXSegmentedControl.board")));
        compact.getStyleClass().add("with-icons");
        compact.valueProperty().bindBidirectional(view.valueProperty());
        VBox box = new VBox(14.0, view, compact);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static RXSegmentedItem<String> iconOnly(String value, String iconClass, String tip) {
        RXSegmentedItem<String> item = new RXSegmentedItem<>(value, tip);
        item.setContent(icon(iconClass));
        item.setTooltip(new Tooltip(tip));
        return item;
    }

    private static Node signIn() {
        RXSegmentedControl<String> mode = new RXSegmentedControl<>(
                RXSegmentedItem.of("in", ui("common.signIn")),
                RXSegmentedItem.of("up", ui("common.createAccount")));
        mode.setBlock(true);
        TextField email = new TextField();
        email.setPromptText(ui("common.email"));
        TextField name = new TextField();
        name.setPromptText(ui("common.fullName"));
        name.visibleProperty().bind(mode.valueProperty().isEqualTo("up"));
        name.managedProperty().bind(name.visibleProperty());
        // Takes the name field's row while signing in, so switching modes does not
        // resize the card, and with it the row and the cards beside it.
        Label reserve = text(ui("RXSegmentedControl.newHerePickCreateAccountAbove")
                .formatted(ui("common.createAccount")), "hint");
        reserve.minHeightProperty().bind(email.heightProperty());
        reserve.prefHeightProperty().bind(email.heightProperty());
        reserve.visibleProperty().bind(name.visibleProperty().not());
        reserve.managedProperty().bind(reserve.visibleProperty());
        VBox form = new VBox(10.0, mode, name, email, reserve);
        form.getStyleClass().add("form-panel");
        form.setPrefWidth(300.0);
        form.setMaxWidth(Region.USE_PREF_SIZE);
        return form;
    }

    private static Node equalWidths() {
        RXSegmentedControl<String> natural = sizes();
        RXSegmentedControl<String> equal = sizes();
        equal.setEqualSegmentWidth(true);
        VBox box = new VBox(6.0, text(ui("common.default"), "hint"), natural, text("equalSegmentWidth", "hint"), equal);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXSegmentedControl<String> sizes() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>(
                RXSegmentedItem.of("all", ui("common.all")),
                RXSegmentedItem.of("unread", ui("RXSegmentedControl.unread")),
                RXSegmentedItem.of("mentions", ui("RXSegmentedControl.mentions")),
                RXSegmentedItem.of("me", ui("common.me")));
        control.getStyleClass().add("compact");
        control.setValue("unread");
        return control;
    }

    private static Node colors() {
        VBox box = new VBox(12.0,
                colored("teal", ui("RXSegmentedControl.song"), ui("RXSegmentedControl.album"),
                        ui("RXSegmentedControl.artist"), ui("RXSegmentedControl.playlist")),
                colored("orange", ui("common.hot"), ui("common.new"), ui("RXSegmentedControl.top"), ui("RXSegmentedControl.rising")),
                colored("violet", ui("common.light"), ui("common.dark"), ui("RXSegmentedControl.dim"), ui("RXSegmentedControl.auto")));
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node colored(String color, String... texts) {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        for (String value : texts) {
            control.getItems().add(RXSegmentedItem.of(value, value));
        }
        // block lets the box stretch all three to the widest one.
        control.setBlock(true);
        control.getStyleClass().addAll(color, "compact");
        return control;
    }

    private static Node optional() {
        RXSegmentedControl<String> size = optionalFilter("M", "S", "M", "L", "XL");
        disable(size, 3, ui("RXSegmentedControl.soldOut"));
        RXSegmentedControl<String> color = optionalFilter(null, ui("RXSegmentedControl.black"),
                ui("RXSegmentedControl.white"), ui("RXSegmentedControl.sand"), ui("RXSegmentedControl.red"));
        disable(color, 3, ui("RXSegmentedControl.outOfStock"));
        Label status = text("", "hint");
        status.textProperty().bind(Bindings.createStringBinding(
                () -> String.join(" · ",
                        size.getValue() == null ? ui("RXSegmentedControl.anySize")
                                : ui("RXSegmentedControl.size").formatted(size.getValue()),
                        color.getValue() == null ? ui("RXSegmentedControl.anyColor") : color.getValue()),
                size.valueProperty(), color.valueProperty()));
        VBox box = new VBox(10.0, size, color, status);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXSegmentedControl<String> optionalFilter(String value, String... texts) {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        for (String text : texts) {
            control.getItems().add(RXSegmentedItem.of(text, text));
        }
        control.setAllowEmptySelection(true);
        control.setBlock(true);
        control.setValue(value);
        return control;
    }

    private static void disable(RXSegmentedControl<String> control, int index, String reason) {
        control.getItems().get(index).setDisable(true);
        control.getItems().get(index).setTooltip(new Tooltip(reason));
    }

}
