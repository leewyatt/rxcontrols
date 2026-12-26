package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.RXTitledPane.IndicatorPosition;
import io.github.leewyatt.rxcontrols.RXTitledPane.ToggleTrigger;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Supplier;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.area;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;

/**
 * The RXTitledPane page: a settings section with an icon, a section whose header
 * switch turns the feature on without opening it, build output that only the arrow
 * opens, and an activity panel whose content is built the first time it opens.
 */
public final class RXTitledPaneSamples {

    private static final double AREA_WIDTH = 420.0;
    private static final double AREA_HEIGHT = 260.0;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private RXTitledPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTitledPane.description"),
                List.of(example("RXTitledPane.usage1"),
                        example("RXTitledPane.usage2")),
                List.of(
                        SampleCard.large(example("RXTitledPane.settingsSection.title"),
                                example("RXTitledPane.settingsSection.hint"),
                                appearance()),
                        SampleCard.large(example("RXTitledPane.switchInTheHeader.title"),
                                example("RXTitledPane.switchInTheHeader.hint"),
                                backup()),
                        SampleCard.large(example("RXTitledPane.openWithTheArrow.title"),
                                example("RXTitledPane.openWithTheArrow.hint"),
                                buildLog()),
                        SampleCard.large(example("RXTitledPane.builtOnFirstOpen.title"),
                                example("RXTitledPane.builtOnFirstOpen.hint"),
                                activity())),
                NavKit.STYLESHEET);
    }

    // ==================== Settings section ====================

    private static Node appearance() {
        ToggleGroup theme = new ToggleGroup();
        HBox themes = new HBox(14.0);
        for (String name : List.of(ui("common.light"), ui("common.dark"), ui("RXTitledPane.system"))) {
            RXRadioButton radio = new RXRadioButton(name);
            radio.setToggleGroup(theme);
            themes.getChildren().add(radio);
        }
        theme.selectToggle(theme.getToggles().get(2));
        VBox content = new VBox(12.0,
                text(ui("RXTitledPane.theme"), "muted"), themes,
                row(ui("RXTitledPane.compactLists"), false),
                row(ui("RXTitledPane.showFileExtensions"), true));
        RXTitledPane pane = new RXTitledPane(ui("common.appearance"), content);
        pane.setGraphic(icon("palette-icon", "violet"));
        pane.setExpanded(true);
        pane.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, pane);
    }

    // ==================== Switch in the header ====================

    private static Node backup() {
        RXSwitchButton enabled = new RXSwitchButton();
        enabled.setSelected(true);
        Label state = text("", "muted");
        state.textProperty().bind(Bindings.when(enabled.selectedProperty())
                .then(ui("RXTitledPane.nextBackupTonightAt0200")).otherwise(ui("RXTitledPane.backupsAreOff")));
        VBox content = new VBox(12.0,
                state,
                row(ui("RXTitledPane.includePhotos"), true),
                row(ui("RXTitledPane.onlyOnWiFi"), true),
                row(ui("RXTitledPane.keep30DaysOfVersions"), false));
        content.disableProperty().bind(enabled.selectedProperty().not());
        RXTitledPane pane = new RXTitledPane(ui("RXTitledPane.automaticBackup"), content);
        pane.setGraphic(icon("cloud-icon", "sky"));
        pane.setHeaderTrailing(enabled);
        pane.setExpanded(true);
        pane.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, pane);
    }

    // ==================== Open with the arrow ====================

    private static Node buildLog() {
        VBox log = new VBox(3.0,
                text("> Task :compileJava", "code"),
                text("> Task :processResources", "code"),
                text("> Task :test  412 tests passed", "code"),
                text("> Task :jar", "code"),
                text("BUILD SUCCESSFUL in 38s", "code", "success"));
        RXTitledPane pane = new RXTitledPane(ui("RXTitledPane.build1842OnMain"), log);
        pane.setGraphic(icon("check-icon", "lime"));
        pane.setHeaderTrailing(pill(ui("RXTitledPane.passed"), "lime"));
        pane.setToggleTrigger(ToggleTrigger.INDICATOR);
        pane.setIndicatorPosition(IndicatorPosition.END);
        pane.setExpanded(true);

        RXTitledPane failed = new RXTitledPane(ui("RXTitledPane.build1841OnFeatureLogin"), new VBox(3.0,
                text("> Task :test", "code"),
                text("LoginTest > rejectsEmptyPassword FAILED", "code", "failure")));
        failed.setGraphic(icon("close-icon", "rose"));
        failed.setHeaderTrailing(pill(ui("RXTitledPane.failed"), "rose"));
        failed.setToggleTrigger(ToggleTrigger.INDICATOR);
        failed.setIndicatorPosition(IndicatorPosition.END);

        VBox box = new VBox(12.0, pane, failed);
        box.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, box);
    }

    // ==================== Built on first open ====================

    private static Node activity() {
        RXTitledPane week = lazy(ui("RXTitledPane.activityThisWeek"), "chart-icon", "orange", RXTitledPaneSamples::chart);
        RXTitledPane pages = lazy(ui("RXTitledPane.topPages"), "file-icon", "sky", RXTitledPaneSamples::topPages);
        VBox box = new VBox(12.0, week, pages);
        box.setPrefWidth(AREA_WIDTH);
        return area(AREA_WIDTH, AREA_HEIGHT, box);
    }

    private static RXTitledPane lazy(String title, String iconClass, String color, Supplier<Node> content) {
        Label built = text(ui("RXTitledPane.notBuiltYet"), "muted");
        RXTitledPane pane = new RXTitledPane(title);
        pane.setGraphic(icon(iconClass, color));
        pane.setHeaderTrailing(built);
        pane.setContentFactory(() -> {
            built.setText(ui("RXTitledPane.builtAt").formatted(LocalTime.now().format(CLOCK)));
            return content.get();
        });
        return pane;
    }

    private static Node topPages() {
        VBox rows = new VBox(6.0);
        String[][] pages = {{"/pricing", NumberFormat.getIntegerInstance().format(1204)}, {"/blog/release-notes", "866"}, {"/docs/install", "512"}};
        for (String[] page : pages) {
            HBox row = new HBox(text(page[0], "copy"), spacer(), text(page[1], "muted"));
            rows.getChildren().add(row);
        }
        return rows;
    }

    private static Node chart() {
        String[] days = {ui("common.mon"), ui("common.tue"), ui("common.wed"), ui("common.thu"), ui("common.fri"),
                ui("common.sat"), ui("common.sun")};
        int[] values = {42, 66, 54, 80, 71, 30, 22};
        HBox bars = new HBox(14.0);
        bars.setAlignment(Pos.BOTTOM_CENTER);
        for (int i = 0; i < days.length; i++) {
            Region bar = new Region();
            bar.getStyleClass().addAll("bar", "orange");
            bar.setPrefSize(26.0, values[i] * 1.2);
            bar.setMaxHeight(Region.USE_PREF_SIZE);
            VBox column = new VBox(4.0, bar, text(days[i], "muted"));
            column.setAlignment(Pos.BOTTOM_CENTER);
            bars.getChildren().add(column);
        }
        return bars;
    }

    // ==================== Shared ====================

    private static Node row(String label, boolean on) {
        RXSwitchButton toggle = new RXSwitchButton();
        toggle.setSelected(on);
        HBox row = new HBox(10.0, text(label, "copy"), spacer(), toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
