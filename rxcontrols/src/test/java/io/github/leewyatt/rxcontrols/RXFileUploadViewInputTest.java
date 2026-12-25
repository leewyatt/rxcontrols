package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileItem.State;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.collections.SetChangeListener;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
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
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for what the user does to {@link RXFileUploadView} with the mouse: dropping
 * files on it and on its drop target, and asking to remove a file. The drags
 * are built in memory. The file dialog and the clipboard are left out: a test
 * must not open the one or read the other.
 */
public class RXFileUploadViewInputTest {

    private static final PseudoClass DRAG_ACCEPT = PseudoClass.getPseudoClass("drag-accept");
    private static final PseudoClass DRAG_REJECT = PseudoClass.getPseudoClass("drag-reject");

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

    // ==================== Dropping on the control ====================

    @Test
    public void droppedFilesAreAddedAndTheDropIsCompleted() throws Exception {
        List<File> files = files("data.csv", "more.csv");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            FileDrag drag = FileDrag.copying(files);

            assertTrue(drag.over(dropArea(upload)));
            assertMarks(upload, true, false);
            assertTrue(drag.drop());
            assertMarks(upload, false, false);
            assertEquals(files, localFiles(upload));
        });
    }

    @Test
    public void filesThatCannotBeAddedAreTakenToSayWhy() throws Exception {
        List<File> files = files("notes.txt");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            upload.getAcceptedExtensions().add("csv");
            String prompt = promptText(upload);
            String accessibleText = dropArea(upload).getAccessibleText();
            String reason = Translations.format("RXFileUploadView.reasonType", ".csv");
            FileDrag drag = FileDrag.copying(files);

            assertTrue(drag.over(dropArea(upload)), "accepted, or the drop would never arrive");
            assertMarks(upload, false, true);
            assertEquals(reason, promptText(upload));
            assertEquals(accessibleText, dropArea(upload).getAccessibleText());

            assertFalse(drag.drop());
            assertMarks(upload, false, false);
            assertEquals(prompt, promptText(upload));
            assertEquals(List.of(), upload.getItems());
            assertEquals(Translations.format("RXFileUploadView.rejectedBecause", 1, reason),
                    ((Label) upload.lookup(".message")).getText());
        });
    }

    @Test
    public void theDropIsCompletedIfAtLeastOneFileWasAdded() throws Exception {
        List<File> files = files("notes.txt", "data.csv");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            upload.getAcceptedExtensions().add("csv");
            FileDrag drag = FileDrag.copying(files);

            drag.over(dropArea(upload));
            assertMarks(upload, true, false);
            assertTrue(drag.drop());
            assertEquals(files.subList(1, 2), localFiles(upload));
        });
    }

    @Test
    public void leavingRemovesTheMarks() throws Exception {
        List<File> files = files("one.csv", "two.csv");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            String prompt = promptText(upload);
            FileDrag drag = FileDrag.copying(files);

            drag.over(dropArea(upload));
            assertMarks(upload, true, false);
            drag.leave();
            assertMarks(upload, false, false);

            upload.setMaxFiles(1);
            String singlePrompt = promptText(upload);
            drag.over(dropArea(upload));
            assertMarks(upload, false, true);
            drag.leave();
            assertMarks(upload, false, false);
            assertEquals(singlePrompt, promptText(upload));
            assertFalse(prompt.equals(singlePrompt));
        });
    }

    @Test
    public void theFilesAreReadOnceWhileThePointerIsInside() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView());
            FileDrag drag = FileDrag.copying(files);

            drag.over(dropArea(upload));
            drag.over(upload);
            drag.over(dropArea(upload));
            assertEquals(1, drag.fileReads());

            drag.leave();
            drag.over(upload);
            assertEquals(2, drag.fileReads());
        });
    }

    @Test
    public void onlyFilesThatCanBeCopiedAreTaken() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            StackPane page = new StackPane(upload);
            laidOut(page);
            AtomicInteger reachedThePage = new AtomicInteger();
            page.addEventHandler(DragEvent.DRAG_OVER, event -> reachedThePage.incrementAndGet());

            FileDrag text = new FileDrag(null, TransferMode.COPY);
            assertFalse(text.over(dropArea(upload)));
            assertMarks(upload, false, false);
            text.leave();
            FileDrag moving = new FileDrag(files, TransferMode.MOVE);
            assertFalse(moving.over(dropArea(upload)));
            assertMarks(upload, false, false);
            assertFalse(moving.drop());
            assertEquals(List.of(), upload.getItems());
            assertEquals(2, reachedThePage.get());

            assertTrue(FileDrag.copying(files).over(dropArea(upload)));
            assertEquals(2, reachedThePage.get(), "what the control takes is consumed");
        });
    }

    // ==================== Drop target ====================

    @Test
    @Tag("ui")
    public void theDropTargetTakesFilesForTheControl() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            Label text = new Label("Report");
            VBox page = new VBox(text, upload);
            upload.setDropTarget(page);
            show(page);
            AtomicInteger events = new AtomicInteger();
            upload.setOnFilesChecked(event -> events.incrementAndGet());

            FileDrag drag = FileDrag.copying(files);
            assertTrue(drag.over(text));
            assertMarks(upload, true, false);
            assertTrue(drag.over(dropArea(upload)));
            assertMarks(upload, true, false);
            assertTrue(drag.over(text));
            assertMarks(upload, true, false);
            assertEquals(1, drag.fileReads(), "the pointer never left the page");
            assertTrue(drag.drop());
            assertMarks(upload, false, false);
            assertEquals(files, localFiles(upload));

            upload.getItems().clear();
            FileDrag onControl = FileDrag.copying(files);
            onControl.over(dropArea(upload));
            assertTrue(onControl.drop());
            assertEquals(2, events.get(), "one event for each drop, also inside the control");
            assertEquals(files, localFiles(upload));
        });
    }

    @Test
    @Tag("ui")
    public void theMarksStayWhileThePointerMovesBetweenTheControlAndItsTarget() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            Label text = new Label("Report");
            VBox page = new VBox(text, upload);
            upload.setDropTarget(page);
            show(page);
            FileDrag drag = FileDrag.copying(files);
            drag.over(text);
            List<Boolean> marks = new ArrayList<>();
            upload.getPseudoClassStates().addListener((SetChangeListener<PseudoClass>) change ->
                    marks.add(change.wasAdded()));

            drag.over(dropArea(upload));
            drag.over(text);
            assertEquals(List.of(), marks);
        });
    }

    @Test
    @Tag("ui")
    public void theControlAsItsOwnTargetTakesFilesOnce() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setDropTarget(upload);
            show(new StackPane(upload));
            AtomicInteger events = new AtomicInteger();
            upload.setOnFilesChecked(event -> events.incrementAndGet());

            FileDrag drag = FileDrag.copying(files);
            drag.over(dropArea(upload));
            assertTrue(drag.drop());
            assertEquals(1, events.get());
            upload.getItems().clear();

            upload.setDropTarget(null);
            assertTakes(upload, files, dropArea(upload), true);
        });
    }

    @Test
    @Tag("ui")
    public void aDisabledControlLeavesTheDropTargetAlone() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            Label text = new Label("Report");
            VBox page = new VBox(text, upload);
            StackPane window = new StackPane(page);
            upload.setDropTarget(page);
            show(window);
            AtomicInteger reachedTheWindow = new AtomicInteger();
            window.addEventHandler(DragEvent.DRAG_OVER, event -> reachedTheWindow.incrementAndGet());
            FileDrag drag = FileDrag.copying(files);

            upload.setDisable(true);
            assertFalse(drag.over(text));
            assertMarks(upload, false, false);
            assertEquals(1, reachedTheWindow.get());
            assertFalse(drag.drop());
            assertEquals(List.of(), upload.getItems());

            upload.setDisable(false);
            assertTrue(drag.over(text));
            assertMarks(upload, true, false);

            // Disabled while the files are over the page.
            upload.setDisable(true);
            assertFalse(drag.over(text));
            assertMarks(upload, false, false);
        });
    }

    @Test
    @Tag("ui")
    public void nodesThatAreNoTargetAnyMoreTakeNothing() throws Exception {
        List<File> files = files("data.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            Label first = new Label("First");
            Label second = new Label("Second");
            StackPane tab = new StackPane(upload);
            upload.setDropTarget(first);
            show(new VBox(first, second, tab));
            assertTakes(upload, files, first, true);

            FileDrag drag = FileDrag.copying(files);
            drag.over(first);
            upload.setDropTarget(second);
            assertMarks(upload, false, false);
            assertTakes(upload, files, first, false);
            assertTakes(upload, files, second, true);

            // Another page is shown instead of the one with the control.
            tab.setVisible(false);
            assertTakes(upload, files, second, false);
            tab.setVisible(true);
            assertTakes(upload, files, second, true);

            tab.getChildren().clear();
            assertTakes(upload, files, second, false);
            tab.getChildren().add(upload);
            assertTakes(upload, files, second, true);

            upload.setSkin(new OtherSkin(upload));
            AtomicInteger events = new AtomicInteger();
            upload.setOnFilesChecked(event -> events.incrementAndGet());
            assertTakes(upload, files, second, true);
            assertEquals(1, events.get(), "only the new skin takes files");

            upload.setSkin(null);
            assertTakes(upload, files, second, false);
            assertTakes(upload, files, upload, false);
        });
    }

    // ==================== Removing ====================

    @Test
    public void theRemoveButtonAsksFirst() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setAnimated(false);
            RXFileItem first = item("first.csv");
            RXFileItem second = item("second.csv");
            upload.getItems().addAll(List.of(first, second));
            StackPane page = new StackPane(upload);
            laidOut(page);
            List<RXFileItem> requested = new ArrayList<>();
            upload.setOnRemoveRequest(event -> {
                requested.add(event.getItem());
                event.consume();
            });

            removeButton(upload, 0).fire();
            assertEquals(List.of(first), requested);
            assertEquals(List.of(first, second), upload.getItems());

            // An ancestor sees a copy of the event and can keep the file too.
            upload.setOnRemoveRequest(null);
            page.addEventHandler(RXFileUploadEvent.REMOVE_REQUEST, event -> {
                if (event.getItem() == first) {
                    event.consume();
                }
            });
            removeButton(upload, 0).fire();
            assertEquals(List.of(first, second), upload.getItems());

            removeButton(upload, 1).fire();
            assertEquals(List.of(first), upload.getItems());
        });
    }

    @Test
    @Tag("ui")
    public void aRowThatIsFadingOutAsksNoMore() throws Exception {
        AtomicReference<RXFileUploadView> shown = new AtomicReference<>();
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setAnimationDuration(Duration.millis(900.0));
            upload.getItems().addAll(List.of(item("first.csv"), item("second.csv")));
            show(new StackPane(upload));
            shown.set(upload);
        });
        waitPulses(200L);
        runFx(() -> {
            RXFileUploadView upload = shown.get();
            AtomicInteger requests = new AtomicInteger();
            upload.setOnRemoveRequest(event -> requests.incrementAndGet());
            Button button = removeButton(upload, 0);

            button.fire();
            assertEquals(1, upload.getItems().size());
            assertTrue(button.getScene() != null, "the row is still fading out");
            button.fire();
            assertEquals(1, requests.get());
            assertEquals(1, upload.getItems().size());
        });
    }

    @Test
    public void removingAnUploadingFileCancelsItBeforeTheListChanges() throws Exception {
        List<File> files = files("one.csv", "two.csv", "three.csv");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setAnimated(false);
            upload.setMaxConcurrentUploads(2);
            List<CompletableFuture<Object>> attempts = new ArrayList<>();
            upload.setUploadHandler(run -> {
                CompletableFuture<Object> attempt = new CompletableFuture<>();
                attempts.add(attempt);
                return attempt;
            });
            laidOut(upload);
            // Changed at once on purpose: during a removal by the user this is safe,
            // because the control cancels the upload before it changes the list.
            upload.uploadingProperty().addListener((observable, before, uploading) -> {
                if (!uploading) {
                    upload.getItems().removeIf(item -> item.getState() == State.SUCCEEDED);
                }
            });
            upload.addFiles(files.subList(0, 2));
            attempts.get(0).complete("id-1");
            CompletableFuture<Void> outcome = upload.uploadAll().toCompletableFuture();

            removeButton(upload, 1).fire();
            assertTrue(attempts.get(1).isCancelled());
            assertEquals(List.of(), upload.getItems());
            assertTrue(outcome.isDone() && !outcome.isCompletedExceptionally(),
                    "the removed file is not one that failed to upload");

            // The control still hears of changes to its list.
            upload.addFiles(files.subList(2, 3));
            assertEquals(List.of(State.UPLOADING), upload.getItems().stream()
                    .map(RXFileItem::getState).collect(Collectors.toList()));
            assertEquals(3, attempts.size());
        });
    }

    // ==================== Helpers ====================

    /** Another skin class: the control ignores a second skin of the installed class. */
    private static final class OtherSkin extends RXFileUploadViewSkin {
        private OtherSkin(RXFileUploadView control) {
            super(control);
        }
    }

    private void show(Parent root) {
        stage = PulseTestSupport.show(root);
        root.applyCss();
        root.layout();
    }

    private static <T extends Parent> T laidOut(T root) {
        new Scene(root, 300.0, 300.0);
        root.applyCss();
        root.layout();
        return root;
    }

    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 1000L);
    }

    private List<File> files(String... names) throws IOException {
        List<File> files = new ArrayList<>();
        for (String name : names) {
            files.add(Files.write(directory.resolve(name), new byte[10]).toFile());
        }
        return files;
    }

    private static List<File> localFiles(RXFileUploadView upload) {
        return upload.getItems().stream().map(RXFileItem::getFile).collect(Collectors.toList());
    }

    private static Button dropArea(RXFileUploadView upload) {
        return (Button) upload.lookup(".drop-area");
    }

    private static String promptText(RXFileUploadView upload) {
        return ((Label) upload.lookup(".drop-area > .prompt > .label")).getText();
    }

    private static Button removeButton(RXFileUploadView upload, int index) {
        List<Node> buttons = new ArrayList<>(upload.lookupAll(".remove-button"));
        return (Button) buttons.get(index);
    }

    private static void assertMarks(RXFileUploadView upload, boolean accept, boolean reject) {
        assertEquals(accept, upload.getPseudoClassStates().contains(DRAG_ACCEPT), ":drag-accept");
        assertEquals(reject, upload.getPseudoClassStates().contains(DRAG_REJECT), ":drag-reject");
    }

    /** Drops files on a node, checks whether the control takes them, and empties its list. */
    private static void assertTakes(RXFileUploadView upload, List<File> files, Node node, boolean expected) {
        FileDrag drag = FileDrag.copying(files);
        assertEquals(expected, drag.over(node));
        assertMarks(upload, expected, false);
        assertEquals(expected, drag.drop());
        assertEquals(expected ? files : List.of(), localFiles(upload));
        upload.getItems().clear();
    }
}
