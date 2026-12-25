package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileUploadView.RejectionContext;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the texts an application gives an {@link RXFileUploadView}: when its
 * factories are asked, and what the control does with the answers.
 */
public class RXFileUploadViewContentTest {

    private static final PseudoClass DRAG_REJECT = PseudoClass.getPseudoClass("drag-reject");

    @TempDir
    Path directory;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Description ====================

    @Test
    public void theDescriptionIsTheTextOfTheApplicationOrElseTheBuiltInOne() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(2), 320.0);
            String builtIn = description(upload, 0).getText();
            RXFileItem item = upload.getItems().get(0);
            upload.setDescriptionTextFactory(file -> switch (file.getState()) {
                case READY -> null;
                case QUEUED -> "";
                default -> file.getState() + " " + file.getErrorMessage();
            });
            assertTexts(upload, builtIn, "file-0, " + builtIn);

            item.toQueued();
            assertTexts(upload, "", "file-0");
            item.toUploading();
            assertTexts(upload, "UPLOADING null", "file-0, UPLOADING null");
            item.toFailed(null, "No room");
            assertTexts(upload, "FAILED No room", "file-0, FAILED No room");

            upload.setDescriptionTextFactory(file -> "Other");
            assertTexts(upload, "Other", "file-0, Other");
            upload.setDescriptionTextFactory(null);
            assertTexts(upload, "No room", "file-0, 1.2 kB, No room");
        });
    }

    @Test
    public void theDescriptionOfTheApplicationFollowsTheProgress() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(1), 320.0);
            RXFileItem item = upload.getItems().get(0);
            item.toUploading();
            upload.setDescriptionTextFactory(file -> Math.round(file.getProgress() * 100.0) + " of 100");
            item.updateProgress(0.25);
            assertTexts(upload, "25 of 100", "file-0, 25 of 100");
            item.updateProgress(0.5);
            assertTexts(upload, "50 of 100", "file-0, 50 of 100");
        });
    }

    @Test
    public void aTextThatFailsDoesNotBreakTheListForGood() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(1);
            upload.setAnimated(false);
            upload.setDescriptionTextFactory(item -> item.getFile().getName());
            laidOut(upload, 320.0);
            RXFileItem attachment = RXFileItem.uploaded("on the server", 5L, null);
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler handler = thread.getUncaughtExceptionHandler();
            List<Throwable> errors = new ArrayList<>();
            thread.setUncaughtExceptionHandler((source, error) -> errors.add(error));
            try {
                upload.getItems().add(attachment);
                assertEquals(List.of(NullPointerException.class), errors.stream().map(Object::getClass).toList());
                upload.getItems().remove(attachment);
                upload.getItems().add(item("other"));
            } finally {
                thread.setUncaughtExceptionHandler(handler);
            }
            relayout(upload);
            assertEquals(1, errors.size());
            assertEquals(2, rows(upload).size());
        });
    }

    // ==================== Rejections ====================

    @Test
    public void theApplicationSaysWhyFilesWereNotAdded() throws Exception {
        List<File> files = files("a.txt", "b.png", "c.txt");
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView(), 320.0);
            upload.getAcceptedExtensions().add("txt");
            List<String> messages = messages(upload);
            List<RejectionContext> contexts = new ArrayList<>();
            upload.setRejectionTextFactory(context -> {
                contexts.add(context);
                return context.rejected().size() + " missing";
            });

            upload.addFiles(files.subList(0, 1));
            assertEquals(List.of(), contexts, "every file was added");
            upload.addFiles(files.subList(1, 3));
            assertEquals(List.of(new RejectionContext(List.of(new Rejection(files.get(1), Reason.TYPE)), false)),
                    contexts);
            assertEquals("1 missing", ((Label) upload.lookup(".message")).getText());

            upload.setRejectionTextFactory(context -> "");
            upload.addFiles(files.subList(1, 2));
            assertNull(upload.lookup(".message"));

            upload.setRejectionTextFactory(context -> null);
            upload.addFiles(files.subList(1, 2));
            String builtIn = Translations.format("RXFileUploadView.rejectedBecause", 1,
                    Translations.format("RXFileUploadView.reasonType", ".txt"));
            assertEquals(builtIn, ((Label) upload.lookup(".message")).getText());
            List<String> expected = new ArrayList<>();
            expected.add(null);
            expected.addAll(List.of("1 missing", "", builtIn));
            assertEquals(expected, messages);
        });
    }

    @Test
    public void foldersWithoutAFileGiveAnEmptyListOfRejections() throws Exception {
        File folder = Files.createDirectory(directory.resolve("empty")).toFile();
        List<RejectionContext> contexts = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = new RXFileUploadView();
            control.setFolderDropEnabled(true);
            control.setRejectionTextFactory(context -> {
                contexts.add(context);
                return "Nothing there";
            });
            control.addFiles(List.of(folder));
            return control;
        });
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (onFx(upload::isChecking)) {
            assertTrue(System.nanoTime() < deadline, "still checking");
            Thread.sleep(5L);
        }
        assertEquals(List.of(new RejectionContext(List.of(), false)), contexts);
    }

    @Test
    public void theApplicationSaysWhyDraggedFilesAreRefused() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(new RXFileUploadView(), 320.0);
            upload.setPromptText("Drop here");
            upload.getAcceptedExtensions().add("txt");
            List<File> files = List.of(new File("a.png"), new File("b.png"));
            List<RejectionContext> contexts = new ArrayList<>();
            upload.setRejectionTextFactory(context -> {
                contexts.add(context);
                return "Only texts";
            });
            Node dropArea = upload.lookup(".drop-area");

            FileDrag drag = FileDrag.copying(files);
            drag.over(dropArea);
            drag.over(dropArea);
            assertEquals("Only texts", prompt(upload));
            assertEquals(List.of(new RejectionContext(files.stream()
                    .map(file -> new Rejection(file, Reason.TYPE)).toList(), true)), contexts, "asked once");
            drag.leave();
            assertEquals("Drop here", prompt(upload));

            double width = upload.prefWidth(-1.0);
            upload.setRejectionTextFactory(context -> "");
            drag = FileDrag.copying(files);
            drag.over(dropArea);
            assertEquals("Drop here", prompt(upload));
            assertEquals(width, upload.prefWidth(-1.0));
            assertTrue(upload.getPseudoClassStates().contains(DRAG_REJECT));
            drag.leave();

            upload.setRejectionTextFactory(context -> null);
            FileDrag.copying(files).over(dropArea);
            assertEquals(Translations.format("RXFileUploadView.reasonType", ".txt"), prompt(upload));
        });
    }

    @Test
    public void theRejectionsCannotBeChanged() throws Exception {
        List<File> files = files("a.png");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getAcceptedExtensions().add("txt");
            upload.setRejectionTextFactory(context -> {
                assertThrows(UnsupportedOperationException.class, () -> context.rejected().clear());
                return null;
            });
            List<Integer> rejected = new ArrayList<>();
            upload.setOnFilesChecked(event -> rejected.add(event.getRejected().size()));
            upload.addFiles(files);
            assertEquals(List.of(1), rejected);
        });
    }

    @Test
    public void nothingIsAddedWhenTheTextOfTheApplicationFails() throws Exception {
        List<File> files = files("a.txt", "b.png");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getAcceptedExtensions().add("txt");
            upload.setRejectionTextFactory(context -> {
                throw new IllegalStateException("text");
            });
            assertThrows(IllegalStateException.class, () -> upload.addFiles(files));
            assertEquals(List.of(), upload.getItems());
            upload.setRejectionTextFactory(null);
            upload.addFiles(files);
            assertEquals(1, upload.getItems().size());
        });
    }

    // ==================== Helpers ====================

    private static RXFileUploadView withItems(int count) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setAutoUpload(false);
        for (int i = 0; i < count; i++) {
            upload.getItems().add(item("file-" + i));
        }
        return upload;
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 1200L);
    }

    private List<File> files(String... names) throws IOException {
        List<File> files = new ArrayList<>();
        for (String name : names) {
            files.add(Files.write(directory.resolve(name), new byte[10]).toFile());
        }
        return files;
    }

    private static List<String> messages(RXFileUploadView upload) {
        List<String> messages = new ArrayList<>();
        upload.addEventHandler(RXFileUploadEvent.FILES_CHECKED, event -> messages.add(event.getMessage()));
        return messages;
    }

    private static RXFileUploadView laidOut(RXFileUploadView upload, double width) {
        new Scene(new StackPane(upload), width, 480.0);
        relayout(upload);
        return upload;
    }

    private static void relayout(RXFileUploadView upload) {
        Parent root = upload.getScene().getRoot();
        root.applyCss();
        root.layout();
    }

    private static ScrollPane scrollPane(RXFileUploadView upload) {
        return (ScrollPane) upload.lookup(".file-list > .scroll-pane");
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return List.copyOf(((Parent) scrollPane(upload).getContent()).getChildrenUnmodifiable());
    }

    private static Label description(RXFileUploadView upload, int row) {
        return (Label) rows(upload).get(row).lookup(".description");
    }

    private static String prompt(RXFileUploadView upload) {
        return ((Label) upload.lookup(".drop-area > .prompt > .label")).getText();
    }

    private static void assertTexts(RXFileUploadView upload, String description, String accessibleText) {
        assertEquals(description, description(upload, 0).getText());
        assertEquals(accessibleText, rows(upload).get(0).getAccessibleText());
    }
}
