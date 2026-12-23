package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXTextField page: an icon, an action and both slots at once, units and addons, a
 * status mark and a shortcut hint.
 */
public final class RXTextFieldSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXTextFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTextField.description"),
                List.of(example("RXTextField.usage1"),
                        example("RXTextField.usage2")),
                List.of(
                        SampleCard.medium(example("RXTextField.leadingIcon.title"),
                                example("RXTextField.leadingIcon.hint"),
                                searchField()),
                        SampleCard.medium(example("RXTextField.trailingAction.title"),
                                example("RXTextField.trailingAction.hint"),
                                copyField()),
                        SampleCard.medium(example("RXTextField.bothSlots.title"),
                                example("RXTextField.bothSlots.hint"),
                                clearableField()),
                        SampleCard.medium(example("RXTextField.unitsAndAddons.title"),
                                example("RXTextField.unitsAndAddons.hint"),
                                unitFields()),
                        SampleCard.medium(example("RXTextField.statusMark.title"),
                                example("RXTextField.statusMark.hint"),
                                statusField()),
                        SampleCard.medium(example("RXTextField.shortcutHint.title"),
                                example("RXTextField.shortcutHint.hint"),
                                shortcutField())),
                SampleContent.class.getResource("rx-text-field-samples.css").toExternalForm());
    }

    private static Node searchField() {
        RXTextField field = field(null);
        field.setPromptText(ui("RXTextField.searchComponents"));
        field.setLeading(glyph("search-glyph"));
        return field;
    }

    private static Node copyField() {
        RXTextField field = field("https://example.com/invite/7Q2K");
        field.setEditable(false);
        RXCopyButton copy = FieldSlots.trailingAddon(field, new RXCopyButton());
        copy.setCopiedText(null);
        copy.setFocusTraversable(false);
        copy.setContentFactory(() -> RXCopyButton.textContent(field.getText()));
        field.setTrailing(copy);
        return field;
    }

    private static Node clearableField() {
        RXTextField field = field("Ada Lovelace");
        field.setPromptText(ui("common.fullName"));
        field.setLeading(glyph("user-glyph"));

        Region clearGlyph = glyph("clear-glyph");
        clearGlyph.setMouseTransparent(true);
        StackPane clear = new StackPane(clearGlyph);
        clear.getStyleClass().add("clear-button");
        clear.setOnMouseClicked(event -> {
            field.clear();
            field.requestFocus();
        });
        clear.visibleProperty().bind(field.textProperty().isNotEmpty());
        field.setTrailing(clear);
        return field;
    }

    private static Node unitFields() {
        RXTextField weight = field("72");
        weight.setTrailing(FieldSlots.unit("kg"));
        RXTextField site = field("example");
        site.setLeading(FieldSlots.leadingAddon(site, "https://"));
        site.setTrailing(FieldSlots.trailingAddon(site, ".com"));
        return new VBox(12.0, weight, site);
    }

    private static Node statusField() {
        RXTextField field = field("aurora-team");
        field.setPromptText(ui("common.username"));
        field.setLeading(FieldSlots.unit("@"));
        Label available = new Label(ui("common.available"), glyph("check-glyph"));
        available.getStyleClass().add("status");
        field.setTrailing(available);
        return field;
    }

    private static Node shortcutField() {
        RXTextField field = field(null);
        field.setPromptText(ui("RXTextField.jumpToPage"));
        field.setLeading(glyph("search-glyph"));
        Label keys = new Label("Ctrl K");
        keys.getStyleClass().add("keycap");
        field.setTrailing(keys);
        return field;
    }

    private static RXTextField field(String text) {
        RXTextField field = new RXTextField(text);
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }

    private static Region glyph(String styleClass) {
        return FieldSlots.glyph(styleClass);
    }
}
