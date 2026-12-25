package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.event.RXChipEvent;
import io.github.leewyatt.rxcontrols.internal.ChipInputAccess;
import io.github.leewyatt.rxcontrols.internal.chip.ChipEditor;
import io.github.leewyatt.rxcontrols.internal.chip.ChipFlowLayout;
import io.github.leewyatt.rxcontrols.internal.popup.PopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.PopupWidthMode;
import io.github.leewyatt.rxcontrols.internal.popup.SuggestionListView;
import javafx.animation.PauseTransition;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Default skin for {@link RXChipInput}: it owns the text editor, the flow layout
 * that wraps the chips and fills the row remainder with the editor, and the
 * index-aligned mapping from the control's chip items to chip nodes.
 *
 * <p>The control owns the model and the commit decision; this skin renders it and
 * orchestrates removal. Removing a chip (close click, Backspace on an empty editor,
 * or {@code removeChip}) fires the vetoable {@link RXChipEvent#REMOVE_REQUEST} on the chip
 * node; if not consumed the skin removes the item at that node's index, and the
 * chip-list listener detaches the node and fires {@link RXChipEvent#REMOVED}. Because
 * the mapping is by index (not {@code equals}), duplicate items are removed exactly.</p>
 *
 * @param <T> the chip item type
 */
public class RXChipInputSkin<T> extends RXSkinBase<RXChipInput<T>> {

    private static final String CONTENT_STYLE_CLASS = "content";
    private static final Duration FILTER_DEBOUNCE = Duration.millis(150);
    private static final double POPUP_GAP = 4.0;
    // Named after the pseudo-class JavaFX 19 sets on its own; JavaFX 17 has none.
    private static final PseudoClass FOCUS_WITHIN = PseudoClass.getPseudoClass("focus-within");

    private final ChipEditor editor;
    private final ChipFlowLayout content;
    private final List<RXChip> chipNodes = new ArrayList<>();
    private final SuggestionListView<T> suggestionListView = new SuggestionListView<>();
    private final PopupSupport popup = new PopupSupport(suggestionListView);
    private final PauseTransition filterDebounce = new PauseTransition(FILTER_DEBOUNCE);

    // Direction hint for the refocus after a keyboard chip removal: +1 (Delete) focuses
    // the next chip, -1 (Backspace) the previous; 0 (close-click) uses the default rule.
    private int pendingRemoveFocusDir;

    // Set while a chosen suggestion is written back, so the resulting editor-text
    // change does not immediately re-open the just-dismissed popup.
    private boolean suppressAutoShow;

    private ScrollPane scrollPane;
    private Region currentContent;

    // The field shows focus while the editor or one of its chips holds it: the scene's
    // focus owner is tracked, and the owner's own focused state (false while the
    // window is inactive, as for any focused control).
    private final InvalidationListener focusWithinListener = observable -> updateFocusWithin();
    private Scene observedScene;
    private Node observedOwner;

    /**
     * Creates a skin for the given chip input.
     *
     * @param control the chip input this skin is attached to
     */
    public RXChipInputSkin(RXChipInput<T> control) {
        super(control);

        editor = new ChipEditor(control::getMinEditorWidth);
        content = new ChipFlowLayout(editor, control::getMinEditorWidth, control::getHgap, control::getVgap);
        content.getStyleClass().add(CONTENT_STYLE_CLASS);

        // The control itself is no Tab stop, but code may focus it, such as a form that
        // sends the user to its first problem. A control that was just added can have the
        // focus before the editor is in the scene: the editor comes with this skin or, with
        // maxRows, with the skin of the scroll pane.
        Runnable forwardFocus = () -> {
            if (control.isFocused()) {
                editor.requestFocus();
            }
        };
        disposer.registerListener(control.focusedProperty(), forwardFocus);
        disposer.registerListener(editor.sceneProperty(), forwardFocus);

        // Editor <-> control wiring.
        editor.textProperty().bindBidirectional(control.editorTextProperty());
        disposer.registerDisposeTask(
                () -> editor.textProperty().unbindBidirectional(control.editorTextProperty()));
        disposer.registerBinding(editor.editableProperty(), control.editableProperty());
        disposer.registerBinding(editor.promptTextProperty(),
                Bindings.when(Bindings.isEmpty(control.getChips()))
                        .then(control.promptTextProperty())
                        .otherwise(""));

        disposer.registerEventFilter(editor, KeyEvent.KEY_PRESSED, this::onEditorKeyPressed);
        disposer.registerEventFilter(editor, KeyEvent.KEY_TYPED, this::onEditorKeyTyped);
        // Chip-focus navigation. A capturing filter so Delete / Backspace on a focused chip
        // are steered here (with a focus direction) before the chip removes itself.
        disposer.registerEventFilter(control, KeyEvent.KEY_PRESSED, this::onChipNavKey);

        // Removal veto flow: a REMOVE_REQUEST bubbling from a chip node removes its item.
        disposer.registerEventHandler(control, RXChipEvent.REMOVE_REQUEST, this::onChipRemoveRequested);

        // A press on empty space focuses the editor, so the whole field behaves like a text
        // input; a press on a chip body is handled by the chip itself (which takes focus).
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onContentMousePressed);

        // Chip model -> nodes, kept index-aligned.
        rebuildAllChipNodes();
        ListChangeListener<T> chipsListener = this::onChipsChanged;
        control.getChips().addListener(chipsListener);
        disposer.registerDisposeTask(() -> control.getChips().removeListener(chipsListener));

        disposer.registerListener(control.maxRowsProperty(), this::updateContentStructure);
        disposer.registerListener(control.minEditorWidthProperty(), content::requestLayout);
        disposer.registerListener(control.hgapProperty(), content::requestLayout);
        disposer.registerListener(control.vgapProperty(), content::requestLayout);

        // Suggestion popup wiring.
        suggestionListView.observeSuggestions(control.getSuggestions());
        suggestionListView.setConverter(control.getConverter());
        suggestionListView.setApplicationCellFactory(control.getSuggestionCellFactory());
        suggestionListView.setVisibleRowCount(control.getVisibleRowCount());
        popup.setPopupStyleClass(SuggestionListView.POPUP_STYLE_CLASS);
        // The popup's own Escape close does not consume the key, so it would go on
        // to a dialog's cancel button. Escape is left to the editor's key handling,
        // which closes the popup and consumes the event.
        popup.setHideOnEscape(false);
        popup.setOffset(0, POPUP_GAP);
        // Anchor to the editor (which rides the caret row) at content width, so the
        // list opens next to what is being typed rather than under the whole field.
        popup.setWidthMode(PopupWidthMode.PREF_CONTENT);
        // Already-chosen options are shown greyed and non-selectable when they cannot be
        // added again (duplicates off); allowDuplicates on leaves them selectable.
        suggestionListView.setDisabledPredicate(item -> isSuggestionDisabled(control, item));
        suggestionListView.setAutoHighlightFirst(control.isAutoSelectFirstSuggestion(), false);
        suggestionListView.setOnSuggestionSelected(this::commitSuggestion);
        popup.setOnHidden(filterDebounce::stop);
        filterDebounce.setOnFinished(event -> applyFilterAndMaybeShow(false));

        disposer.registerListener(editor.textProperty(), this::onEditorTextChanged);
        disposer.registerListener(editor.focusedProperty(), this::onEditorFocusChanged);
        // The editor moves inside the scrolled rows when chips are added or removed or
        // it wraps; a manual scroll moves the rows, not the editor, so it is kept.
        disposer.registerListener(editor.boundsInParentProperty(), this::revealEditor);
        disposer.registerListener(control.filterFactoryProperty(), this::onEditorTextChanged);
        disposer.registerListener(control.filterSelectedOptionsProperty(), this::refilterOpenPopup);
        disposer.registerListener(control.allowDuplicatesProperty(), this::refilterOpenPopup);
        disposer.registerListener(control.autoSelectFirstSuggestionProperty(),
                () -> suggestionListView.setAutoHighlightFirst(
                        control.isAutoSelectFirstSuggestion(), popup.isShowing()));
        disposer.registerListener(control.converterProperty(), () -> {
            suggestionListView.setConverter(control.getConverter());
            rebuildChipNodesKeepingFocus();
        });
        disposer.registerListener(control.chipFactoryProperty(), this::rebuildChipNodesKeepingFocus);
        disposer.registerListener(control.suggestionCellFactoryProperty(),
                () -> suggestionListView.setApplicationCellFactory(control.getSuggestionCellFactory()));
        disposer.registerListener(control.visibleRowCountProperty(),
                () -> suggestionListView.setVisibleRowCount(control.getVisibleRowCount()));
        disposer.registerListener(popup.showingProperty(), () -> {
            updateSuggestionHighlight(true);
            ChipInputAccess.setPopupShowing(control, popup.isShowing());
        });
        disposer.registerListener(suggestionListView.getFilteredSuggestions(), this::onFilteredSuggestionsChanged);
        disposer.registerDisposeTask(filterDebounce::stop);
        // Registered after the showing listener, so it runs before that listener is
        // removed: closing the popup still reaches the control's popupShowing.
        disposer.registerDisposeTask(() -> {
            suggestionListView.dispose();
            popup.dispose();
        });

        updateContentStructure();

        disposer.registerListener(control.sceneProperty(), this::observeScene);
        disposer.registerDisposeTask(() -> {
            observeOwner(null);
            if (observedScene != null) {
                observedScene.focusOwnerProperty().removeListener(focusWithinListener);
                observedScene = null;
            }
            control.pseudoClassStateChanged(FOCUS_WITHIN, false);
        });
        observeScene();
    }

    // ==================== Focus within ====================

    private void observeScene() {
        Scene scene = getSkinnable().getScene();
        if (scene != observedScene) {
            if (observedScene != null) {
                observedScene.focusOwnerProperty().removeListener(focusWithinListener);
            }
            observedScene = scene;
            if (scene != null) {
                scene.focusOwnerProperty().addListener(focusWithinListener);
            }
        }
        updateFocusWithin();
    }

    private void updateFocusWithin() {
        RXChipInput<T> control = getSkinnable();
        Node owner = observedScene == null ? null : observedScene.getFocusOwner();
        observeOwner(owner);
        boolean within = false;
        if (owner != null && owner.isFocused()) {
            for (Node node = owner; node != null; node = node.getParent()) {
                if (node == control) {
                    within = true;
                    break;
                }
            }
        }
        control.pseudoClassStateChanged(FOCUS_WITHIN, within);
    }

    private void observeOwner(Node owner) {
        if (owner == observedOwner) {
            return;
        }
        if (observedOwner != null) {
            observedOwner.focusedProperty().removeListener(focusWithinListener);
        }
        observedOwner = owner;
        if (owner != null) {
            owner.focusedProperty().addListener(focusWithinListener);
        }
    }

    // ==================== Chip node mapping ====================

    private void rebuildAllChipNodes() {
        chipNodes.clear();
        for (T item : getSkinnable().getChips()) {
            chipNodes.add(createChipNode(item));
        }
        content.setChipNodes(chipNodes);
    }

    // A new converter or chip factory changes how every chip looks, so the existing chips
    // are created again; a focused chip hands its focus to the chip rebuilt at its index.
    private void rebuildChipNodesKeepingFocus() {
        Scene scene = getSkinnable().getScene();
        int focusedIndex = scene == null ? -1 : chipNodes.indexOf(scene.getFocusOwner());
        rebuildAllChipNodes();
        if (focusedIndex >= 0) {
            RXChip chip = chipNodes.get(focusedIndex);
            if (!chip.isDisabled() && chip.isVisible()) {
                chip.requestFocus();
            } else {
                editor.requestFocus();
            }
        }
    }

    private void onChipsChanged(ListChangeListener.Change<? extends T> change) {
        List<RXChipEvent> addedEvents = new ArrayList<>();
        List<RXChipEvent> removedEvents = new ArrayList<>();
        while (change.next()) {
            if (change.wasPermutated()) {
                int from = change.getFrom();
                int to = change.getTo();
                List<RXChip> moved = new ArrayList<>(chipNodes.subList(from, to));
                for (int i = from; i < to; i++) {
                    chipNodes.set(change.getPermutation(i), moved.get(i - from));
                }
            } else {
                if (change.wasRemoved()) {
                    List<? extends T> removedItems = change.getRemoved();
                    int from = change.getFrom();
                    for (int k = 0; k < removedItems.size(); k++) {
                        RXChip node = chipNodes.remove(from);
                        removedEvents.add(new RXChipEvent(RXChipEvent.REMOVED, node, removedItems.get(k)));
                    }
                }
                if (change.wasAdded()) {
                    List<? extends T> addedItems = change.getAddedSubList();
                    int from = change.getFrom();
                    for (int k = 0; k < addedItems.size(); k++) {
                        T item = addedItems.get(k);
                        RXChip node = createChipNode(item);
                        chipNodes.add(from + k, node);
                        addedEvents.add(new RXChipEvent(RXChipEvent.ADDED, node, item));
                    }
                }
            }
        }
        content.setChipNodes(chipNodes);
        RXChipInput<T> control = getSkinnable();
        for (RXChipEvent event : removedEvents) {
            control.fireEvent(event);
        }
        for (RXChipEvent event : addedEvents) {
            control.fireEvent(event);
        }
        // A just-added chip must drop out of an open suggestion list when duplicates are
        // not allowed (and a removed one may re-enter it). During a suggestion commit the
        // query here is still pre-clearInput, so skip this stale-query refresh and let
        // commitSuggestion's post-clear refresh be the single authority (else the
        // keep-open multi-tag popup would hide on the transient empty result).
        if (!suppressAutoShow) {
            refilterOpenPopup();
        }
    }

    private RXChip createChipNode(T item) {
        Callback<T, RXChip> factory = getSkinnable().getChipFactory();
        if (factory != null) {
            return factory.call(item);
        }
        RXChip chip = new RXChip(textFor(item));
        chip.setRemovable(true);
        return chip;
    }

    private String textFor(T item) {
        StringConverter<T> converter = getSkinnable().getConverter();
        return converter != null ? converter.toString(item) : String.valueOf(item);
    }

    // ==================== Removal ====================

    private void onChipRemoveRequested(RXChipEvent event) {
        RXChip chip = event.getChip();
        int index = chipNodes.indexOf(chip);
        if (index < 0) {
            return;
        }
        boolean wasFocused = isChipFocused(chip);
        int dir = pendingRemoveFocusDir;
        getSkinnable().getChips().remove(index);
        event.consume();
        if (wasFocused) {
            // Keep keyboard focus in the input rather than losing it with the removed node.
            refocusAfterRemoval(index, dir);
        }
    }

    // Moves focus after a removal at removedIndex: Backspace (dir < 0) prefers the previous
    // chip, Delete / close-click (dir >= 0) the chip that shifted into the slot; the editor
    // when no chip remains to take focus.
    private void refocusAfterRemoval(int removedIndex, int dir) {
        int target;
        if (dir < 0) {
            target = nextFocusableChip(removedIndex, -1);
            if (target < 0) {
                target = nextFocusableChip(removedIndex - 1, 1);
            }
        } else {
            target = nextFocusableChip(removedIndex - 1, 1);
            if (target < 0) {
                target = nextFocusableChip(removedIndex, -1);
            }
        }
        if (target >= 0) {
            chipNodes.get(target).requestFocus();
        } else {
            editor.requestFocus();
        }
    }

    private boolean isChipFocused(RXChip chip) {
        Scene scene = getSkinnable().getScene();
        return scene != null && scene.getFocusOwner() == chip;
    }

    /**
     * First chip strictly past {@code from} in the {@code step} direction that can take
     * focus (enabled and visible); {@code -1} if none — a disabled node refuses
     * {@code requestFocus()}, so disabled/invisible chips must be stepped over.
     */
    private int nextFocusableChip(int from, int step) {
        for (int i = from + step; i >= 0 && i < chipNodes.size(); i += step) {
            RXChip chip = chipNodes.get(i);
            if (!chip.isDisabled() && chip.isVisible()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Runs the vetoable removal flow for the chip at {@code index} (used by {@link
     * RXChipInput#removeChip}).
     *
     * @param index the chip-node index
     * @return {@code true} if the chip was removed (not vetoed)
     */
    public boolean requestRemoveAt(int index) {
        if (index < 0 || index >= chipNodes.size()) {
            return false;
        }
        int before = getSkinnable().getChips().size();
        chipNodes.get(index).remove();
        return getSkinnable().getChips().size() < before;
    }

    // ==================== Editor keys ====================

    private void onEditorKeyPressed(KeyEvent event) {
        KeyCode code = event.getCode();
        // A separator key (other than Enter) commits the current text like Enter. Only
        // an unmodified press counts: a modifier chord (e.g. Shift+Comma -> '<') is a
        // different character, not a separator, so it must fall through to normal typing.
        if (code != KeyCode.ENTER && !hasModifier(event) && getSkinnable().getSeparatorKeys().contains(code)) {
            handleSeparatorCommit(event);
            return;
        }
        switch (code) {
            case ENTER -> handleEnter(event);
            case DOWN -> handleDown(event);
            case UP -> handleUp(event);
            case ESCAPE -> handleEscape(event);
            case BACK_SPACE -> handleBackspace(event);
            case LEFT -> handleEditorCursorInto(event, false);
            case RIGHT -> handleEditorCursorInto(event, true);
            case HOME -> handleEditorCursorInto(event, false);
            default -> {
            }
        }
    }

    private void handleSeparatorCommit(KeyEvent event) {
        RXChipInput<T> control = getSkinnable();
        String text = control.getEditorText();
        if (text != null && !text.isEmpty()) {
            control.commitInput();
            event.consume();
        }
    }

    // Entering chip-focus mode from the editor: LEFT (RIGHT under RTL) with an empty editor
    // moves focus to the last chip; HOME jumps to the first chip. With text in the editor
    // the keys fall through so the TextField moves its own text caret.
    private void handleEditorCursorInto(KeyEvent event, boolean rightKey) {
        if (!editor.getText().isEmpty() || chipNodes.isEmpty()) {
            return;
        }
        boolean rtl = getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        boolean home = event.getCode() == KeyCode.HOME;
        boolean towardChips = home || (rightKey == rtl);
        if (!towardChips) {
            return;
        }
        int target = home ? nextFocusableChip(-1, 1) : nextFocusableChip(chipNodes.size(), -1);
        if (target < 0) {
            return;
        }
        chipNodes.get(target).requestFocus();
        event.consume();
    }

    private void onEditorKeyTyped(KeyEvent event) {
        String character = event.getCharacter();
        if (character != null && !character.isEmpty() && separatorCharacters().contains(character)) {
            // Swallow the separator character so it does not leak into the editor.
            event.consume();
        }
    }

    private Set<String> separatorCharacters() {
        Set<String> characters = new HashSet<>();
        for (KeyCode code : getSkinnable().getSeparatorKeys()) {
            if (code != KeyCode.ENTER) {
                String character = code.getChar();
                if (character != null && !character.isEmpty()) {
                    characters.add(character);
                }
            }
        }
        return characters;
    }

    private static boolean hasModifier(KeyEvent event) {
        return event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown();
    }

    private void handleEnter(KeyEvent event) {
        // A highlighted suggestion commits first, regardless of policy.
        if (popup.isShowing() && suggestionListView.highlightedItem() != null) {
            suggestionListView.selectHighlighted();
            event.consume();
            return;
        }
        RXChipInput<T> control = getSkinnable();
        String text = control.getEditorText();
        if (text == null || text.isEmpty()) {
            return;
        }
        control.commitInput();
        // FREE / CREATE consume the Enter; a rejected STRICT commit keeps the text and
        // lets it bubble.
        if (control.getCustomInputPolicy() != RXChipInput.CustomInputPolicy.STRICT
                || !text.equals(control.getEditorText())) {
            event.consume();
        }
    }

    private void handleDown(KeyEvent event) {
        // Navigating now: cancel any pending re-filter that would clear the highlight.
        filterDebounce.stop();
        if (popup.isShowing()) {
            suggestionListView.moveHighlight(1);
        } else {
            applyFilterAndMaybeShow(true);
            // Do not advance past the first selectable row if opening already highlighted it.
            if (popup.isShowing() && suggestionListView.highlightedItem() == null) {
                suggestionListView.moveHighlight(1);
            }
        }
        event.consume();
    }

    private void handleUp(KeyEvent event) {
        if (popup.isShowing()) {
            filterDebounce.stop();
            suggestionListView.moveHighlight(-1);
            event.consume();
        }
    }

    private void handleEscape(KeyEvent event) {
        if (popup.isShowing()) {
            hidePopup();
            event.consume();
        } else {
            filterDebounce.stop();
        }
    }

    private void handleBackspace(KeyEvent event) {
        // Backspace on an empty editor removes the last chip (fast trailing delete),
        // only when the user could remove it with Delete or its close button too.
        if (editor.getText().isEmpty() && !chipNodes.isEmpty()) {
            RXChip last = chipNodes.get(chipNodes.size() - 1);
            if (last.isRemovable()) {
                last.remove();
                event.consume();
            }
        }
    }

    // ==================== Chip-focus navigation ====================

    // Keys while a chip is focused. Registered as a capturing filter so Delete / Backspace
    // are handled here (with a focus direction) before the chip's own removal handler.
    private void onChipNavKey(KeyEvent event) {
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        int current = chipNodes.indexOf(scene.getFocusOwner());
        if (current < 0) {
            // Focus is on the editor (handled by its own filter) or elsewhere.
            return;
        }
        boolean rtl = getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        switch (event.getCode()) {
            case LEFT -> moveChipCursor(current, rtl ? 1 : -1, event);
            case RIGHT -> moveChipCursor(current, rtl ? -1 : 1, event);
            case HOME -> {
                int first = nextFocusableChip(-1, 1);
                if (first >= 0) {
                    chipNodes.get(first).requestFocus();
                    event.consume();
                }
            }
            case END, ESCAPE -> {
                editor.requestFocus();
                event.consume();
            }
            case DELETE -> removeFocusedChip(current, 1, event);
            case BACK_SPACE -> removeFocusedChip(current, -1, event);
            default -> {
            }
        }
    }

    private void moveChipCursor(int current, int step, KeyEvent event) {
        int target = nextFocusableChip(current, step);
        if (target >= 0) {
            chipNodes.get(target).requestFocus();
            event.consume();
        } else if (step > 0) {
            // Past the last focusable chip: return to the editor.
            editor.requestFocus();
            event.consume();
        }
        // step < 0 with no focusable chip to the left: leave focus and do not consume,
        // so platform traversal can move out of the input.
    }

    // Removes the focused chip and records which way focus should move afterwards: Delete
    // (dir +1) toward the next chip, Backspace (dir -1) toward the previous.
    private void removeFocusedChip(int index, int dir, KeyEvent event) {
        RXChip chip = chipNodes.get(index);
        if (!chip.isRemovable()) {
            return;
        }
        event.consume();
        pendingRemoveFocusDir = dir;
        try {
            chip.remove();
        } finally {
            pendingRemoveFocusDir = 0;
        }
    }

    // ==================== Suggestion popup ====================

    private void onEditorTextChanged() {
        if (suppressAutoShow) {
            return;
        }
        filterDebounce.playFromStart();
    }

    private void onEditorFocusChanged() {
        if (editor.isFocused()) {
            revealEditor();
        } else {
            hidePopup();
        }
    }

    // One-way close-on-empty: an open dropdown whose matches vanish (a live
    // suggestions mutation) hides; re-opening stays typing / Down / showSuggestions
    // driven, so an empty popup never lingers and data arrival never pops it open.
    private void onFilteredSuggestionsChanged() {
        if (popup.isShowing() && suggestionListView.getFilteredSuggestions().isEmpty()) {
            hidePopup();
        }
    }

    private void hidePopup() {
        filterDebounce.stop();
        popup.hide();
    }

    private void applyFilterAndMaybeShow(boolean openOnEmptyText) {
        String query = editor.getText() == null ? "" : editor.getText();
        suggestionListView.applyFilter(buildPredicate(query));
        boolean shouldShow = editor.isFocused()
                && !suggestionListView.getFilteredSuggestions().isEmpty()
                && (openOnEmptyText || !query.isEmpty());
        if (shouldShow) {
            popup.show(editor);
        } else {
            hidePopup();
        }
    }

    private Predicate<T> buildPredicate(String query) {
        RXChipInput<T> control = getSkinnable();
        Function<String, Predicate<T>> function = control.getFilterFactory();
        Predicate<T> base = function != null ? function.apply(query) : defaultPredicate(query);
        // Hiding already-chosen options is opt-in via filterSelectedOptions. Otherwise
        // they stay in the list, shown disabled when they cannot be added again — see the
        // popup's disabledPredicate wired in the constructor.
        if (control.isFilterSelectedOptions()) {
            return base.and(item -> !control.getChips().contains(item));
        }
        return base;
    }

    // Re-applies the current query's filter to an OPEN popup — used when the chip set,
    // allowDuplicates or filterSelectedOptions change. An emptied list closes the popup
    // via the filtered-suggestions listener (single close-on-empty funnel).
    private void refilterOpenPopup() {
        if (!popup.isShowing()) {
            return;
        }
        String query = editor.getText() == null ? "" : editor.getText();
        suggestionListView.applyFilter(buildPredicate(query));
        // Chip set / allowDuplicates changed, so an item's selectable state may have too.
        suggestionListView.refreshDisabledState();
        updateSuggestionHighlight(false);
    }

    private static <T> boolean isSuggestionDisabled(RXChipInput<T> control, T item) {
        return !control.isAllowDuplicates() && control.getChips().contains(item);
    }

    // The same predicate preserves the old highlight even when row availability changes.
    private void updateSuggestionHighlight(boolean visibilityChanged) {
        if (!popup.isShowing()) {
            return;
        }
        RXChipInput<T> control = getSkinnable();
        T highlighted = suggestionListView.highlightedItem();
        boolean disabled = highlighted != null && isSuggestionDisabled(control, highlighted);
        if (control.isAutoSelectFirstSuggestion() && (visibilityChanged || highlighted == null || disabled)) {
            suggestionListView.highlightFirstSelectable();
        } else if (disabled) {
            suggestionListView.getSelectionModel().clearSelection();
        }
    }

    private Predicate<T> defaultPredicate(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        return item -> {
            String text = textFor(item);
            return text != null && text.toLowerCase(Locale.ROOT).contains(needle);
        };
    }

    private void commitSuggestion(T item) {
        filterDebounce.stop();
        RXChipInput<T> control = getSkinnable();
        // Close before the chip is added; kept open for multi-tagging otherwise.
        if (control.isHideOnSelect()) {
            popup.hide();
        }
        suppressAutoShow = true;
        try {
            if (!isSuggestionDisabled(control, item)) {
                control.getChips().add(item);
            }
            control.clearInput();
        } finally {
            suppressAutoShow = false;
        }
        // When the popup is kept open (multi-tagging), refresh it for the now-cleared
        // query so the just-chosen item drops out and an emptied list closes.
        refilterOpenPopup();
    }

    // ==================== Focus on click ====================

    private void onContentMousePressed(MouseEvent event) {
        if (!getSkinnable().isEditable()) {
            return;
        }
        if (event.getTarget() instanceof Node target && isInChipOrEditor(target)) {
            // A chip (which takes focus) or the editor itself handles its own press.
            return;
        }
        editor.requestFocus();
        editor.end();
        event.consume();
    }

    private boolean isInChipOrEditor(Node node) {
        for (Node n = node; n != null && n != getSkinnable(); n = n.getParent()) {
            if (n == editor || chipNodes.contains(n)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Opens the suggestion popup (used by {@link RXChipInput#showSuggestions()}).
     */
    public void showSuggestions() {
        applyFilterAndMaybeShow(true);
    }

    /**
     * Closes the suggestion popup (used by {@link RXChipInput#hideSuggestions()}).
     */
    public void hideSuggestions() {
        hidePopup();
    }

    // ==================== Content structure (maxRows) ====================

    // With maxRows the rows scroll; keep the editor's row in view while it owns focus,
    // scrolling only as far as needed and only while it is cut off.
    private void revealEditor() {
        // Read first, on every path: the invalidation listener on these bounds fires
        // again only after they have been read.
        Bounds bounds = editor.getBoundsInParent();
        Scene scene = editor.getScene();
        if (currentContent != scrollPane || scene == null || scene.getFocusOwner() != editor) {
            return;
        }
        double viewportHeight = scrollPane.getViewportBounds().getHeight();
        double scrollable = content.getLayoutBounds().getHeight() - viewportHeight;
        double range = scrollPane.getVmax() - scrollPane.getVmin();
        if (viewportHeight <= 0 || scrollable <= 0 || range <= 0) {
            return;
        }
        double top = (scrollPane.getVvalue() - scrollPane.getVmin()) / range * scrollable;
        double target;
        if (bounds.getMinY() < top) {
            target = bounds.getMinY();
        } else if (bounds.getMaxY() > top + viewportHeight) {
            target = bounds.getMaxY() - viewportHeight;
        } else {
            return;
        }
        double fraction = Math.min(1.0, Math.max(0.0, target / scrollable));
        scrollPane.setVvalue(scrollPane.getVmin() + fraction * range);
    }

    private void updateContentStructure() {
        boolean wantScroll = getSkinnable().getMaxRows() > 0;
        if (scrollPane != null) {
            scrollPane.setContent(null);
        }
        getChildren().clear();
        if (wantScroll) {
            if (scrollPane == null) {
                scrollPane = new ScrollPane();
                scrollPane.setFitToWidth(true);
                scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            }
            scrollPane.setContent(content);
            currentContent = scrollPane;
        } else {
            currentContent = content;
        }
        getChildren().add(currentContent);
        getSkinnable().requestLayout();
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY,
                                  double contentWidth, double contentHeight) {
        currentContent.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + content.minWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + content.prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + cappedContentHeight(innerWidth(width, leftInset, rightInset), true) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + cappedContentHeight(innerWidth(width, leftInset, rightInset), false) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        // As in TextFieldSkin: the field's own preferred height, so a parent cannot stretch
        // it into a tall empty box (SkinBase's default max is Double.MAX_VALUE), while a
        // height set on the field in code or CSS still sizes it.
        return getSkinnable().prefHeight(width);
    }

    private double cappedContentHeight(double innerWidth, boolean min) {
        double natural = min ? content.minHeight(innerWidth) : content.prefHeight(innerWidth);
        int maxRows = getSkinnable().getMaxRows();
        if (maxRows > 0) {
            return Math.min(natural, maxRowsHeight(maxRows));
        }
        return natural;
    }

    private double maxRowsHeight(int maxRows) {
        double rowHeight = content.singleRowHeight();
        if (rowHeight <= 0) {
            rowHeight = editor.prefHeight(-1);
        }
        Insets flowInsets = content.getInsets();
        return flowInsets.getTop() + flowInsets.getBottom()
                + maxRows * rowHeight + Math.max(0, maxRows - 1) * content.rowGap();
    }

    private static double innerWidth(double width, double leftInset, double rightInset) {
        return width < 0 ? -1 : width - leftInset - rightInset;
    }
}
