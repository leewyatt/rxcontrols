package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXSelectBox page shows a searchable time zone list, issue labels with a
 * custom summary and restorable defaults, grouped cities, ten thousand orders,
 * a leading icon next to a read-only box, and a popup footer with an action.
 * Every searchable box shows a placeholder when nothing matches the search.
 */
public final class RXSelectBoxSamples {

    private static final double BOX_WIDTH = 240.0;

    private static final List<String> TIME_ZONES = List.of(
            "Pacific/Honolulu", "America/Anchorage", "America/Los_Angeles", "America/Denver",
            "America/Chicago", "America/New_York", "America/Sao_Paulo", "Atlantic/Azores",
            "Europe/London", "Europe/Paris", "Europe/Berlin", "Africa/Cairo", "Europe/Moscow",
            "Asia/Dubai", "Asia/Kolkata", "Asia/Bangkok", "Asia/Shanghai", "Asia/Tokyo",
            "Australia/Sydney", "Pacific/Auckland");

    private static final List<String[]> CITIES = List.of(
            new String[]{"Canada", "Montreal"}, new String[]{"Canada", "Toronto"}, new String[]{"Canada", "Vancouver"},
            new String[]{"China", "Beijing"}, new String[]{"China", "Shanghai"}, new String[]{"China", "Shenzhen"},
            new String[]{"Germany", "Berlin"}, new String[]{"Germany", "Hamburg"}, new String[]{"Germany", "Munich"},
            new String[]{"Japan", "Kyoto"}, new String[]{"Japan", "Osaka"}, new String[]{"Japan", "Tokyo"},
            new String[]{"Spain", "Barcelona"}, new String[]{"Spain", "Madrid"}, new String[]{"Spain", "Seville"},
            new String[]{"United States", "New York"}, new String[]{"United States", "San Francisco"},
            new String[]{"United States", "Seattle"});

