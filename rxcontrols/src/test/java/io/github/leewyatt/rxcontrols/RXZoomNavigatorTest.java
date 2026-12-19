package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the navigator in a corner overlay and checks the actual thumbnail pixels. */
class RXZoomNavigatorTest {

    private static final double EPSILON = 1e-5;

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static final class MapView {
        final RXZoomPane pane = new RXZoomPane();
        final RXZoomNavigator map = new RXZoomNavigator(pane);
        final StackPane root = new StackPane(pane, map);
        final Region container;
        final Region frame;
        final ImageView preview;

        MapView(Node content) {
            StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
            pane.setContent(content);
            new Scene(root, 800, 600);
            layout();
            container = (Region) map.lookup(".container");
            frame = (Region) map.lookup(".frame");
            preview = (ImageView) map.lookup(".preview");
        }

        void layout() {
            root.applyCss();
            root.layout();
        }

        void mouse(EventType<MouseEvent> type, double x, double y) {
            Point2D p = container.localToScene(x, y);
            container.fireEvent(new MouseEvent(type, p.getX(), p.getY(), p.getX(), p.getY(),
                    MouseButton.PRIMARY, 1, false, false, false, false, type != MouseEvent.MOUSE_RELEASED,
                    false, false, false, false, false, new PickResult(container, p.getX(), p.getY())));
        }

        void frame(double x, double y, double width, double height) {
            assertEquals(x, frame.getLayoutX(), EPSILON);
            assertEquals(y, frame.getLayoutY(), EPSILON);
            assertEquals(width, frame.getWidth(), EPSILON);
            assertEquals(height, frame.getHeight(), EPSILON);
        }
    }

