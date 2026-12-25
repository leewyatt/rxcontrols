package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileItem.State;
import io.github.leewyatt.rxcontrols.internal.feedback.RingIndicator;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Arc;
import javafx.scene.shape.Circle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the skin of {@link RXFileUploadView} without a window: its nodes and
 * pseudo-classes, what a row shows and offers in each state, the height of the
 * list, and replacing the skin.
 */
public class RXFileUploadViewSkinTest {

    private static final double EPSILON = 0.5;
    private static final PseudoClass HAS_DROP_CONTENT = PseudoClass.getPseudoClass("has-drop-content");

    @TempDir
    Path directory;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Structure ====================

    @Test
    public void theEmptyControlShowsOnlyTheDropArea() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());

            assertEquals(List.of("drop-area", "file-list"), upload.getChildrenUnmodifiable().stream()
                    .map(node -> node.getStyleClass().get(node.getStyleClass().size() - 1))
                    .collect(Collectors.toList()));
            assertEquals(List.of("drop-area"), dropArea(upload).getStyleClass());
            assertFalse(upload.lookup(".file-list").isManaged());
            assertFalse(upload.lookup(".file-list").isVisible());
            assertNotNull(upload.lookup(".drop-area > .prompt > .icon"));
        });
    }

    @Test
    public void thePromptFollowsTheLimitUntilItIsSet() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            assertPrompt(upload, Translations.text("RXFileUploadView.prompt"));

            upload.setMaxFiles(1);
            assertPrompt(upload, Translations.text("RXFileUploadView.promptSingle"));

            upload.setPromptText("Drop the data here");
            assertPrompt(upload, "Drop the data here");

            upload.setPromptText(null);
            assertPrompt(upload, Translations.text("RXFileUploadView.promptSingle"));
        });
    }

    @Test
    public void dropContentTakesThePlaceOfThePrompt() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            Circle picture = new Circle(20.0, Color.TEAL);

            upload.setDropContent(picture);
            assertSame(picture, dropArea(upload).getGraphic());
            assertTrue(upload.getPseudoClassStates().contains(HAS_DROP_CONTENT));

            upload.setDropContent(null);
            assertNull(picture.getParent());
            assertNotNull(upload.lookup(".drop-area > .prompt"));
            assertFalse(upload.getPseudoClassStates().contains(HAS_DROP_CONTENT));
        });
    }

    @Test
    public void theReasonStaysUntilTheNextAddition() throws Exception {
        File text = Files.write(directory.resolve("notes.txt"), new byte[10]).toFile();
        File data = Files.write(directory.resolve("data.csv"), new byte[10]).toFile();
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            upload.getAcceptedExtensions().add("csv");
            List<String> messages = new ArrayList<>();
            upload.setOnFilesChecked(event -> messages.add(event.getMessage()));
            assertNull(upload.lookup(".message"));

            upload.addFiles(List.of(text));
            assertEquals(messages.get(0), ((Label) upload.lookup(".message")).getText());
            upload.addFiles(List.of(text, text));
            assertEquals(messages.get(1), ((Label) upload.lookup(".message")).getText());

            upload.addFiles(List.of(data));
            assertNull(upload.lookup(".message"));
        });
    }

    @Test
    public void aReasonTheApplicationHidesTakesNoSpace() throws Exception {
        File text = Files.write(directory.resolve("notes.txt"), new byte[10]).toFile();
        File styles = Files.writeString(directory.resolve("app.css"),
                ".rx-file-upload-view > .message { visibility: hidden; }").toFile();
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            upload.getScene().getStylesheets().add(styles.toURI().toString());
            upload.getAcceptedExtensions().add("csv");
            double height = upload.prefHeight(300.0);

            for (int i = 0; i < 2; i++) {
                upload.addFiles(List.of(text));
                assertNotNull(upload.lookup(".message"));
                relayout(upload);
                assertFalse(upload.lookup(".message").isVisible());
                assertEquals(height, upload.prefHeight(300.0));
            }
        });
    }

    @Test
    public void textsThatComeAndGoKeepTheWidth() throws Exception {
        File text = Files.write(directory.resolve("notes.txt"), new byte[10]).toFile();
        runFx(() -> {
            for (List<String> extensions : List.of(List.of("csv"), List.of("png", "jpg", "jpeg", "gif", "webp"))) {
                for (int count : new int[] {0, 2}) {
                    RXFileUploadView upload = laidOut(withItems(count));
                    upload.getAcceptedExtensions().setAll(extensions);
                    double width = upload.prefWidth(-1.0);

                    FileDrag drag = FileDrag.copying(List.of(text));
                    drag.over(upload);
                    relayout(upload);
                    assertNotEquals(Translations.text("RXFileUploadView.prompt"),
                            ((Label) upload.lookup(".drop-area > .prompt > .label")).getText());
                    assertEquals(width, upload.prefWidth(-1.0), "the reason in the drop area");

                    drag.drop();
                    relayout(upload);
                    assertNotNull(upload.lookup(".message"));
                    assertEquals(width, upload.prefWidth(-1.0), "the reason below it");
                }
            }
        });
    }

    @Test
    public void aSmallDropContentLeavesRoomForTheReason() throws Exception {
        File text = Files.write(directory.resolve("notes.txt"), new byte[10]).toFile();
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            upload.setDropContent(new Circle(20.0, Color.TEAL));
            upload.setFileListVisible(false);
            upload.getAcceptedExtensions().add("csv");
            upload.addFiles(List.of(text));
            relayout(upload);
            assertTrue(upload.prefWidth(-1.0) >= ((Label) upload.lookup(".message")).prefWidth(-1.0));
        });
    }

    // ==================== Rows ====================

    @Test
    public void rowsFollowTheItemsAndAreReused() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(4));
            List<Node> before = rows(upload);
            assertEquals(names(upload), titles(upload));

            Collections.swap(before, 0, 3);
            upload.getItems().sort(Comparator.comparingInt(item -> switch (item.getName()) {
                case "file-3" -> 0;
                case "file-0" -> 3;
                default -> 1;
            }));
            assertEquals(List.of("file-3", "file-1", "file-2", "file-0"), titles(upload));
            assertEquals(before, rows(upload), "a new order keeps the rows");

            upload.getItems().add(1, item("added"));
            upload.getItems().remove(3);
            assertEquals(List.of("file-3", "added", "file-1", "file-0"), titles(upload));
            assertSame(before.get(0), rows(upload).get(0));
            assertSame(before.get(3), rows(upload).get(3));

            List<RXFileItem> mixed = new ArrayList<>(upload.getItems());
            Collections.reverse(mixed);
            mixed.remove(1);
            mixed.add(1, item("another"));
            upload.getItems().setAll(mixed);
            assertEquals(List.of("file-0", "another", "added", "file-3"), titles(upload));
            assertSame(before.get(0), rows(upload).get(3));

            upload.getItems().clear();
            assertEquals(List.of(), rows(upload));
            assertFalse(upload.lookup(".file-list").isManaged());
        });
    }

    @Test
    public void rowsFollowItemsThatAreSwappedOneAfterTheOther() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(4);
            upload.setAnimated(false);
            laidOut(upload);
            List<Throwable> errors = new ArrayList<>();
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler handler = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((source, error) -> errors.add(error));
            try {
                Collections.swap(upload.getItems(), 0, 2);
                assertEquals(List.of("file-2", "file-1", "file-0", "file-3"), titles(upload));
                Collections.reverse(upload.getItems());
                assertEquals(List.of("file-3", "file-0", "file-1", "file-2"), titles(upload));
                upload.getItems().add(item("added"));
                upload.getItems().remove(0);
                assertEquals(List.of("file-0", "file-1", "file-2", "added"), titles(upload));
            } finally {
                thread.setUncaughtExceptionHandler(handler);
            }
            assertEquals(List.of(), errors);
        });
    }

    @Test
    public void eachStateHasItsPseudoClassAndText() throws Exception {
        runFx(() -> {
            Fixture fixture = new Fixture(2);
            RXFileUploadView upload = fixture.upload;
            upload.setMaxConcurrentUploads(1);
            RXFileItem item = upload.getItems().get(1);
            assertRow(upload, 1, "ready", "1.2 kB", "file-1, 1.2 kB");

            upload.uploadAll();
            assertRow(upload, 1, "queued", details("stateQueued"), accessible("stateQueued"));

            fixture.futures.get(0).complete(null);
            assertRow(upload, 0, "succeeded", details("stateSucceeded"),
                    accessible("stateSucceeded").replace("file-1", "file-0"));
            assertRow(upload, 1, "uploading", details("stateUploading"), accessible("stateUploading"));

            upload.cancel(item);
            assertRow(upload, 1, "cancelled", details("stateCancelled"), accessible("stateCancelled"));

            upload.upload(item);
            fixture.futures.get(2).completeExceptionally(new IllegalStateException("not shown"));
            String failed = Translations.text("RXFileUploadView.stateFailed");
            assertRow(upload, 1, "failed", failed, accessible("stateFailed"));

            upload.setUploadHandler(run -> {
                run.fail("The file is too old");
                return new CompletableFuture<>();
            });
            upload.upload(item);
            assertRow(upload, 1, "failed", "The file is too old",
                    Translations.format("RXFileUploadView.itemText", "file-1", "1.2 kB", "The file is too old"));
        });
    }

    @Test
    public void aFileOfUnknownSizeShowsNoSize() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getItems().addAll(new RXFileItem(new File("unknown"), -1L),
                    RXFileItem.uploaded("stored", -1L, "id"));
            laidOut(upload);
            String uploaded = Translations.text("RXFileUploadView.stateSucceeded");
            assertRow(upload, 0, "ready", null, "unknown");
            assertRow(upload, 1, "succeeded", uploaded,
                    Translations.format("RXFileUploadView.itemTextShort", "stored", uploaded));
        });
    }

    @Test
    public void theActionButtonFitsTheState() throws Exception {
        runFx(() -> {
            Fixture fixture = new Fixture(2);
            RXFileUploadView upload = fixture.upload;
            upload.setMaxConcurrentUploads(1);
            AtomicInteger actions = new AtomicInteger();
            upload.addEventHandler(ActionEvent.ACTION, event -> actions.incrementAndGet());
            List<RXFileItem> items = List.copyOf(upload.getItems());

            assertAction(upload, 0, "icon", "upload");
            action(upload, 0).fire();
            action(upload, 1).fire();
            assertEquals(List.of(State.UPLOADING, State.QUEUED), states(items));
            assertAction(upload, 0, "indicator", "cancel");
            assertAction(upload, 1, "indicator", "cancel");

            action(upload, 1).fire();
            action(upload, 0).fire();
            assertEquals(List.of(State.CANCELLED, State.CANCELLED), states(items));
            assertAction(upload, 0, "icon", "retry");

            action(upload, 0).fire();
            assertEquals(State.UPLOADING, items.get(0).getState());
            fixture.futures.get(1).completeExceptionally(new IllegalStateException());
            assertAction(upload, 0, "icon", "retry");

            action(upload, 0).fire();
            fixture.futures.get(2).complete(null);
            assertEquals(State.SUCCEEDED, items.get(0).getState());
            assertFalse(action(upload, 0).isVisible() || action(upload, 0).isManaged());
            assertEquals(0, actions.get(), "the row keeps the action to itself");
            assertTrue(rows(upload).stream().allMatch(row -> row.lookup(".remove-button").isVisible()));
        });
    }

    @Test
    public void withoutAHandlerOnlyCancellingIsOffered() throws Exception {
        runFx(() -> {
            Fixture fixture = new Fixture(3);
            RXFileUploadView upload = fixture.upload;
            upload.setMaxConcurrentUploads(1);
            RXFileItem uploading = upload.getItems().get(0);
            upload.upload(uploading);
            upload.upload(upload.getItems().get(1));

            upload.setUploadHandler(null);
            assertAction(upload, 0, "indicator", "cancel");
            assertAction(upload, 1, "indicator", "cancel");
            assertFalse(action(upload, 2).isVisible());

            action(upload, 0).fire();
            assertEquals(State.CANCELLED, uploading.getState());
            assertFalse(action(upload, 0).isVisible(), "nothing can be retried");

            upload.setUploadHandler(run -> new CompletableFuture<>());
            assertAction(upload, 0, "icon", "retry");
            assertAction(upload, 2, "icon", "upload");
        });
    }

    @Test
    public void theRingHasAColorAndShowsTheProgress() throws Exception {
        runFx(() -> {
            Fixture fixture = new Fixture(1);
            fixture.upload.setAnimated(false);
            fixture.upload.uploadAll();
            relayout(fixture.upload);
            RingIndicator ring = (RingIndicator) action(fixture.upload, 0).getGraphic();
            assertNotNull(ring.paintProperty().get());
            assertEquals(action(fixture.upload, 0).getTextFill(), ring.paintProperty().get());
            assertFalse(ring.animatedProperty().get());
            assertTrue(ring.isStopMarkVisible());

            Arc arc = (Arc) ring.getChildrenUnmodifiable().get(1);
            assertEquals(-90.0, arc.getLength(), 1.0e-9, "a resting quarter while the progress is unknown");
            fixture.runs.get(0).updateProgress(0.4);
            assertEquals(-144.0, arc.getLength(), 1.0e-9);
        });
    }

    // ==================== Height of the list ====================

    @Test
    public void theListAsksForUpToFiveRowsAndNeedsOne() throws Exception {
        runFx(() -> {
            double one = listHeight(1);
            double two = listHeight(2);
            double row = two - one;
            assertTrue(row > 20.0, "rows have a height");
            assertEquals(one + 4 * row, listHeight(5), EPSILON);
            assertEquals(one + 4 * row, listHeight(9), EPSILON);

            RXFileUploadView upload = laidOut(withItems(9));
            Region list = (Region) upload.lookup(".file-list");
            assertEquals(one, list.minHeight(list.getWidth()), EPSILON);
        });
    }

    @Test
    public void aHiddenListTakesNoRoom() throws Exception {
        runFx(() -> {
            double empty = laidOut(new RXFileUploadView()).prefHeight(300.0);
            RXFileUploadView upload = laidOut(withItems(3));
            assertNotEquals(empty, upload.prefHeight(300.0), EPSILON);

            upload.setFileListVisible(false);
            assertFalse(upload.lookup(".file-list").isVisible() || upload.lookup(".file-list").isManaged());
            assertEquals(empty, upload.prefHeight(300.0), EPSILON);

            upload.setFileListVisible(true);
            assertTrue(upload.lookup(".file-list").isVisible() && upload.lookup(".file-list").isManaged());
        });
    }

    @Test
    public void aNarrowListShortensTheNamesAndKeepsTheButtons() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getItems().add(item("a-very-long-name-that-does-not-fit-into-a-narrow-control.xlsx"));
            upload.setUploadHandler(run -> new CompletableFuture<>());
            double preferred = laidOut(upload).prefWidth(-1.0);
            assertTrue(preferred < 400.0, "a long name does not widen the control: " + preferred);

            StackPane root = (StackPane) upload.getParent();
            root.resize(200.0, 400.0);
            root.layout();
            Node remove = upload.lookup(".remove-button");
            double right = upload.sceneToLocal(remove.localToScene(remove.getLayoutBounds())).getMaxX();
            assertTrue(right <= upload.getWidth(), "remove button ends at " + right + " of " + upload.getWidth());
        });
    }

    @Test
    public void aDisabledControlFadesOnce() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(8));
            upload.setDisable(true);
            relayout(upload);
            assertEquals(0.4, upload.getOpacity(), 0.01);
            assertTrue(upload.lookup(".scroll-bar:vertical").isVisible());
            for (Node node : upload.lookupAll("*")) {
                assertTrue(node == upload || node.getOpacity() == 1.0, "fades by itself: " + node);
            }
        });
    }

    @Test
    public void aDragOutlinesTheDropAreaWhateverTheValidationSays() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            for (String drag : List.of("drag-accept", "drag-reject")) {
                Paint expected = outline(upload, drag);
                for (String mark : List.of("rx-invalid", "rx-warning")) {
                    assertEquals(expected, outline(upload, drag, mark), drag + " with " + mark);
                }
            }
            assertNotEquals(outline(upload, "drag-accept"), outline(upload, "rx-invalid"));
        });
    }

    // ==================== Replacing the skin ====================

    @Test
    public void aNewSkinTakesOverWhileUploadsGoOn() throws Exception {
        runFx(() -> {
            Fixture fixture = new Fixture(3);
            RXFileUploadView upload = fixture.upload;
            Circle picture = new Circle(20.0, Color.TEAL);
            upload.setDropContent(picture);
            upload.uploadAll();
            List<Node> oldRows = rows(upload);
            Label oldDescription = (Label) oldRows.get(0).lookup(".description");
            String oldText = oldDescription.getText();

            upload.setSkin(new OtherSkin(upload));
            relayout(upload);
            assertEquals(2, upload.getChildrenUnmodifiable().size(), "no nodes of the old skin stay");
            assertSame(picture, dropArea(upload).getGraphic());
            assertEquals(names(upload), titles(upload));
            assertTrue(Collections.disjoint(oldRows, rows(upload)));
            assertRow(upload, 0, "uploading", details("stateUploading"), accessible("stateUploading")
                    .replace("file-1", "file-0"));

            fixture.futures.get(0).complete(null);
            assertRow(upload, 0, "succeeded", details("stateSucceeded"), accessible("stateSucceeded")
                    .replace("file-1", "file-0"));
            assertEquals(oldText, oldDescription.getText(), "an old row no longer listens");

            upload.setSkin(null);
            assertNull(picture.getParent());
            assertFalse(upload.getPseudoClassStates().contains(HAS_DROP_CONTENT));
            assertEquals(0, upload.getChildrenUnmodifiable().size());
            fixture.futures.get(1).complete(null);
            assertEquals(State.SUCCEEDED, upload.getItems().get(1).getState());
        });
    }

    @Test
    public void aSkinThatIsNotInstalledTouchesNothing() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(1);
            Circle picture = new Circle(20.0, Color.TEAL);
            upload.setDropContent(picture);
            RXFileUploadViewSkin skin = new RXFileUploadViewSkin(upload);
            assertNull(picture.getParent());
            assertEquals(0, upload.getChildrenUnmodifiable().size());

            skin.dispose();
            laidOut(upload);
            assertSame(picture, dropArea(upload).getGraphic());
        });
    }

    // An application can keep the items of a page that is gone, for example to save them.
    @Test
    public void keptItemsDoNotKeepTheControl() throws Exception {
        List<RXFileItem> items = List.of(item("file-0"), item("file-1"));
        List<WeakReference<Object>> dropped = new ArrayList<>();
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getItems().addAll(items);
            dropped.add(new WeakReference<>(laidOut(upload)));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20L);
        }
        assertNull(dropped.get(0).get());
        assertEquals("file-0", items.get(0).getName());
    }

    // ==================== Helpers ====================

    private static final class OtherSkin extends RXFileUploadViewSkin {
        private OtherSkin(RXFileUploadView control) {
            super(control);
        }
    }

    /** A laid out control whose handler returns futures. */
    private static final class Fixture {
        private final RXFileUploadView upload;
        private final List<RXFileUploadView.Run> runs = new ArrayList<>();
        private final List<CompletableFuture<Object>> futures = new ArrayList<>();

        private Fixture(int count) {
            upload = withItems(count);
            upload.setUploadHandler(run -> {
                CompletableFuture<Object> future = new CompletableFuture<>();
                runs.add(run);
                futures.add(future);
                return future;
            });
            laidOut(upload);
        }
    }

    private static RXFileUploadView withItems(int count) {
        RXFileUploadView upload = new RXFileUploadView();
        for (int i = 0; i < count; i++) {
            upload.getItems().add(item("file-" + i));
        }
        return upload;
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 1200L);
    }

    private static RXFileUploadView laidOut(RXFileUploadView upload) {
        new Scene(new StackPane(upload), 320.0, 480.0);
        relayout(upload);
        return upload;
    }

    private static void relayout(RXFileUploadView upload) {
        Parent root = upload.getScene().getRoot();
        root.applyCss();
        root.layout();
    }

    private static double listHeight(int count) {
        Region list = (Region) laidOut(withItems(count)).lookup(".file-list");
        return list.prefHeight(300.0);
    }

    private static Button dropArea(RXFileUploadView upload) {
        return (Button) upload.lookup(".drop-area");
    }

    private static Paint outline(RXFileUploadView upload, String... states) {
        for (String state : states) {
            upload.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), true);
        }
        relayout(upload);
        Paint outline = dropArea(upload).getBorder().getStrokes().get(0).getTopStroke();
        for (String state : states) {
            upload.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), false);
        }
        return outline;
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return new ArrayList<>(((Parent) upload.lookup(".container")).getChildrenUnmodifiable());
    }

    private static Button action(RXFileUploadView upload, int index) {
        return (Button) rows(upload).get(index).lookup(".action-button");
    }

    private static List<String> titles(RXFileUploadView upload) {
        return rows(upload).stream().map(row -> ((Label) row.lookup(".title")).getText())
                .collect(Collectors.toList());
    }

    private static List<String> names(RXFileUploadView upload) {
        return upload.getItems().stream().map(RXFileItem::getName).collect(Collectors.toList());
    }

    private static List<State> states(List<RXFileItem> items) {
        return items.stream().map(RXFileItem::getState).collect(Collectors.toList());
    }

    private static String details(String stateKey) {
        return Translations.format("RXFileUploadView.itemDetails", "1.2 kB",
                Translations.text("RXFileUploadView." + stateKey));
    }

    private static String accessible(String stateKey) {
        return Translations.format("RXFileUploadView.itemText", "file-1", "1.2 kB",
                Translations.text("RXFileUploadView." + stateKey));
    }

    private static void assertPrompt(RXFileUploadView upload, String text) {
        assertEquals(text, ((Label) upload.lookup(".drop-area > .prompt > .label")).getText());
        assertEquals(text, dropArea(upload).getAccessibleText());
    }

    private static void assertRow(RXFileUploadView upload, int index, String pseudoClass, String text,
                                  String accessibleText) {
        Node row = rows(upload).get(index);
        for (String name : List.of("ready", "queued", "uploading", "succeeded", "failed", "cancelled")) {
            assertEquals(name.equals(pseudoClass),
                    row.getPseudoClassStates().contains(PseudoClass.getPseudoClass(name)), name);
        }
        assertEquals(text, ((Label) row.lookup(".description")).getText());
        assertEquals(accessibleText, row.getAccessibleText());
    }

    private static void assertAction(RXFileUploadView upload, int index, String graphicStyleClass, String nameKey) {
        Button button = action(upload, index);
        assertTrue(button.isVisible() && button.isManaged());
        assertTrue(button.getGraphic().getStyleClass().contains(graphicStyleClass),
                () -> "graphic " + button.getGraphic().getStyleClass());
        assertEquals(Translations.text("RXFileUploadView." + nameKey), button.getAccessibleText());
    }
}
