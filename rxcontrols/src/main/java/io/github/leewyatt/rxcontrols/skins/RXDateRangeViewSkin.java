package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXDateRange;
import io.github.leewyatt.rxcontrols.RXDateRangeView;
import io.github.leewyatt.rxcontrols.internal.datetime.CalendarPanel;
import io.github.leewyatt.rxcontrols.internal.datetime.DateTimeTexts;
import io.github.leewyatt.rxcontrols.internal.datetime.TemporalRules;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Default skin for {@link RXDateRangeView}: linked day pages with an anchor-then-end
 * range selection and a live preview.
 */
public class RXDateRangeViewSkin extends TemporalViewSkinBase<RXDateRangeView> {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

    private final CalendarPanel panel = new CalendarPanel(CalendarPanel.Level.DAY);
    private final ReadOnlyObjectWrapper<LocalDate> anchor = new ReadOnlyObjectWrapper<>(this, "anchor");
    private LocalDate hover;
    private boolean writingDisplayedMonth;
    private boolean pickingValue;

    /**
     * Creates the skin for the given range view.
     *
     * @param control the range view
     */
    public RXDateRangeViewSkin(RXDateRangeView control) {
        super(control);
        panel.setStateProvider(this::stateOf);
        panel.setCursorSeed(this::cursorSeed);
        panel.setOnPick(this::onPick);
        panel.setOnHover(this::onHover);
        panel.setOnPageChanged(this::onPageChanged);
        getChildren().add(panel);
        disposer.registerDisposeTask(() -> getChildren().remove(panel));

        updateConfiguration();
        updateToday();
        showDisplayedMonth();
        updateConstraints();

        disposer.registerListener(control.valueProperty(), this::onValueChanged);
        // A change listener reads the value on every change. An invalidation listener that
        // returns early during this skin's own write-back would leave the property invalid,
        // and the next set would notify nobody.
        disposer.registerListener(control.displayedMonthProperty(),
                (observable, old, month) -> showDisplayedMonth());
        disposer.registerListener(control.monthCountProperty(), this::updateConfiguration);
        disposer.registerListener(control.localeProperty(), this::updateConfiguration);
        disposer.registerListener(control.weekFieldsProperty(), this::updateConfiguration);
        disposer.registerListener(control.showWeekNumbersProperty(), this::updateConfiguration);
        disposer.registerListener(control.showAdjacentDaysProperty(), this::updateConfiguration);
        disposer.registerListener(control.minDateProperty(), this::updateConstraints);
        disposer.registerListener(control.maxDateProperty(), this::updateConstraints);
        disposer.registerListener(control.dateFilterProperty(), this::updateConstraints);
        disposer.registerListener(control.clockProperty(), this::updateToday);
        // A change listener reads the value: an invalidation listener that never does is
        // notified once and then never again.
        disposer.registerListener(controlTreeShowingProperty(), (observable, was, showing) -> {
            if (showing) {
                updateToday();
            }
        });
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

    // ==================== Keyboard / anchor ====================

    /**
     * Returns the first endpoint the user chose while the second is still pending. Pickers observe it to move their
     * active field; it is never part of the committed value.
     *
     * @return the anchor property; {@code null} while no range is half picked
     */
    ReadOnlyObjectProperty<LocalDate> anchorProperty() {
        return anchor.getReadOnlyProperty();
    }

    @Override
    boolean handleKey(KeyEvent event) {
        if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE
                && anchor.get() != null) {
            clearAnchor();
            return true;
        }
        return panel.handleKey(event);
    }

    @Override
    boolean isKeyboardCursorVisible() {
        return panel.isKeyboardCursorVisible();
    }

    @Override
    void clearKeyboardCursor() {
        panel.clearKeyboardCursor();
    }

    // ==================== Panel callbacks ====================

    private int stateOf(LocalDate date) {
        RXDateRangeView control = getSkinnable();
        int state = isSelectable(date) ? 0 : CalendarPanel.DISABLED;
        RXDateRange shown;
        LocalDate pending = anchor.get();
        if (pending != null) {
            shown = RXDateRange.ofOrdered(pending, hover != null ? hover : pending);
            state |= CalendarPanel.PREVIEW;
        } else {
            shown = control.getValue();
        }
        if (shown != null && shown.contains(date)) {
            state |= CalendarPanel.IN_RANGE;
            if (date.equals(shown.start())) {
                state |= CalendarPanel.RANGE_START;
            }
            if (date.equals(shown.end())) {
                state |= CalendarPanel.RANGE_END;
            }
        } else {
            state &= ~CalendarPanel.PREVIEW;
        }
        return state;
    }

