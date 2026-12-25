package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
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
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the thumbnails of {@link RXFileUploadView}: which files get one, which
 * rows load, and that a picture that arrives late is not shown where it is no
 * longer wanted. The pictures are small bitmaps the test writes itself.
 *
 * <p>A picture is always delivered after the code that is running on the FX
 * thread, so what happens in the same block as the first layout happens while
 * it loads.</p>
 */
public class RXFileUploadViewThumbnailTest {

    private static final long TIMEOUT_MILLIS = 5000L;
    /** Long enough for a small picture that nobody waits for to arrive. */
    private static final long LATE_MILLIS = 400L;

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

    // ==================== Which files ====================

    @Test
    public void picturesReplaceTheIconAndOtherFilesKeepIt() throws Exception {
        List<File> files = List.of(picture("one.png"), picture("two.JPG"), picture("three.bmp"),
                picture("four.gif"), text("five.csv"), text("broken.png"));
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = new RXFileUploadView();
            created.getItems().addAll(files.stream().map(RXFileItem::new).toList());
            created.getItems().add(RXFileItem.uploaded("six.png", 100L, "id"));
            return laidOut(created);
        });

        waitFor(() -> thumbnailCount(upload) == 3);
        waitPulses(LATE_MILLIS);
        assertEquals(List.of(true, true, true, false, false, false, false), onFx(() -> thumbnails(upload)));
        assertEquals(List.of(false, false, false, true, true, true, true), onFx(() -> rows(upload).stream()
                .map(row -> row.lookup(".thumbnail > .icon").isVisible()).collect(Collectors.toList())));
    }

    @Test
    public void thePictureCoversItsBox() throws Exception {
        List<File> files = List.of(picture("wide.png"));
        RXFileUploadView upload = onFx(() -> laidOut(withFiles(files)));
        waitFor(() -> thumbnailCount(upload) == 1);
        runFx(() -> {
            upload.layout();
            StackPane box = (StackPane) upload.lookup(".thumbnail");
            ImageView view = (ImageView) box.lookup(".image-view");
            assertEquals(box.getWidth(), view.getFitWidth(), 0.01);
            assertEquals(box.getHeight(), view.getFitHeight(), 0.01);
            assertEquals(view.getViewport().getWidth(), view.getViewport().getHeight(), 0.01,
                    "cut to the shape of the box, not stretched");
            assertTrue(view.getImage().getWidth() <= Math.ceil(box.getWidth() * 2.0), "not loaded in full");
        });
    }

    @Test
    public void onlyRowsNearTheViewportLoad() throws Exception {
        List<File> files = pictures(40);
        RXFileUploadView upload = onFx(() -> laidOut(withFiles(files)));

        waitFor(() -> visibleRowsHaveThumbnails(upload));
        waitPulses(LATE_MILLIS);
        int first = onFx(() -> thumbnailCount(upload));
        assertTrue(first >= 5 && first < 12, "loaded at the top: " + first);
        assertFalse(onFx(() -> thumbnails(upload)).get(39));

        runFx(() -> {
            ((ScrollPane) upload.lookup(".scroll-pane")).setVvalue(1.0);
            upload.layout();
        });
        waitFor(() -> thumbnails(upload).get(39));
        assertFalse(onFx(() -> thumbnails(upload)).get(20), "scrolled past");
    }

    @Test
    public void aHiddenListLoadsNothingUntilItIsShown() throws Exception {
        List<File> files = pictures(2);
        RXFileUploadView upload = onFx(() -> laidOut(withFiles(files.subList(0, 1))));
        waitFor(() -> thumbnailCount(upload) == 1);

        runFx(() -> {
            upload.setFileListVisible(false);
            upload.getItems().add(new RXFileItem(files.get(1)));
            upload.applyCss();
            upload.layout();
        });
        waitPulses(LATE_MILLIS);
        assertEquals(List.of(true, false), onFx(() -> thumbnails(upload)));

        runFx(() -> {
            upload.setFileListVisible(true);
            upload.applyCss();
            upload.layout();
        });
        waitFor(() -> thumbnailCount(upload) == 2);
    }

    // ==================== Late pictures ====================

    @Test
    public void hidingTheThumbnailsKeepsLatePicturesOut() throws Exception {
        List<File> files = pictures(4);
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = withFiles(files);
            created.setThumbnailsVisible(false);
            return laidOut(created);
        });
        waitPulses(LATE_MILLIS);
        assertEquals(0, onFx(() -> thumbnailCount(upload)));

        runFx(() -> {
            upload.setThumbnailsVisible(true);
            upload.setThumbnailsVisible(false);
        });
        waitPulses(LATE_MILLIS);
        assertEquals(0, onFx(() -> thumbnailCount(upload)), "they were loading when the switch went off");

        // The abandoned loads have given their places back.
        runFx(() -> upload.setThumbnailsVisible(true));
        waitFor(() -> thumbnailCount(upload) == 4);

        runFx(() -> upload.setThumbnailsVisible(false));
        assertEquals(0, onFx(() -> thumbnailCount(upload)));
        assertTrue(onFx(() -> upload.lookup(".thumbnail > .icon").isVisible()));
    }

    @Test
    public void aRowOfAnItemThatCameBackLoadsItsOwnPicture() throws Exception {
        List<File> files = pictures(1);
        Node[] firstRow = new Node[1];
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = laidOut(withFiles(files));
            firstRow[0] = rows(created).get(0);
            RXFileItem item = created.getItems().remove(0);
            created.getItems().add(item);
            created.applyCss();
            created.layout();
            return created;
        });

        waitFor(() -> thumbnailCount(upload) == 1);
        assertNotSame(firstRow[0], onFx(() -> rows(upload).get(0)));
        assertFalse(onFx(() -> hasThumbnail(firstRow[0])));
    }

    @Test
    public void aReplacedSkinShowsNoLatePictureAndTheNewOneLoadsItsOwn() throws Exception {
        List<File> files = pictures(3);
        List<Node> oldRows = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = laidOut(withFiles(files));
            oldRows.addAll(rows(created));
            created.setSkin(new OtherSkin(created));
            created.applyCss();
            created.layout();
            return created;
        });

        waitFor(() -> thumbnailCount(upload) == 3);
        assertEquals(3, oldRows.size());
        assertFalse(onFx(() -> oldRows.stream().anyMatch(RXFileUploadViewThumbnailTest::hasThumbnail)));
    }

    // ==================== Fade ====================

    @Test
    @Tag("ui")
    public void aThumbnailFadesInUntilTheAnimationIsSwitchedOff() throws Exception {
        List<File> files = pictures(1);
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView created = withFiles(files);
            created.setAnimationDuration(Duration.seconds(4.0));
            stage = PulseTestSupport.show(new StackPane(created));
            return created;
        });
        waitFor(() -> thumbnailCount(upload) == 1);
        waitPulses(100L);
        double opacity = onFx(() -> upload.lookup(".image-view").getOpacity());
        assertTrue(opacity < 0.9, "opacity while fading in: " + opacity);

        runFx(() -> {
            upload.setAnimated(false);
            assertEquals(1.0, upload.lookup(".image-view").getOpacity());
        });
        waitPulses(100L);
        assertEquals(1.0, onFx(() -> upload.lookup(".image-view").getOpacity()));
    }

    // ==================== Helpers ====================

    /** Another skin class: the control ignores a second skin of the installed class. */
    private static final class OtherSkin extends RXFileUploadViewSkin {
        private OtherSkin(RXFileUploadView control) {
            super(control);
        }
    }

    private static RXFileUploadView withFiles(List<File> files) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.getItems().addAll(files.stream().map(RXFileItem::new).toList());
        return upload;
    }

    private static RXFileUploadView laidOut(RXFileUploadView upload) {
        new Scene(upload, 300.0, 400.0);
        upload.applyCss();
        upload.layout();
        return upload;
    }

    private static List<Node> rows(RXFileUploadView upload) {
        return ((StackPane) upload.lookup(".file-list")).lookupAll(".item").stream().collect(Collectors.toList());
    }

    private static boolean hasThumbnail(Node row) {
        return row.lookup(".image-view") instanceof ImageView view && view.getImage() != null;
    }

    private static List<Boolean> thumbnails(RXFileUploadView upload) {
        return rows(upload).stream().map(RXFileUploadViewThumbnailTest::hasThumbnail).collect(Collectors.toList());
    }

    private static int thumbnailCount(RXFileUploadView upload) {
        return (int) thumbnails(upload).stream().filter(shown -> shown).count();
    }

    private static boolean visibleRowsHaveThumbnails(RXFileUploadView upload) {
        return rows(upload).stream().filter(Node::isVisible).allMatch(RXFileUploadViewThumbnailTest::hasThumbnail);
    }

    private static void waitFor(Callable<Boolean> condition) throws InterruptedException {
        long end = System.nanoTime() + TIMEOUT_MILLIS * 1_000_000L;
        while (!onFx(condition)) {
            assertTrue(System.nanoTime() < end, "nothing arrived in time");
            Thread.sleep(20L);
        }
    }

    private List<File> pictures(int count) throws IOException {
        return IntStream.range(0, count).mapToObj(index -> picture("photo-" + index + ".png"))
                .collect(Collectors.toList());
    }

    private File text(String name) throws IOException {
        return Files.writeString(directory.resolve(name), "a,b,c", StandardCharsets.UTF_8).toFile();
    }

    /** Writes a small bitmap, twice as wide as high. JavaFX tells the format from the content. */
    private File picture(String name) {
        int width = 240;
        int height = 120;
        int headerSize = 54;
        ByteBuffer bytes = ByteBuffer.allocate(headerSize + width * height * 3).order(ByteOrder.LITTLE_ENDIAN);
        bytes.put((byte) 'B').put((byte) 'M').putInt(bytes.capacity()).putInt(0).putInt(headerSize);
        bytes.putInt(40).putInt(width).putInt(height).putShort((short) 1).putShort((short) 24);
        bytes.putInt(0).putInt(width * height * 3).putInt(2835).putInt(2835).putInt(0).putInt(0);
        while (bytes.hasRemaining()) {
            bytes.put((byte) 0xC0).put((byte) 0x80).put((byte) 0x20);
        }
        try {
            return Files.write(directory.resolve(name), bytes.array()).toFile();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
