package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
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
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for moving the files of {@link RXFileUploadView} with the mouse, in a real window:
 * when a drag starts, where the rows make room, what the items report, and that nothing
 * of the drag is left behind however it ends.
 */
@Tag("ui")
public class RXFileUploadViewReorderTest {

    private static final PseudoClass DRAGGING = PseudoClass.getPseudoClass("dragging");

    /** Long enough to look at the picture of the row on its way. */
    private static final Duration SLOW = Duration.millis(900.0);
    private static final long PARTWAY_MILLIS = 300L;
    private static final long SETTLED_MILLIS = 1300L;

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

    // ==================== Start ====================

    @Test
    public void aPressBecomesADragOnceThePointerHasMovedFarEnough() throws Exception {
        RXFileUploadView upload = show(4, false);
        runFx(() -> {
            Pointer pointer = press(upload, 1);
            pointer.moveBy(4.0);
            assertNothingIsDragged(upload);
            pointer.moveBy(3.0);
            assertEquals("1", draggedRow(upload));
            Node ghost = ghost(upload);
            assertNotNull(ghost);
            Node row = rows(upload).get(1);
            assertEquals(row.getLayoutBounds().getWidth(), ghost.getLayoutBounds().getWidth());
            assertEquals(sceneY(row) + 7.0, sceneY(ghost), 1.0, "the picture follows the pointer");
            pointer.release();
            assertNothingIsDragged(upload);
            assertOrder(upload, "0123");
        });
    }

    @Test
    public void onlyThePrimaryButtonOnAFreePartOfARowDrags() throws Exception {
        RXFileUploadView upload = show(3, false);
        runFx(() -> {
            Node row = rows(upload).get(0);
            Pointer onButton = new Pointer(row.lookup(".remove-button"), MouseButton.PRIMARY);
            onButton.moveBy(80.0);
            assertNothingIsDragged(upload);

            Pointer secondary = new Pointer(row.lookup(".title"), MouseButton.SECONDARY);
            secondary.moveBy(80.0);
            assertNothingIsDragged(upload);

            upload.setReorderable(false);
            Pointer notReorderable = press(upload, 0);
            notReorderable.moveBy(80.0);
            assertNothingIsDragged(upload);
            notReorderable.release();
            assertOrder(upload, "012");
        });
    }

    // ==================== Move and drop ====================

    @Test
    public void aRowGivesWayWhenThePointerCrossesItsMiddle() throws Exception {
        RXFileUploadView upload = show(4, false);
        runFx(() -> {
            List<String> changes = recordChanges(upload);
            List<Node> rows = rows(upload);
            double middleOfTwo = sceneMiddle(rows.get(2));
            double middleOfThree = sceneMiddle(rows.get(3));
            double middleOfOne = sceneMiddle(rows.get(1));

            Pointer pointer = press(upload, 1);
            pointer.moveTo(middleOfTwo - 1.0);
            assertRows(upload, "0123");
            pointer.moveTo(middleOfTwo + 1.0);
            assertRows(upload, "0213");
            pointer.moveTo(middleOfTwo - 1.0);
            assertRows(upload, "0213");
            pointer.moveTo(middleOfOne - 1.0);
            assertRows(upload, "0123");
            pointer.moveTo(middleOfThree + 1.0);
            assertRows(upload, "0231");
            assertEquals(List.of(), changes, "the items wait for the drop");

            pointer.release();
            assertOrder(upload, "0231");
            assertEquals(List.of("permutation"), changes);
            assertNothingIsDragged(upload);

            // Dropped where it came from.
            Pointer back = press(upload, 0);
            back.moveBy(10.0);
            back.moveBy(-10.0);
            back.release();
            assertEquals(1, changes.size());
        });
    }

    @Test
    public void movingAFileDoesNotDisturbTheUploads() throws Exception {
        RXFileUploadView upload = show(3, false);
        runFx(() -> {
            List<RXFileUploadView.Run> runs = new ArrayList<>();
            upload.setMaxConcurrentUploads(1);
            upload.setUploadHandler(run -> {
                runs.add(run);
                return new CompletableFuture<>();
            });
            upload.uploadAll();
            Pointer pointer = press(upload, 0);
            pointer.moveTo(sceneMiddle(rows(upload).get(2)) + 1.0);
            pointer.release();
            assertOrder(upload, "120");
            assertEquals(1, runs.size());
            assertTrue(runs.get(0).isCurrent());
            assertEquals(RXFileItem.State.UPLOADING, upload.getItems().get(2).getState());
        });
    }

