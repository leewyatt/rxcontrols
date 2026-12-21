package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTimeView;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The other-endpoint hook of {@link RXTimeViewSkin}, through which a time range picker
 * seeds the view that edits one endpoint.
 */
public class RXTimeViewSkinTest {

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
     * Verifies a view without a value picks from the other endpoint's time, and from the first time without one.
     */
    @Test
    public void otherEndpointSeedsPicks() {
        RXTimeView view = newView();
        setOtherEndpoint(view, LocalTime.of(18, 30));
        click(cell(view, ".minute-column", "45"));
        assertEquals(LocalTime.of(18, 45), view.getValue());

        view.setValue(null);
        setOtherEndpoint(view, null);
        click(cell(view, ".minute-column", "45"));
        assertEquals(LocalTime.of(0, 45), view.getValue());
    }

    /**
     * Verifies the first keyboard move without a value lands on the other endpoint's time, snapped to the steps.
     */
    @Test
    public void otherEndpointSeedsKeyboardMoves() {
        RXTimeView view = newView();
        view.setMinuteStep(15);
        setOtherEndpoint(view, LocalTime.of(18, 37));
        press(view, KeyCode.DOWN);
        press(view, KeyCode.DOWN);
        assertEquals(LocalTime.of(18, 30), view.getValue());
        press(view, KeyCode.DOWN);
        assertEquals(LocalTime.of(19, 30), view.getValue());
    }

    /**
     * Verifies a 12-hour view without a value offers the half of the day of the other endpoint.
     */
    @Test
    public void otherEndpointChoosesHalfOfDay() {
        RXTimeView view = newView();
        view.setTwelveHourClock(true);
        view.applyCss();
        setOtherEndpoint(view, LocalTime.of(18, 30));
        click(cell(view, ".hour-column", "07"));
        assertEquals(LocalTime.of(19, 30), view.getValue());
    }

    private static void setOtherEndpoint(RXTimeView view, LocalTime time) {
        ((RXTimeViewSkin) view.getSkin()).setOtherEndpoint(time);
    }

    private static RXTimeView newView() {
        RXTimeView view = new RXTimeView();
        view.setLocale(Locale.US);
        Scene scene = new Scene(new StackPane(view), 300, 400);
        view.applyCss();
        scene.getRoot().layout();
        return view;
    }

    private static Label cell(RXTimeView view, String column, String text) {
        return view.lookup(column).lookupAll(".time-cell").stream()
                .filter(node -> node.isVisible() && text.equals(((Label) node).getText()))
                .map(node -> (Label) node).findFirst()
                .orElseThrow(() -> new AssertionError("no " + text + " in " + column));
    }

    private static void click(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, false, null));
    }

    private static void press(Node node, KeyCode code) {
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }
}
