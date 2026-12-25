package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import javafx.event.Event;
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
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the list of {@link RXFileUploadView} in a real window: which rows are
 * visible while it scrolls and changes, and the animation of the rows, which
 * the items and the events never wait for.
 */
@Tag("ui")
public class RXFileUploadViewListTest {

    /** Long enough to look at the rows while they still move. */
    private static final Duration SLOW = Duration.millis(900.0);
    private static final long PARTWAY_MILLIS = 300L;
    private static final long SETTLED_MILLIS = 1300L;

    @TempDir
    Path directory;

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

    // ==================== Rows outside the viewport ====================

    @Test
    public void onlyRowsNearTheViewportAreVisible() throws Exception {
        RXFileUploadView upload = show(40, false);
        assertVisibleRowsFitTheViewport(upload, "at the top");
        List<String> top = onFx(() -> visibleTitles(upload));
        assertTrue(top.contains("file-0") && top.size() < 10, "visible at the top: " + top);

        runFx(() -> scrollPane(upload).setVvalue(0.5));
        waitPulses(100L);
        assertVisibleRowsFitTheViewport(upload, "in the middle");
        assertFalse(onFx(() -> visibleTitles(upload)).contains("file-0"));

        runFx(() -> scrollPane(upload).setVvalue(1.0));
        waitPulses(100L);
        assertVisibleRowsFitTheViewport(upload, "at the end");
        assertTrue(onFx(() -> visibleTitles(upload)).contains("file-39"));

        runFx(() -> upload.getItems().remove(5, 40));
        waitPulses(100L);
        assertVisibleRowsFitTheViewport(upload, "after most rows are gone");
    }

    @Test
    public void noRowIsMissingWhileRowsMove() throws Exception {
        RXFileUploadView upload = show(40, true);
        runFx(() -> scrollPane(upload).setVvalue(0.5));
        waitPulses(100L);

        runFx(() -> upload.getItems().remove(10, 20));
        assertNoRowIsMissing(upload, "removing");
        runFx(() -> {
            List<RXFileItem> reversed = new ArrayList<>(upload.getItems());
            Collections.reverse(reversed);
            upload.getItems().setAll(reversed);
        });
        assertNoRowIsMissing(upload, "reversing");
        runFx(() -> upload.getItems().addAll(8, List.of(item("new-0"), item("new-1"), item("new-2"))));
        assertNoRowIsMissing(upload, "inserting");
        waitPulses(SETTLED_MILLIS);
        assertVisibleRowsFitTheViewport(upload, "at rest");
    }

    @Test
    public void noRowIsMissingAfterTheFontHasChanged() throws Exception {
        RXFileUploadView upload = show(60, true);
        runFx(() -> scrollPane(upload).setVvalue(0.5));
        waitPulses(100L);

        for (String size : List.of("20px", "9px")) {
            runFx(() -> upload.setStyle("-fx-font-size: " + size));
            assertNoRowIsMissing(upload, "with a font of " + size);
            waitPulses(SETTLED_MILLIS);
            assertVisibleRowsFitTheViewport(upload, "at rest with a font of " + size);
        }
    }

    @Test
    public void noRowIsMissingWhenTheListIsShownAfterAChange() throws Exception {
        RXFileUploadView upload = show(20, true);
        runFx(() -> upload.setFileListVisible(false));
        waitPulses(100L);

        runFx(() -> {
            upload.getItems().remove(0, 12);
            upload.setFileListVisible(true);
        });
        assertNoRowIsMissing(upload, "after the list is back");
        waitPulses(SETTLED_MILLIS);
        assertVisibleRowsFitTheViewport(upload, "at rest");
    }

    // ==================== Animation ====================

    @Test
    public void theModelIsTheSameWithAndWithoutAnimation() throws Exception {
        List<File> files = List.of(file("a.txt"), file("b.txt"), file("c.txt"), file("d.txt"));
        List<String> animated = runSequence(files, true);
        List<String> plain = runSequence(files, false);
        assertEquals(plain, animated);
        assertTrue(plain.contains("a.txt FAILED") && plain.contains("a.txt SUCCEEDED")
                && plain.contains("d.txt CANCELLED"), "sequence " + plain);
    }

