package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXColorFormat;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXColorView;
import io.github.leewyatt.rxcontrols.internal.color.ColorMath;
import io.github.leewyatt.rxcontrols.internal.color.ColorSwatch;
import io.github.leewyatt.rxcontrols.internal.color.ColorViewAccess;
import io.github.leewyatt.rxcontrols.internal.popup.AnchorFocusWatch;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupWidthMode;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleDecoration;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Default skin for {@link RXColorPicker}: a swatch (and optional text) as the
 * trigger, and a popup hosting an {@link RXColorView} built by this skin.
 *
 * <p>The picker and its view are kept in step by listeners, not bidirectional
 * bindings: a picker value bound by the application would make the view's
 * write-back throw. Each side writes the other only outside a sync, and a
 * value the picker did not take (bound, or changed by a listener) is written
 * back to the view. The view is locked against input while the picker's value
 * is bound; the lock is evaluated whenever input starts, since unbinding sends
 * no notification.
 *
 * <p>Keys the popup does not consume are redirected by JavaFX to the owner
 * scene's focus owner, the picker; the popup consumes the keys the picker or a
 * dialog would act on. A window-side close (a click outside, the owner going
 * away) runs inside the popup window's hide call, and reopening the same popup
 * there would be undone by the rest of that call: a show requested during it
 * is carried out once the call has returned.
 */
public class RXColorPickerSkin extends RXSkinBase<RXColorPicker> {

    // ==================== Constants ====================

