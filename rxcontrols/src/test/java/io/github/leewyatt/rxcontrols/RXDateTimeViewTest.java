package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.datetime.RangeEndpointTarget;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.leewyatt.rxcontrols.PickerTestSupport.click;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.dayCell;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.doubleClick;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.hasPseudoClass;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.press;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Date and time composition, combined constraints and keyboard flow of {@link RXDateTimeView}.
 */
public class RXDateTimeViewTest {

    private static final Clock CLOCK = Clock.fixed(
            LocalDate.of(2026, 11, 14).atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PickerTestSupport.startToolkit();
    }

    /**
     * Verifies a day pick keeps the time and a time pick keeps the day, without firing the action.
     */
    @Test
    public void picksKeepTheOtherPart() {
        RXDateTimeView view = newView();
        AtomicInteger actions = new AtomicInteger();
        view.setOnAction(event -> actions.incrementAndGet());
        click(dayCell(view, LocalDate.of(2026, 11, 20)));
        assertEquals(LocalDate.of(2026, 11, 20).atStartOfDay(), view.getValue());
        click(timeCell(view, ".hour-column", "15"));
        assertEquals(LocalDate.of(2026, 11, 20).atTime(15, 0), view.getValue());
        click(dayCell(view, LocalDate.of(2026, 11, 21)));
        assertEquals(LocalDate.of(2026, 11, 21).atTime(15, 0), view.getValue());
        assertEquals(0, actions.get());
        assertEquals("15:00", ((Label) view.lookup(".rx-date-time-view > .content > .time-pane > .label")).getText());
    }

    /**
     * Verifies a time pick without a value uses today.
     */
    @Test
    public void timeFirstUsesToday() {
        RXDateTimeView view = newView();
        click(timeCell(view, ".hour-column", "08"));
        assertEquals(LocalDate.of(2026, 11, 14).atTime(8, 0), view.getValue());
    }

    /**
     * Verifies the minimum's own day limits its times and picking it snaps the kept time.
     */
    @Test
    public void minimumDayLimitsTimes() {
        RXDateTimeView view = newView();
        view.setMinDateTime(LocalDateTime.of(2026, 11, 14, 15, 30));
        view.setValue(LocalDateTime.of(2026, 11, 16, 10, 0));
        assertTrue(dayCell(view, LocalDate.of(2026, 11, 13)).isDisabled());
        assertFalse(dayCell(view, LocalDate.of(2026, 11, 14)).isDisabled());
        assertFalse(timeCell(view, ".hour-column", "10").isDisabled());
        click(dayCell(view, LocalDate.of(2026, 11, 14)));
        assertEquals(LocalDateTime.of(2026, 11, 14, 15, 30), view.getValue());
        view.applyCss();
        assertTrue(timeCell(view, ".hour-column", "14").isDisabled());
    }

    /**
     * Verifies Enter on a day moves the keyboard to the time columns and Enter there confirms.
     */
    @Test
    public void keyboardFlowsFromDayToTime() {
        RXDateTimeView view = newView();
        view.setValue(LocalDateTime.of(2026, 11, 10, 9, 0));
        AtomicInteger actions = new AtomicInteger();
        view.setOnAction(event -> actions.incrementAndGet());
        press(view, KeyCode.DOWN);
        press(view, KeyCode.RIGHT);
        press(view, KeyCode.ENTER);
        assertEquals(LocalDateTime.of(2026, 11, 11, 9, 0), view.getValue());
        assertTrue(hasPseudoClass(view.lookup(".hour-column"), "active"));
        press(view, KeyCode.DOWN);
        assertEquals(LocalDateTime.of(2026, 11, 11, 10, 0), view.getValue());
        press(view, KeyCode.ENTER);
        assertEquals(1, actions.get());
        press(view, KeyCode.LEFT);
        assertFalse(hasPseudoClass(view.lookup(".hour-column"), "active"));
        press(view, KeyCode.RIGHT);
        press(view, KeyCode.ENTER);
        assertEquals(LocalDate.of(2026, 11, 12), view.getValue().toLocalDate());
    }