    // Adds three files, removes one, replaces another, moves one with the keyboard,
    // uploads, cancels and retries, all in one go, and returns everything the application could notice.
    private List<String> runSequence(List<File> files, boolean animated) throws Exception {
        RXFileUploadView upload = show(0, animated);
        List<String> seen = new ArrayList<>();
        List<CompletableFuture<Object>> futures = new ArrayList<>();
        runFx(() -> {
            upload.setAutoUpload(false);
            upload.setUploadHandler(run -> {
                CompletableFuture<Object> future = new CompletableFuture<>();
                futures.add(future);
                return future;
            });
            upload.addEventHandler(RXFileUploadEvent.FILES_CHECKED, event -> {
                seen.add("checked " + event.getAccepted().size());
                event.getAccepted().forEach(item -> item.stateProperty().addListener(
                        (obs, old, state) -> seen.add(item.getName() + " " + state)));
            });

            upload.addFiles(files.subList(0, 3));
            assertRowsMatchTheItems(upload, animated);
            upload.getItems().remove(1);
            assertRowsMatchTheItems(upload, animated);
            upload.addFiles(files.subList(3, 4));
            RXFileItem replacement = upload.getItems().remove(2);
            upload.getItems().set(1, replacement);
            assertRowsMatchTheItems(upload, animated);
            upload.addFiles(files.subList(2, 3));
            moveLastRowUpWithTheKeyboard(upload);
            assertRowsMatchTheItems(upload, animated);
            upload.uploadAll();
            futures.get(0).completeExceptionally(new IllegalStateException("made up"));
            upload.cancel(upload.getItems().get(2));
            upload.upload(upload.getItems().get(0));
            futures.get(futures.size() - 1).complete(null);
            assertRowsMatchTheItems(upload, animated);
            upload.getItems().forEach(item -> seen.add("listed " + item.getName() + " " + item.getState()));
        });
        waitPulses(SETTLED_MILLIS);
        runFx(() -> {
            assertRowsMatchTheItems(upload, false);
            assertRowsAreAtRest(upload);
            stage.hide();
        });
        return seen;
    }

