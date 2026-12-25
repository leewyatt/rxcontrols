package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileUploadView.RejectionContext;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the texts and the row content an application gives an
 * {@link RXFileUploadView}: when its factories are asked, what the control does
 * with the answers, and how controls inside a row get along with the list.
 */
public class RXFileUploadViewContentTest {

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

    // ==================== Content of a row ====================

    @Test
    public void aRowKeepsItsContentUntilTheItemLeavesTheList() throws Exception {
        runFx(() -> {
            List<String> calls = new ArrayList<>();
            RXFileUploadView upload = withItems(3);
            upload.setAnimated(false);
            upload.setItemContentFactory(item -> {
                calls.add(item.getName());
                return item.getName().equals("file-1") ? null : new Label("own " + item.getName());
            });
            laidOut(upload, 320.0);
            assertEquals(List.of("file-0", "file-1", "file-2"), calls);
            Node own = content(upload, 0);
            assertEquals("own file-0", ((Label) own).getText());
            assertNull(rows(upload).get(0).lookup(".label-container"));
            assertNull(content(upload, 1));
            assertNotNull(rows(upload).get(1).lookup(".label-container > .title"));

            RXFileItem item = upload.getItems().get(0);
            item.toQueued();
            item.toUploading();
            item.updateProgress(0.5);
            upload.getItems().sort((a, b) -> b.getName().compareTo(a.getName()));
            relayout(upload);
            assertSame(own, content(upload, 2));
            assertEquals(3, calls.size());

            upload.getItems().remove(item);
            upload.getItems().add(item);
            relayout(upload);
            assertEquals(4, calls.size());
            assertNotSame(own, content(upload, 2));
        });
    }

