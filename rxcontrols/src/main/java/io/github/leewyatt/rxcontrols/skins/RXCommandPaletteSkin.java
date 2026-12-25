package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteAccess;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.DefaultSection;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Kind;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Row;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Snapshot;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.event.EventTarget;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Default skin for {@link RXCommandPalette}: the query field, the list of commands and a
 * line with the keys. While the children of a command are shown, a back button and the
 * text of that command are in front of the field.
 *
 * <p>The query field keeps the focus and the keys; the list only shows which command is
 * active. The palette holds the query, the level and the active command, so another skin
 * goes on where this one stopped.</p>
 */
public class RXCommandPaletteSkin extends RXSkinBase<RXCommandPalette> {

    private final InvalidationListener skinListener = observable -> activate();
    private final CommandPaletteModel model;

    private final VBox container = new VBox();
    private final HBox header = new HBox();
    private final Region searchIcon = new Region();
    private final Button backButton = new Button();
    private final Label level = new Label();
    private final QueryField queryField = new QueryField();
    private final CommandListView list = new CommandListView();
    private final Label placeholder = new Label();
    private final HBox footer = new HBox();
    private final Label selectCaption = new Label();
    private final Label runCaption = new Label();
    private final Label escapeCaption = new Label();
    // Every cell the list has asked for, to take the graphics of the commands out of them.
    private final List<CommandCell> cells = new ArrayList<>();

    private boolean activated;
    private List<Row> rows = List.of();
    private Row pressedRow;
    private boolean activeCellMissing;

    // Whether an input method is composing text in the field, and the composed text.
    private boolean composing;
    private String composedText = "";