    @Test
    public void switchingTheAnimationOffFinishesItAtOnce() throws Exception {
        RXFileUploadView upload = show(5, true);
        runFx(() -> upload.getItems().remove(1));
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            Node leaving = rows(upload).get(1);
            assertEquals(5, rows(upload).size(), "the row is still fading out");
            assertTrue(leaving.isMouseTransparent(), "its buttons are out of reach");
            assertNotEquals(1.0, leaving.getOpacity());

            upload.setAnimated(false);
            assertRowsMatchTheItems(upload, false);
            assertRowsAreAtRest(upload);
        });

        runFx(() -> upload.setAnimated(true));
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            assertRowsAreAtRest(upload);
            upload.getItems().remove(0);
        });
        waitPulses(PARTWAY_MILLIS);
        assertEquals(4, onFx(() -> rows(upload).size()), "the next removal is animated again");
        waitPulses(SETTLED_MILLIS);
        runFx(() -> assertRowsMatchTheItems(upload, false));
    }

    @Test
    public void rowsLeaveAtOnceWhereNobodySeesThem() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(3, true);
            Parent root = new StackPane(upload);
            new Scene(root, 240.0, 240.0);
            root.applyCss();
            root.layout();
            upload.getItems().remove(1);
            assertRowsMatchTheItems(upload, false);
        });

        RXFileUploadView hidden = show(3, true);
        runFx(() -> {
            hidden.setFileListVisible(false);
            hidden.getItems().remove(1);
            assertRowsMatchTheItems(hidden, false);
        });
    }

    @Test
    public void hidingTheWindowLeavesNoRowBehind() throws Exception {
        RXFileUploadView upload = show(5, true);
        runFx(() -> upload.getItems().remove(1));
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            assertEquals(5, rows(upload).size());
            stage.hide();
            assertRowsMatchTheItems(upload, false);
            stage.show();
        });
        waitPulses(PARTWAY_MILLIS);
        runFx(() -> {
            assertRowsMatchTheItems(upload, false);
            assertRowsAreAtRest(upload);
        });
        assertVisibleRowsFitTheViewport(upload, "after the window was hidden");
    }

    // ==================== Helpers ====================

    private RXFileUploadView show(int count, boolean animated) throws InterruptedException {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = withItems(count, animated);
            stage = PulseTestSupport.show(new StackPane(control));
            return control;
        });
        waitPulses(200L);
        return upload;
    }

    private static RXFileUploadView withItems(int count, boolean animated) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setAnimated(animated);
        upload.setAnimationDuration(SLOW);
        for (int i = 0; i < count; i++) {
            upload.getItems().add(item("file-" + i));
        }
        return upload;
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 1200L);
    }

    private File file(String name) throws IOException {
        return Files.write(directory.resolve(name), new byte[10]).toFile();
    }

    private static ScrollPane scrollPane(RXFileUploadView upload) {
        return (ScrollPane) upload.lookup(".file-list > .scroll-pane");
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return new ArrayList<>(((Parent) upload.lookup(".container")).getChildrenUnmodifiable());
    }

    private static String title(Node row) {
        return ((Label) row.lookup(".title")).getText();
    }

    private static List<String> visibleTitles(RXFileUploadView upload) {
        return rows(upload).stream().filter(Node::isVisible).map(RXFileUploadViewListTest::title)
                .collect(Collectors.toList());
    }

    // Rows on their way out are allowed only while the animation is on, and then
    // no longer take the mouse.
    private static void assertRowsMatchTheItems(RXFileUploadView upload, boolean leavingAllowed) {
        List<String> staying = rows(upload).stream()
                .filter(row -> !leavingAllowed || !row.isMouseTransparent())
                .map(RXFileUploadViewListTest::title).collect(Collectors.toList());
        assertEquals(upload.getItems().stream().map(RXFileItem::getName).collect(Collectors.toList()), staying);
    }

    private static void assertRowsAreAtRest(RXFileUploadView upload) {
        for (Node row : rows(upload)) {
            assertEquals(0.0, row.getTranslateX(), title(row));
            assertEquals(0.0, row.getTranslateY(), title(row));
            assertEquals(1.0, row.getOpacity(), title(row));
        }
    }

    private static void moveLastRowUpWithTheKeyboard(RXFileUploadView upload) {
        upload.setReorderable(true);
        Node list = upload.lookup(".file-list");
        Node row = rows(upload).get(rows(upload).size() - 1);
        Event.fireEvent(row, new MouseEvent(MouseEvent.MOUSE_PRESSED, 1.0, 1.0, 1.0, 1.0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, true, null));
        Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.UP, false, false, true, false));
    }

    private static void assertNoRowIsMissing(RXFileUploadView upload, String when) throws InterruptedException {
        for (int i = 0; i < 12; i++) {
            waitPulses(80L);
            runFx(() -> assertRowsInViewportAreVisible(upload, when));
        }
    }

    private static void assertRowsInViewportAreVisible(RXFileUploadView upload, String when) {
        ScrollPane pane = scrollPane(upload);
        Bounds viewport = pane.localToScene(pane.getLayoutBounds());
        for (Node row : rows(upload)) {
            if (row.localToScene(row.getLayoutBounds()).intersects(viewport)) {
                assertTrue(row.isVisible(), title(row) + " is missing " + when);
            }
        }
    }

    private static void assertVisibleRowsFitTheViewport(RXFileUploadView upload, String when)
            throws InterruptedException {
        runFx(() -> {
            assertRowsInViewportAreVisible(upload, when);
            ScrollPane pane = scrollPane(upload);
            Bounds viewport = pane.localToScene(pane.getLayoutBounds());
            for (Node row : rows(upload)) {
                Bounds bounds = row.localToScene(row.getLayoutBounds());
                double spare = 2.0 * bounds.getHeight();
                if (bounds.getMaxY() < viewport.getMinY() - spare || bounds.getMinY() > viewport.getMaxY() + spare) {
                    assertFalse(row.isVisible(), title(row) + " is drawn for nothing " + when);
                }
            }
        });
    }
}