    /**
     * Verifies a time pick without a value lands on the nearest selectable day.
     */
    @Test
    public void timeFirstSkipsFilteredToday() {
        RXDateTimeView view = newView();
        view.setDateFilter(date -> date.getDayOfWeek().getValue() < 6);
        click(timeCell(view, ".hour-column", "10"));
        assertEquals(LocalDate.of(2026, 11, 13).atTime(10, 0), view.getValue());
        assertFalse(hasPseudoClass(view, "invalid"));
    }

    /**
     * Verifies a bound day without a time in the columns is picked with the bound's time and shown selected.
     */
    @Test
    public void boundDayWithoutColumnTimesPicksBound() {
        RXDateTimeView view = newView();
        view.setMinuteStep(15);
        view.setMinDateTime(LocalDateTime.of(2026, 11, 14, 23, 50));
        view.setValue(LocalDateTime.of(2026, 11, 16, 10, 0));
        assertFalse(dayCell(view, LocalDate.of(2026, 11, 14)).isDisabled());
        click(dayCell(view, LocalDate.of(2026, 11, 14)));
        assertEquals(LocalDateTime.of(2026, 11, 14, 23, 50), view.getValue());
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 14)), "selected"));
        assertFalse(hasPseudoClass(view, "invalid"));
    }

    /**
     * Verifies the keys on the time columns of such a day keep its value.
     */
    @Test
    public void keysOnBoundDayWithoutColumnTimesKeepValue() {
        RXDateTimeView view = newView();
        view.setMinuteStep(15);
        view.setMinDateTime(LocalDateTime.of(2026, 11, 14, 23, 50));
        view.setValue(LocalDateTime.of(2026, 11, 15, 10, 0));
        press(view, KeyCode.DOWN);
        press(view, KeyCode.LEFT);
        press(view, KeyCode.ENTER);
        assertEquals(LocalDateTime.of(2026, 11, 14, 23, 50), view.getValue());
        press(view, KeyCode.DOWN);
        press(view, KeyCode.UP);
        press(view, KeyCode.RIGHT);
        assertEquals(LocalDateTime.of(2026, 11, 14, 23, 50), view.getValue());
    }

    /**
     * Verifies a bound day without any acceptable time is disabled.
     */
    @Test
    public void boundDayWithoutTimesIsDisabled() {
        RXDateTimeView view = newView();
        view.setMinuteStep(15);
        view.setMinDateTime(LocalDateTime.of(2026, 11, 14, 23, 50));
        view.setTimeFilter(time -> time.getHour() != 23);
        assertTrue(dayCell(view, LocalDate.of(2026, 11, 14)).isDisabled());
        assertFalse(dayCell(view, LocalDate.of(2026, 11, 15)).isDisabled());
    }

    /**
     * Verifies a rule change keeps the displayed month.
     */
    @Test
    public void ruleChangeKeepsDisplayedMonth() {
        RXDateTimeView view = newView();
        view.setValue(LocalDateTime.of(2026, 11, 14, 9, 0));
        click(view.lookup(".next-button"));
        view.setTwelveHourClock(true);
        view.setMinDateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        assertEquals(YearMonth.of(2026, 12), view.getDisplayedMonth());
    }

    /**
     * Verifies a mouse day pick made while the keyboard cursor shows keeps the keys on the calendar.
     */
    @Test
    public void mousePickKeepsKeysOnCalendar() {
        RXDateTimeView view = newView();
        press(view, KeyCode.DOWN);
        click(dayCell(view, LocalDate.of(2026, 11, 20)));
        assertFalse(hasPseudoClass(view.lookup(".hour-column"), "active"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "focused"));
        press(view, KeyCode.RIGHT);
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 21)), "focused"));
    }

    /**
     * Verifies confirming a time fires no action while there is no value.
     */
    @Test
    public void confirmWithoutValueFiresNothing() {
        RXDateTimeView view = newView();
        AtomicInteger actions = new AtomicInteger();
        view.setOnAction(event -> actions.incrementAndGet());
        doubleClick(view.lookup(".hour-column").lookup(".items"));
        assertEquals(0, actions.get());
        click(timeCell(view, ".hour-column", "08"));
        doubleClick(view.lookup(".hour-column").lookup(".items"));
        assertEquals(1, actions.get());
    }

    /**
     * Verifies day picks, a time pick and a bound change ask the time filter once per time.
     */
    @Test
    public void timeFilterIsAskedOncePerTime() {
        RXDateTimeView view = newView();
        int[] asked = new int[24 * 60];
        view.setTimeFilter(time -> {
            asked[time.toSecondOfDay() / 60]++;
            return time.getHour() >= 9 && time.getHour() < 18;
        });
        click(dayCell(view, LocalDate.of(2026, 11, 20)));
        click(dayCell(view, LocalDate.of(2026, 11, 21)));
        click(timeCell(view, ".hour-column", "10"));
        view.setMinDateTime(LocalDateTime.of(2026, 11, 14, 15, 30));
        click(dayCell(view, LocalDate.of(2026, 11, 14)));
        assertEquals(LocalDateTime.of(2026, 11, 14, 15, 30), view.getValue());
        assertEquals(1, Arrays.stream(asked).max().getAsInt());
    }

    /**
     * Verifies a displayed month set right after paging still pages the grid.
     */
    @Test
    public void displayedMonthSetAfterPagingPagesGrid() {
        RXDateTimeView view = newView();
        click(view.lookup(".next-button"));
        view.setDisplayedMonth(YearMonth.of(2020, 1));
        assertTrue(dayCell(view, LocalDate.of(2020, 1, 15)).isVisible());
    }

    /**
     * Verifies a view given a range's other endpoint draws the span to its value instead of a selected day.
     */
    @Test
    public void otherEndpointDrawsSpanToValue() {
        RXDateTimeView view = newView();
        view.setValue(LocalDateTime.of(2026, 11, 20, 10, 0));
        RangeEndpointTarget endpoint = (RangeEndpointTarget) view.getSkin();
        endpoint.setOtherEndpoint(LocalDate.of(2026, 11, 17));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 18)), "in-range"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "range-end"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "selected"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 21)), "in-range"));
        endpoint.setOtherEndpoint(null);
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "selected"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 18)), "in-range"));
    }

    /**
     * Verifies the hovered day previews the span from the other endpoint until the pointer leaves.
     */
    @Test
    public void hoverPreviewsSpanFromOtherEndpoint() {
        RXDateTimeView view = newView();
        ((RangeEndpointTarget) view.getSkin()).setOtherEndpoint(LocalDate.of(2026, 11, 17));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-end"));
        dayCell(view, LocalDate.of(2026, 11, 13)).fireEvent(new MouseEvent(MouseEvent.MOUSE_ENTERED, 0, 0, 0, 0,
                MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false, false, null));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 13)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 15)), "preview"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-end"));
        view.lookup(".rx-calendar-panel").fireEvent(new MouseEvent(MouseEvent.MOUSE_EXITED_TARGET, 0, 0, 0, 0,
                MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false, false, null));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 15)), "in-range"));
        click(dayCell(view, LocalDate.of(2026, 11, 13)));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 15)), "preview"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 15)), "in-range"));
    }

    /**
     * Verifies a time pick without a value uses the other endpoint's day.
     */
    @Test
    public void timeFirstUsesOtherEndpointDay() {
        RXDateTimeView view = newView();
        ((RangeEndpointTarget) view.getSkin()).setOtherEndpoint(LocalDate.of(2026, 11, 17));
        click(timeCell(view, ".hour-column", "08"));
        assertEquals(LocalDate.of(2026, 11, 17).atTime(8, 0), view.getValue());
    }

    private static RXDateTimeView newView() {
        RXDateTimeView view = new RXDateTimeView();
        view.setLocale(Locale.US);
        view.setClock(CLOCK);
        Scene scene = new Scene(new StackPane(view), 600, 400);
        view.applyCss();
        scene.getRoot().layout();
        return view;
    }

    private static Label timeCell(Node root, String column, String text) {
        return root.lookup(column).lookupAll(".time-cell").stream()
                .filter(node -> node.isVisible() && text.equals(((Label) node).getText()))
                .map(node -> (Label) node).findFirst()
                .orElseThrow(() -> new AssertionError("no " + text + " in " + column));
    }
}
