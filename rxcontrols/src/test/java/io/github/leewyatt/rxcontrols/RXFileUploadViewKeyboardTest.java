package io.github.leewyatt.rxcontrols;

import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests for the keyboard and the accessibility of the list of {@link RXFileUploadView}:
 * the current row, what the keys do with it, where the focus goes, and what the
 * list tells assistive technologies.
 *
 * <p>The keys of the drop area and the paste keys are not tested here: they open
 * the file dialog and read the system clipboard.</p>
 */
public class RXFileUploadViewKeyboardTest {

    private static final PseudoClass CURRENT = PseudoClass.getPseudoClass("current");
    private static final PseudoClass FOCUS_SHOWN = PseudoClass.getPseudoClass("focus-shown");

    private Stage stage;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @AfterEach
    public void closeWindow() throws InterruptedException {
        runFx(() -> {
            if (stage != null) {
                stage.hide();
            }
        });
    }

    // ==================== Moving ====================

    @Test
    public void theKeysMoveTheCurrentRowAndStopAtTheEnds() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(5));
            press(rows(upload).get(1));
            assertCurrent(upload, 1);

            assertTrue(key(upload, KeyCode.DOWN));
            assertCurrent(upload, 2);
            assertTrue(key(upload, KeyCode.UP));
            assertCurrent(upload, 1);
            assertTrue(key(upload, KeyCode.END));
            assertCurrent(upload, 4);
            assertTrue(key(upload, KeyCode.DOWN), "the focus must not leave the list");
            assertCurrent(upload, 4);
            assertTrue(key(upload, KeyCode.HOME));
            assertCurrent(upload, 0);
            assertTrue(key(upload, KeyCode.UP));
            assertCurrent(upload, 0);
        });
    }

    @Test
    public void theListScrollsToTheCurrentRow() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(30));
            press(rows(upload).get(0));
            for (int i = 0; i < 12; i++) {
                key(upload, KeyCode.DOWN);
                assertCurrentInView(upload);
            }
            assertCurrent(upload, 12);
            double scrolled = scrollPane(upload).getVvalue();
            key(upload, KeyCode.UP);
            assertEquals(scrolled, scrollPane(upload).getVvalue(), "that row was in view");

            key(upload, KeyCode.END);
            assertCurrentInView(upload);
            assertEquals(1.0, scrollPane(upload).getVvalue(), 1.0e-6);
            key(upload, KeyCode.HOME);
            assertCurrentInView(upload);
            assertEquals(0.0, scrollPane(upload).getVvalue(), 1.0e-6);

            // The user scrolls away and goes on with the keys.
            scrollPane(upload).setVvalue(1.0);
            key(upload, KeyCode.DOWN);
            assertCurrent(upload, 1);
            assertCurrentInView(upload);
        });
    }

    @Test
    public void thePageKeysMoveByWhatFitsTheViewport() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(30));
            press(rows(upload).get(0));
            long visible = rows(upload).stream().filter(row -> isInView(upload, row)).count();
            assertTrue(visible > 1);

            assertTrue(key(upload, KeyCode.PAGE_DOWN));
            int first = currentIndex(upload);
            assertTrue(Math.abs(first - visible) <= 1, "moved by " + first + ", visible " + visible);
            assertCurrentInView(upload);
            key(upload, KeyCode.PAGE_DOWN);
            assertCurrent(upload, 2 * first);
            assertTrue(key(upload, KeyCode.PAGE_UP));
            key(upload, KeyCode.PAGE_UP);
            key(upload, KeyCode.PAGE_UP);
            assertCurrent(upload, 0);
            assertCurrentInView(upload);
        });
    }

    @Test
    public void otherKeysAreLeftAlone() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(3));
            press(rows(upload).get(0));
            assertFalse(key(upload, KeyCode.A));
            assertFalse(fire(fileList(upload), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.DOWN,
                    false, true, false, false)), "with a modifier key");
            assertFalse(key(upload, KeyCode.ENTER), "a file that nothing can upload has no action");
            assertFalse(key(upload, KeyCode.SPACE));
            assertCurrent(upload, 0);
        });
    }

    // ==================== Reordering ====================

    @Test
    public void altWithAnArrowMovesTheCurrentFile() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(4));
            upload.setReorderable(true);
            press(rows(upload).get(1));

            assertTrue(alt(upload, KeyCode.DOWN));
            assertEquals(List.of(0, 2, 1, 3), order(upload));
            assertCurrent(upload, 2);
            assertTrue(alt(upload, KeyCode.DOWN));
            assertTrue(alt(upload, KeyCode.DOWN), "the focus must not leave the list");
            assertEquals(List.of(0, 2, 3, 1), order(upload));
            assertCurrent(upload, 3);
            for (int i = 0; i < 4; i++) {
                assertTrue(alt(upload, KeyCode.UP));
            }
            assertEquals(List.of(1, 0, 2, 3), order(upload));
            assertCurrent(upload, 0);
            assertFalse(alt(upload, KeyCode.HOME));
            assertFalse(alt(upload, KeyCode.DELETE));

            upload.setReorderable(false);
            assertFalse(alt(upload, KeyCode.DOWN));
            assertEquals(List.of(1, 0, 2, 3), order(upload));
        });
    }

    @Test
    public void movingAFileIsOnePermutationAndCancelsNothing() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(4));
            upload.setReorderable(true);
            upload.setMaxConcurrentUploads(1);
            List<String> started = new ArrayList<>();
            List<RXFileUploadView.Run> runs = new ArrayList<>();
            upload.setUploadHandler(run -> {
                started.add(run.getItem().getName());
                runs.add(run);
                return new CompletableFuture<>();
            });
            upload.uploadAll();
            RXFileItem uploading = upload.getItems().get(0);

            List<String> changes = new ArrayList<>();
            upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
                while (change.next()) {
                    changes.add(change.wasPermutated() ? "permutation" : "other");
                }
            });
            press(rows(upload).get(0));
            alt(upload, KeyCode.DOWN);
            assertEquals(List.of("permutation"), changes);
            assertEquals(RXFileItem.State.UPLOADING, uploading.getState());
            assertTrue(runs.get(0).isCurrent());

            // The last file goes to the front of those that are waiting.
            press(rows(upload).get(3));
            alt(upload, KeyCode.UP);
            alt(upload, KeyCode.UP);
            alt(upload, KeyCode.UP);
            runs.get(0).fail("made up");
            assertEquals(List.of("file-0.csv", "file-3.csv"), started);
        });
    }

    @Test
    public void theListScrollsWithTheFileThatIsMoved() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(30));
            upload.setReorderable(true);
            press(rows(upload).get(0));
            for (int i = 1; i <= 12; i++) {
                alt(upload, KeyCode.DOWN);
                upload.layout();
                assertCurrent(upload, i);
                assertCurrentInView(upload);
            }
            // Repeated keys can arrive before the next layout.
            for (int i = 0; i < 12; i++) {
                alt(upload, KeyCode.UP);
            }
            upload.layout();
            assertCurrent(upload, 0);
            assertCurrentInView(upload);
        });
    }

    // ==================== Removing ====================

    @Test
    public void deleteAsksFirstAndMovesOnToTheNextRow() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(4));
            List<RXFileItem> items = List.copyOf(upload.getItems());
            List<RXFileItem> asked = new ArrayList<>();
            boolean[] refuse = {true};
            upload.setOnRemoveRequest(event -> {
                asked.add(event.getItem());
                if (refuse[0]) {
                    event.consume();
                }
            });
            press(rows(upload).get(1));

            assertTrue(key(upload, KeyCode.DELETE));
            assertEquals(items, upload.getItems());
            assertCurrent(upload, 1);

            refuse[0] = false;
            key(upload, KeyCode.DELETE);
            assertEquals(List.of(items.get(0), items.get(2), items.get(3)), upload.getItems());
            assertCurrent(upload, 1);
            key(upload, KeyCode.BACK_SPACE);
            assertCurrent(upload, 1);
            key(upload, KeyCode.DELETE);
            assertEquals(List.of(items.get(0)), upload.getItems());
            assertCurrent(upload, 0);
            assertEquals(List.of(items.get(1), items.get(1), items.get(2), items.get(3)), asked);
        });
    }

    @Test
    public void theCurrentRowFollowsItsItem() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(5));
            List<RXFileItem> items = List.copyOf(upload.getItems());
            press(rows(upload).get(2));

            upload.getItems().setAll(items.get(4), items.get(2), items.get(0));
            assertCurrent(upload, 1);
            upload.getItems().removeAll(items.get(2), items.get(0));
            assertCurrent(upload, 0);
        });
    }

    @Test
    public void theFocusGoesToTheDropAreaWhenTheListGoesAway() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(1));
            press(rows(upload).get(0));
            key(upload, KeyCode.DELETE);
            assertSame(dropArea(upload), focusOwner(upload));

            upload.getItems().add(item("next.csv"));
            upload.applyCss();
            upload.layout();
            press(rows(upload).get(0));
            assertSame(fileList(upload), focusOwner(upload));
            upload.setFileListVisible(false);
            assertSame(dropArea(upload), focusOwner(upload));
        });
    }

    @Test
    public void aFocusOutsideTheListStaysWhereItIs() throws Exception {
        runFx(() -> {
            Button other = new Button();
            RXFileUploadView upload = withItems(1);
            laidOut(new VBox(upload, other));
            other.requestFocus();
            upload.getItems().clear();
            assertSame(other, focusOwner(upload));
        });
    }

    // ==================== Pointer ====================

    @Test
    public void aPressAnywhereInARowMakesItCurrentAndFocusesTheList() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(3);
            Button other = new Button();
            laidOut(new VBox(other, upload));

            List<String> parts = List.of(".title", ".remove-button", ".thumbnail");
            for (int i = 0; i < parts.size(); i++) {
                other.requestFocus();
                press(rows(upload).get(i).lookup(parts.get(i)));
                assertCurrent(upload, i);
                assertSame(fileList(upload), focusOwner(upload), "pressed " + parts.get(i));
            }
            key(upload, KeyCode.UP);
            assertCurrent(upload, 1);

            other.requestFocus();
            press(scrollPane(upload).lookup(".viewport"));
            assertCurrent(upload, 1);
            assertSame(fileList(upload), focusOwner(upload), "pressed beside the rows");
            assertEquals(3, upload.getItems().size());
        });
    }

    // ==================== Action ====================

    @Test
    public void enterAndSpaceStartCancelAndRetry() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(2));
            RXFileItem item = upload.getItems().get(1);
            List<CompletableFuture<Void>> attempts = new ArrayList<>();
            upload.setUploadHandler(run -> {
                CompletableFuture<Void> attempt = new CompletableFuture<>();
                attempts.add(attempt);
                return attempt;
            });
            press(rows(upload).get(1));

            assertTrue(type(upload, KeyCode.ENTER));
            assertEquals(RXFileItem.State.UPLOADING, item.getState());
            assertTrue(type(upload, KeyCode.SPACE));
            assertEquals(RXFileItem.State.CANCELLED, item.getState());
            assertTrue(type(upload, KeyCode.SPACE));
            assertEquals(RXFileItem.State.UPLOADING, item.getState());
            assertEquals(2, attempts.size());
            assertEquals(RXFileItem.State.READY, upload.getItems().get(0).getState());

            attempts.get(1).complete(null);
        });
        // The end of an upload reaches the item in a later turn.
        waitPulses(50L);
    }

    @Test
    public void aFinishedFileHasNoAction() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setUploadHandler(run -> new CompletableFuture<>());
            upload.getItems().add(RXFileItem.uploaded("done.csv", 100L, "id"));
            laidOut(upload);
            press(rows(upload).get(0));
            assertFalse(key(upload, KeyCode.ENTER));
        });
    }

    @Test
    public void aKeyThatIsHeldDownActsOnce() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(1));
            RXFileItem item = upload.getItems().get(0);
            upload.setUploadHandler(run -> new CompletableFuture<>());
            press(rows(upload).get(0));

            for (int i = 0; i < 4; i++) {
                assertTrue(key(upload, KeyCode.SPACE));
                assertEquals(RXFileItem.State.UPLOADING, item.getState(), "press " + i);
            }
            release(upload, KeyCode.SPACE);
            key(upload, KeyCode.SPACE);
            assertEquals(RXFileItem.State.CANCELLED, item.getState());
        });
    }

    @Test
    public void theFocusOfTheControlGoesToTheDropArea() throws Exception {
        runFx(() -> {
            FocusableUpload upload = laidOut(new FocusableUpload());
            // What requestFocus() does in a window that has the focus.
            upload.focus();
            assertSame(dropArea(upload), focusOwner(upload));
        });
    }

    @Test
    public void theFocusTakenBeforeTheSkinExistsGoesToTheDropArea() throws Exception {
        runFx(() -> {
            FocusableUpload upload = new FocusableUpload();
            upload.focus();
            laidOut(upload);
            assertSame(dropArea(upload), focusOwner(upload));
        });
    }

    @Test
    public void aKeyForTheDropContentDoesNotPressTheDropArea() throws Exception {
        runFx(() -> {
            TextField link = new TextField();
            RXFileUploadView upload = new RXFileUploadView();
            upload.setDropContent(new VBox(link));
            laidOut(upload);

            // Arming is what a key does on its way down; only the release opens the dialog.
            link.requestFocus();
            dropArea(upload).arm();
            assertFalse(dropArea(upload).isArmed());

            dropArea(upload).requestFocus();
            dropArea(upload).arm();
            assertTrue(dropArea(upload).isArmed());
            dropArea(upload).disarm();
        });
    }

    // ==================== Tab ====================

    @Test
    public void theDropAreaAndTheListAreOneTabStopEach() throws Exception {
        runFx(() -> {
            Button before = new Button();
            Button after = new Button();
            RXFileUploadView upload = withItems(30);
            laidOut(new VBox(before, upload, after));
            scrollPane(upload).setVvalue(0.5);
            upload.layout();

            before.requestFocus();
            tab(upload);
            assertSame(dropArea(upload), focusOwner(upload));
            tab(upload);
            assertSame(fileList(upload), focusOwner(upload));
            upload.layout();
            assertEquals(0.5, scrollPane(upload).getVvalue(), "entering the list does not scroll it");
            tab(upload);
            assertSame(after, focusOwner(upload));
        });
    }

    @Test
    @Tag("ui")
    public void enteringTheListStartsAtTheFirstRowInView() throws Exception {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = withItems(30);
            stage = PulseTestSupport.show(new StackPane(created));
            return created;
        });
        waitPulses(300L);
        assumeTrue(onFx(() -> stage.isFocused()), "the test window did not get the focus");
        runFx(() -> {
            scrollPane(upload).setVvalue(0.5);
            dropArea(upload).requestFocus();
            tab(upload);
            assertCurrentInView(upload);
            assertTrue(currentIndex(upload) > 5);
            assertEquals(0.5, scrollPane(upload).getVvalue());
            assertTrue(fileList(upload).getPseudoClassStates().contains(FOCUS_SHOWN));

            // A press shows where the focus is; the next key shows the ring.
            press(rows(upload).get(currentIndex(upload) + 1).lookup(".title"));
            assertFalse(fileList(upload).getPseudoClassStates().contains(FOCUS_SHOWN));
            key(upload, KeyCode.UP);
            assertTrue(fileList(upload).getPseudoClassStates().contains(FOCUS_SHOWN));

            // All the rows are replaced while the list has the focus.
            upload.getItems().setAll(item("a.csv"), item("b.csv"));
            assertCurrent(upload, 0);

            // Emptied with the pointer: no ring appears on the drop area.
            press(rows(upload).get(0).lookup(".title"));
            upload.getItems().clear();
            assertTrue(dropArea(upload).isFocused());
            assertFalse(dropArea(upload).getPseudoClassStates().contains(FOCUS_SHOWN));
        });
    }

    // ==================== Accessibility ====================

    @Test
    @Tag("ui")
    public void theListReportsTheItemsAndTheCurrentRow() throws Exception {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = withItems(3);
            created.setAnimationDuration(Duration.seconds(4.0));
            stage = PulseTestSupport.show(new StackPane(created));
            return created;
        });
        waitPulses(200L);
        runFx(() -> {
            StackPane list = fileList(upload);
            List<Node> rows = rows(upload);
            assertEquals(AccessibleRole.LIST_VIEW, list.getAccessibleRole());
            assertEquals(AccessibleRole.LIST_ITEM, rows.get(0).getAccessibleRole());
            press(rows.get(2));
            assertSame(rows.get(2), list.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            assertEquals(List.of(rows.get(2)), list.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS));
            assertEquals(true, rows.get(2).queryAccessibleAttribute(AccessibleAttribute.SELECTED));
            assertEquals(false, rows.get(1).queryAccessibleAttribute(AccessibleAttribute.SELECTED));

            upload.getItems().remove(0);
            assertEquals(3, rows(upload).size(), "the first row is still fading out");
            assertEquals(2, list.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
            assertSame(rows.get(1), list.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 0));
            assertNull(list.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 2));
            assertNull(list.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, -1));
            assertEquals(0, rows.get(1).queryAccessibleAttribute(AccessibleAttribute.INDEX));
            assertEquals(1, rows.get(2).queryAccessibleAttribute(AccessibleAttribute.INDEX));
            assertTrue(rows.get(1).getAccessibleText().startsWith("file-1.csv, "), rows.get(1).getAccessibleText());
        });
    }

    // ==================== Helpers ====================

    private static final class FocusableUpload extends RXFileUploadView {
        private void focus() {
            setFocused(true);
        }
    }

    private static RXFileUploadView withItems(int count) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setAutoUpload(false);
        for (int i = 0; i < count; i++) {
            upload.getItems().add(item("file-" + i + ".csv"));
        }
        return upload;
    }

    /** The numbers in the names of the files, in the order of the list. */
    private static List<Integer> order(RXFileUploadView upload) {
        return upload.getItems().stream()
                .map(item -> Integer.valueOf(item.getName().replaceAll("\\D", ""))).toList();
    }

    private static boolean alt(RXFileUploadView upload, KeyCode code) {
        return fire(fileList(upload), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, true, false));
    }

    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 2048L);
    }

    private static <T extends Parent> T laidOut(T root) {
        new Scene(root, 300.0, 420.0);
        root.applyCss();
        root.layout();
        return root;
    }

    private static StackPane fileList(RXFileUploadView upload) {
        return (StackPane) upload.lookup(".file-list");
    }

    private static ScrollPane scrollPane(RXFileUploadView upload) {
        return (ScrollPane) upload.lookup(".file-list > .scroll-pane");
    }

    private static Button dropArea(RXFileUploadView upload) {
        return (Button) upload.lookup(".drop-area");
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return List.copyOf(((Parent) scrollPane(upload).getContent()).getChildrenUnmodifiable());
    }

    private static Node focusOwner(RXFileUploadView upload) {
        return upload.getScene().getFocusOwner();
    }

    private static int currentIndex(RXFileUploadView upload) {
        List<Node> current = rows(upload).stream()
                .filter(row -> row.getPseudoClassStates().contains(CURRENT)).toList();
        assertEquals(1, current.size(), "current rows");
        return (Integer) current.get(0).queryAccessibleAttribute(AccessibleAttribute.INDEX);
    }

    private static void assertCurrent(RXFileUploadView upload, int index) {
        assertEquals(index, currentIndex(upload));
    }

    private static void assertCurrentInView(RXFileUploadView upload) {
        assertTrue(isInView(upload, (Node) fileList(upload)
                .queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM)), "row " + currentIndex(upload));
    }

    private static boolean isInView(RXFileUploadView upload, Node row) {
        ScrollPane pane = scrollPane(upload);
        Bounds viewport = pane.lookup(".viewport").localToScene(pane.lookup(".viewport").getLayoutBounds());
        Bounds bounds = row.localToScene(row.getLayoutBounds());
        return row.isVisible() && bounds.getMinY() >= viewport.getMinY() - 1.0
                && bounds.getMaxY() <= viewport.getMaxY() + 1.0;
    }

    private static void press(Node node) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        double x = bounds.getMinX() + 2.0;
        double y = bounds.getMinY() + 2.0;
        fire(node, new MouseEvent(MouseEvent.MOUSE_PRESSED, x, y, x, y, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, true, null));
    }

    /** Presses a key in the list and returns whether the list used it. */
    private static boolean key(RXFileUploadView upload, KeyCode code) {
        return fire(fileList(upload), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void release(RXFileUploadView upload, KeyCode code) {
        fire(fileList(upload), new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, false, false, false, false));
    }

    private static boolean type(RXFileUploadView upload, KeyCode code) {
        boolean used = key(upload, code);
        release(upload, code);
        return used;
    }

    private static void tab(RXFileUploadView upload) {
        fire(focusOwner(upload), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB, false, false, false, false));
    }

    /** Returns whether the event was consumed before it reached the root of the scene. */
    private static boolean fire(Node node, Event event) {
        boolean[] arrived = new boolean[1];
        EventHandler<Event> handler = reached -> arrived[0] = true;
        Node root = node.getScene().getRoot();
        EventType<Event> type = cast(event.getEventType());
        root.addEventHandler(type, handler);
        Event.fireEvent(node, event);
        root.removeEventHandler(type, handler);
        return !arrived[0];
    }

    @SuppressWarnings("unchecked")
    private static EventType<Event> cast(EventType<? extends Event> type) {
        return (EventType<Event>) type;
    }
}
