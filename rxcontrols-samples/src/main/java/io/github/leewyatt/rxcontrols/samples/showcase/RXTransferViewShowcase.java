package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXTransferView;
import io.github.leewyatt.rxcontrols.RXTransferView.Side;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Demonstrates key-based reloading, filtering, directional restrictions, independent ordering
 * and switching the row marks from a stylesheet.
 */
public class RXTransferViewShowcase extends RXShowcaseApplication {

    private record Field(int id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    private static final int LARGE_CATALOG = 10_000;
    private static final int PREVIEW_LIMIT = 8;
    private static final Field IDENTIFIER = new Field(1, "Account ID");
    private static final Field EMAIL = new Field(2, "Email");
    private static final Field NOTES = new Field(3, "Private notes");
    private static final List<Field> FIELDS = List.of(IDENTIFIER, EMAIL, NOTES, new Field(4, "First name"),
            new Field(5, "Last name"), new Field(6, "Phone"), new Field(7, "Department"),
            new Field(8, "Country"), new Field(9, "Creation date"));
    private static final List<Integer> SAVED = List.of(EMAIL.id(), IDENTIFIER.id());
    private static final String CHECK_BOXES = "Check boxes";
    private static final String CHECKMARKS = "Checkmarks";
    private static final String ROW_FILL = "Row fill";
    private static final String CHECKMARK_ROWS = "checkmark-rows";
    private static final String FILL_ROWS = "fill-rows";

    private RXTransferView<Field, Integer> view;
    private List<Field> catalog;
    private int changes;

    @Override
    protected String title() {
        return "RXTransferView";
    }

    @Override
    protected String subtitle() {
        return "Filter two lists and edit one ordered assignment";
    }

    @Override
    protected double sceneWidth() {
        return 1190;
    }

    @Override
    protected double sceneHeight() {
        return 780;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-transfer-view-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        view = new RXTransferView<>(Field::id);
        view.setSourceHeaderText("Available fields");
        view.setTargetHeaderText("Export order");
        catalog = FIELDS;
        view.load(catalog, SAVED);
        changes = 0;
        Label results = new Label(describe());
        results.setMinWidth(0);
        view.targetKeysProperty().addListener((o, old, keys) -> {
            changes++;
            results.setText(describe());
        });
        VBox preview = new VBox(12, view, results);
        preview.getStyleClass().add("transfer-view-preview");
        VBox.setVgrow(view, Priority.ALWAYS);
        return preview;
    }

    private String describe() {
        List<Integer> keys = view.getTargetKeys();
        String text = keys.size() <= PREVIEW_LIMIT ? keys.toString()
                : keys.subList(0, PREVIEW_LIMIT) + " … (" + keys.size() + " total)";
        return "Result changes: " + changes + "     Target keys: " + text;
    }

    @Override
    protected List<Section> createSections() {
        ComboBox<Orientation> orientation = new ComboBox<>();
        orientation.getItems().setAll(Orientation.values());
        orientation.valueProperty().bindBidirectional(view.orientationProperty());
        TextField source = new TextField();
        source.textProperty().bindBidirectional(view.sourceHeaderTextProperty());
        TextField target = new TextField();
        target.textProperty().bindBidirectional(view.targetHeaderTextProperty());
        TextField prompt = new TextField();
        prompt.textProperty().bindBidirectional(view.searchPromptTextProperty());
        CheckBox sourceIcon = new CheckBox("Source icon");
        CheckBox targetIcon = new CheckBox("Target icon");
        Region fieldsIcon = headerIcon("fields-icon");
        Region orderIcon = headerIcon("order-icon");
        sourceIcon.selectedProperty().addListener((o, old, checked) ->
                view.setSourceHeaderGraphic(checked ? fieldsIcon : null));
        targetIcon.selectedProperty().addListener((o, old, checked) ->
                view.setTargetHeaderGraphic(checked ? orderIcon : null));
        CheckBox counts = new CheckBox("Counts");
        counts.selectedProperty().bindBidirectional(view.summaryVisibleProperty());
        CheckBox search = new CheckBox("Searchable");
        search.selectedProperty().bindBidirectional(view.searchableProperty());
        CheckBox selectAll = new CheckBox("Select all");
        selectAll.selectedProperty().bindBidirectional(view.selectAllEnabledProperty());
        CheckBox sourceOrder = new CheckBox("Reorder source");
        sourceOrder.selectedProperty().bindBidirectional(view.sourceReorderableProperty());
        CheckBox targetOrder = new CheckBox("Reorder target");
        targetOrder.selectedProperty().bindBidirectional(view.targetReorderableProperty());
        CheckBox transferOnDoubleClick = new CheckBox("Transfer on double-click");
        transferOnDoubleClick.selectedProperty().bindBidirectional(view.transferOnDoubleClickProperty());
        CheckBox disabled = new CheckBox("Disabled");
        view.disableProperty().bind(disabled.selectedProperty());

        CheckBox restrictAdd = new CheckBox("Prevent adding field " + NOTES.id());
        restrictAdd.selectedProperty().addListener((o, old, checked) ->
                view.setAddValidator(checked ? field -> field.id() != NOTES.id() : null));
        CheckBox restrictReturn = new CheckBox("Keep field " + IDENTIFIER.id() + " assigned");
        restrictReturn.selectedProperty().addListener((o, old, checked) ->
                view.setRemoveValidator(checked ? field -> field.id() != IDENTIFIER.id() : null));
        CheckBox identifiers = new CheckBox("Include IDs in labels");
        identifiers.selectedProperty().addListener((o, old, checked) ->
                view.setConverter(checked ? new FieldConverter() : null));
        identifiers.setSelected(true);
        CheckBox suffix = new CheckBox("Search by ID suffix only");
        suffix.selectedProperty().addListener((o, old, checked) ->
                view.setFilterFactory(checked ? term -> field -> Integer.toString(field.id()).endsWith(term) : null));
        CheckBox cells = new CheckBox("Number the target rows");
        cells.selectedProperty().addListener((o, old, checked) ->
                view.setCellFactory(checked ? side -> side == Side.TARGET ? new OrderCell() : null : null));
        // The lists belong to the skin, so the showcase stylesheet switches their marks
        // through a style class on the view.
        ComboBox<String> marks = new ComboBox<>();
        marks.getItems().setAll(CHECK_BOXES, CHECKMARKS, ROW_FILL);
        marks.setValue(CHECK_BOXES);
        marks.valueProperty().addListener((o, old, choice) -> {
            view.getStyleClass().removeAll(CHECKMARK_ROWS, FILL_ROWS);
            if (CHECKMARKS.equals(choice)) {
                view.getStyleClass().add(CHECKMARK_ROWS);
            } else if (ROW_FILL.equals(choice)) {
                view.getStyleClass().add(FILL_ROWS);
            }
        });
        CheckBox sourcePlaceholder = new CheckBox("Source");
        CheckBox targetPlaceholder = new CheckBox("Target");
        Label noAvailableFields = new Label("No available fields to show");
        Label noExportFields = new Label("No export fields to show");
        sourcePlaceholder.selectedProperty().addListener((o, old, checked) ->
                view.setSourcePlaceholder(checked ? noAvailableFields : null));
        targetPlaceholder.selectedProperty().addListener((o, old, checked) ->
                view.setTargetPlaceholder(checked ? noExportFields : null));

        return List.of(
                section("Layout", createGrid(row("Orientation", orientation), row("Source title", source),
                        row("Target title", target), row("Search prompt", prompt),
                        row(new HBox(12, sourceIcon, targetIcon)),
                        row(new HBox(12, search, selectAll, counts)),
                        row(new HBox(12, sourceOrder, targetOrder)), row(transferOnDoubleClick), row(disabled))),
                section("Rules and presentation", createGrid(row(restrictAdd), row(restrictReturn),
                        row(identifiers), row(suffix), row(cells), row("Row marks", marks),
                        row("Custom placeholder", new HBox(12, sourcePlaceholder, targetPlaceholder)))),
                section("Catalog", catalogControls()));
    }

    private static Region headerIcon(String styleClass) {
        Region icon = new Region();
        icon.getStyleClass().add(styleClass);
        RXSizing.lockToPrefSize(icon);
        icon.setMouseTransparent(true);
        return icon;
    }

    private Node catalogControls() {
        Button reset = new Button("Reset");
        reset.setOnAction(event -> {
            catalog = FIELDS;
            view.load(catalog, SAVED);
        });
        Button empty = new Button("Empty");
        empty.setOnAction(event -> {
            catalog = List.of();
            view.load(catalog, List.of());
        });
        Button large = new Button("10,000 fields");
        large.setOnAction(event -> {
            catalog = IntStream.rangeClosed(1, LARGE_CATALOG).mapToObj(i -> new Field(i, "Field " + i)).toList();
            view.load(catalog, List.of());
        });
        Button rename = new Button("Rename field " + EMAIL.id() + " without changing its key");
        rename.setOnAction(event -> {
            catalog = catalog.stream().map(field -> field.id() == EMAIL.id()
                    ? new Field(field.id(), "Business email") : field).toList();
            view.load(catalog, view.getTargetKeys());
        });
        Label hint = new Label("Load 10,000 fields, turn on ID suffix search and type 7 to match 1,000 rows.");
        hint.setWrapText(true);
        return new VBox(10, new HBox(8, reset, empty, large), rename, hint);
    }

    private static class FieldConverter extends StringConverter<Field> {
        @Override
        public String toString(Field field) {
            return field.id() + " · " + field.name();
        }

        @Override
        public Field fromString(String text) {
            throw new UnsupportedOperationException();
        }
    }

    private final class OrderCell extends RXListCell<Field> {
        @Override
        protected void updateItem(Field field, boolean empty) {
            super.updateItem(field, empty);
            setGraphic(null);
            if (empty) {
                setText(null);
                return;
            }
            Predicate<Field> allowed = view.getRemoveValidator();
            String note = allowed != null && !allowed.test(field) ? " (required)" : "";
            setText((getIndex() + 1) + ".  " + primaryText(field) + note);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
