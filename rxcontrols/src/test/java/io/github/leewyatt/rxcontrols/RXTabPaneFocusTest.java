package io.github.leewyatt.rxcontrols;

import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests the keyboard focus ring of {@link RXTabPane} in a real window: the tab that
 * holds the focus is ringed for the keyboard and for focus from code, not after a
 * click, and the ring moves neither the tab nor its label.
 *
 * <p>Tagged {@code "ui"} so a headless run can exclude it
 * ({@code -DexcludedGroups=ui}).</p>
 */
@Tag("ui")
public class RXTabPaneFocusTest {

    private Stage stage;
    private Button other;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @AfterEach
    public void cleanUp() throws InterruptedException {
        runFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    @Test
    public void theFocusedTabIsRingedForTheKeyboardOnly() throws Exception {
        RXTabPane pane = showFocused();
        runFx(() -> {
            pressMouse(cellAt(pane, 1));
            assertTrue(pane.isFocused());
            assertEquals(1, pane.getSelectionModel().getSelectedIndex());
            assertFalse(focusShown(pane), "a click gives the focus without the ring");

            press(pane, KeyCode.RIGHT);
            assertTrue(focusShown(pane), "a key brings the ring back");

            pressMouse(cellAt(pane, 0));
            assertEquals(0, pane.getSelectionModel().getSelectedIndex());
            assertFalse(focusShown(pane), "a click on another tab takes it away again");

            press(pane, KeyCode.RIGHT);
            cellAt(pane, 2).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(2, pane.getSelectionModel().getSelectedIndex());
            assertTrue(focusShown(pane), "a screen reader's press is not a click");

            other.requestFocus();
            pane.requestFocus();
            assertTrue(focusShown(pane), "focus from code is ringed");
        });
    }

    @Test
    public void theRingMovesNeitherTheTabNorItsLabel() throws Exception {
        RXTabPane pane = showFocused();
        runFx(() -> {
            Region cell = (Region) cellAt(pane, 1);
            Node label = cell.lookup(".label");
            pressMouse(cell);
            settle(pane);
            assertFalse(focusShown(pane));
            Paint hidden = ringPaint(cell);
            Bounds cellBefore = cell.getBoundsInParent();
            Bounds labelBefore = label.localToScene(label.getLayoutBounds());

            // A key that moves nothing: only the ring comes back.
            press(pane, KeyCode.A);
            settle(pane);
            assertTrue(focusShown(pane));
            assertEquals(Color.TRANSPARENT, hidden);
            assertNotEquals(Color.TRANSPARENT, ringPaint(cell), "the ring is drawn");
            assertEquals(cellBefore, cell.getBoundsInParent());
            assertEquals(labelBefore, label.localToScene(label.getLayoutBounds()));
        });
    }

    // ==================== Helpers ====================

    /** Shows a pane above a button in a window; skips the test when the window gets no focus. */
    private RXTabPane showFocused() throws InterruptedException {
        RXTabPane pane = onFx(() -> {
            RXTabPane created = new RXTabPane(new RXTab("Alpha"), new RXTab("Beta"), new RXTab("Gamma"));
            other = new Button("Other");
            stage = new Stage();
            stage.setScene(new Scene(new VBox(created, other), 600.0, 300.0));
            stage.show();
            stage.requestFocus();
            other.requestFocus();
            return created;
        });
        // Node.focused needs a focused window, which a test run cannot always get.
        assumeTrue(onFx(other::isFocused), "the test window did not receive focus");
        return pane;
    }

    private static Node cellAt(RXTabPane pane, int index) {
        return (Node) pane.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, index);
    }

    private static boolean focusShown(Node node) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass("focus-shown"));
    }

    private static Paint ringPaint(Region cell) {
        return cell.getBorder().getStrokes().get(0).getTopStroke();
    }

    private static void settle(RXTabPane pane) {
        pane.applyCss();
        pane.layout();
    }

    private static void press(RXTabPane pane, KeyCode code) {
        pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void pressMouse(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 1.0, 1.0, 1.0, 1.0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, false, null));
    }
}