    private LocalDate cursorSeed() {
        if (anchor.get() != null) {
            return anchor.get();
        }
        RXDateRange value = getSkinnable().getValue();
        return value != null ? value.start() : today();
    }

    private void onPick(LocalDate date) {
        LocalDate pending = anchor.get();
        if (pending == null) {
            hover = date;
            anchor.set(date);
            panel.refresh();
            return;
        }
        RXDateRangeView control = getSkinnable();
        RXDateRange range = RXDateRange.ofOrdered(pending, date);
        hover = null;
        anchor.set(null);
        pickingValue = true;
        try {
            control.setValue(range);
        } finally {
            pickingValue = false;
        }
        panel.refresh();
        control.fireEvent(new ActionEvent());
    }

    /** A {@code null} date (the pointer left the calendar) ends the preview at the anchor. */
    private void onHover(LocalDate date) {
        if (anchor.get() != null && !Objects.equals(date, hover)) {
            hover = date;
            panel.refresh();
        }
    }

    /**
     * Drops the pending first endpoint, if any.
     */
    void clearAnchor() {
        hover = null;
        anchor.set(null);
        panel.refresh();
    }

    private void onPageChanged() {
        RXDateRangeView control = getSkinnable();
        YearMonth shown = panel.getDisplayedMonth();
        if (!control.displayedMonthProperty().isBound() && !shown.equals(control.getDisplayedMonth())) {
            writingDisplayedMonth = true;
            try {
                control.setDisplayedMonth(shown);
            } finally {
                writingDisplayedMonth = false;
            }
        }
    }

    // ==================== Updates ====================

    private void onValueChanged() {
        hover = null;
        anchor.set(null);
        RXDateRange value = getSkinnable().getValue();
        if (value != null && !pickingValue) {
            panel.reveal(value.start());
        }
        updateValue();
    }

    private void updateValue() {
        RXDateRangeView control = getSkinnable();
        RXDateRange value = control.getValue();
        panel.refresh();
        control.pseudoClassStateChanged(INVALID,
                value != null && !(isSelectable(value.start()) && isSelectable(value.end())));
    }

    private void showDisplayedMonth() {
        if (writingDisplayedMonth) {
            return;
        }
        RXDateRangeView control = getSkinnable();
        YearMonth month = control.getDisplayedMonth();
        if (month == null) {
            RXDateRange value = control.getValue();
            LocalDate base = value != null ? value.start() : today();
            panel.showPeriodOf(TemporalRules.clamp(base, control.getMinDate(), control.getMaxDate()));
            onPageChanged();
        } else {
            panel.showPeriodOf(month.atDay(1));
        }
    }

    private void updateConfiguration() {
        RXDateRangeView control = getSkinnable();
        panel.setPageCount(control.getMonthCount());
        panel.setLocale(control.getLocale());
        panel.setWeekFields(control.getWeekFields());
        panel.setShowWeekNumbers(control.isShowWeekNumbers());
        panel.setShowAdjacentDays(control.isShowAdjacentDays());
    }

    private void updateConstraints() {
        RXDateRangeView control = getSkinnable();
        if (anchor.get() != null && !isSelectable(anchor.get())) {
            // A bounds or filter change made the pending first endpoint unpickable.
            hover = null;
            anchor.set(null);
        }
        panel.setBounds(control.getMinDate(), control.getMaxDate());
        updateValue();
    }

    private void updateToday() {
        panel.setToday(today());
    }

    private LocalDate today() {
        return LocalDate.now(DateTimeTexts.clock(getSkinnable().getClock()));
    }

    private boolean isSelectable(LocalDate date) {
        RXDateRangeView control = getSkinnable();
        return TemporalRules.isSelectable(date, control.getMinDate(), control.getMaxDate(), control.getDateFilter());
    }

    // ==================== Layout ====================

    // SkinBase's default preferred size leaves the padding out, while its minimum size
    // and its layout both count it.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + panel.prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + panel.prefHeight(-1) + bottomInset;
    }
}
