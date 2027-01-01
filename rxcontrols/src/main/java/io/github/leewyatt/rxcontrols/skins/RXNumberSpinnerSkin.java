package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXNumberSpinner.ButtonLayout;
import io.github.leewyatt.rxcontrols.internal.NumberSpinnerAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.internal.number.Stepping;
import io.github.leewyatt.rxcontrols.utils.RXMouse;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleRole;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.math.BigDecimal;
import java.util.stream.Collectors;

/**
 * Default skin of {@link RXNumberSpinner}. The text field is always there and always has
 * the focus, so Tab, input methods and copying work as in any field. Until someone edits,
 * it is transparent and the rolling number is seen in its place: the digits of the two do
 * not line up, as those of the rolling number are all equally wide.
 */
public class RXNumberSpinnerSkin extends RXSkinBase<RXNumberSpinner> {

    private static final PseudoClass FOCUS_WITHIN = PseudoClass.getPseudoClass("focus-within");
    private static final int LARGE_STEP = 10;
    // Room for this many digits, so that small numbers do not move the buttons.
    private static final int MIN_DIGITS = 3;

    private final RXNumberFlow flow = new RXNumberFlow();
    private final Rectangle flowClip = new Rectangle();
    private final NumberEditor editor;
    private final StackPane incrementButton = createButton("increment-button",
            AccessibleRole.INCREMENT_BUTTON, "RXNumberSpinner.incrementButton", 1);
    private final StackPane decrementButton = createButton("decrement-button",
            AccessibleRole.DECREMENT_BUTTON, "RXNumberSpinner.decrementButton", -1);

    private final StepRepeater repeater = new StepRepeater();
    private final BooleanProperty editing = new SimpleBooleanProperty(this, "editing");
    private boolean selectAllOnRelease;

    private NumberMetrics metrics = new NumberMetrics(flow.getFont());
    private double limitsWidth;
    private double numberWidth;

    private final InvalidationListener skinListener = observable -> activate();
    private final ReadOnlyBooleanProperty treeShowing;
    private boolean activated;

