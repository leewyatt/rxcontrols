package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.css.PseudoClass;
import javafx.geometry.HorizontalDirection;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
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
 * The RXSwitchButton page: a settings list, a master switch that enables its options,
 * the small size, inset thumbs, switches before their labels and a live dark-mode
 * preview.
 */
public final class RXSwitchButtonSamples {

    private static final PseudoClass DARK = PseudoClass.getPseudoClass("dark");

    private RXSwitchButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSwitchButton.description"),
                List.of(example("RXSwitchButton.usage1"),
                        example("RXSwitchButton.usage2")),
                List.of(
                        SampleCard.large(example("RXSwitchButton.settingsList.title"),
                                example("RXSwitchButton.settingsList.hint"),
                                settings()),
                        SampleCard.large(example("RXSwitchButton.masterSwitch.title"),
                                example("RXSwitchButton.masterSwitch.hint"),
                                master()),
                        SampleCard.medium(example("RXSwitchButton.darkMode.title"),
                                example("RXSwitchButton.darkMode.hint"),
                                darkMode()),
                        SampleCard.medium(example("RXSwitchButton.insetThumb.title"),
                                example("RXSwitchButton.insetThumb.hint"),
                                insetThumbs()),
                        SampleCard.medium(example("RXSwitchButton.smallSize.title"),
                                example("RXSwitchButton.smallSize.hint"),
                                small()),
                        SampleCard.medium(example("RXSwitchButton.switchFirst.title"),
                                example("RXSwitchButton.switchFirst.hint"),
                                leading())),
                SelectionIcons.STYLESHEET);
    }

    private static Node settings() {
        VBox list = new VBox(0.0,
                setting("wifi-icon", "sky", "Wi-Fi", ui("RXSwitchButton.homeNetwork"), true),
                setting("bluetooth-icon", "indigo", ui("RXSwitchButton.bluetooth"), ui("RXSwitchButton.2DevicesConnected"), true),
                setting("airplane-icon", "orange", ui("RXSwitchButton.airplaneMode"), ui("RXSwitchButton.turnsOffAllRadios"), false),
                setting("location-icon", "rose", ui("RXSwitchButton.location"), ui("RXSwitchButton.usedByMapsAndWeather"), false));
        list.getStyleClass().add("settings-list");
        list.setPrefWidth(340.0);
        list.setMaxWidth(Region.USE_PREF_SIZE);
        return list;
    }

    private static HBox setting(String iconClass, String color, String title, String hint, boolean on) {
        Region glyph = icon(iconClass);
        glyph.setMouseTransparent(true);
        HBox badge = new HBox(glyph);
        badge.setAlignment(Pos.CENTER);
        badge.getStyleClass().addAll("icon-badge", color);
        VBox texts = new VBox(1.0, text(title, "body"), text(hint, "hint"));
        HBox.setHgrow(texts, Priority.ALWAYS);
        RXSwitchButton toggle = new RXSwitchButton();
        toggle.setSelected(on);
        HBox row = new HBox(12.0, badge, texts, toggle);
        row.getStyleClass().add("setting-row");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node master() {
        RXSwitchButton all = new RXSwitchButton();
        all.setSelected(true);
        HBox head = row(ui("RXSwitchButton.allowNotifications"), all);
        head.getStyleClass().add("master-row");
        VBox options = new VBox(0.0,
                option(ui("common.sounds"), true),
                option(ui("RXSwitchButton.badgesOnTheAppIcon"), true),
                option(ui("RXSwitchButton.showPreviews"), false));
        options.getStyleClass().add("dependent");
        options.disableProperty().bind(all.selectedProperty().not());
        VBox box = new VBox(4.0, head, options);
        box.setPrefWidth(320.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static HBox option(String title, boolean on) {
        RXSwitchButton toggle = new RXSwitchButton();
        toggle.getStyleClass().add("small");
        toggle.setSelected(on);
        return row(title, toggle);
    }

    private static HBox row(String title, Node end) {
        Label label = text(title, "body");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(8.0, label, spacer, end);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("switch-row");
        return row;
    }

    private static Node darkMode() {
        Label title = text(SampleAuthor.NAME, "preview-title");
        Label body = text(ui("RXSwitchButton.2H").formatted(SampleAuthor.X_HANDLE), "preview-hint");
        VBox preview = new VBox(4.0, title, body);
        preview.getStyleClass().add("theme-preview");
        preview.setPrefWidth(200.0);
        preview.setMaxWidth(Region.USE_PREF_SIZE);

        RXSwitchButton dark = new RXSwitchButton(ui("RXSwitchButton.darkMode"));
        dark.getStyleClass().add("theme-switch");
        dark.selectedProperty().addListener((obs, was, now) -> preview.pseudoClassStateChanged(DARK, now));
        dark.setSelected(true);
        VBox box = new VBox(14.0, dark, preview);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node insetThumbs() {
        VBox column = new VBox(10.0,
                insetSwitch(ui("RXSwitchButton.autoSave"), "teal", true),
                insetSwitch(ui("RXSwitchButton.focusMode"), "violet", true),
                insetSwitch(ui("RXSwitchButton.lowPower"), "amber", true));
        column.setAlignment(Pos.CENTER_RIGHT);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }

    private static RXSwitchButton insetSwitch(String text, String color, boolean on) {
        RXSwitchButton toggle = new RXSwitchButton(text);
        toggle.getStyleClass().addAll("inset", color);
        toggle.setSelected(on);
        return toggle;
    }

    private static Node small() {
        RXSwitchButton regular = new RXSwitchButton(ui("common.default"));
        regular.setSelected(true);
        RXSwitchButton compact = new RXSwitchButton(ui("common.small"));
        compact.getStyleClass().add("small");
        compact.setSelected(true);
        VBox column = new VBox(10.0, regular, compact);
        column.setAlignment(Pos.CENTER_RIGHT);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }

    private static Node leading() {
        VBox column = new VBox(8.0,
                first(ui("RXSwitchButton.rememberMe"), true),
                first(ui("RXSwitchButton.keepMeSignedInFor30"), false));
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }

    private static RXSwitchButton first(String text, boolean on) {
        RXSwitchButton toggle = new RXSwitchButton(text);
        toggle.setSwitchPosition(HorizontalDirection.LEFT);
        toggle.setSelected(on);
        return toggle;
    }
}
