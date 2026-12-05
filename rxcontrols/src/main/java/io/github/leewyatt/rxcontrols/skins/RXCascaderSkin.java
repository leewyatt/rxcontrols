package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import io.github.leewyatt.rxcontrols.internal.CascaderText;
import io.github.leewyatt.rxcontrols.internal.popup.AnchorFocusWatch;
import io.github.leewyatt.rxcontrols.internal.popup.PopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.PopupWidthMode;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import java.util.function.Function;

import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * Default skin for {@link RXCascader}.
 *
 * <p>This skin is not an application extension point: the constructor needs the
 * control's private embedded view, which only {@code RXCascader.createDefaultSkin()}
 * can supply, so application code can neither construct a working instance nor
 * replace it via CSS {@code -fx-skin}. Customize rendering through
 * {@link RXCascader#cellFactoryProperty() cellFactory} and
 * {@link RXCascader#pathTextFactoryProperty() pathTextFactory} instead.
 *
 * @param <T> application value type
 */
public class RXCascaderSkin<T> extends RXSkinBase<RXCascader<T>> {

    // ==================== Constants ====================

    private static final double DEFAULT_PREF_WIDTH = 220.0;
    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SHOWING = PseudoClass.getPseudoClass("showing");

    // ==================== Nodes ====================

    private final HBox display = new HBox();
    private final Label textLabel = new Label();
    private final StackPane clearButton = new StackPane();
    private final Region clearIcon = new Region();
    private final StackPane arrowButton = new StackPane();
    private final Region arrow = new Region();

    // ==================== State ====================

    /** The embedded view used as popup content, injected by the control. */
    private final RXCascaderView<T> view;

    /** Positioning + lifecycle for the popup shell hosting {@link #view}. */
    private final PopupSupport popupSupport;

    private final AnchorFocusWatch focusWatch = new AnchorFocusWatch(this::closeForFocusMove);

    /** Items of the currently displayed path(s) whose value the field text mirrors. */
    private final List<RXCascaderItem<T>> observedPathItems = new ArrayList<>();
    // Application items can outlive the skin (a cached option tree reused across
    // dialogs); observe their value weakly so a discarded, never-disposed skin stays
    // collectible. The strong delegate is kept as a field so the weak listener holds.
    private final InvalidationListener pathValueListener = observable -> updateDisplay();
    private final WeakInvalidationListener weakPathValueListener =
            new WeakInvalidationListener(pathValueListener);

    // ==================== Constructor ====================

    /**
     * Creates a skin for the given cascader. Intended to be created by the
     * control's {@code createDefaultSkin()}: {@code view} must be that control's
     * own embedded popup view, otherwise the popup is wired to a foreign view and
     * will not reflect the control's state.
     *
     * @param control the skinnable cascader
     * @param view    the control's embedded view to host as popup content
     */
    public RXCascaderSkin(RXCascader<T> control, RXCascaderView<T> view) {
        super(control);
        this.view = view;
        this.popupSupport = new PopupSupport(view);
        initializeNodes(control);
        initializePopupSupport();
        registerListeners(control);
        getChildren().setAll(display);
        // Observe the value of any selection that already existed before this skin
        // was created (skins are created lazily, after a select() can have run).
        rebindPathValueListeners();
        updateDisplay();
        syncPopupShowing();
    }

    private void initializeNodes(RXCascader<T> control) {
        display.getStyleClass().add("display");
        textLabel.setMaxWidth(Double.MAX_VALUE);

        clearIcon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(clearIcon);
        clearIcon.setMouseTransparent(true);
        clearButton.getStyleClass().add("clear-button");
        clearButton.getChildren().add(clearIcon);

        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        arrow.setMouseTransparent(true);
        arrowButton.getStyleClass().add("arrow-button");
        arrowButton.getChildren().add(arrow);

        HBox.setHgrow(textLabel, Priority.ALWAYS);
        display.getChildren().setAll(textLabel, clearButton, arrowButton);

        disposer.registerEventHandler(display, MouseEvent.MOUSE_CLICKED, event -> handleDisplayClicked(control, event));
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_CLICKED, event -> handleClearClicked(control, event));
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, event -> handleKeyPressed(control, event));
    }

    private void initializePopupSupport() {
        // The cascader popup width follows the view's own (multi-column) width, not
        // the trigger width, so it uses PREF_CONTENT rather than the default
        // anchor-width lower bound.
        popupSupport.setPopupStyleClass("rx-cascader-popup");
        popupSupport.setWidthMode(PopupWidthMode.PREF_CONTENT);
        // The event that auto-hides the popup is consumed (PopupWindow's own
        // default), so it does not also act on whatever sits beneath the popup.
        // PopupSupport defaults this to false (combo-box style) for other consumers.
        popupSupport.setConsumeAutoHidingEvents(true);
        popupSupport.setOnHidden(this::onPopupHidden);
        disposer.registerDisposeTask(focusWatch::stop);
        disposer.registerDisposeTask(popupSupport::dispose);
    }

    private void registerListeners(RXCascader<T> control) {
        disposer.registerListener(control.showingProperty(), this::syncPopupShowing);
        disposer.registerListener(control.disabledProperty(), () -> {
            if (control.isDisabled()) {
                control.hide();
            }
        });
        disposer.registerListener(control.selectedPathProperty(), () -> handleSelectionChanged(control));
        disposer.registerListener(control.getCheckedPaths(), this::onSelectionItemsChanged);
        disposer.registerListener(control.selectionModeProperty(), this::onSelectionItemsChanged);
        disposer.registerListener(control.promptTextProperty(), this::updateDisplay);
        disposer.registerListener(control.pathTextFactoryProperty(), this::updateDisplay);
        disposer.registerListener(control.converterProperty(), this::updateDisplay);
        disposer.registerListener(control.separatorProperty(), this::updateDisplay);
        disposer.registerListener(control.showAllLevelsProperty(), this::updateDisplay);
        disposer.registerListener(control.clearableProperty(), this::updateDisplay);
        // The field mirrors the live value of the displayed path items; drop those
        // listeners on dispose.
        disposer.registerDisposeTask(this::clearPathValueListeners);
    }

    // ==================== Events ====================

    private void handleDisplayClicked(RXCascader<T> control, MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || control.isDisabled()) {
            return;
        }
        control.requestFocus();
        if (control.isShowing()) {
            control.hide();
        } else {
            control.show();
        }
        event.consume();
    }

    private void handleClearClicked(RXCascader<T> control, MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || !control.isClearable()) {
            return;
        }
        control.clearSelection();
        control.requestFocus();
        event.consume();
    }

    private void handleKeyPressed(RXCascader<T> control, KeyEvent event) {
        if (control.isDisabled()) {
            return;
        }
        KeyCode code = event.getCode();
        if (code == KeyCode.ESCAPE) {
            // Only consume Escape when there is a popup to close; otherwise let it
            // bubble so an enclosing dialog / cancel button still sees it.
            if (control.isShowing()) {
                control.hide();
                event.consume();
            }
        } else if ((code == KeyCode.DELETE || code == KeyCode.BACK_SPACE) && hasNoModifiers(event)
                && control.isClearable() && hasSelection(control)) {
            // The keyboard route to the mouse-only clear button.
            control.clearSelection();
            event.consume();
        } else if (isPopupToggleKey(code, event)) {
            // Dedicated popup toggle keys, always consuming: F4 and Alt+Up/Down
            // match ComboBox, and Space follows the common dropdown convention.
            togglePopup(control);
            event.consume();
        } else if (control.isShowing() && isColumnNavigationKey(code, event)) {
            // The popup never takes key focus, so column navigation is routed from
            // here into the view skin: arrows / Home / End move the keyboard focus,
            // Enter activates the focused item. An Enter with no keyboard focus
            // closes the popup.
            if (navigateColumns(event)) {
                event.consume();
            } else if (code == KeyCode.ENTER) {
                control.hide();
                event.consume();
            }
            // Note: plain arrows on a CLOSED cascader deliberately do nothing
            // — they stay available for form focus traversal;
            // the dedicated openers are Space / F4 / Alt+Up / Alt+Down.
        } else if (code == KeyCode.ENTER) {
            // Enter mirrors ComboBox: it closes an open popup (consuming, so the same
            // keystroke does not also fire an enclosing dialog's default button —
            // ComboBox's popup content consumes it for the same reason), but when the
            // popup is closed it neither opens it nor consumes, letting Enter reach a
            // default / submit button of an enclosing form.
            if (control.isShowing()) {
                control.hide();
                event.consume();
            }
        }
    }

    private static boolean hasNoModifiers(KeyEvent event) {
        return !event.isShiftDown() && !event.isControlDown()
                && !event.isAltDown() && !event.isMetaDown();
    }

    private static boolean isColumnNavigationKey(KeyCode code, KeyEvent event) {
        if (!hasNoModifiers(event)) {
            return false;
        }
        switch (code) {
            case UP:
            case DOWN:
            case LEFT:
            case RIGHT:
            case HOME:
            case END:
            case ENTER:
                return true;
            default:
                return false;
        }
    }

    @SuppressWarnings("unchecked")
    private boolean navigateColumns(KeyEvent event) {
        Skin<?> skin = view.getSkin();
        return skin instanceof RXCascaderViewSkin
                && ((RXCascaderViewSkin<T>) skin).handleNavigationKey(event);
    }

    @SuppressWarnings("unchecked")
    private void clearViewKeyboardFocus() {
        Skin<?> skin = view.getSkin();
        if (skin instanceof RXCascaderViewSkin) {
            ((RXCascaderViewSkin<T>) skin).clearKeyboardFocus();
        }
    }

    private static boolean isPopupToggleKey(KeyCode code, KeyEvent event) {
        // Match ComboBox's KeyBinding specificity exactly: bare Space / F4 (no other
        // modifiers), and Alt+Up/Down with Alt only. Being stricter than "code plus
        // altDown" avoids hijacking OS/app combos such as Alt+F4 (close window),
        // Ctrl+Space (IME), or Shift+Alt+Down.
        boolean noModifiers = hasNoModifiers(event);
        boolean altOnly = event.isAltDown() && !event.isShiftDown()
                && !event.isControlDown() && !event.isMetaDown();
        if (code == KeyCode.SPACE || code == KeyCode.F4) {
            return noModifiers;
        }
        if (code == KeyCode.UP || code == KeyCode.DOWN) {
            return altOnly;
        }
        return false;
    }

    private void togglePopup(RXCascader<T> control) {
        if (control.isShowing()) {
            control.hide();
        } else {
            control.show();
        }
    }

    /**
     * Driven by the popup support on every hide path (auto-hide, Escape,
     * programmatic hide, owner detach): pull the control's showing state back.
     */
    private void onPopupHidden() {
        focusWatch.stop();
        getSkinnable().hide();
    }

    // Closes the way a press outside does, so the focus stays where it was moved.
    private void closeForFocusMove() {
        popupSupport.hide();
    }

    private void handleSelectionChanged(RXCascader<T> control) {
        rebindPathValueListeners();
        updateDisplay();
        if (control.getSelectionMode() != SelectionMode.MULTIPLE
                && control.getSelectedPath() != null) {
            control.hide();
        }
    }

    private void onSelectionItemsChanged() {
        rebindPathValueListeners();
        updateDisplay();
    }

    /**
     * Rebinds the field's value listeners to the items of the currently displayed
     * path(s) — the selected path in single mode, or every checked path's items in
     * multiple mode — so changing a displayed item's value refreshes the field.
     */
    private void rebindPathValueListeners() {
        clearPathValueListeners();
        RXCascader<T> control = getSkinnable();
        if (control.getSelectionMode() == SelectionMode.MULTIPLE) {
            for (RXCascaderPath<T> path : control.getCheckedPaths()) {
                for (RXCascaderItem<T> item : path.getItems()) {
                    if (!observedPathItems.contains(item)) {
                        observedPathItems.add(item);
                    }
                }
            }
        } else {
            RXCascaderPath<T> selected = control.getSelectedPath();
            if (selected != null) {
                observedPathItems.addAll(selected.getItems());
            }
        }
        for (RXCascaderItem<T> item : observedPathItems) {
            item.valueProperty().addListener(weakPathValueListener);
        }
    }

    private void clearPathValueListeners() {
        for (RXCascaderItem<T> item : observedPathItems) {
            item.valueProperty().removeListener(weakPathValueListener);
        }
        observedPathItems.clear();
    }

    // ==================== Display ====================

    private void updateDisplay() {
        RXCascader<T> control = getSkinnable();
        boolean hasSelection = hasSelection(control);
        String displayText = hasSelection ? selectedText(control) : promptText(control);

        textLabel.setText(displayText);
        clearButton.setVisible(control.isClearable() && hasSelection);
        clearButton.setManaged(control.isClearable() && hasSelection);

        control.pseudoClassStateChanged(EMPTY, !hasSelection);
        control.pseudoClassStateChanged(SHOWING, control.isShowing());
        textLabel.pseudoClassStateChanged(EMPTY, !hasSelection);
    }

    private boolean hasSelection(RXCascader<T> control) {
        if (control.getSelectionMode() == SelectionMode.MULTIPLE) {
            return !control.getCheckedPaths().isEmpty();
        }
        return control.getSelectedPath() != null;
    }

    private String selectedText(RXCascader<T> control) {
        if (control.getSelectionMode() == SelectionMode.MULTIPLE) {
            StringJoiner joiner = new StringJoiner(", ");
            for (RXCascaderPath<T> path : control.getCheckedPaths()) {
                joiner.add(formatPath(control, path));
            }
            return joiner.toString();
        }
        return formatPath(control, control.getSelectedPath());
    }

    private String promptText(RXCascader<T> control) {
        String promptText = control.getPromptText();
        return promptText == null ? "" : promptText;
    }

    private String formatPath(RXCascader<T> control, RXCascaderPath<T> path) {
        if (path == null) {
            return "";
        }
        Function<RXCascaderPath<T>, String> factory = control.getPathTextFactory();
        String text = factory == null
                ? defaultPathText(control, path)
                : factory.apply(path);
        return text == null ? "" : text;
    }

    private String defaultPathText(RXCascader<T> control, RXCascaderPath<T> path) {
        StringConverter<T> converter = control.getConverter();
        if (!control.isShowAllLevels()) {
            RXCascaderItem<T> leaf = path.getLeaf();
            return leaf == null ? "" : CascaderText.resolve(converter, leaf.getValue());
        }
        String separator = control.getSeparator();
        StringJoiner joiner = new StringJoiner(separator == null ? RXCascader.DEFAULT_SEPARATOR : separator);
        for (RXCascaderItem<T> item : path.getItems()) {
            joiner.add(CascaderText.resolve(converter, item.getValue()));
        }
        return joiner.toString();
    }

    // ==================== Popup ====================

    private void syncPopupShowing() {
        updateDisplay();
        // Each popup session starts without a stale keyboard highlight; the first
        // arrow key seeds it (on the revealed selection when one exists).
        clearViewKeyboardFocus();
        if (getSkinnable().isShowing()) {
            // Reveal the current selection before showing so the popup opens already
            // expanded to (and highlighting) the selected path, at the right size.
            view.revealSelectedPath();
            popupSupport.show(getSkinnable());
            if (popupSupport.isShowing()) {
                focusWatch.watch(getSkinnable());
            }
        } else {
            popupSupport.hide();
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        display.resizeRelocate(x, y, Math.max(0.0, w), Math.max(0.0, h));
    }

    // A fixed width rather than the text's, so the field keeps its width while the selection
    // changes and a long path is cut short. Only fixed parts that need more room than the
    // default widen it.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + Math.max(DEFAULT_PREF_WIDTH, display.minWidth(height)) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + display.prefHeight(width) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return getSkinnable().prefWidth(height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return getSkinnable().prefHeight(width);
    }

    // The text's baseline: the display row centers it and, not being baseline aligned,
    // reports no baseline of its own.
    /** {@inheritDoc} */
    @Override
    protected double computeBaselineOffset(double topInset, double rightInset, double bottomInset,
                                           double leftInset) {
        double rowHeight = Math.max(0.0, getSkinnable().prefHeight(-1) - topInset - bottomInset);
        return topInset + Baselines.inRow(display, textLabel, rowHeight);
    }
}
