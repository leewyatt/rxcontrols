package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ListChangeListener;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXFileUploadView} without a skin and without uploads: defaults,
 * CSS metadata, what an addition of files does to the list and tells in its
 * event, the single-file mode, and the veto of a removal.
 */
public class RXFileUploadViewTest {

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SINGLE = PseudoClass.getPseudoClass("single");
    private static final PseudoClass FULL = PseudoClass.getPseudoClass("full");

    @TempDir
    Path directory;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Defaults ====================

    @Test
    public void defaults() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            assertTrue(upload.getStyleClass().contains("rx-file-upload-view"));
            assertFalse(upload.isFocusTraversable());
            assertTrue(upload.getItems().isEmpty());
            assertEquals(0, upload.getMaxFiles());
            assertEquals(0L, upload.getMaxFileSize());
            assertTrue(upload.getAcceptedExtensions().isEmpty());
            assertEquals("Accepted files", upload.getExtensionFilterDescription());
            assertNull(upload.getDropContent());
            assertNull(upload.getDropTarget());
            assertNull(upload.getPromptText());
            assertTrue(upload.isFileListVisible());
            assertTrue(upload.isThumbnailsVisible());
            assertFalse(upload.isReorderable());
            assertTrue(upload.isAnimated());
            assertEquals(Duration.millis(200.0), upload.getAnimationDuration());
            assertNull(upload.getOnFilesChecked());
            assertNull(upload.getOnRemoveRequest());
            assertEquals(Set.of(EMPTY), upload.getPseudoClassStates());
        });
    }

    @Test
    public void cssMetaDataListsTheStyleablePropertiesAndHonorsBindings() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            Set<String> names = new HashSet<>();
            for (CssMetaData<? extends Styleable, ?> meta : RXFileUploadView.getClassCssMetaData()) {
                names.add(meta.getProperty());
            }
            assertTrue(names.containsAll(List.of("-rx-file-list-visible", "-rx-thumbnails-visible",
                    "-fx-animated", "-rx-animation-duration")), names.toString());

            upload.setStyle("-rx-file-list-visible: false; -rx-thumbnails-visible: false; -fx-animated: false;"
                    + " -rx-animation-duration: 90ms;");
            upload.thumbnailsVisibleProperty().bind(new SimpleBooleanProperty(true));
            StackPane root = new StackPane(upload);
            new Scene(root);
            root.applyCss();
            assertFalse(upload.isFileListVisible());
            assertTrue(upload.isThumbnailsVisible(), "a bound property is not set from CSS");
            assertFalse(upload.isAnimated());
            assertEquals(Duration.millis(90.0), upload.getAnimationDuration());
        });
    }

    @Test
    public void pseudoClassesFollowTheListAndTheLimit() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setMaxFiles(2);
            upload.getItems().add(RXFileItem.uploaded("a.txt", 1L, null));
            assertEquals(Set.of(), upload.getPseudoClassStates());
            upload.getItems().add(RXFileItem.uploaded("b.txt", 1L, null));
            assertEquals(Set.of(FULL), upload.getPseudoClassStates());
            upload.setMaxFiles(1);
            assertEquals(Set.of(SINGLE), upload.getPseudoClassStates());
            upload.getItems().clear();
            assertEquals(Set.of(SINGLE, EMPTY), upload.getPseudoClassStates());
            upload.setMaxFiles(-1);
            assertEquals(Set.of(EMPTY), upload.getPseudoClassStates());
        });
    }

    // ==================== Adding files ====================

    @Test
    public void acceptedFilesAreAddedTogetherBeforeTheEvent() throws Exception {
        File a = file("a.txt", 10L);
        File b = file("b.txt", 20L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            List<String> log = new ArrayList<>();
            upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
                while (change.next()) {
                    log.add("added " + change.getAddedSize());
                }
            });
            upload.setOnFilesChecked(event -> {
                log.add("event");
                assertEquals(upload.getItems(), event.getAccepted());
                assertTrue(event.getRejected().isEmpty());
                assertNull(event.getMessage());
                assertNull(event.getItem());
            });
            upload.addFiles(List.of(a, b));
            assertEquals(List.of("added 2", "event"), log);
            assertEquals(List.of(a, b), files(upload));
            assertEquals(10L, upload.getItems().get(0).getSize());
            assertEquals(RXFileItem.State.READY, upload.getItems().get(0).getState());
        });
    }

    @Test
    public void nothingHappensForAnEmptyListAndNullIsRejected() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            List<RXFileUploadEvent> events = record(upload);
            upload.addFiles(List.of());
            assertTrue(events.isEmpty());
            assertThrows(NullPointerException.class, () -> upload.addFiles(null));
        });
    }

    @Test
    public void methodsMustRunOnTheFxThread() throws Exception {
        RXFileUploadView upload = PulseTestSupport.onFx(RXFileUploadView::new);
        assertThrows(IllegalStateException.class, () -> upload.addFiles(List.of()));
    }

    @Test
    public void eachReasonIsReportedWithItsText() throws Exception {
        File folder = Files.createDirectory(directory.resolve("folder")).toFile();
        File text = file("a.txt", 10L);
        File large = file("large.csv", 5_000_001L);
        File missing = directory.resolve("missing.csv").toFile();
        File first = file("first.csv", 1L);
        File second = file("second.csv", 1L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getAcceptedExtensions().setAll("csv", "*.TSV");
            upload.setMaxFileSize(5_000_000L);
            List<RXFileUploadEvent> events = record(upload);

            upload.addFiles(List.of(folder));
            assertRejected(events, folder, Reason.DIRECTORY, "1 file was not added. Folders are not accepted");
            upload.addFiles(List.of(text));
            assertRejected(events, text, Reason.TYPE, "1 file was not added. Only .csv, .tsv files are accepted");
            upload.addFiles(List.of(missing));
            assertRejected(events, missing, Reason.UNREADABLE, "1 file was not added. Cannot be read");
            upload.addFiles(List.of(large));
            assertRejected(events, large, Reason.SIZE, "1 file was not added. Files can be up to 5 MB");
            assertTrue(upload.getItems().isEmpty());

            upload.addFiles(List.of(first));
            events.clear();
            upload.addFiles(List.of(first));
            assertRejected(events, first, Reason.DUPLICATE, "1 file was not added. Already in the list");
            upload.getItems().add(RXFileItem.uploaded("saved.csv", 1L, null));
            upload.setMaxFiles(2);
            upload.addFiles(List.of(second));
            assertRejected(events, second, Reason.COUNT, "1 file was not added. At most 2 files");
            assertEquals(2, upload.getItems().size(), "the item without a local file takes a place");
        });
    }

    @Test
    public void oneEventCarriesAcceptedAndRejectedFiles() throws Exception {
        File a = file("a.csv", 1L);
        File text = file("a.txt", 1L);
        File b = file("b.csv", 1L);
        File c = file("c.csv", 1L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getAcceptedExtensions().add("csv");
            upload.setMaxFiles(2);
            List<RXFileUploadEvent> events = record(upload);
            upload.addFiles(List.of(a, text, b, c));
            assertEquals(1, events.size());
            RXFileUploadEvent event = events.get(0);
            assertSame(upload, event.getSource());
            assertEquals(List.of(a, b), files(upload));
            assertEquals(upload.getItems(), event.getAccepted());
            assertEquals(List.of(new Rejection(text, Reason.TYPE), new Rejection(c, Reason.COUNT)),
                    event.getRejected());
            assertEquals("2 files were not added", event.getMessage());
            assertThrows(UnsupportedOperationException.class, () -> event.getAccepted().clear());
            assertThrows(UnsupportedOperationException.class, () -> event.getRejected().clear());
        });
    }

    @Test
    public void itemsWrittenByTheApplicationAreNotChecked() throws Exception {
        File text = file("a.txt", 10L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getAcceptedExtensions().add("csv");
            upload.setMaxFiles(2);
            List<RXFileUploadEvent> events = record(upload);
            upload.getItems().addAll(new RXFileItem(text), new RXFileItem(text), new RXFileItem(text));
            assertEquals(3, upload.getItems().size());
            assertTrue(events.isEmpty());
        });
    }

    // ==================== Single-file mode ====================

    @Test
    public void severalFilesInSingleModeAddNone() throws Exception {
        File a = file("a.txt", 1L);
        File b = file("b.txt", 1L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setMaxFiles(1);
            RXFileItem saved = RXFileItem.uploaded("saved.txt", 1L, null);
            upload.getItems().add(saved);
            List<RXFileUploadEvent> events = record(upload);
            upload.addFiles(List.of(a, b));
            assertEquals(List.of(saved), upload.getItems());
            assertEquals(List.of(new Rejection(a, Reason.COUNT), new Rejection(b, Reason.COUNT)),
                    events.get(0).getRejected());
            assertEquals("2 files were not added. At most 1 file", events.get(0).getMessage());
        });
    }

    @Test
    public void aNewFileReplacesTheOldOneWithoutARemoveRequest() throws Exception {
        File a = file("a.txt", 1L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setMaxFiles(1);
            List<RXFileUploadEvent> events = record(upload);
            upload.addFiles(List.of(a));
            RXFileItem first = upload.getItems().get(0);

            List<List<RXFileItem>> removed = new ArrayList<>();
            upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
                while (change.next()) {
                    removed.add(List.copyOf(change.getRemoved()));
                }
            });
            upload.addFiles(List.of(a));
            assertEquals(1, upload.getItems().size());
            assertNotSame(first, upload.getItems().get(0), "the same path again is a replacement too");
            assertEquals(List.of(List.of(first)), removed, "one change");
            assertEquals(2, events.size());
            assertTrue(events.stream().allMatch(e -> e.getEventType() == RXFileUploadEvent.FILES_CHECKED));
        });
    }

    @Test
    public void aNewFileReplacesEveryItemInSingleMode() throws Exception {
        File a = file("a.txt", 1L);
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.getItems().addAll(RXFileItem.uploaded("one.txt", 1L, null),
                    RXFileItem.uploaded("two.txt", 1L, null));
            upload.setMaxFiles(1);
            upload.addFiles(List.of(a));
            assertEquals(List.of(a), files(upload));
        });
    }

    // ==================== Events ====================

    @Test
    public void aRemoveRequestCanBeVetoedOnTheControlAndOnAParent() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            StackPane parent = new StackPane(upload);
            RXFileItem item = RXFileItem.uploaded("a.txt", 1L, null);

            RXFileUploadEvent ignored = new RXFileUploadEvent(upload, item);
            upload.fireEvent(ignored);
            assertFalse(ignored.isConsumed());
            assertSame(item, ignored.getItem());
            assertTrue(ignored.getAccepted().isEmpty());

            upload.setOnRemoveRequest(RXFileUploadEvent::consume);
            RXFileUploadEvent onControl = new RXFileUploadEvent(upload, item);
            upload.fireEvent(onControl);
            assertTrue(onControl.isConsumed());

            upload.setOnRemoveRequest(null);
            parent.addEventHandler(RXFileUploadEvent.REMOVE_REQUEST, RXFileUploadEvent::consume);
            RXFileUploadEvent onParent = new RXFileUploadEvent(upload, item);
            upload.fireEvent(onParent);
            assertTrue(onParent.isConsumed(), "the parent's copy shares the veto");
        });
    }

    // ==================== Helpers ====================

    private static List<RXFileUploadEvent> record(RXFileUploadView upload) {
        List<RXFileUploadEvent> events = new ArrayList<>();
        upload.addEventHandler(RXFileUploadEvent.ANY, events::add);
        return events;
    }

    private static void assertRejected(List<RXFileUploadEvent> events, File file, Reason reason, String message) {
        assertEquals(1, events.size());
        assertTrue(events.get(0).getAccepted().isEmpty());
        assertEquals(List.of(new Rejection(file, reason)), events.get(0).getRejected());
        assertEquals(message, events.get(0).getMessage());
        events.clear();
    }

    private static List<File> files(RXFileUploadView upload) {
        return upload.getItems().stream().map(RXFileItem::getFile).collect(Collectors.toList());
    }

    // A file of the given length without content.
    private File file(String name, long size) throws IOException {
        File file = directory.resolve(name).toFile();
        try (RandomAccessFile access = new RandomAccessFile(file, "rw")) {
            access.setLength(size);
        }
        return file;
    }
}