    @Test
    void cornerMapTracksZoomAndOffCenterGrabWithoutJumping() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 900));
            assertEquals(PreviewMode.OUTLINE, v.map.getPreviewMode());
            assertNull(v.preview.getImage());
            assertEquals(620, v.map.getLayoutX());
            assertEquals(480, v.map.getLayoutY());
            v.frame(0, 9.375, 180, 101.25);
            v.pane.zoomTo(1, new Point2D(560, 210));
            v.frame(63, 16.125, 90, 67.5);
            v.pane.centerOn(new Point2D(880, 400));
            v.mouse(MouseEvent.MOUSE_PRESSED, 66, 28.625);
            v.frame(54, 20.625, 90, 67.5);
            v.mouse(MouseEvent.MOUSE_DRAGGED, 84, 37.625);
            v.frame(72, 29.625, 90, 67.5);
            assertEquals(new Point2D(1040, 480), v.pane.getView().center());
            v.mouse(MouseEvent.MOUSE_RELEASED, 84, 37.625);
            v.root.resize(600, 600);
            v.layout();
            v.frame(83.25, 29.625, 67.5, 67.5);
            v.mouse(MouseEvent.MOUSE_PRESSED, 4, 4);
            v.frame(83.25, 29.625, 67.5, 67.5);
            v.mouse(MouseEvent.MOUSE_PRESSED, 5, 10);
            v.frame(0, 9.375, 67.5, 67.5);
        });
    }

    @Test
    void draggingOnlyMovesTheAxisThatOverflows() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 400));
            v.pane.zoomTo(1);
            v.frame(45, 37.5, 90, 45);
            v.mouse(MouseEvent.MOUSE_PRESSED, 90, 60);
            v.mouse(MouseEvent.MOUSE_DRAGGED, 108, 75);
            assertEquals(new Point2D(960, 200), v.pane.getView().center());
            v.frame(63, 37.5, 90, 45);
        });
    }

    @Test
    void tinyFrameHasALargerGrabAreaAndReversesAtTheBoundary() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(16000, 9000));
            v.pane.zoomTo(RXZoomPane.MAX_ZOOM);
            v.mouse(MouseEvent.MOUSE_PRESSED, 95, 60);
            v.frame(89.4375, 59.578125, 1.125, 0.84375);
            v.mouse(MouseEvent.MOUSE_DRAGGED, -20, 60);
            v.frame(0, 59.578125, 1.125, 0.84375);
            v.mouse(MouseEvent.MOUSE_DRAGGED, -19, 60);
            v.frame(1, 59.578125, 1.125, 0.84375);
        });
    }

    @Test
    void emptyAndReconnectedMapsStopRespondingToTheOldView() throws Exception {
        runFx(() -> {
            MapView v = new MapView(null);
            assertFalse(v.container.isVisible());
            assertFalse(v.map.contains(30, 30));
            v.pane.setContent(new Rectangle(1600, 900));
            v.layout();
            assertTrue(v.container.isVisible());
            v.map.setZoomPane(null);
            assertFalse(v.container.isVisible());
            v.pane.zoomIn();
            assertFalse(v.container.isVisible());
            v.map.setZoomPane(v.pane);
            assertTrue(v.container.isVisible());
            v.map.setSkin(null);
            assertNull(v.container.getParent());
        });
    }

    @Test
    void snapshotCoversTheWholeNodeAndStaysFrozenUntilRefresh() throws Exception {
        Rectangle left = new Rectangle(-200, -100, 800, 900);
        left.setFill(Color.RED);
        Rectangle right = new Rectangle(600, -100, 800, 900);
        right.setFill(Color.BLUE);
        MapView v = onFx(() -> {
            Group picture = new Group(left, right);
            picture.setTranslateX(30);
            picture.setTranslateY(20);
            picture.setLayoutX(7);
            return new MapView(picture);
        });
        Stage window = onFx(() -> {
            Stage stage = new Stage();
            stage.setScene(v.root.getScene());
            stage.show();
            v.pane.zoomTo(2);
            v.map.setPreviewMode(PreviewMode.SNAPSHOT);
            v.layout();
            v.pane.zoomTo(4);
            return stage;
        });
        try {
            Image first = awaitPreview(v.preview, null);
            runFx(() -> {
                assertEquals(180, first.getWidth());
                assertEquals(102, first.getHeight());
                assertEquals(Color.RED, first.getPixelReader().getColor(20, 50));
                assertEquals(Color.BLUE, first.getPixelReader().getColor(160, 50));
                left.setFill(Color.LIME);
                v.pane.fitToViewport();
                v.pane.zoomIn();
                v.map.setPrefWidth(160);
                v.layout();
            });
            PulseTestSupport.waitPulses(100);
            runFx(() -> {
                assertSame(first, v.preview.getImage());
                v.map.refreshPreview();
            });
            Image refreshed = awaitPreview(v.preview, first);
            runFx(() -> {
                assertEquals(Color.LIME, refreshed.getPixelReader().getColor(20, 50));
                left.setX(-300);
                v.layout();
                assertNull(v.preview.getImage());
                v.pane.setContent(new Rectangle(800, 600, Color.ORANGE));
                v.layout();
                v.pane.setContent(new Rectangle(800, 600, Color.PURPLE));
                v.layout();
            });
            Image replaced = awaitPreview(v.preview, null);
            runFx(() -> {
                assertEquals(Color.PURPLE, replaced.getPixelReader().getColor(30, 30));
                v.map.refreshPreview();
                v.layout();
                v.map.setPreviewMode(PreviewMode.OUTLINE);
            });
            PulseTestSupport.waitPulses(100);
            runFx(() -> assertNull(v.preview.getImage()));
        } finally {
            runFx(window::close);
        }
    }

    @Test
    void refreshUsesNewImageSizeWhenTheNavigatorIsLaidOutFirst() throws Exception {
        ImageView photo = new ImageView(new WritableImage(1600, 900));
        RXZoomPane pane = onFx(() -> new RXZoomPane(photo));
        RXZoomNavigator map = onFx(() -> new RXZoomNavigator(pane));
        Stage window = onFx(() -> {
            map.setPreviewMode(PreviewMode.SNAPSHOT);
            Stage stage = new Stage();
            stage.setScene(new Scene(new HBox(map, pane), 900, 500));
            stage.show();
            return stage;
        });
        try {
            ImageView preview = onFx(() -> (ImageView) map.lookup(".preview"));
            Image landscape = awaitPreview(preview, null);
            runFx(() -> {
                photo.setImage(new WritableImage(900, 1600));
                pane.fitToViewport();
                map.refreshPreview();
            });
            Image portrait = awaitPreview(preview, landscape);
            assertEquals(68, portrait.getWidth());
            assertEquals(120, portrait.getHeight());
        } finally {
            runFx(window::close);
        }
    }

    private static Image awaitPreview(ImageView preview, Image previous) throws Exception {
        for (int i = 0; i < 100; i++) {
            Image image = onFx(preview::getImage);
            if (image != null && image != previous) {
                return image;
            }
            PulseTestSupport.waitPulses(20);
        }
        throw new AssertionError("No preview after waiting for a snapshot");
    }
}
