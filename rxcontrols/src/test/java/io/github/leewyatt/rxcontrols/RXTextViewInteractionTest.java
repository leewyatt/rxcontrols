package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.utils.RXOS;
import javafx.application.Platform;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.IndexRange;
import javafx.scene.control.MenuItem;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;
import javafx.scene.text.HitInfo;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Interaction tests for {@link RXTextView}: synthesized keyboard and mouse events
 * are dispatched to the skin's handlers to verify the event-to-API mapping (select-all,
 * deselect, copy, double-click word, triple-click paragraph, drag, shift-click extend) and
 * the selectable-text-view semantics: arrow keys do not move an insertion point, and the
 * text shows an I-beam cursor only while selection is enabled. Runs on the FX thread with a
 * live toolkit.
 */
public class RXTextViewInteractionTest {

    private static final boolean MAC = RXOS.isMacOS();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        // Closing a test's window must not shut the toolkit down for the next test.
        Platform.setImplicitExit(false);
    }

    private interface FxTask {
        void run() throws Exception;
    }

    private static void onFx(FxTask task) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }

    private static RXTextView laidOut(String text) {
        RXTextView control = new RXTextView(text);
        StackPane root = new StackPane(control);
        new Scene(root, 400, 200);
        root.applyCss();
        root.layout();
        return control;
    }

    private static KeyEvent key(KeyCode code, boolean shift, boolean shortcut) {
        // isShortcutDown() resolves to meta on macOS and control elsewhere.
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift,
                shortcut && !MAC, false, shortcut && MAC);
    }

    private static MouseEvent mouse(EventType<MouseEvent> type, double x, double y, int clickCount, boolean shift) {
        return new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, clickCount,
                shift, false, false, false,
                true, false, false,
                false, false, false, null);
    }

    private static MouseEvent press(double x, double y, int clickCount) {
        return mouse(MouseEvent.MOUSE_PRESSED, x, y, clickCount, false);
    }

    // ==================== Keyboard ====================

    @Test
    public void shortcutASelectsAll() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.fireEvent(key(KeyCode.A, false, true));
            selection.set(control.getSelection());
        });
        assertEquals(0, selection.get().getStart());
        assertEquals(11, selection.get().getEnd());
    }

    @Test
    public void escapeDeselects() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        AtomicInteger reachedParent = new AtomicInteger();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> reachedParent.incrementAndGet());
            control.selectAll();
            control.fireEvent(key(KeyCode.ESCAPE, false, false));
            selection.set(control.getSelection());
        });
        assertEquals(0, selection.get().getLength());
        assertEquals(0, reachedParent.get(), "the Escape that cleared the selection is used up");
    }

    @Test
    public void escapeWithoutSelectionGoesOnToTheParents() throws Exception {
        // A dialog or popover around the text view closes on an Escape that nothing used.
        AtomicInteger reachedParent = new AtomicInteger();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> reachedParent.incrementAndGet());
            control.fireEvent(key(KeyCode.ESCAPE, false, false));
        });
        assertEquals(1, reachedParent.get());
    }

    @Test
    public void arrowKeysDoNotMoveCaretOrChangeSelection() throws Exception {
        // A selectable text view has no insertion point: arrow keys (with or without Shift)
        // must leave caretPosition and selection untouched.
        AtomicReference<Integer> caret = new AtomicReference<>();
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("line one\nline two");
            control.positionCaret(4);
            control.fireEvent(key(KeyCode.LEFT, false, false));
            control.fireEvent(key(KeyCode.RIGHT, false, false));
            control.fireEvent(key(KeyCode.UP, false, false));
            control.fireEvent(key(KeyCode.DOWN, false, false));
            control.fireEvent(key(KeyCode.RIGHT, true, false));
            caret.set(control.getCaretPosition());
            selection.set(control.getSelection());
        });
        assertEquals(4, caret.get(), "arrow keys must not move the caret position");
        assertEquals(0, selection.get().getLength(), "arrow keys must not change the selection");
    }

    @Test
    public void notSelectableIgnoresKeyboard() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.setSelectable(false);
            control.fireEvent(key(KeyCode.A, false, true));
            selection.set(control.getSelection());
        });
        assertEquals(0, selection.get().getLength(), "selectable=false should ignore keyboard selection");
    }

    // ==================== Mouse ====================

    @Test
    public void doubleClickSelectsWord() throws Exception {
        AtomicReference<String> selectedText = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(press(5, 5, 2));
            selectedText.set(control.getSelectedText());
        });
        // hitting near the start lands inside "hello"; the whole word is selected
        assertEquals("hello", selectedText.get());
    }

    @Test
    public void doubleClickOnTheRightHalfOfAWordsLastCharacterSelectsThatWord() throws Exception {
        AtomicReference<String> selectedText = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("the quick brown fox");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            // The "k" of "quick" is at index 8; press on its right half, where the
            // insertion index is already past the word.
            Bounds k = new Path(flow.rangeShape(8, 9)).getLayoutBounds();
            double x = k.getMinX() + k.getWidth() * 0.75;
            double y = k.getCenterY();
            HitInfo hit = flow.hitTest(new Point2D(x, y));
            assertEquals(8, hit.getCharIndex());
            assertEquals(9, hit.getInsertionIndex());
            flow.fireEvent(press(x + flow.snappedLeftInset(), y + flow.snappedTopInset(), 2));
            selectedText.set(control.getSelectedText());
        });
        assertEquals("quick", selectedText.get());
    }

    @Test
    public void singleClickPlacesCaretAndClearsSelection() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.selectAll();
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(press(5, 5, 1));
            selection.set(control.getSelection());
        });
        assertEquals(0, selection.get().getLength(), "a single click should collapse the selection");
    }

    @Test
    public void tripleClickSelectsParagraph() throws Exception {
        AtomicReference<String> selectedText = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("line one\nline two");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 5, 5, 3, false));
            selectedText.set(control.getSelectedText());
        });
        assertEquals("line one", selectedText.get());
    }

    @Test
    public void shiftClickExtendsSelectionFromAnchor() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.positionCaret(0);
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 60, 5, 1, true));
            selection.set(control.getSelection());
        });
        assertEquals(0, selection.get().getStart());
        assertTrue(selection.get().getEnd() > 0, "shift-click should extend the selection from the anchor");
    }

    @Test
    public void dragExtendsSelection() throws Exception {
        AtomicReference<IndexRange> selection = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 5, 5, 1, false));
            flow.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 60, 5, 1, false));
            selection.set(control.getSelection());
        });
        assertTrue(selection.get().getLength() > 0, "dragging should extend the selection");
    }

    // Commented out: this test writes to the system clipboard and reads it back, which
    // replaces whatever the person running the suite had copied. Uncomment it only while
    // working on the copy path of RXTextView.
    // @Test
    // public void shortcutCCopiesSelectionToClipboard() throws Exception {
    //     AtomicReference<String> clipboard = new AtomicReference<>();
    //     onFx(() -> {
    //         RXTextView control = laidOut("hello world");
    //         control.selectRange(0, 5);
    //         control.fireEvent(key(KeyCode.C, false, true));
    //         clipboard.set(Clipboard.getSystemClipboard().getString());
    //     });
    //     assertEquals("hello", clipboard.get());
    // }

    @Test
    public void notSelectableIgnoresMouse() throws Exception {
        AtomicReference<String> selectedText = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.setSelectable(false);
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, 5, 5, 2, false));
            selectedText.set(control.getSelectedText());
        });
        assertEquals("", selectedText.get(), "selectable=false should ignore mouse selection");
    }

    @Test
    public void dragKeepsAnchorAtPressPosition() throws Exception {
        // Reverse / jittery drag: the anchor must stay at the press position. extendSelection
        // recomputes from the live caret and drifts the anchor when the drag reverses.
        AtomicReference<Integer> pressAnchor = new AtomicReference<>();
        AtomicReference<Integer> finalAnchor = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world example text here");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.fireEvent(press(140, 5, 1));
            pressAnchor.set(control.getAnchor());
            flow.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 20, 5, 1, false));  // drag far left
            flow.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, 60, 5, 1, false));  // jitter back right
            finalAnchor.set(control.getAnchor());
        });
        assertEquals(pressAnchor.get(), finalAnchor.get(),
                "drag must keep the anchor fixed at the press position");
    }

    @Test
    public void hitTestAccountsForTextFlowPadding() throws Exception {
        // With left padding on the internal .text-flow, the inset-free hitTest must subtract
        // the inset so a click at the padded text start still resolves to index 0.
        AtomicReference<Integer> caret = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = new RXTextView("hello world");
            StackPane root = new StackPane(control);
            new Scene(root, 400, 200);
            root.applyCss();
            root.layout();
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            flow.setPadding(new Insets(0, 0, 0, 50));
            root.layout();
            // x=51 is just past the 50px left padding; without the inset-aware hitTest it
            // would map ~50px into the text and land mid-word.
            flow.fireEvent(press(51, 5, 1));
            caret.set(control.getCaretPosition());
        });
        assertEquals(0, caret.get(),
                "a click at the padded text start must map to index 0");
    }

    // ==================== Cursor ====================

    @Test
    public void cursorIsTextWhenSelectableAndEnabled() throws Exception {
        AtomicReference<Cursor> cursor = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            cursor.set(flow.getCursor());
        });
        assertEquals(Cursor.TEXT, cursor.get(),
                "the text region should show the I-beam cursor when selectable and enabled");
    }

    @Test
    public void cursorIsNotTextWhenNotSelectable() throws Exception {
        AtomicReference<Cursor> cursor = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.setSelectable(false);
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            cursor.set(flow.getCursor());
        });
        assertNotEquals(Cursor.TEXT, cursor.get(),
                "a non-selectable text view must not show the I-beam cursor");
    }

    @Test
    public void cursorIsNotTextWhenDisabled() throws Exception {
        AtomicReference<Cursor> cursor = new AtomicReference<>();
        onFx(() -> {
            RXTextView control = laidOut("hello world");
            control.setDisable(true);
            TextFlow flow = (TextFlow) control.lookup(".text-flow");
            cursor.set(flow.getCursor());
        });
        assertNotEquals(Cursor.TEXT, cursor.get(),
                "a disabled text view must not show the I-beam cursor");
    }

    // ==================== Context menu ====================

    @Test
    public void anOwnMenuTakesThePlaceOfTheBuiltInOne() throws Exception {
        onFx(() -> {
            RXTextView view = new RXTextView("hello world");
            MenuItem copy = new MenuItem("Copy text");
            copy.disableProperty().bind(view.selectedTextProperty().isEmpty());
            MenuItem selectAll = new MenuItem("Select everything");
            selectAll.setOnAction(event -> view.selectAll());
            ContextMenu menu = new ContextMenu(copy, selectAll);
            view.setContextMenu(menu);
            Stage stage = PulseTestSupport.show(new StackPane(view));
            try {
                Point2D at = view.localToScreen(5.0, 5.0);
                view.fireEvent(new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                        5.0, 5.0, at.getX(), at.getY(), false, null));
                assertEquals(List.of(menu),
                        Window.getWindows().stream().filter(ContextMenu.class::isInstance).toList());
                assertTrue(copy.isDisable(), "nothing is selected yet");
                selectAll.fire();
                assertEquals("hello world", view.getSelectedText());
                assertFalse(copy.isDisable());
            } finally {
                menu.hide();
                stage.hide();
            }
        });
    }
}