    private RXSelectBoxSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSelectBox.description"),
                List.of(example("RXSelectBox.usage1"),
                        example("RXSelectBox.usage2")),
                List.of(
                        SampleCard.medium(example("RXSelectBox.searchableList.title"),
                                example("RXSelectBox.searchableList.hint"),
                                timeZone()),
                        SampleCard.medium(example("RXSelectBox.multipleChoice.title"),
                                example("RXSelectBox.multipleChoice.hint"),
                                labels()),
                        SampleCard.medium(example("RXSelectBox.groupedItems.title"),
                                example("RXSelectBox.groupedItems.hint"),
                                cities()),
                        SampleCard.medium(example("RXSelectBox.tenThousandItems.title"),
                                example("RXSelectBox.tenThousandItems.hint"),
                                orders()),
                        SampleCard.medium(example("RXSelectBox.iconAndReadOnly.title"),
                                example("RXSelectBox.iconAndReadOnly.hint"),
                                assignees()),
                        SampleCard.medium(example("RXSelectBox.popupFooter.title"),
                                example("RXSelectBox.popupFooter.hint"),
                                footer())),
                SelectionIcons.STYLESHEET);
    }

    private static Node timeZone() {
        RXSelectBox<String> box = sized(new RXSelectBox<>(FXCollections.observableArrayList(TIME_ZONES)));
        box.setPromptText(ui("RXSelectBox.chooseATimeZone"));
        box.setSearchPromptText(ui("RXSelectBox.searchTimeZones"));
        box.setPlaceholder(noMatches(ui("RXSelectBox.noZones")));
        box.getSelectionModel().select("Europe/Berlin");
        return withSummary(box, ui("RXSelectBox.meetingsAreShownIn"));
    }

    private static Node labels() {
        List<String> labelsData = List.of(
                ui("common.bug"), ui("common.feature"), ui("common.design"), ui("common.docs"), ui("common.performance"),
                        ui("common.security"), ui("RXSelectBox.goodFirstIssue"), ui("RXSelectBox.helpWanted"));
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList(labelsData));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.setPrefWidth(300.0);
        box.setPromptText(ui("RXSelectBox.addLabels"));
        box.setPlaceholder(noMatches(ui("RXSelectBox.noLabels")));
        box.setSelectAllButtonVisible(true);
        box.setClearButtonVisible(true);
        box.setSelectedItemsConverter(new StringConverter<>() {
            @Override
            public String toString(List<String> items) {
                final int maxNamedLabels = 2;
                if (items.size() > maxNamedLabels) {
                    return count("RXSelectBox.label", items.size());
                }
                return items.size() + " · " + String.join(", ", items);
            }

            @Override
            public List<String> fromString(String text) {
                return List.of();
            }
        });
        List<String> defaults = List.of(ui("common.bug"), ui("common.performance"));
        box.clearAndSelectItems(defaults);
        RXButton restore = new RXButton(ui("RXSelectBox.restoreDefaults"));
        restore.getStyleClass().add("flat");
        restore.setOnAction(event -> box.clearAndSelectItems(defaults));
        return column(box, restore);
    }

    private static Node cities() {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (String[] city : CITIES) {
            items.add(city[1] + ", " + city[0]);
        }
        RXSelectBox<String> box = sized(new RXSelectBox<>(items));
        box.setPromptText(ui("RXSelectBox.pickAnOffice"));
        box.setPlaceholder(noMatches(ui("RXSelectBox.noOffices")));
        box.setSectionKeyFactory(item -> item.substring(item.indexOf(", ") + 2));
        box.getSelectionModel().select("New York, United States");
        return withSummary(box, ui("RXSelectBox.office"));
    }

    private static Node orders() {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int i = 1; i <= 10_000; i++) {
            items.add(String.format(ui("RXSelectBox.order"), i));
        }
        RXSelectBox<String> box = sized(new RXSelectBox<>(items));
        box.setPromptText(ui("RXSelectBox.findAnOrder"));
        box.setSearchPromptText(ui("RXSelectBox.typeAnOrderNumber"));
        box.setPlaceholder(noMatches(ui("RXSelectBox.noOrders")));
        box.setVisibleRowCount(10);
        return withSummary(box, ui("RXSelectBox.selected"));
    }

    private static Node assignees() {
        List<String> people = List.of("Lee Wyatt", "Ada Brooks", "Sam Ortega", "Mia Chen");
        RXSelectBox<String> owner = sized(new RXSelectBox<>(FXCollections.observableArrayList(people)));
        owner.setGraphic(icon("person-icon"));
        owner.setPromptText(ui("common.assignTo"));
        owner.setPlaceholder(noMatches(ui("RXSelectBox.noPeople")));
        owner.getSelectionModel().select("Lee Wyatt");
        RXSelectBox<String> reporter = sized(new RXSelectBox<>(FXCollections.observableArrayList(people)));
        reporter.setGraphic(icon("flag-icon"));
        reporter.getSelectionModel().select("Mia Chen");
        reporter.setReadOnly(true);
        return column(text(ui("RXSelectBox.assignee"), "hint"), owner, text(ui("RXSelectBox.reporterReadOnly"), "hint"), reporter);
    }

    private static Node footer() {
        RXSelectBox<String> box = sized(new RXSelectBox<>(FXCollections.observableArrayList(
                ui("common.inbox"), ui("RXSelectBox.receipts"), ui("common.travel"), ui("RXSelectBox.newsletters"),
                        ui("RXSelectBox.work"))));
        box.setPromptText(ui("common.moveToFolder"));
        box.setSearchable(false);
        box.setGraphic(icon("folder-icon"));
        RXButton manage = new RXButton(ui("RXSelectBox.manageFolders"));
        manage.getStyleClass().add("flat");
        manage.setMaxWidth(Double.MAX_VALUE);
        manage.setAlignment(Pos.CENTER_LEFT);
        manage.setOnAction(event -> box.hide());
        box.setPopupFooter(manage);
        box.getSelectionModel().select(ui("RXSelectBox.receipts"));
        return withSummary(box, ui("RXSelectBox.folder"));
    }

    private static RXSelectBox<String> sized(RXSelectBox<String> box) {
        box.setPrefWidth(BOX_WIDTH);
        return box;
    }

    // A single row: the popup leaves one row of room for an empty list.
    private static Node noMatches(String message) {
        HBox row = new HBox(6.0, icon("search-icon"), text(message, "hint"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node withSummary(RXSelectBox<String> box, String pattern) {
        Label summary = NavKit.wrapped("", "hint");
        summary.setMaxWidth(BOX_WIDTH);
        summary.textProperty().bind(Bindings.createStringBinding(
                () -> box.getSelectedItem() == null ? ui("RXSelectBox.notSelected")
                        : pattern.formatted(box.getSelectedItem()),
                box.getSelectionModel().selectedItemProperty()));
        return column(box, summary);
    }

    private static Node column(Node... nodes) {
        VBox column = new VBox(8.0, nodes);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }
}
