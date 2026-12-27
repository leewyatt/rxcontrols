package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.layout.RXFormPane.LabelPlacement;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import javafx.beans.binding.Bindings;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Showcase for {@link RXFormPane} and {@link RXFormItem}: an event form with inputs of all kinds.
 * The panel covers the width of the form, the place, the alignment and the widths of the labels,
 * the columns and the gaps, and for the fields the required marks, help texts, errors and
 * warnings, the language, hidden fields and right-to-left.
 */
public class RXFormPaneShowcase extends RXShowcaseApplication {

    private enum Messages {
        NONE("None"), ERROR("An error"), BOTH("An error and a warning"), LONG("Two at one field");

        private final String label;

        Messages(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final Map<String, List<String>> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put("English", List.of("Title", "Kind", "Dates", "Speakers", "Reachable with public transport",
                "Notes"));
        LABELS.put("Deutsch", List.of("Titel", "Art", "Termin", "Vortragende",
                "Mit \u00F6ffentlichen Verkehrsmitteln erreichbar", "Notizen"));
        LABELS.put("\u4E2D\u6587", List.of("\u6807\u9898", "\u7C7B\u578B", "\u65E5\u671F", "\u4E3B\u8BB2\u4EBA",
                "\u516C\u5171\u4EA4\u901A\u53EF\u8FBE", "\u5907\u6CE8"));
    }

    private final RXTextField titleField = new RXTextField("Open house");
    private final RXFormItem titleItem = new RXFormItem(null, titleField);
    private final RXFormItem kindItem = new RXFormItem();
    private final RXFormItem datesItem = new RXFormItem();
    private final RXFormItem speakersItem = new RXFormItem();
    private final RXFormItem transportItem = new RXFormItem();
    private final RXFormItem notesItem = new RXFormItem();
    private final List<RXFormItem> labeled =
            List.of(titleItem, kindItem, datesItem, speakersItem, transportItem, notesItem);
    private final RXFormPane form = new RXFormPane();
    private final StackPane frame = new StackPane(form);

    @Override
    protected String title() {
        return "RXFormPane";
    }

    @Override
    protected String subtitle() {
        return "Labels and inputs that line up";
    }

    @Override
    protected double sceneWidth() {
        return 1360.0;
    }

    @Override
    protected double sceneHeight() {
        return 800.0;
    }

    @Override
    protected double controlPaneWidth() {
        return 400.0;
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        RXSelectBox<String> kind = new RXSelectBox<>();
        kind.getItems().setAll(List.of("Talk", "Workshop", "Exhibition"));
        kind.getSelectionModel().select(1);
        kindItem.setContent(kind);

        DatePicker from = new DatePicker();
        DatePicker to = new DatePicker();
        from.setPrefWidth(130.0);
        to.setPrefWidth(130.0);
        Label dash = new Label("\u2013");
        dash.setMinWidth(Region.USE_PREF_SIZE);
        HBox dates = new HBox(8.0, from, dash, to);
        dates.setAlignment(Pos.CENTER_LEFT);
        datesItem.setContent(dates);

        RXChipInput<String> speakers = new RXChipInput<>();
        speakers.getChips().addAll("Nora", "Priya", "Tom");
        speakersItem.setContent(speakers);

        ToggleGroup transport = new ToggleGroup();
        RadioButton yes = new RadioButton("Yes");
        RadioButton no = new RadioButton("No");
        yes.setToggleGroup(transport);
        no.setToggleGroup(transport);
        yes.setSelected(true);
        transportItem.setContent(new HBox(16.0, yes, no));

        TextArea notes = new TextArea();
        notes.setPrefRowCount(3);
        notesItem.setContent(notes);

        Button save = new Button("Save");
        save.setDefaultButton(true);
        RXFormItem buttons = new RXFormItem(null, new HBox(8.0, save, new Button("Cancel")));

        form.getChildren().addAll(labeled);
        form.getChildren().add(buttons);
        form.setPadding(new Insets(24.0));
        applyLanguage("English");

        frame.setMaxWidth(Region.USE_PREF_SIZE);
        frame.setStyle("-fx-border-color: -fx-box-border; -fx-border-style: segments(4, 4);");
        StackPane.setAlignment(frame, Pos.TOP_CENTER);
        ScrollPane scrollPane = new ScrollPane(new StackPane(frame));
        scrollPane.setFitToWidth(true);
        return scrollPane;
    }

    private void applyLanguage(String language) {
        List<String> texts = LABELS.get(language);
        for (int i = 0; i < labeled.size(); i++) {
            labeled.get(i).setLabel(texts.get(i));
        }
    }