    @Test
    public void aNewFactoryOrSkinReplacesTheContentAtOnce() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(1), 320.0);
            Label first = new Label("first");
            Label second = new Label("second");
            upload.setItemContentFactory(item -> first);
            assertSame(first, content(upload, 0));
            upload.setItemContentFactory(item -> second);
            assertSame(second, content(upload, 0));
            assertNull(first.getParent());
            upload.setItemContentFactory(null);
            assertNull(content(upload, 0));
            assertNull(second.getParent());
            assertEquals("file-0", ((Label) rows(upload).get(0).lookup(".label-container > .title")).getText());

            upload.setItemContentFactory(item -> second);
            upload.setAnimated(true);
            upload.setSkin(null);
            assertNull(second.getParent());
            upload.setSkin(new RXFileUploadViewSkin(upload));
            relayout(upload);
            assertSame(second, content(upload, 0));
        });
    }

    @Test
    public void wideContentGetsNarrowerAndLeavesTheButtonsInTheRow() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(2), 240.0);
            double width = upload.prefWidth(-1.0);
            upload.setItemContentFactory(item -> new Label("A text that is much too long for such a narrow list"));
            relayout(upload);
            Region row = (Region) rows(upload).get(0);
            Node remove = row.lookup(".remove-button");
            assertTrue(remove.getBoundsInParent().getMaxX() <= row.getWidth());
            assertTrue(content(upload, 0).getBoundsInParent().getMaxX() <= remove.getLayoutX());
            assertEquals(width, upload.prefWidth(-1.0));
        });
    }

    @Test
    public void contentOfTheApplicationFadesOnceWithADisabledControl() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = laidOut(withItems(1), 320.0);
            Label faint = new Label("faint");
            faint.setOpacity(0.6);
            HBox row = new HBox(new Label("name"), new Button("open"), new TextField());
            HBox drop = new HBox(new Label("drop"), new Button("choose"));
            upload.setItemContentFactory(item -> new HBox(row, faint));
            upload.setDropContent(drop);
            relayout(upload);
            upload.setDisable(true);
            relayout(upload);
            assertEquals(0.4, upload.getOpacity(), 0.01);
            for (HBox box : List.of(row, drop)) {
                for (Node node : box.getChildren()) {
                    assertEquals(1.0, node.getOpacity(), 0.01, node::toString);
                }
            }
            assertEquals(0.6, faint.getOpacity(), 0.01, "set by the application");
        });
    }

    // ==================== Controls in a row ====================

    @Test
    public void keysBelongToTheControlThatHasTheFocus() throws Exception {
        for (KeyCode code : List.of(KeyCode.ENTER, KeyCode.DELETE)) {
            runFx(() -> {
                List<String> uploads = new ArrayList<>();
                RXFileUploadView upload = withItems(2);
                upload.setUploadHandler(run -> {
                    uploads.add(run.getItem().getName());
                    return new CompletableFuture<>();
                });
                upload.setItemContentFactory(item -> new Button("open"));
                laidOut(upload, 320.0);
                Button button = (Button) content(upload, 1);
                click(button);
                assertSame(button, upload.getScene().getFocusOwner());
                key(upload, code);
                assertEquals(List.of(), uploads);
                assertEquals(2, upload.getItems().size());

                // Like the built-in buttons: the list has the focus, and the keys act on the row.
                button.setFocusTraversable(false);
                click(button);
                assertSame(upload.lookup(".file-list"), upload.getScene().getFocusOwner());
                key(upload, code);
                assertEquals(code == KeyCode.ENTER ? List.of("file-1") : List.of(), uploads);
                assertEquals(code == KeyCode.ENTER ? 2 : 1, upload.getItems().size());
            });
        }
    }

    @Test
    public void aClickIntoAFieldThatHasTheFocusDoesNotTakeItAway() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = withItems(2);
            upload.setItemContentFactory(item -> new TextField(item.getName()));
            laidOut(upload, 320.0);
            Node field = content(upload, 1);
            click(field);
            assertSame(field, upload.getScene().getFocusOwner());
            List<Node> owners = new ArrayList<>();
            upload.getScene().focusOwnerProperty().addListener((observable, old, value) -> owners.add(value));
            click(field);
            assertEquals(List.of(), owners);
        });
    }

    @Test
    public void onlyWhatDoesNotUseTheMouseItselfDragsTheRow() throws Exception {
        for (Node node : onFx(() -> List.of(new TextField("abc"), new Slider(), new Button("open"), new Label("name"),
                new ProgressBar(0.5)))) {
            runFx(() -> {
                RXFileUploadView upload = withItems(2);
                upload.setReorderable(true);
                upload.setItemContentFactory(item -> item.getName().equals("file-0") ? node : null);
                stage = PulseTestSupport.show(new StackPane(upload));
                relayout(upload);
                mouse(node, MouseEvent.MOUSE_PRESSED, 0.0);
                mouse(node, MouseEvent.MOUSE_DRAGGED, 20.0);
                boolean dragged = upload.lookup(".file-list > .ghost") != null;
                mouse(node, MouseEvent.MOUSE_RELEASED, 20.0);
                stage.hide();
                assertEquals(node instanceof Label || node instanceof ProgressBar, dragged, node::toString);
            });
        }
    }

    @Test
    public void scrollingLeavesTheFocusWhereItIs() throws Exception {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = withItems(40);
            control.setItemContentFactory(item -> new TextField(item.getName()));
            stage = PulseTestSupport.show(new StackPane(control));
            relayout(control);
            content(control, 0).requestFocus();
            return control;
        });
        waitPulses(100L);
        for (double value : new double[] {0.1, 0.5, 1.0}) {
            runFx(() -> scrollPane(upload).setVvalue(value));
            waitPulses(100L);
            runFx(() -> {
                assertSame(content(upload, 0), upload.getScene().getFocusOwner());
                assertEquals(value, scrollPane(upload).getVvalue(), 0.001);
                assertFalse(rows(upload).get(20).isVisible() && value != 0.5, "rows out of view stay invisible");
            });
        }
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

    /** The node of the application in a row, or {@code null}. */
    private static Node content(RXFileUploadView upload, int row) {
        StackPane slot = (StackPane) rows(upload).get(row).lookup(".content-slot");
        return slot == null ? null : slot.getChildren().get(0);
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

    private static void click(Node node) {
        mouse(node, MouseEvent.MOUSE_PRESSED, 0.0);
        mouse(node, MouseEvent.MOUSE_RELEASED, 0.0);
    }

    private static void mouse(Node node, EventType<MouseEvent> type, double dy) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        double x = bounds.getMinX() + 5.0;
        double y = bounds.getMinY() + 5.0 + dy;
        Event.fireEvent(node, new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1, false, false, false, false,
                true, false, false, false, false, dy == 0.0, null));
    }

    /** Presses a key the way a scene does it: whatever has the focus gets it. */
    private static void key(RXFileUploadView upload, KeyCode code) {
        Event.fireEvent(upload.getScene().getFocusOwner(),
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }
}
