package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTimeView;
import io.github.leewyatt.rxcontrols.internal.datetime.MemoizedTimeFilter;
import io.github.leewyatt.rxcontrols.internal.datetime.TimeColumns;
import io.github.leewyatt.rxcontrols.internal.datetime.TimeConstraints;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;

import java.time.LocalTime;
import java.util.function.Predicate;

/**
 * Default skin for {@link RXTimeView}: scrolling time columns.
 */
public class RXTimeViewSkin extends TemporalViewSkinBase<RXTimeView> {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

    private final TimeColumns columns = new TimeColumns();
    /** The control's time filter with its answers remembered; replaced when the filter is. */
    private Predicate<LocalTime> timeFilter;

    /**
     * Creates the skin for the given time view.
     *
     * @param control the time view
     */
    public RXTimeViewSkin(RXTimeView control) {
        super(control);
        columns.setOnChange(this::onPick);
        columns.setOnCommit(this::onCommit);
        getChildren().add(columns);
        disposer.registerDisposeTask(() -> getChildren().remove(columns));
        disposer.registerDisposeTask(columns::dispose);

        updateConstraints();
        columns.setWheelMultiplier(control.getWheelMultiplier());
        disposer.registerListener(control.wheelMultiplierProperty(),
                () -> columns.setWheelMultiplier(control.getWheelMultiplier()));
        disposer.registerListener(control.valueProperty(), () -> updateValue(true));
        disposer.registerListener(control.localeProperty(), this::updateConstraints);
        disposer.registerListener(control.showSecondsProperty(), this::updateConstraints);
        disposer.registerListener(control.twelveHourClockProperty(), this::updateConstraints);
        disposer.registerListener(control.hourStepProperty(), this::updateConstraints);
        disposer.registerListener(control.minuteStepProperty(), this::updateConstraints);
        disposer.registerListener(control.secondStepProperty(), this::updateConstraints);
        disposer.registerListener(control.minTimeProperty(), this::updateConstraints);
        disposer.registerListener(control.maxTimeProperty(), this::updateConstraints);
        disposer.registerListener(control.timeFilterProperty(), this::updateConstraints);
        disposer.registerListener(control.focusedProperty(), () -> {
            if (!control.isFocused()) {
                clearKeyboardCursor();
            }
        });
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, event -> {
            if (handleKey(event)) {
                event.consume();
            }
        });
        disposer.registerEventFilter(control, MouseEvent.MOUSE_PRESSED, event -> {
            if (control.isFocusTraversable() && !control.isFocused()) {
                control.requestFocus();
            }
        });
    }

    // ==================== Keyboard / range endpoint ====================

    @Override
    boolean handleKey(KeyEvent event) {
        return columns.handleKey(event);
    }

    @Override
    boolean isKeyboardCursorVisible() {
        return columns.isKeyboardCursorVisible();
    }

    @Override
    void clearKeyboardCursor() {
        columns.clearKeyboardCursor();
    }

    /**
     * Sets the time of the range's other endpoint, while the view stands in for one
     * endpoint of a time range. Without a value, picks and keyboard moves then start
     * from that time instead of the first selectable time.
     *
     * @param time the other endpoint's time, or {@code null} to show a plain single value
     */
    void setOtherEndpoint(LocalTime time) {
        columns.setFallbackTime(time);
    }

    // ==================== Updates ====================

    private void onPick(LocalTime time) {
        getSkinnable().setValue(time);
    }

    private void onCommit() {
        RXTimeView control = getSkinnable();
        // Without a value there is nothing to confirm.
        if (control.getValue() != null) {
            control.fireEvent(new ActionEvent());
        }
    }

    private TimeConstraints constraints() {
        RXTimeView control = getSkinnable();
        timeFilter = MemoizedTimeFilter.of(control.getTimeFilter(), timeFilter);
        return new TimeConstraints(control.getMinTime(), control.getMaxTime(), timeFilter,
                control.getHourStep(), control.getMinuteStep(), control.getSecondStep(), control.isShowSeconds());
    }

    private void updateConstraints() {
        RXTimeView control = getSkinnable();
        columns.configure(constraints(), control.isTwelveHourClock(), control.getLocale());
        updateValue(false);
    }

    private void updateValue(boolean animate) {
        RXTimeView control = getSkinnable();
        LocalTime value = control.getValue();
        columns.setValue(value, animate);
        control.pseudoClassStateChanged(INVALID, value != null && !constraints().isAcceptable(value));
    }

    // ==================== Layout ====================

    // SkinBase's default preferred size leaves the padding out, while its minimum size
    // and its layout both count it.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + columns.prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + columns.prefHeight(-1) + bottomInset;
    }
}