    /**
     * Creates the skin for a palette. It adds nothing to the palette until it is its skin.
     *
     * @param control the palette
     */
    public RXCommandPaletteSkin(RXCommandPalette control) {
        super(control);
        model = CommandPaletteAccess.model(control);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // Not install(): since JavaFX 20, Skin has a method of that name.
    private void activate() {
        RXCommandPalette palette = getSkinnable();
        if (activated || palette == null || palette.getSkin() != this) {
            return;
        }
        activated = true;
        buildHeader();
        buildList();
        buildFooter();
        container.getStyleClass().add("container");
        container.getChildren().addAll(header, list, footer);
        VBox.setVgrow(list, Priority.ALWAYS);
        getChildren().add(container);

        disposer.registerBinding(queryField.promptTextProperty(), palette.promptTextProperty());
        disposer.registerListener(queryField.textProperty(), (observable, oldText, text) -> onTextChanged(text));
        disposer.registerListener(queryField.focusedProperty(), (observable, wasFocused, focused) -> onFocusChanged(focused));
        disposer.registerEventFilter(queryField, InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, this::onInputMethod);
        disposer.registerEventFilter(palette, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(list, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(list, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
        disposer.registerEventHandler(list, MouseEvent.MOUSE_MOVED, this::onMouseMoved);
        disposer.registerListener(model.snapshotProperty(), (observable, before, snapshot) -> show(snapshot, false));
        disposer.registerListener(palette.emptyTextProperty(), this::updatePlaceholder);
        disposer.registerListener(palette.noMatchesTextProperty(), this::updatePlaceholder);
        disposer.registerListener(palette.recentHeaderTextProperty(), this::updateCells);
        disposer.registerListener(palette.commandsHeaderTextProperty(), this::updateCells);
        disposer.registerListener(palette.unavailableTextProperty(), this::updateCells);
        disposer.registerListener(palette.selectHintTextProperty(), this::updateHints);
        disposer.registerListener(palette.runHintTextProperty(), this::updateHints);
        disposer.registerListener(palette.closeHintTextProperty(), this::updateHints);
        disposer.registerListener(palette.backHintTextProperty(), this::updateHints);

        show(model.getSnapshot(), true);
        if (palette.isShowing()) {
            queryField.requestFocus();
        }
    }

    private void buildHeader() {
        searchIcon.getStyleClass().add("search-icon");
        RXSizing.lockToPrefSize(searchIcon);

        Region icon = new Region();
        icon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(icon);
        backButton.getStyleClass().add("back-button");
        backButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        backButton.setGraphic(icon);
        backButton.setAccessibleText(Translations.text("RXCommandPalette.back"));
        RXSizing.lockToPrefSize(backButton);
        backButton.setOnAction(event -> model.back());

        level.getStyleClass().add("level");
        queryField.getStyleClass().add("query-field");
        queryField.setAccessibleText(Translations.text("RXCommandPalette.query"));
        HBox.setHgrow(queryField, Priority.ALWAYS);

        header.getStyleClass().add("header");
        header.getChildren().addAll(searchIcon, backButton, level, queryField);
    }

    private void buildList() {
        placeholder.getStyleClass().add("placeholder");
        list.setFocusTraversable(false);
        list.setFixedCellSize(-1.0);
        list.setStickySectionHeader(false);
        // Rows are highlighted, never checked. Bound, so a stylesheet cannot give them marks.
        disposer.registerBinding(list.selectionVisualModeProperty(),
                Bindings.createObjectBinding(() -> RXListView.SelectionVisualMode.ROW));
        list.setPlaceholder(placeholder);
        list.setSectionHeaderFactory(view -> new HeadingCell());
        list.setCellFactory(view -> {
            CommandCell cell = new CommandCell();
            cells.add(cell);
            return cell;
        });
    }

    private void buildFooter() {
        footer.getStyleClass().add("footer");
        footer.getChildren().addAll(
                hint("\u2191 \u2193", selectCaption),
                hint("Enter", runCaption),
                hint("Esc", escapeCaption));
    }

    private static HBox hint(String keyText, Label caption) {
        Label key = new Label(keyText);
        key.getStyleClass().add("key");
        caption.getStyleClass().add("caption");
        HBox hint = new HBox(key, caption);
        hint.getStyleClass().add("hint");
        return hint;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        if (activated) {
            clearCells();
            getChildren().remove(container);
        }
    }

    // ==================== Sizing ====================

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + container.prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + container.prefHeight(-1) + bottomInset;
    }

    // ==================== Showing a snapshot ====================

    // A skin that has just been installed has to show all of it, whatever led to it.
    private void show(Snapshot snapshot, boolean fresh) {
        Kind kind = snapshot.kind();
        if (kind == Kind.FOCUS && !fresh) {
            queryField.requestFocus();
            return;
        }
        if (kind == Kind.BACK && backButton.getScene() != null
                && backButton.getScene().getFocusOwner() == backButton) {
            // Before the button goes. Not isFocused(): a command that becomes unavailable
            // ends the level in a window in the background too.
            queryField.requestFocus();
        }
        if (fresh || kind == Kind.OPEN || kind == Kind.ENTER || kind == Kind.BACK || kind == Kind.CLOSE) {
            showQuery(snapshot.query());
        }
        showLevel(snapshot.level());
        showRows(snapshot);
        if (kind == Kind.CLOSE) {
            clearCells();
            return;
        }
        scroll(snapshot, fresh);
        reportActiveCell();
    }

    private void showQuery(String query) {
        composing = false;
        composedText = "";
        queryField.setText(query);
        queryField.end();
    }

    private void showLevel(RXCommand command) {
        boolean inLevel = command != null;
        showNode(searchIcon, !inLevel);
        showNode(backButton, inLevel);
        showNode(level, inLevel);
        level.setText(inLevel ? command.getText() : null);
        updateHints();
    }

    private void updateHints() {
        RXCommandPalette palette = getSkinnable();
        boolean inLevel = model.getSnapshot().level() != null;
        showHint(selectCaption, palette.getSelectHintText());
        showHint(runCaption, palette.getRunHintText());
        showHint(escapeCaption, inLevel ? palette.getBackHintText() : palette.getCloseHintText());
        showNode(footer, footer.getChildren().stream().anyMatch(Node::isVisible));
    }

    // The key alone would not say what it does.
    private static void showHint(Label caption, String text) {
        caption.setText(text);
        showNode(caption.getParent(), hasText(text));
    }

    private static void showNode(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private static boolean hasText(String text) {
        return text != null && !text.isEmpty();
    }

    private static String textOrDefault(String text, String defaultKey) {
        return hasText(text) ? text : Translations.text(defaultKey);
    }

    private void showRows(Snapshot snapshot) {
        if (rows != snapshot.rows()) {
            rows = snapshot.rows();
            list.getSelectionModel().clearSelection();
            boolean sectioned = !rows.isEmpty() && rows.get(0).section() != null;
            list.setSectionKeyFactory(sectioned ? Row::section : null);
            list.getItems().setAll(rows);
        }
        updatePlaceholder();
        if (snapshot.active() < 0) {
            list.getSelectionModel().clearSelection();
        } else if (list.getSelectionModel().getSelectedIndex() != snapshot.active()) {
            list.getSelectionModel().clearAndSelect(snapshot.active());
        }
    }

    private void updatePlaceholder() {
        RXCommandPalette palette = getSkinnable();
        String text = !rows.isEmpty() ? null : model.getSnapshot().query().isBlank()
                ? palette.getEmptyText() : palette.getNoMatchesText();
        placeholder.setText(text);
        queryField.setAccessibleHelp(text);
    }

    // By way of the list: another text may wrap the title next to it, and only the list
    // measures its rows.
    private void updateCells() {
        if (list.getSkin() instanceof RXListViewSkin<?> skin) {
            skin.requestLayoutPass();
        }
    }

    // ==================== Scrolling ====================

    private void scroll(Snapshot snapshot, boolean fresh) {
        int active = snapshot.active();
        switch (snapshot.kind()) {
            case OPEN, QUERY, ENTER -> scrollToTop();
            case BACK -> {
                scrollBack(snapshot.first());
                if (active >= 0) {
                    // The row at the top may have been cut, so the active one, at the
                    // bottom, may be now. Where it is shows only after the layout.
                    list.layout();
                    list.scrollTo(active);
                }
            }
            case MOVE -> {
                if (active == 0) {
                    scrollToTop();
                } else {
                    list.scrollTo(active);
                }
            }
            default -> {
                if (fresh && active >= 0) {
                    list.scrollTo(active);
                }
            }
        }
    }

    // With the heading above the first row, if there is one.
    private void scrollToTop() {
        if (list.getSections().isEmpty()) {
            list.scrollTo(0, RXScrollAlignment.START);
        } else {
            list.scrollToSectionIndex(0);
        }
    }

    private void scrollBack(int first) {
        for (RXListSection section : list.getSections()) {
            if (section.firstItemIndex() == first) {
                list.scrollToSectionIndex(section.sectionIndex());
                return;
            }
        }
        list.scrollTo(Math.max(0, first), RXScrollAlignment.START);
    }

    private RXCommand firstVisibleCommand() {
        int first = list.getVisibleRange().firstIndex();
        return first < 0 || first >= rows.size() ? null : rows.get(first).command();
    }

    // ==================== Typing ====================

    private void onTextChanged(String text) {
        if (!composing) {
            model.setQuery(text);
        }
    }

    // An input method that loses the field leaves its text there.
    private void onFocusChanged(boolean focused) {
        if (!focused && composing) {
            composing = false;
            composedText = "";
            model.setQuery(queryField.getText());
        }
    }

    // Runs before the field puts the composed or committed text in.
    private void onInputMethod(InputMethodEvent event) {
        StringBuilder composed = new StringBuilder();
        for (InputMethodTextRun run : event.getComposed()) {
            composed.append(run.getText());
        }
        boolean ending = composing && composed.length() == 0;
        String previous = composedText;
        composing = composed.length() > 0;
        composedText = composed.toString();
        if (ending && event.getCommitted().equals(previous)) {
            // The committed text replaces equal composed text: no change of the field's
            // text reports it.
            model.setQuery(queryField.getText());
        }
    }

    // ==================== Keys ====================

    private void onKeyPressed(KeyEvent event) {
        if (event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        if (event.getCode() == KeyCode.ESCAPE) {
            // At the root it goes on to the dialog, which closes.
            if (composing || model.back()) {
                event.consume();
            }
            return;
        }
        if (event.getTarget() != queryField) {
            return;
        }
        switch (event.getCode()) {
            case UP, KP_UP -> {
                event.consume();
                move(false);
            }
            case DOWN, KP_DOWN -> {
                event.consume();
                move(true);
            }
            case ENTER -> {
                // Also with nothing to run, so it presses no default button.
                event.consume();
                if (!composing) {
                    runActive();
                }
            }
            case BACK_SPACE -> {
                if (queryField.getText().isEmpty() && model.back()) {
                    event.consume();
                }
            }
            default -> {
            }
        }
    }

    private void move(boolean forward) {
        if (!composing) {
            model.move(forward);
        }
    }

    private void runActive() {
        Row row = model.getSnapshot().activeRow();
        if (row == null) {
            return;
        }
        if (row.branch()) {
            model.enter(firstVisibleCommand());
        } else {
            CommandPaletteAccess.submit(getSkinnable());
        }
    }

    // ==================== Mouse ====================

    // Kept from the list, which would select the row: only the model says which is active.
    private void onMousePressed(MouseEvent event) {
        CommandCell cell = cellAt(event.getTarget());
        pressedRow = cell != null && event.getButton() == MouseButton.PRIMARY ? cell.getItem() : null;
        if (cell != null) {
            event.consume();
        }
    }

    // Only a click that began on the same command counts: another one may have come under
    // the pointer. The second click of a double click on a command with children would hit
    // the first of them.
    private void onMouseClicked(MouseEvent event) {
        CommandCell cell = cellAt(event.getTarget());
        Row pressed = pressedRow;
        pressedRow = null;
        if (cell != null && pressed != null && event.getClickCount() == 1
                && cell.getItem().sameTarget(pressed)) {
            run(cell.getItem());
        }
    }

    private void onMouseMoved(MouseEvent event) {
        CommandCell cell = cellAt(event.getTarget());
        if (cell != null) {
            model.point(cell.getItem().command());
        }
    }

    private void run(Row row) {
        model.point(row.command());
        Row active = model.getSnapshot().activeRow();
        if (active != null && active.sameTarget(row)) {
            runActive();
        }
    }

    private CommandCell cellAt(EventTarget target) {
        Node node = target instanceof Node hit ? hit : null;
        while (node != null && node != list) {
            if (node instanceof CommandCell cell) {
                return cell.getItem() == null ? null : cell;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Accessibility ====================

    // The focus stays in the field, so a screen reader learns of the active row from it.
    // After new rows or a scroll the cell exists only once the list is laid out.
    private void reportActiveCell() {
        activeCellMissing = model.getSnapshot().active() >= 0 && activeCell() == null;
        queryField.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    private Node activeCell() {
        Row row = model.getSnapshot().activeRow();
        if (row == null) {
            return null;
        }
        Object cell = list.queryAccessibleAttribute(
                AccessibleAttribute.ITEM_AT_INDEX, model.getSnapshot().active());
        return cell instanceof CommandCell commandCell && commandCell.getItem() == row ? commandCell : null;
    }

    private final class QueryField extends TextField {

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            return attribute == AccessibleAttribute.FOCUS_ITEM
                    ? activeCell() : super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    private final class CommandListView extends RXListView<Row> {

        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (activeCellMissing && activeCell() != null) {
                reportActiveCell();
            }
        }
    }

    // ==================== Cells ====================

    // No layout follows once the palette has left the scene graph, so the list does not
    // empty its cells by itself.
    private void clearCells() {
        for (CommandCell cell : cells) {
            cell.updateIndex(-1);
        }
    }

    private String headingText(Object section) {
        if (section instanceof DefaultSection defaultSection) {
            RXCommandPalette palette = getSkinnable();
            return defaultSection == DefaultSection.RECENT
                    ? textOrDefault(palette.getRecentHeaderText(), "RXCommandPalette.recent")
                    : textOrDefault(palette.getCommandsHeaderText(), "RXCommandPalette.commands");
        }
        return section == null ? null : section.toString();
    }

    private final class HeadingCell extends RXListSectionHeaderCell {

        @Override
        protected void updateItem(RXListSection section, boolean empty) {
            super.updateItem(section, empty);
            if (!empty && section != null) {
                setText(headingText(section.key()));
            }
        }
    }

    private final class CommandCell extends RXListCell<Row> {

        private final HBox container = new HBox();
        private final StackPane graphicSlot = new StackPane();
        private final RXHighlightTextView title = new RXHighlightTextView();
        private final Label path = new Label();
        private final Label unavailable = new Label();
        private final Label accelerator = new Label();
        private final Region arrow = new Region();

        private CommandCell() {
            graphicSlot.getStyleClass().add("graphic-slot");
            title.getStyleClass().add("title");
            path.getStyleClass().add("path");
            unavailable.getStyleClass().add("unavailable");
            accelerator.getStyleClass().add("accelerator");
            accelerator.setMinWidth(Region.USE_PREF_SIZE);
            unavailable.setMinWidth(Region.USE_PREF_SIZE);
            arrow.getStyleClass().add("arrow");
            RXSizing.lockToPrefSize(arrow);
            HBox.setHgrow(title, Priority.ALWAYS);
            container.getStyleClass().add("container");
            container.getChildren().addAll(graphicSlot, title, path, unavailable, accelerator, arrow);
            // The whole row is the target, the graphic of the command is only to look at.
            container.setMouseTransparent(true);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Row row, boolean empty) {
            super.updateItem(row, empty);
            if (empty || row == null) {
                showGraphic(null);
                setGraphic(null);
                setDisable(false);
                setAccessibleText(null);
                return;
            }
            RXCommand command = row.command();
            KeyCombination keys = command.getAccelerator();
            boolean inLevel = model.getSnapshot().level() != null;
            showGraphic(command.getGraphic());
            title.setText(command.getText());
            showHighlight(row.titleHit() ? model.getSnapshot().query().strip() : "");
            showText(path, inLevel || row.parent() == null ? null : row.parent().getText());
            showText(unavailable, row.available()
                    ? null : RXCommandPaletteSkin.this.getSkinnable().getUnavailableText());
            showText(accelerator, keys == null ? null : keys.getDisplayText());
            showNode(arrow, row.branch());
            setDisable(!row.available());
            setAccessibleText(description(row));
            setGraphic(container);
        }

        private void showGraphic(Node graphic) {
            if (graphic == null) {
                graphicSlot.getChildren().clear();
            } else if (graphic.getParent() != graphicSlot) {
                graphicSlot.getChildren().setAll(graphic);
            }
            showNode(graphicSlot, graphic != null);
        }

        private void showHighlight(String text) {
            List<String> keywords = text.isEmpty() ? List.of() : List.of(text);
            if (!title.getKeywords().equals(keywords)) {
                title.getKeywords().setAll(keywords);
            }
        }

        private static void showText(Label label, String text) {
            label.setText(text);
            showNode(label, hasText(text));
        }

        private String description(Row row) {
            List<String> parts = new ArrayList<>();
            parts.add(title.getText());
            if (path.isVisible()) {
                parts.add(path.getText());
            }
            if (row.branch()) {
                parts.add(Translations.text("RXCommandPalette.branch"));
            }
            if (!row.available()) {
                parts.add(textOrDefault(unavailable.getText(), "RXCommandPalette.unavailable"));
            }
            if (accelerator.isVisible()) {
                parts.add(accelerator.getText());
            }
            return String.join(", ", parts);
        }

        @Override
        public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
            if (action == AccessibleAction.FIRE) {
                if (getItem() != null) {
                    run(getItem());
                }
            } else {
                super.executeAccessibleAction(action, parameters);
            }
        }
    }
}
