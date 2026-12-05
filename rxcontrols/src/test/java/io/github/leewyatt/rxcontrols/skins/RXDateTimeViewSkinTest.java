package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXDateTimeView;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.DateCell;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The other-endpoint hook of {@link RXDateTimeViewSkin}, through which a date-time range
 * picker shows the range around the view that edits one endpoint.
 */
public class RXDateTimeViewSkinTest {

    private static final Clock CLOCK = Clock.fixed(
            LocalDate.of(2026, 11, 14).atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    /**
     * Verifies a view given a range's other endpoint draws the span to its value instead of a selected day.
     */
    @Test
    public void otherEndpointDrawsSpanToValue() {
        RXDateTimeView view = newView();
        view.setValue(LocalDate.of(2026, 11, 20).atTime(10, 0));
        setOtherEndpoint(view, LocalDate.of(2026, 11, 17));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 18)), "in-range"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "range-end"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "selected"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 21)), "in-range"));
        setOtherEndpoint(view, null);
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 20)), "selected"));
        assertFalse(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 18)), "in-range"));
    }

    /**
     * Verifies the hovered day previews the span from the other endpoint until the pointer leaves.
     */
    @Test
    public void hoverPreviewsSpanFromOtherEndpoint() {
        RXDateTimeView view = newView();
        setOtherEndpoint(view, LocalDate.of(2026, 11, 17));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-end"));
        dayCell(view, LocalDate.of(2026, 11, 13)).fireEvent(new MouseEvent(MouseEvent.MOUSE_ENTERED, 0, 0, 0, 0,
                MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false, false, null));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 13)), "range-start"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 15)), "preview"));
        assertTrue(hasPseudoClass(dayCell(view, LocalDate.of(2026, 11, 17)), "range-end"));
        view.lookup(".calendar-panel").fireEvent(new MouseEvent(MouseEvent.MOUSE_EXITED_TARGET, 0, 0, 0, 0,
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
        setOtherEndpoint(view, LocalDate.of(2026, 11, 17));
        click(timeCell(view, ".hour-column", "08"));
        assertEquals(LocalDate.of(2026, 11, 17).atTime(8, 0), view.getValue());
    }

    private static void setOtherEndpoint(RXDateTimeView view, LocalDate day) {
        ((RXDateTimeViewSkin) view.getSkin()).setOtherEndpoint(day);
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

    private static DateCell dayCell(Node root, LocalDate date) {
        return root.lookupAll(".day-cell").stream()
                .filter(node -> node instanceof DateCell && node.isVisible())
                .map(node -> (DateCell) node)
                .filter(cell -> date.equals(cell.getItem()) && !hasPseudoClass(cell, "adjacent"))
                .findFirst().orElseThrow(() -> new AssertionError("no cell for " + date));
    }

    private static Label timeCell(Node root, String column, String text) {
        return root.lookup(column).lookupAll(".time-cell").stream()
                .filter(node -> node.isVisible() && text.equals(((Label) node).getText()))
                .map(node -> (Label) node).findFirst()
                .orElseThrow(() -> new AssertionError("no " + text + " in " + column));
    }

    private static boolean hasPseudoClass(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(p -> p.getPseudoClassName().equals(name));
    }

    private static void click(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, false, null));
    }
}