    // ==================== Panel ====================

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Width", widthGrid()),
                section("Labels", labelsGrid()),
                section("Columns and gaps", columnsGrid()),
                section("Fields", fieldsGrid()),
                section("Messages", messagesGrid()));
    }

    private Node widthGrid() {
        Slider width = createSlider(240.0, 900.0, 640.0);
        frame.prefWidthProperty().bind(width.valueProperty());
        return createGrid(row("Form width", width, createValueLabel(width, "%.0f px")));
    }

    private Node labelsGrid() {
        ChoiceBox<LabelPlacement> placement = choice(form.labelPlacementProperty(), LabelPlacement.values());
        ChoiceBox<HPos> halignment = choice(form.labelHalignmentProperty(), HPos.values());

        CheckBox computed = new CheckBox("As wide as the longest label");
        computed.setSelected(true);
        Slider pref = createSlider(40.0, 240.0, 120.0);
        pref.disableProperty().bind(computed.selectedProperty());
        form.prefLabelWidthProperty().bind(Bindings.when(computed.selectedProperty())
                .then(Region.USE_COMPUTED_SIZE).otherwise(pref.valueProperty()));
        Slider max = createSlider(40.0, 320.0, form.getMaxLabelWidth());
        form.maxLabelWidthProperty().bind(max.valueProperty());
        Slider minContent = createSlider(80.0, 400.0, form.getMinContentWidth());
        form.minContentWidthProperty().bind(minContent.valueProperty());
        Slider gap = createSlider(0.0, 40.0, form.getLabelGap());
        form.labelGapProperty().bind(gap.valueProperty());
        return createGrid(
                row("Placement", placement),
                row("Alignment", halignment),
                row(computed),
                row("Label width", pref, createValueLabel(pref, "%.0f px")),
                row("Max width", max, createValueLabel(max, "%.0f px")),
                row("Label gap", gap, createValueLabel(gap, "%.0f px")),
                row("Min content", minContent, createValueLabel(minContent, "%.0f px")));
    }

    private Node columnsGrid() {
        Slider columns = createSlider(1.0, 4.0, form.getMaxColumns());
        columns.setMajorTickUnit(1.0);
        columns.setMinorTickCount(0);
        columns.setSnapToTicks(true);
        columns.valueProperty().addListener((observable, oldValue, newValue) ->
                form.setMaxColumns((int) Math.round(newValue.doubleValue())));
        Slider hgap = createSlider(0.0, 60.0, form.getHgap());
        form.hgapProperty().bind(hgap.valueProperty());
        Slider vgap = createSlider(0.0, 60.0, form.getVgap());
        form.vgapProperty().bind(vgap.valueProperty());
        CheckBox wide = new CheckBox("Notes over two columns");
        wide.selectedProperty().addListener((observable, oldValue, newValue) ->
                RXFormPane.setColumnSpan(notesItem, newValue ? 2 : null));
        return createGrid(
                row("Max columns", columns, createValueLabel(columns, "%.0f")),
                row("Horizontal gap", hgap, createValueLabel(hgap, "%.0f px")),
                row("Vertical gap", vgap, createValueLabel(vgap, "%.0f px")),
                row(wide));
    }

    private Node fieldsGrid() {
        ChoiceBox<String> language = new ChoiceBox<>();
        language.getItems().setAll(LABELS.keySet());
        language.setValue("English");
        language.valueProperty().addListener((observable, oldValue, newValue) -> applyLanguage(newValue));

        CheckBox required = new CheckBox("Required title and dates");
        titleItem.requiredProperty().bind(required.selectedProperty());
        datesItem.requiredProperty().bind(required.selectedProperty());
        required.setSelected(true);
        CheckBox help = new CheckBox("Help texts");
        help.selectedProperty().addListener((observable, oldValue, newValue) -> {
            titleItem.setHelpText(newValue ? "Shown on the poster and in the calendar." : null);
            speakersItem.setHelpText(newValue ? "Press Enter after each name." : null);
        });
        help.setSelected(true);
        // The field with the longest label.
        SimpleBooleanProperty transportShown = new SimpleBooleanProperty(true);
        transportItem.visibleProperty().bind(transportShown);
        transportItem.managedProperty().bind(transportShown);
        CheckBox transport = new CheckBox("Public transport field");
        transport.selectedProperty().bindBidirectional(transportShown);
        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((observable, oldValue, newValue) ->
                frame.setNodeOrientation(newValue ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));
        return createGrid(row("Language", language), row(required), row(help), row(transport), row(rightToLeft));
    }

    private Node messagesGrid() {
        ChoiceBox<Messages> messages = new ChoiceBox<>();
        messages.getItems().setAll(Messages.values());
        messages.setValue(Messages.NONE);
        messages.valueProperty().addListener((observable, oldValue, newValue) -> showMessages(newValue));
        Label note = new Label("Set through getMessages() here. A validated form shows them with "
                + "RXValidationFeedback.show(check, input, item).");
        note.setWrapText(true);
        note.setMinHeight(Region.USE_PREF_SIZE);
        return createGrid(row("Show", messages), row(note));
    }

    private void showMessages(Messages messages) {
        titleItem.getMessages().clear();
        datesItem.getMessages().clear();
        switch (messages) {
            case ERROR -> titleItem.getMessages().setAll(RXValidationMessage.error("Another event has this title"));
            case BOTH -> {
                titleItem.getMessages().setAll(RXValidationMessage.error("Another event has this title"));
                datesItem.getMessages().setAll(RXValidationMessage.warning("The second day is a public holiday"));
            }
            case LONG -> datesItem.getMessages().setAll(
                    RXValidationMessage.error("The hall is booked on the first day, and on the days after it "
                            + "only the small rooms on the second floor are free until six in the evening"),
                    RXValidationMessage.warning("The second day is a public holiday"));
            default -> {
            }
        }
    }

    @SafeVarargs
    private static <T> ChoiceBox<T> choice(Property<T> property, T... values) {
        ChoiceBox<T> box = new ChoiceBox<>();
        box.getItems().setAll(values);
        box.valueProperty().bindBidirectional(property);
        return box;
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