    /**
     * Creates the skin for a number spinner. It adds nothing to the control until it is
     * its skin.
     *
     * @param control the control
     */
    public RXNumberSpinnerSkin(RXNumberSpinner control) {
        super(control);
        editor = new NumberEditor(control, control::getNumberFormat, this::commit);
        treeShowing = controlTreeShowingProperty();
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // Not install(): since JavaFX 20, Skin has a method of that name.
    private void activate() {
        RXNumberSpinner spinner = getSkinnable();
        if (activated || spinner == null || spinner.getSkin() != this) {
            return;
        }
        activated = true;
        flow.setMouseTransparent(true);
        // The editor tells assistive technology the same number.
        flow.setAccessibleRole(AccessibleRole.NODE);
        flow.setClip(flowClip);
        // Bound, so that no stylesheet can show both numbers, or change the size of the
        // number as soon as someone edits it.
        disposer.registerBinding(editor.fontProperty(), flow.fontProperty());
        disposer.registerBinding(flow.visibleProperty(), editing.not());
        disposer.registerBinding(editor.opacityProperty(), Bindings.when(editing).then(1.0).otherwise(0.0));

        disposer.registerBinding(flow.numberFormatProperty(), spinner.numberFormatProperty());
        disposer.registerBinding(flow.animatedProperty(), spinner.animatedProperty());
        disposer.registerBinding(flow.animationDurationProperty(), spinner.animationDurationProperty());
        disposer.registerBinding(editor.editableProperty(), spinner.editableProperty());
        measureLimits();
        showValue();
        getChildren().addAll(flow, editor, decrementButton, incrementButton);

        NumberSpinnerAccess.setCommitAction(spinner, this::finishEditing);

        disposer.registerListener(spinner.valueProperty(), this::onValueChanged);
        disposer.registerListener(spinner.minProperty(), this::updateLimits);
        disposer.registerListener(spinner.maxProperty(), this::updateLimits);
        disposer.registerListener(spinner.numberFormatProperty(), () -> {
            cancelEditing();
            measureLimits();
        });
        disposer.registerListener(flow.fontProperty(), () -> {
            metrics = new NumberMetrics(flow.getFont());
            measureLimits();
        });
        disposer.registerListener(spinner.editableProperty(), this::cancelEditing);
        disposer.registerListener(spinner.disabledProperty(), () -> {
            repeater.stop();
            cancelEditing();
        });
        // A change listener: this lazy property only notifies once it has been read.
        disposer.registerListener(treeShowing, (observable, was, showing) -> repeater.stop());

        disposer.registerEventFilter(editor, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(editor, KeyEvent.KEY_TYPED, this::onKeyTyped);
        // In this order: the second filter looks at the selection the first one makes.
        disposer.registerEventFilter(editor, InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, this::onTextComposed);
        disposer.registerEventFilter(editor, InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                editor.createCompositionFilter());
        disposer.registerEventFilter(editor, MouseEvent.MOUSE_PRESSED, this::onEditorPressed);
        disposer.registerEventHandler(editor, MouseEvent.MOUSE_RELEASED, this::onEditorReleased);
        disposer.registerListener(editor.textProperty(), this::onTextChanged);
        disposer.registerListener(editor.focusedProperty(), this::onFocusChanged);
        disposer.registerEventHandler(spinner, MouseEvent.MOUSE_PRESSED, event -> focusEditor());
        // The control itself is no Tab stop, but code may focus it, also before the editor
        // is in the scene.
        disposer.registerListener(spinner.focusedProperty(), this::forwardFocus);
        disposer.registerListener(editor.sceneProperty(), this::forwardFocus);
        forwardFocus();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        repeater.stop();
        getSkinnable().pseudoClassStateChanged(FOCUS_WITHIN, false);
        NumberSpinnerAccess.setCommitAction(getSkinnable(), null);
        getChildren().removeAll(flow, editor, decrementButton, incrementButton);
    }

    private StackPane createButton(String styleClass, AccessibleRole role, String nameKey, int steps) {
        Region icon = RXSizing.lockToPrefSize(new Region());
        icon.getStyleClass().add("icon");
        icon.setMouseTransparent(true);
        StackPane button = new StackPane(icon) {
            @Override
            public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
                if (action == AccessibleAction.FIRE) {
                    if (!isDisabled()) {
                        step(steps);
                    }
                } else {
                    super.executeAccessibleAction(action, parameters);
                }
            }
        };
        button.getStyleClass().add(styleClass);
        button.setAccessibleRole(role);
        button.setAccessibleText(Translations.text(nameKey));
        button.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            repeater.stop();
            if (RXMouse.isPlainPrimaryPress(event)) {
                boolean showing = treeShowing.get();
                // Another field commits what was typed there before this number changes.
                focusEditor();
                RXNumberSpinner spinner = getSkinnable();
                if (spinner == null || button.isDisabled() || treeShowing.get() != showing) {
                    // That commit has turned this spinner off or taken it away.
                    return;
                }
                // Before the first step: a listener of the value may take the spinner away.
                repeater.start(() -> step(steps), spinner.getInitialDelay(), spinner.getRepeatDelay());
                if (!step(steps)) {
                    repeater.stop();
                }
            }
        });
        button.addEventHandler(MouseEvent.MOUSE_RELEASED, event -> repeater.stop());
        // Coming back does not resume; that takes another press.
        button.addEventHandler(MouseEvent.MOUSE_EXITED, event -> repeater.stop());
        return button;
    }

    // ==================== Value ====================

    private void showValue() {
        RXNumberSpinner spinner = getSkinnable();
        if (spinner == null) {
            // A listener of the value has taken the skin away.
            return;
        }
        flow.setValue(spinner.getValue());
        editor.show(spinner.getValue());
        updateButtons();
        updateNumberWidth();
    }

    private void onValueChanged() {
        RXNumberSpinner spinner = getSkinnable();
        // Setting the same number again, as a refresh does, drops nothing that is typed.
        if (spinner != null && !(editing.get() && Stepping.same(spinner.getValue(), editor.shownNumber()))) {
            showValue();
        }
    }

    private void updateLimits() {
        updateButtons();
        measureLimits();
    }

    private void updateButtons() {
        RXNumberSpinner spinner = getSkinnable();
        BigDecimal typed = editing.get() ? editor.draft() : null;
        Number from = typed == null ? spinner.getValue() : typed;
        incrementButton.setDisable(spinner.getMax() != null && from != null
                && Stepping.compare(from, spinner.getMax()) >= 0);
        decrementButton.setDisable(spinner.getMin() != null && from != null
                && Stepping.compare(from, spinner.getMin()) <= 0);
    }

    // Counts from what was typed, so the value changes only once.
    private boolean step(int steps) {
        RXNumberSpinner spinner = getSkinnable();
        Number before = spinner.getValue();
        BigDecimal typed = editing.get() ? editor.draft() : null;
        stopEditing(typed);
        write(Stepping.step(typed == null ? before : typed, steps,
                spinner.getStep(), spinner.getMin(), spinner.getMax()));
        // A disabled button does not see its release.
        StackPane button = steps > 0 ? incrementButton : decrementButton;
        return spinner.getValue() != before && !button.isDisabled();
    }

    private void commit(BigDecimal typed) {
        RXNumberSpinner spinner = getSkinnable();
        if (spinner == null) {
            // The editor of a replaced skin loses the focus only later.
            return;
        }
        stopEditing(typed);
        write(Stepping.clamp(typed, spinner.getMin(), spinner.getMax()));
    }

    private void write(BigDecimal number) {
        RXNumberSpinner spinner = getSkinnable();
        if (Stepping.same(number, spinner.getValue()) || spinner.valueProperty().isBound()) {
            // The value does not change, but the text may have been edited.
            showValue();
        } else {
            spinner.setValue(number);
        }
    }

    // ==================== Editing ====================

    private void startEditing() {
        if (editing.get() || !getSkinnable().isEditable()) {
            return;
        }
        repeater.stop();
        editing.set(true);
    }

    // The digits roll on from the typed number.
    private void stopEditing(BigDecimal typed) {
        if (!editing.get()) {
            return;
        }
        if (typed != null) {
            flow.setValue(typed);
        }
        editing.set(false);
    }

    // The field would commit by itself, but perhaps only after the listeners here.
    private void finishEditing() {
        if (editing.get()) {
            editor.commitValue();
            cancelEditing();
        }
    }

    private void cancelEditing() {
        stopEditing(null);
        showValue();
    }

    private void onTextChanged() {
        if (editor.isChanged()) {
            startEditing();
        }
        updateButtons();
    }

    private void onFocusChanged() {
        boolean focused = editor.isFocused();
        getSkinnable().pseudoClassStateChanged(FOCUS_WITHIN, focused);
        if (!focused) {
            repeater.stop();
            finishEditing();
        }
    }

    private void focusEditor() {
        if (!editor.isFocused()) {
            editor.requestFocus();
        }
    }

    private void forwardFocus() {
        if (getSkinnable().isFocused()) {
            editor.requestFocus();
        }
    }

    // The first click selects the number and the next one places the caret, as in the
    // address bar of a browser: a number is mostly typed anew.
    private void onEditorPressed(MouseEvent event) {
        selectAllOnRelease = !editing.get() && editor.isEditable() && event.getButton() == MouseButton.PRIMARY;
        startEditing();
    }

    private void onEditorReleased(MouseEvent event) {
        if (selectAllOnRelease && event.isStillSincePress()) {
            editor.selectAll();
        }
        selectAllOnRelease = false;
    }

    // ==================== Keyboard ====================

    private void onKeyTyped(KeyEvent event) {
        String text = event.getCharacter();
        // Control with Alt is AltGr on Windows, which types characters.
        boolean shortcut = event.isMetaDown() || event.isControlDown() && !event.isAltDown();
        if (!shortcut && !text.isEmpty() && !Character.isISOControl(text.charAt(0))) {
            startTyping();
        }
    }

    private void onTextComposed(InputMethodEvent event) {
        String composed = event.getComposed().stream()
                .map(InputMethodTextRun::getText).collect(Collectors.joining());
        if (editor.accepts(composed) || editor.accepts(event.getCommitted())) {
            startTyping();
        }
    }

    // Before the first character is there: one that is the same as the number shown, such as
    // the 1 of 12 typed over 1, does not change the text.
    private void startTyping() {
        if (!editing.get()) {
            editor.selectAll();
            startEditing();
        }
    }

    private void onKeyPressed(KeyEvent event) {
        if (!editing.get()) {
            // Deleting and pasting replace the number, and copying takes all of it.
            editor.selectAll();
        }
        if (event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        KeyCode code = event.getCode();
        int steps = event.isShiftDown() ? LARGE_STEP : 1;
        switch (code) {
            case UP, KP_UP -> step(event, steps);
            case DOWN, KP_DOWN -> step(event, -steps);
            case PAGE_UP -> step(event, LARGE_STEP);
            case PAGE_DOWN -> step(event, -LARGE_STEP);
            case HOME -> moveToLimit(event, getSkinnable().getMin());
            case END -> moveToLimit(event, getSkinnable().getMax());
            case LEFT, KP_LEFT, RIGHT, KP_RIGHT, F2 -> startEditing();
            // The key goes on, for example to the default button of a form.
            case ENTER -> finishEditing();
            case ESCAPE -> onEscape(event);
            default -> {
            }
        }
    }

    private void onEscape(KeyEvent event) {
        RXNumberSpinner spinner = getSkinnable();
        boolean changed = editing.get() && editor.isChanged();
        event.consume();
        if (editing.get()) {
            cancelEditing();
        }
        if (!changed) {
            // The key goes on, for example to close a dialog. A text field with a formatter
            // would use it up.
            spinner.fireEvent(event.copyFor(spinner, spinner));
        }
    }

    private void step(KeyEvent event, int steps) {
        event.consume();
        step(steps);
    }

    private void moveToLimit(KeyEvent event, Number limit) {
        if (editor.isEditable()) {
            startEditing();
        } else if (limit != null) {
            event.consume();
            write(Stepping.step(limit, 0, null, null, null));
        }
    }

    // ==================== Layout ====================

    // The width leaves room for the limits, so that the buttons stay under the pointer
    // while the number grows.
    private void measureLimits() {
        RXNumberSpinner spinner = getSkinnable();
        limitsWidth = Math.max(MIN_DIGITS * metrics.digitWidth('0'),
                Math.max(widthOf(spinner.getMin()), widthOf(spinner.getMax())));
        updateNumberWidth();
    }

    private void updateNumberWidth() {
        RXNumberSpinner spinner = getSkinnable();
        double width = Math.max(limitsWidth, widthOf(spinner.getValue()));
        if (width != numberWidth) {
            numberWidth = width;
            spinner.requestLayout();
        }
    }

    private double widthOf(Number number) {
        return metrics.widthOf(FormattedNumber.of(number, getSkinnable().getNumberFormat()));
    }

    private ButtonLayout buttonLayoutOrDefault() {
        ButtonLayout layout = getSkinnable().getButtonLayout();
        return layout == null ? ButtonLayout.SPLIT_HORIZONTAL : layout;
    }

    private double widthAround(double number) {
        Insets insets = editor.getInsets();
        double content = snapSizeX(insets.getLeft() + number + insets.getRight());
        double increment = snapSizeX(incrementButton.prefWidth(-1.0));
        double decrement = snapSizeX(decrementButton.prefWidth(-1.0));
        return switch (buttonLayoutOrDefault()) {
            case SPLIT_HORIZONTAL, END_HORIZONTAL, START_HORIZONTAL -> content + increment + decrement;
            case END_VERTICAL, START_VERTICAL -> content + Math.max(increment, decrement);
            case SPLIT_VERTICAL -> Math.max(content, Math.max(increment, decrement));
        };
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + widthAround(numberWidth) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double content = snapSizeY(editor.prefHeight(-1.0));
        double increment = snapSizeY(incrementButton.prefHeight(-1.0));
        double decrement = snapSizeY(decrementButton.prefHeight(-1.0));
        double height = switch (buttonLayoutOrDefault()) {
            case SPLIT_HORIZONTAL, END_HORIZONTAL, START_HORIZONTAL ->
                    Math.max(content, Math.max(increment, decrement));
            case END_VERTICAL, START_VERTICAL -> Math.max(content, increment + decrement);
            case SPLIT_VERTICAL -> content + increment + decrement;
        };
        return topInset + height + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + widthAround(widthOf(getSkinnable().getValue())) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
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

    /** {@inheritDoc} */
    @Override
    protected double computeBaselineOffset(double topInset, double rightInset,
                                           double bottomInset, double leftInset) {
        // Parents ask before they set the height for the first time.
        double height = getSkinnable().getHeight();
        double h = height > 0.0 ? height : getSkinnable().prefHeight(-1.0);
        double above = topInset;
        double below = bottomInset;
        if (buttonLayoutOrDefault() == ButtonLayout.SPLIT_VERTICAL) {
            above += snapSizeY(incrementButton.prefHeight(-1.0));
            below += snapSizeY(decrementButton.prefHeight(-1.0));
        }
        Insets insets = editor.getInsets();
        double space = h - above - below - insets.getTop() - insets.getBottom() - metrics.lineHeight();
        return snapPositionY(above + insets.getTop() + space / 2.0) + metrics.baseline();
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        double increment = snapSizeX(incrementButton.prefWidth(-1.0));
        double decrement = snapSizeX(decrementButton.prefWidth(-1.0));
        double column = Math.max(increment, decrement);
        double upperHalf = snapSizeY(h / 2.0);
        switch (buttonLayoutOrDefault()) {
            case SPLIT_HORIZONTAL -> {
                decrementButton.resizeRelocate(x, y, decrement, h);
                incrementButton.resizeRelocate(x + w - increment, y, increment, h);
                layoutNumber(x + decrement, y, w - decrement - increment, h);
            }
            case END_HORIZONTAL -> {
                decrementButton.resizeRelocate(x + w - increment - decrement, y, decrement, h);
                incrementButton.resizeRelocate(x + w - increment, y, increment, h);
                layoutNumber(x, y, w - increment - decrement, h);
            }
            case START_HORIZONTAL -> {
                decrementButton.resizeRelocate(x, y, decrement, h);
                incrementButton.resizeRelocate(x + decrement, y, increment, h);
                layoutNumber(x + decrement + increment, y, w - decrement - increment, h);
            }
            case END_VERTICAL -> {
                incrementButton.resizeRelocate(x + w - column, y, column, upperHalf);
                decrementButton.resizeRelocate(x + w - column, y + upperHalf, column, h - upperHalf);
                layoutNumber(x, y, w - column, h);
            }
            case START_VERTICAL -> {
                incrementButton.resizeRelocate(x, y, column, upperHalf);
                decrementButton.resizeRelocate(x, y + upperHalf, column, h - upperHalf);
                layoutNumber(x + column, y, w - column, h);
            }
            case SPLIT_VERTICAL -> {
                double above = snapSizeY(incrementButton.prefHeight(-1.0));
                double below = snapSizeY(decrementButton.prefHeight(-1.0));
                incrementButton.resizeRelocate(x, y, w, above);
                decrementButton.resizeRelocate(x, y + h - below, w, below);
                layoutNumber(x, y + above, w, h - above - below);
            }
        }
    }

    private void layoutNumber(double x, double y, double w, double h) {
        double width = Math.max(0.0, w);
        double height = Math.max(0.0, h);
        editor.resizeRelocate(x, y, width, height);
        Insets insets = editor.getInsets();
        double flowWidth = Math.max(0.0, width - insets.getLeft() - insets.getRight());
        double flowHeight = Math.max(0.0, height - insets.getTop() - insets.getBottom());
        flow.resizeRelocate(x + insets.getLeft(), y + insets.getTop(), flowWidth, flowHeight);
        flowClip.setWidth(flowWidth);
        flowClip.setHeight(flowHeight);
    }
}