    @Test
    public void thePictureSlidesIntoTheSlot() throws Exception {
        RXFileUploadView upload = show(4, true);
        double slot = onFx(() -> sceneY(rows(upload).get(2)));
        Pointer pointer = onFx(() -> press(upload, 0));
        runFx(() -> pointer.moveTo(sceneMiddle(rows(upload).get(2)) + 1.0));
        waitPulses(SETTLED_MILLIS);
        runFx(() -> {
            assertEquals(1.02, ghost(upload).getScaleX(), 1.0e-6);
            pointer.release();
            assertOrder(upload, "1203");
            assertEquals("0", draggedRow(upload), "the slot stays empty until the picture is there");
        });
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> assertNotNull(ghost(upload)));
        waitPulses(SETTLED_MILLIS);
        runFx(() -> {
            assertNothingIsDragged(upload);
            assertEquals(slot, sceneY(rows(upload).get(2)), 1.0);
        });
    }

    @Test
    public void aNewPressOrNoAnimationEndsTheSlideAtOnce() throws Exception {
        RXFileUploadView upload = show(4, true);
        List<Consumer<Pointer>> endings = List.of(
                pointer -> press(upload, 3),
                pointer -> upload.setAnimated(false));
        for (Consumer<Pointer> ending : endings) {
            Pointer pointer = onFx(() -> press(upload, 0));
            runFx(() -> {
                pointer.moveBy(60.0);
                pointer.release();
            });
            waitPulses(PARTWAY_MILLIS);
            runFx(() -> {
                assertNotNull(ghost(upload));
                ending.accept(pointer);
                assertNothingIsDragged(upload);
            });
            waitPulses(SETTLED_MILLIS);
        }
    }

    // ==================== Auto-scroll ====================

    @Test
    public void theListScrollsWhileTheRowIsHeldAtItsEdge() throws Exception {
        RXFileUploadView upload = show(40, false);
        Pointer pointer = onFx(() -> press(upload, 0));
        runFx(() -> pointer.moveTo(sceneBottom(scrollPane(upload)) + 60.0));
        waitPulses(PARTWAY_MILLIS);
        double partway = onFx(() -> scrollPane(upload).getVvalue());
        assertTrue(partway > 0.0);
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            assertTrue(scrollPane(upload).getVvalue() > partway);
            assertTrue(isInView(upload, draggedNode(upload)), "the slot stays in the list");
            pointer.release();
        });
        double released = onFx(() -> scrollPane(upload).getVvalue());
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            assertEquals(released, scrollPane(upload).getVvalue());
            assertTrue(upload.getItems().indexOf(itemNamed(upload, "0")) > 5);
            assertNothingIsDragged(upload);
        });
    }

    @Test
    public void theLastFileCanBeDraggedToTheTop() throws Exception {
        RXFileUploadView upload = show(30, true);
        runFx(() -> scrollPane(upload).setVvalue(1.0));
        waitPulses(100L);
        Pointer pointer = onFx(() -> press(upload, 29));
        // Beyond the list, where the pointer ends up when it is moved in one go.
        runFx(() -> pointer.moveTo(sceneY(scrollPane(upload)) - 40.0));
        for (int i = 0; i < 40 && onFx(() -> scrollPane(upload).getVvalue()) > 0.0; i++) {
            waitPulses(100L);
        }
        runFx(() -> {
            assertEquals(0.0, scrollPane(upload).getVvalue());
            pointer.release();
            assertEquals("29", upload.getItems().get(0).getName());
        });
    }

    // ==================== Ends without a move ====================

    @Test
    public void escapeGivesTheDragUp() throws Exception {
        RXFileUploadView upload = show(4, false);
        runFx(() -> {
            List<String> changes = recordChanges(upload);
            assertFalse(escape(upload), "nothing to give up");
            Pointer pointer = press(upload, 0);
            assertFalse(escape(upload), "not a drag yet");
            pointer.moveTo(sceneMiddle(rows(upload).get(3)) + 1.0);
            assertRows(upload, "1230");
            assertTrue(escape(upload));
            assertNothingIsDragged(upload);
            assertRows(upload, "0123");

            // The button is still down.
            pointer.moveBy(-60.0);
            pointer.release();
            assertNothingIsDragged(upload);
            assertEquals(List.of(), changes);
        });
    }

    @Test
    public void aChangeOfTheItemsGivesTheDragUp() throws Exception {
        RXFileUploadView upload = show(5, false);
        runFx(() -> {
            List<String> changes = recordChanges(upload);
            List<Runnable> edits = List.of(
                    () -> upload.getItems().remove(itemNamed(upload, "1")),
                    () -> upload.getItems().remove(itemNamed(upload, "4")),
                    () -> upload.getItems().add(0, item("7")));
            List<String> expected = List.of("0234", "023", "7023");
            for (int i = 0; i < edits.size(); i++) {
                upload.applyCss();
                upload.layout();
                changes.clear();
                Pointer pointer = press(upload, 1);
                pointer.moveTo(sceneMiddle(rows(upload).get(2)) + 1.0);
                assertNotNull(ghost(upload));

                edits.get(i).run();
                assertNothingIsDragged(upload);
                assertRows(upload, expected.get(i));
                pointer.moveBy(-60.0);
                pointer.release();
                assertOrder(upload, expected.get(i));
                assertEquals(List.of("other"), changes);
            }
        });
    }

    @Test
    public void nothingIsLeftWhenTheListIsTakenAway() throws Exception {
        List<Consumer<RXFileUploadView>> causes = List.of(
                upload -> upload.setReorderable(false),
                upload -> upload.setDisable(true),
                upload -> upload.setFileListVisible(false),
                upload -> upload.getScene().getWindow().hide(),
                upload -> ((StackPane) upload.getParent()).getChildren().remove(upload),
                upload -> upload.setSkin(new OtherSkin(upload)));
        for (Consumer<RXFileUploadView> cause : causes) {
            RXFileUploadView upload = show(40, true);
            Pointer pointer = onFx(() -> press(upload, 0));
            runFx(() -> pointer.moveTo(sceneBottom(scrollPane(upload)) - 3.0));
            waitPulses(PARTWAY_MILLIS);
            double scrolled = onFx(() -> {
                ScrollPane scrollPane = scrollPane(upload);
                Parent list = (Parent) upload.lookup(".file-list");
                List<Node> rows = rows(upload);
                cause.accept(upload);
                assertNull(list.lookup(".ghost"));
                assertTrue(rows.stream().noneMatch(row -> row.getPseudoClassStates().contains(DRAGGING)));
                assertEquals("0", upload.getItems().get(0).getName());
                return scrollPane.getVvalue();
            });
            waitPulses(100L);
            runFx(() -> {
                if (upload.isFileListVisible() && !(upload.getSkin() instanceof OtherSkin)) {
                    assertEquals(scrolled, scrollPane(upload).getVvalue(), "still scrolling");
                }
                stage.hide();
            });
        }
    }

    // ==================== Helpers ====================

    private static final class OtherSkin extends RXFileUploadViewSkin {
        OtherSkin(RXFileUploadView control) {
            super(control);
        }
    }

    /** A mouse button that is held down over the node it was pressed on. */
    private static final class Pointer {

        private final Node target;
        private final MouseButton button;
        /** Kept, because the node leaves the scene when its row is removed. */
        private final Parent root;
        private final double x;
        private double y;

        Pointer(Node target, MouseButton button) {
            this.target = target;
            this.button = button;
            root = target.getScene().getRoot();
            Bounds bounds = target.localToScene(target.getLayoutBounds());
            x = bounds.getMinX() + 3.0;
            y = bounds.getMinY() + 3.0;
            send(MouseEvent.MOUSE_PRESSED);
        }

        void moveBy(double distance) {
            moveTo(y + distance);
        }

        void moveTo(double sceneY) {
            y = sceneY;
            send(MouseEvent.MOUSE_DRAGGED);
            root.applyCss();
            root.layout();
        }

        void release() {
            send(MouseEvent.MOUSE_RELEASED);
        }

        private void send(EventType<MouseEvent> type) {
            Event.fireEvent(target, new MouseEvent(type, x, y, x, y, button, 1, false, false, false, false,
                    button == MouseButton.PRIMARY, false, button == MouseButton.SECONDARY, false, false,
                    type == MouseEvent.MOUSE_PRESSED, null));
        }
    }

    private static Pointer press(RXFileUploadView upload, int row) {
        return new Pointer(rows(upload).get(row).lookup(".title"), MouseButton.PRIMARY);
    }

    private RXFileUploadView show(int count, boolean animated) throws InterruptedException {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = new RXFileUploadView();
            control.setAutoUpload(false);
            control.setReorderable(true);
            control.setAnimated(animated);
            control.setAnimationDuration(SLOW);
            for (int i = 0; i < count; i++) {
                control.getItems().add(item(Integer.toString(i)));
            }
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(control), 300.0, 420.0));
            stage.show();
            return control;
        });
        waitPulses(200L);
        return upload;
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 1200L);
    }

    private static RXFileItem itemNamed(RXFileUploadView upload, String name) {
        return upload.getItems().stream().filter(item -> item.getName().equals(name)).findFirst().orElseThrow();
    }

    private static List<String> recordChanges(RXFileUploadView upload) {
        List<String> changes = new ArrayList<>();
        upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
            while (change.next()) {
                changes.add(change.wasPermutated() ? "permutation" : "other");
            }
        });
        return changes;
    }

    /** Presses Escape in the list and returns whether the list used it. */
    private static boolean escape(RXFileUploadView upload) {
        boolean[] arrived = new boolean[1];
        EventHandler<KeyEvent> handler = event -> arrived[0] = true;
        upload.addEventHandler(KeyEvent.KEY_PRESSED, handler);
        Event.fireEvent(upload.lookup(".file-list"),
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
        upload.removeEventHandler(KeyEvent.KEY_PRESSED, handler);
        return !arrived[0];
    }

    private static ScrollPane scrollPane(RXFileUploadView upload) {
        return (ScrollPane) upload.lookup(".file-list > .scroll-pane");
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return List.copyOf(((Parent) scrollPane(upload).getContent()).getChildrenUnmodifiable());
    }

    private static Node ghost(RXFileUploadView upload) {
        return upload.lookup(".file-list > .ghost");
    }

    private static String title(Node row) {
        return ((Label) row.lookup(".title")).getText();
    }

    private static Node draggedNode(RXFileUploadView upload) {
        List<Node> dragged = rows(upload).stream()
                .filter(row -> row.getPseudoClassStates().contains(DRAGGING)).toList();
        assertEquals(1, dragged.size(), "dragged rows");
        return dragged.get(0);
    }

    private static String draggedRow(RXFileUploadView upload) {
        return title(draggedNode(upload));
    }

    private static void assertNothingIsDragged(RXFileUploadView upload) {
        assertNull(ghost(upload));
        assertTrue(rows(upload).stream().noneMatch(row -> row.getPseudoClassStates().contains(DRAGGING)));
    }

    /** Checks the rows from top to bottom, each by its one-digit name. */
    private static void assertRows(RXFileUploadView upload, String names) {
        upload.layout();
        assertEquals(names, String.join("", rows(upload).stream().map(RXFileUploadViewReorderTest::title).toList()));
    }

    private static void assertOrder(RXFileUploadView upload, String names) {
        assertEquals(names, String.join("", upload.getItems().stream().map(RXFileItem::getName).toList()));
        assertRows(upload, names);
    }

    private static double sceneY(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMinY();
    }

    private static double sceneBottom(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMaxY();
    }

    private static double sceneMiddle(Node node) {
        return (sceneY(node) + sceneBottom(node)) / 2.0;
    }

    private static boolean isInView(RXFileUploadView upload, Node row) {
        return row.isVisible() && sceneMiddle(row) >= sceneY(scrollPane(upload))
                && sceneMiddle(row) <= sceneBottom(scrollPane(upload));
    }
}