    private static final double POPUP_GAP = 4.0;
    /** Between the display and each node after it: the copy button, then the arrow. */
    private static final double TRAILING_GAP = 4.0;
    private static final KeyCombination COPY_KEY = new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN);
    /** Keys a popup must not let through to the picker or a dialog. */
    private static final Set<KeyCode> POPUP_KEYS = EnumSet.of(KeyCode.ENTER, KeyCode.SPACE, KeyCode.F4,
            KeyCode.UP, KeyCode.DOWN, KeyCode.LEFT, KeyCode.RIGHT, KeyCode.PAGE_UP, KeyCode.PAGE_DOWN,
            KeyCode.HOME, KeyCode.END);

    // ==================== Nodes ====================

    private final HBox display = new HBox();
    // The swatch and the copy button are one line of the trigger text tall: a text field
    // is its padding plus one line of its text, so with the picker padded as the theme's
    // text field it is exactly as tall, whatever the font and platform.
    private final ColorSwatch swatch = new ColorSwatch("color") {
        @Override
        protected double computePrefWidth(double height) {
            return lineSize();
        }

        @Override
        protected double computePrefHeight(double width) {
            return lineSize();
        }
    };
    private final ValueText text = new ValueText();
    private final RXCopyButton copyButton = new RXCopyButton() {
        @Override
        protected double computePrefWidth(double height) {
            return lineSize();
        }

        @Override
        protected double computePrefHeight(double width) {
            return lineSize();
        }
    };
    private final StackPane arrowButton = new StackPane();
    private final Region arrow = new Region();
    /** The nodes after the display, outermost first. */
    private final Node[] trailingNodes = {arrowButton, copyButton};
    private final RXColorView view = new RXColorView();
    private final RXPopupSupport popupSupport;
    private final AnchorFocusWatch focusWatch = new AnchorFocusWatch(this::closeForFocusMove);
    // Created on activation: it registers handlers on the picker.
    private RippleDecoration ripple;

    // ==================== State ====================

    private boolean activated;
    private boolean disposed;
    /** Set while the picker and the view write each other. */
    private boolean syncing;
    /** Set while the popup window's hide call reports the close. */
    private boolean inPopupHide;
    private boolean reopenScheduled;
    /** Set briefly after a window-side close, so the click that caused it does not reopen. */
    private boolean suppressReopen;
    /** Set when the close should hand the focus back to the picker. */
    private boolean returnFocus;

    private final InvalidationListener skinListener = observable -> activate();

    // ==================== Constructor ====================

    /**
     * Creates the default skin for the given picker. The skin builds its nodes and
     * starts taking input once it is installed as the picker's skin.
     *
     * @param control the picker
     */
    public RXColorPickerSkin(RXColorPicker control) {
        super(control);
        display.getStyleClass().add("display");
        display.setAlignment(Pos.CENTER_LEFT);
        swatch.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        swatch.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        text.getStyleClass().add("text");
        text.setMinWidth(Region.USE_PREF_SIZE);
        display.getChildren().addAll(swatch, text);
        copyButton.getStyleClass().add("copy-button");
        // Square and as tall as the swatch: an empty caption would otherwise make it a
        // line of text high but only an icon wide.
        copyButton.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        copyButton.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        copyButton.setCopiedText(null);
        copyButton.setFocusTraversable(false);
        copyButton.setAccessibleText("Copy color");
        copyButton.setContentFactory(this::copyContent);
        // Decoration only: a click on it is a click on the picker, which opens the popup.
        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        arrowButton.getStyleClass().add("arrow-button");
        arrowButton.setMouseTransparent(true);
        arrowButton.getChildren().add(arrow);

        popupSupport = new RXPopupSupport(view);
        popupSupport.setPopupStyleClass("rx-color-picker-popup");
        popupSupport.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
        popupSupport.setOffset(0.0, POPUP_GAP);
        // The picker handles Escape itself: the popup's own Escape auto-hide does not
        // consume the key, which would let an enclosing dialog's cancel button fire.
        popupSupport.setHideOnEscape(false);
        disposer.registerDisposeTask(popupSupport::dispose);
        disposer.registerDisposeTask(focusWatch::stop);

        // Weak: setSkin drops a skin of the installed class without disposing it,
        // and nothing else may keep such a skin reachable from the picker.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a second
    // skin of the installed class. Taking the picker over only once installed keeps a
    // skin that never gets installed from adding nodes or answering input twice.
    private void activate() {
        RXColorPicker control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;
        ripple = new RippleDecoration(control, control.rippleEnabledProperty(),
                control.stateOverlayEnabledProperty(), control.rippleFillProperty(),
                control::getRippleOpacity, null, null);
        ripple.getLayer().setManaged(false);
        getChildren().setAll(ripple.getLayer(), display, copyButton, arrowButton);

        // Configuration flows down; value and format are synced both ways.
        disposer.registerBinding(view.alphaEnabledProperty(), control.alphaEnabledProperty());
        disposer.registerBinding(view.clearableProperty(), control.clearableProperty());
        Bindings.bindContent(view.getPresets(), control.getPresets());
        disposer.registerDisposeTask(() -> Bindings.unbindContent(view.getPresets(), control.getPresets()));
        ColorViewAccess.setInputLock(view, () -> control.valueProperty().isBound());
        disposer.registerDisposeTask(() -> ColorViewAccess.setInputLock(view, null));
        pickerToView();
        disposer.registerListener(control.valueProperty(), live(this::onPickerValueChanged));
        disposer.registerListener(view.valueProperty(), live(this::viewValueToPicker));
        disposer.registerListener(control.formatProperty(), live(this::onPickerValueChanged));
        disposer.registerListener(view.formatProperty(), live(this::viewFormatToPicker));
        disposer.registerEventHandler(view, ActionEvent.ACTION, event -> {
            if (!disposed && getSkinnable() != null) {
                getSkinnable().fireEvent(new ActionEvent());
            }
        });

        disposer.registerListener(control.showTextProperty(), live(this::updateDisplay));
        disposer.registerListener(control.promptTextProperty(), live(this::updateDisplay));
        disposer.registerListener(control.alphaEnabledProperty(), live(this::updateDisplay));
        disposer.registerListener(control.copyButtonVisibleProperty(), live(this::updateDisplay));
        disposer.registerListener(control.arrowVisibleProperty(), live(this::updateDisplay));
        disposer.registerListener(text.fontProperty(), live(() -> {
            swatch.requestLayout();
            copyButton.requestLayout();
        }));
        // Copying is not an edit: the button's action must not reach the picker's handlers.
        disposer.registerEventHandler(copyButton, ActionEvent.ACTION, Event::consume);
        disposer.registerListener(control.showingProperty(), live(this::syncPopup));
        disposer.registerListener(control.disabledProperty(), live(() -> {
            if (control.isDisabled()) {
                control.hide();
            }
        }));

        popupSupport.setOnHidden(this::onPopupHidden);
        // On the whole picker, so its padding, the gaps and a hidden copy button's
        // space open the popup too. The copy button's skin consumes its own clicks.
        disposer.registerEventHandler(control, MouseEvent.MOUSE_CLICKED, this::onPickerClicked);
        // The copy button consumes its own presses too, so it keeps its own feedback.
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onPickerPressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_RELEASED, event -> ripple.release());
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onPickerKey);
        disposer.registerEventFilter(view, KeyEvent.KEY_PRESSED, this::onPopupKeyFilter);
        disposer.registerEventHandler(view, KeyEvent.KEY_PRESSED, this::onPopupKey);

        updateDisplay();
        syncPopup();
    }

    // A listener removed while its property is notifying still gets that notification,
    // so an earlier listener that replaced the skin would reach this one after dispose.
    private Runnable live(Runnable action) {
        return () -> {
            if (!disposed) {
                action.run();
            }
        };
    }

    // ==================== Sync ====================

    // Value and format both show in the trigger and in the view.
    private void onPickerValueChanged() {
        pickerToView();
        updateDisplay();
    }

    private void pickerToView() {
        if (syncing) {
            return;
        }
        RXColorPicker control = getSkinnable();
        syncing = true;
        try {
            view.setValue(control.getValue());
            view.setFormat(control.getFormat());
        } finally {
            syncing = false;
        }
    }

    // Each direction writes only the property that changed: copying both would put the
    // view's stale other property over what a picker listener just set on it.
    private void viewValueToPicker() {
        if (syncing) {
            return;
        }
        syncing = true;
        try {
            getSkinnable().setValue(view.getValue());
        } finally {
            syncing = false;
        }
        reconcileView();
    }

    private void viewFormatToPicker() {
        if (syncing) {
            return;
        }
        RXColorPicker control = getSkinnable();
        syncing = true;
        try {
            if (!control.formatProperty().isBound()) {
                control.setFormat(view.getFormat());
            }
        } finally {
            syncing = false;
        }
        reconcileView();
    }

    // The picker wins: a bound value or format, or whatever its listeners set while
    // the view was writing it (and could not be told), goes back to the view.
    private void reconcileView() {
        // A picker listener may have replaced this skin.
        if (disposed) {
            return;
        }
        pickerToView();
        updateDisplay();
    }

    // ==================== Display ====================

    private void updateDisplay() {
        RXColorPicker control = getSkinnable();
        Color value = control.getValue();
        swatch.showColor(value);
        // With no color the button only hides, keeping its space, so clearing the
        // color does not resize the picker.
        boolean copyEnabled = control.isCopyButtonVisible();
        copyButton.setManaged(copyEnabled);
        copyButton.setVisible(copyEnabled && value != null);
        boolean arrowShown = control.isArrowVisible();
        arrowButton.setManaged(arrowShown);
        arrowButton.setVisible(arrowShown);
        boolean showText = control.isShowText();
        text.setVisible(showText);
        text.setManaged(showText);
        if (showText) {
            RXColorFormat format = control.getFormat();
            text.setText(value == null ? control.getPromptText() : ColorMath.toText(value, format));
            text.reserve(format, control.isAlphaEnabled(), control.getPromptText());
        }
    }

    private double lineSize() {
        return text.snapSizeY(text.prefHeight(-1));
    }

    private ClipboardContent copyContent() {
        RXColorPicker control = getSkinnable();
        Color value = control == null ? null : control.getValue();
        return RXCopyButton.textContent(value == null ? null : ColorMath.toText(value, control.getFormat()));
    }

    /**
     * The trigger text, at least as wide as the widest text the format can show
     * (and the prompt text), so editing the value does not resize the picker and
     * move it, and its popup, around.
     */
    private static final class ValueText extends Label {

        private static final String HEX_DIGITS = "0123456789ABCDEF";

        private final Text probe = new Text();
        private RXColorFormat format;
        private boolean alpha;
        private String prompt;
        private Font measuredFont;
        private double reservedWidth;

        void reserve(RXColorFormat format, boolean alpha, String prompt) {
            if (format == this.format && alpha == this.alpha && Objects.equals(prompt, this.prompt)) {
                return;
            }
            this.format = format;
            this.alpha = alpha;
            this.prompt = prompt;
            measuredFont = null;
            requestLayout();
        }

        @Override
        protected double computePrefWidth(double height) {
            double pref = super.computePrefWidth(height);
            if (!Objects.equals(getFont(), measuredFont)) {
                measuredFont = getFont();
                reservedWidth = measureReserved();
            }
            Insets padding = getLabelPadding();
            double reserved = snappedLeftInset() + padding.getLeft() + reservedWidth + padding.getRight()
                    + snappedRightInset();
            return Math.max(pref, snapSizeX(reserved));
        }

        // Builds the longest text of the format from the widest glyphs of the font:
        // proportional fonts give hex letters, and often digits, different widths.
        private double measureReserved() {
            String d = widest("0123456789");
            String ddd = d + d + d;
            // The opacity takes three decimals near its ends (0.996).
            String opacity = "0." + ddd;
            String sample;
            if (format == RXColorFormat.RGB) {
                String rgb = ddd + ", " + ddd + ", " + ddd;
                sample = alpha ? "rgba(" + rgb + ", " + opacity + ")" : "rgb(" + rgb + ")";
            } else if (format == RXColorFormat.HSB) {
                String hsb = ddd + ", " + ddd + "%, " + ddd + "%";
                sample = alpha ? "hsba(" + hsb + ", " + opacity + ")" : "hsb(" + hsb + ")";
            } else {
                String h = widest(HEX_DIGITS);
                sample = "#" + h + h + h + h + h + h + (alpha ? h + h : "");
            }
            double width = measure(sample);
            if (prompt != null && !prompt.isEmpty()) {
                width = Math.max(width, measure(prompt));
            }
            return Math.ceil(width);
        }

        private String widest(String glyphs) {
            String widest = glyphs.substring(0, 1);
            double max = 0.0;
            for (int i = 0; i < glyphs.length(); i++) {
                String glyph = glyphs.substring(i, i + 1);
                double width = measure(glyph);
                if (width > max) {
                    max = width;
                    widest = glyph;
                }
            }
            return widest;
        }

        private double measure(String value) {
            probe.setFont(getFont());
            probe.setText(value);
            return probe.getLayoutBounds().getWidth();
        }
    }

    // ==================== Popup ====================

    private void syncPopup() {
        RXColorPicker control = getSkinnable();
        if (control.isShowing()) {
            if (inPopupHide) {
                // Reopening inside the window's hide call would be undone by its rest.
                scheduleReopen();
                return;
            }
            if (popupSupport.isShowing()) {
                return;
            }
            popupSupport.show(control);
            if (popupSupport.isShowing()) {
                focusWatch.watch(control);
                Platform.runLater(() -> {
                    if (!disposed && popupSupport.isShowing()) {
                        view.requestFocus();
                    }
                });
            }
        } else {
            popupSupport.hide();
            // Keyboard closes hand the focus back; a click elsewhere keeps its own target.
            if (!disposed && returnFocus) {
                control.requestFocus();
            }
            returnFocus = false;
        }
    }

    private void scheduleReopen() {
        if (reopenScheduled) {
            return;
        }
        reopenScheduled = true;
        Platform.runLater(() -> {
            reopenScheduled = false;
            if (!disposed) {
                syncPopup();
            }
        });
    }

    /** Every close path ends here, through the popup window's hidden event. */
    private void onPopupHidden() {
        focusWatch.stop();
        if (disposed) {
            return;
        }
        inPopupHide = true;
        try {
            getSkinnable().hide();
        } finally {
            inPopupHide = false;
        }
        suppressReopen = true;
        Platform.runLater(() -> suppressReopen = false);
    }

    // Closes the way a press outside does, so the focus stays where it was moved.
    private void closeForFocusMove() {
        popupSupport.hide();
    }

    private void closeFromKeyboard() {
        returnFocus = true;
        // Abandoned text in a field must not be applied by the focus loss the close causes.
        ColorViewAccess.cancelEdits(view);
        getSkinnable().hide();
    }

    // ==================== Input ====================

    private void onPickerClicked(MouseEvent event) {
        RXColorPicker control = getSkinnable();
        if (event.getButton() != MouseButton.PRIMARY || control.isDisabled()) {
            return;
        }
        event.consume();
        control.requestFocus();
        // A focus listener may have replaced this skin.
        if (disposed) {
            return;
        }
        if (control.isShowing()) {
            control.hide();
        } else if (!suppressReopen) {
            control.show();
        }
    }

    private void onPickerPressed(MouseEvent event) {
        RXColorPicker control = getSkinnable();
        if (event.getButton() != MouseButton.PRIMARY || !control.isRippleEnabled() || control.isDisabled()) {
            return;
        }
        Point2D local = control.sceneToLocal(event.getSceneX(), event.getSceneY());
        ripple.press(local.getX(), local.getY(), false);
    }

    private void pressRippleCentered() {
        RXColorPicker control = getSkinnable();
        if (!control.isRippleEnabled() || control.isDisabled()) {
            return;
        }
        ripple.press(0.0, 0.0, true);
        ripple.release();
    }

    private void onPickerKey(KeyEvent event) {
        RXColorPicker control = getSkinnable();
        if (control.isDisabled()) {
            return;
        }
        if (COPY_KEY.match(event)) {
            if (copyButton.isVisible()) {
                event.consume();
                copyButton.fire();
            }
            return;
        }
        KeyCode code = event.getCode();
        if (!control.isShowing()) {
            // Enter is left to bubble, so an enclosing form's default button still sees it.
            if (code == KeyCode.SPACE || code == KeyCode.F4 || code == KeyCode.DOWN
                    || (code == KeyCode.UP && event.isAltDown())) {
                event.consume();
                control.show();
                // A showing listener may have replaced this skin.
                if (!disposed) {
                    pressRippleCentered();
                }
            }
            return;
        }
        // The popup is open but its scene has no focus yet: the keys come here.
        if (code == KeyCode.ESCAPE || code == KeyCode.F4 || code == KeyCode.SPACE
                || (code == KeyCode.UP && event.isAltDown())) {
            event.consume();
            closeFromKeyboard();
        }
    }

    // A filter, so it runs before a text field's own behavior consumes Escape.
    private void onPopupKeyFilter(KeyEvent event) {
        KeyCode code = event.getCode();
        if (code == KeyCode.ESCAPE || code == KeyCode.F4 || (code == KeyCode.UP && event.isAltDown())) {
            event.consume();
            closeFromKeyboard();
        }
    }

    // A handler: whatever the parts left unconsumed would otherwise be redirected to
    // the picker (Space would close the popup) or reach a dialog's default button.
    private void onPopupKey(KeyEvent event) {
        if (POPUP_KEYS.contains(event.getCode())) {
            event.consume();
        }
    }

    // ==================== Layout ====================

    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        if (ripple != null) {
            ripple.layout(getSkinnable().getWidth(), getSkinnable().getHeight());
        }
        // From the right edge: the arrow, then the copy button; the display takes the rest.
        double right = x + w;
        for (Node trailing : trailingNodes) {
            if (trailing.isManaged()) {
                double width = snapSizeX(trailing.prefWidth(-1));
                right -= width;
                layoutInArea(trailing, right, y, width, h, 0.0, HPos.CENTER, VPos.CENTER);
                right -= TRAILING_GAP;
            }
        }
        display.resizeRelocate(x, y, Math.max(0.0, right - x), h);
    }

    /** The copy button and the arrow that are shown, each with its gap. */
    private double trailingWidth() {
        double width = 0.0;
        for (Node trailing : trailingNodes) {
            if (trailing.isManaged()) {
                width += TRAILING_GAP + snapSizeX(trailing.prefWidth(-1));
            }
        }
        return width;
    }

    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        return leftInset + display.prefWidth(-1) + trailingWidth() + rightInset;
    }

    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
                                       double leftInset) {
        double height = display.prefHeight(-1);
        for (Node trailing : trailingNodes) {
            if (trailing.isManaged()) {
                height = Math.max(height, trailing.prefHeight(-1));
            }
        }
        return topInset + height + bottomInset;
    }

    // From the content, not SkinBase's default, which measures from where the children
    // were last laid out: the copy button sits at the right edge, so a shorter text
    // would keep the minimum above the maximum and the picker could never narrow.
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset,
                                     double leftInset) {
        // The copy button and the arrow are locked to their preferred sizes.
        return leftInset + display.minWidth(-1) + trailingWidth() + rightInset;
    }

    // The picker's own preferred size rather than the content's, as in ComboBoxBaseSkin:
    // a size set on the picker in code or CSS must size it.
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset, double bottomInset,
                                     double leftInset) {
        return getSkinnable().prefWidth(height);
    }

    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        return getSkinnable().prefHeight(width);
    }

    // The text's baseline: the display row centers it and, not being baseline aligned,
    // reports no baseline of its own. A swatch without text keeps the default.
    @Override
    protected double computeBaselineOffset(double topInset, double rightInset, double bottomInset,
                                           double leftInset) {
        if (!text.isManaged()) {
            return super.computeBaselineOffset(topInset, rightInset, bottomInset, leftInset);
        }
        double rowHeight = getSkinnable().prefHeight(-1) - topInset - bottomInset;
        return topInset + Baselines.inRow(display, text, rowHeight);
    }

    // ==================== Dispose ====================

    @Override
    protected void disposeSkin() {
        disposed = true;
        if (ripple != null) {
            ripple.dispose();
            getChildren().remove(ripple.getLayer());
        }
        // JavaFX keeps the children when the next skin is a SkinBase, which has already
        // added its own: take out only the nodes this skin added.
        getChildren().removeAll(display, copyButton, arrowButton);
    }
}
