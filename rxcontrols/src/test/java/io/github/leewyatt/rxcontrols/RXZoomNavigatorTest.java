package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import io.github.leewyatt.rxcontrols.skins.RXZoomNavigatorSkin;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Insets;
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
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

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
        final Region outline;
        final Path mask;
        final Region frame;
        final ImageView preview;

        MapView(Node content) {
            StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
            pane.setContent(content);
            new Scene(root, 800, 600);
            layout();
            container = (Region) map.lookup(".container");
            outline = (Region) map.lookup(".outline");
            mask = (Path) map.lookup(".mask");
            frame = (Region) map.lookup(".frame");
            preview = (ImageView) map.lookup(".preview");
        }

        void layout() {
            root.applyCss();
            root.layout();
        }

        /** Coordinates are relative to the top left of the map, inside the padding. */
        void mouse(EventType<MouseEvent> type, double x, double y) {
            Point2D p = outline.localToScene(x, y);
            container.fireEvent(new MouseEvent(type, p.getX(), p.getY(), p.getX(), p.getY(),
                    MouseButton.PRIMARY, 1, false, false, false, false, type != MouseEvent.MOUSE_RELEASED,
                    false, false, false, false, false, new PickResult(container, p.getX(), p.getY())));
        }

        void framed(boolean expected) {
            assertEquals(expected, frame.isVisible());
            assertEquals(expected, mask.isVisible());
        }

        void frame(double x, double y, double width, double height) {
            assertEquals(x, frame.getLayoutX() - outline.getLayoutX(), EPSILON);
            assertEquals(y, frame.getLayoutY() - outline.getLayoutY(), EPSILON);
            assertEquals(width, frame.getWidth(), EPSILON);
            assertEquals(height, frame.getHeight(), EPSILON);
        }

        /** The card hugs the map, apart from rounding the size up to whole pixels. */
        void size(double mapWidth, double mapHeight) {
            assertEquals(mapWidth, outline.getWidth(), 1);
            assertEquals(mapHeight, outline.getHeight(), 1);
            assertEquals(outline.getWidth() + 10, map.getWidth(), 1);
            assertEquals(outline.getHeight() + 10, map.getHeight(), 1);
            assertEquals(5, outline.getLayoutX(), 0.5);
            assertEquals(5, outline.getLayoutY(), 0.5);
        }
    }

    @Test
    void cornerMapTracksZoomAndOffCenterGrabWithoutJumping() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 900));
            assertEquals(800, v.map.getLayoutX() + v.map.getWidth());
            assertEquals(600, v.map.getLayoutY() + v.map.getHeight());
            v.frame(0, 0, 180, 101.25);
            v.pane.zoomTo(1, new Point2D(560, 210));
            v.frame(63, 6.75, 90, 67.5);
            v.pane.centerOn(new Point2D(880, 400));
            v.mouse(MouseEvent.MOUSE_PRESSED, 66, 19.25);
            v.frame(54, 11.25, 90, 67.5);
            v.mouse(MouseEvent.MOUSE_DRAGGED, 84, 28.25);
            v.frame(72, 20.25, 90, 67.5);
            assertEquals(new Point2D(1040, 480), v.pane.getView().center());
            v.mouse(MouseEvent.MOUSE_RELEASED, 84, 28.25);
            v.root.resize(600, 600);
            v.layout();
            v.frame(83.25, 20.25, 67.5, 67.5);
            v.mouse(MouseEvent.MOUSE_PRESSED, 4, -2);
            v.frame(83.25, 20.25, 67.5, 67.5);
            v.mouse(MouseEvent.MOUSE_PRESSED, 5, 1);
            v.frame(0, 0, 67.5, 67.5);
        });
    }

    @Test
    void draggingOnlyMovesTheAxisThatOverflows() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 400));
            v.pane.zoomTo(1);
            v.frame(45, 0, 90, 45);
            v.mouse(MouseEvent.MOUSE_PRESSED, 90, 22.5);
            v.mouse(MouseEvent.MOUSE_DRAGGED, 108, 37.5);
            assertEquals(new Point2D(960, 200), v.pane.getView().center());
            v.frame(63, 0, 90, 45);
        });
    }

    @Test
    void tinyFrameHasALargerGrabAreaAndReversesAtTheBoundary() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(16000, 9000));
            v.pane.zoomTo(8);
            v.mouse(MouseEvent.MOUSE_PRESSED, 95, 50.625);
            v.frame(89.4375, 50.203125, 1.125, 0.84375);
            v.mouse(MouseEvent.MOUSE_DRAGGED, -20, 50.625);
            v.frame(0, 50.203125, 1.125, 0.84375);
            v.mouse(MouseEvent.MOUSE_DRAGGED, -19, 50.625);
            v.frame(1, 50.203125, 1.125, 0.84375);
        });
    }

    @Test
    void mapFollowsTheProportionsOfTheContentAndOnePreferredSide() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 800));
            v.size(180, 90);
            v.pane.setContent(new Rectangle(800, 1600));
            v.layout();
            v.size(60, 120);
            // A second pass leaves both preferred sizes cached.
            v.map.requestLayout();
            v.layout();
            v.map.setPrefWidth(50);
            v.layout();
            v.size(40, 80);
            v.map.setPrefWidth(Region.USE_COMPUTED_SIZE);
            v.map.setPrefHeight(210);
            v.layout();
            v.size(100, 200);
            v.map.setPrefSize(150, 110);
            v.layout();
            assertEquals(150, v.map.getWidth());
            assertEquals(110, v.map.getHeight());
            v.frame(0, 0, 50, 100);
            assertEquals(50, v.outline.getLayoutX(), EPSILON);
        });
    }

    @Test
    void mapFollowsTheWidthOfAColumn() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 800));
            VBox column = new VBox(v.map);
            column.setMaxWidth(100);
            v.root.getChildren().add(column);
            v.layout();
            Insets padding = v.container.getInsets();
            double mapWidth = 100 - padding.getLeft() - padding.getRight();
            v.size(mapWidth, mapWidth / 2);
            assertEquals(100, v.map.getWidth());
            assertEquals(mapWidth / 2 + padding.getTop() + padding.getBottom(), v.map.getHeight(), EPSILON);
            column.setMaxWidth(300);
            v.map.setMaxWidth(Double.MAX_VALUE);
            v.layout();
            v.size(290, 145);
        });
    }

    @Test
    void roundingTheWidthDoesNotStretchATallMap() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(100, 10000));
            v.root.getChildren().add(new AnchorPane(v.map));
            v.layout();
            v.size(1.2, 120);
        });
    }

    @Test
    void mapFollowsContentThatIsOnlySizedByThePaneLayout() throws Exception {
        Pane board = new Pane();
        board.setPrefSize(800, 1600);
        MapView v = onFx(() -> new MapView(board));
        runFx(() -> {
            v.layout();
            v.size(60, 120);
            board.setPrefSize(1600, 400);
            v.layout();
        });
        runFx(() -> {
            v.layout();
            v.size(180, 45);
        });
    }

    @Test
    void removedSkinRequestsNoLayout() throws Exception {
        MapView v = onFx(() -> {
            MapView view = new MapView(new Rectangle(1600, 800));
            view.map.setSkin(null);
            // Applying CSS would install a new default skin.
            view.root.layout();
            assertFalse(view.map.isNeedsLayout());
            return view;
        });
        runFx(() -> assertFalse(v.map.isNeedsLayout()));
    }

    @Test
    void maskDimsOnlyTheHiddenPartOfTheMap() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 800));
            double x = v.outline.getLayoutX();
            double y = v.outline.getLayoutY();
            assertFalse(v.mask.contains(x + 10, y + 45));
            v.pane.zoomTo(2);
            v.pane.centerOn(new Point2D(1600, 400));
            assertTrue(v.mask.contains(x + 10, y + 45));
            assertFalse(v.mask.contains(x + 170, y + 45));
            assertFalse(v.mask.contains(x - 2, y + 45));
            v.pane.fitToViewport();
            v.pane.zoomOut();
            v.frame(0, 0, 180, 90);
            assertFalse(v.mask.contains(x + 10, y + 45));
        });
    }

    @Test
    void frameAndMaskAppearOnlyWhilePartOfTheContentIsHidden() throws Exception {
        runFx(() -> {
            MapView v = new MapView(new Rectangle(1600, 900));
            v.framed(false);
            v.pane.zoomTo(1);
            v.framed(true);
            v.pane.fitToViewport();
            v.pane.zoomOut();
            v.framed(false);
            Rectangle tilted = new Rectangle(1600.3, 900.7);
            tilted.setLayoutX(0.1);
            tilted.getTransforms().add(new Rotate(7));
            v.pane.setContent(tilted);
            v.layout();
            v.framed(false);
            v.pane.zoomIn();
            v.framed(true);
            // At fit the visible width of this strip rounds one unit below its width.
            v.pane.setContent(new Rectangle(1006, 100));
            v.layout();
            v.framed(false);
            v.pane.setContent(new Rectangle(200, 150));
            v.layout();
            v.pane.zoomTo(2);
            assertFalse(v.pane.getView().fitting());
            v.framed(false);
            v.pane.zoomTo(8);
            v.framed(true);
        });
    }

    @Test
    void snapshotIsTheDefaultAndNullSelectsIt() throws Exception {
        MapView v = onFx(() -> new MapView(new Rectangle(1600, 900, Color.TEAL)));
        Stage window = onFx(() -> {
            assertEquals(PreviewMode.SNAPSHOT, v.map.getPreviewMode());
            Stage stage = new Stage();
            stage.setScene(v.root.getScene());
            stage.show();
            return stage;
        });
        try {
            Image first = awaitPreview(v.preview, null);
            runFx(() -> {
                v.map.setPreviewMode(PreviewMode.OUTLINE);
                assertNull(v.preview.getImage());
                v.map.setPreviewMode(null);
            });
            Image second = awaitPreview(v.preview, first);
            runFx(v.map::refreshPreview);
            awaitPreview(v.preview, second);
        } finally {
            runFx(window::close);
        }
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
    void recomputedBindingsWithTheSameValueKeepTheSnapshot() throws Exception {
        MapView v = onFx(() -> new MapView(null));
        ObservableList<RXZoomPane> panes = FXCollections.observableArrayList(v.pane);
        ObservableList<Node> pages = FXCollections.observableArrayList(new Rectangle(1600, 900));
        SimpleDoubleProperty sideWidth = new SimpleDoubleProperty(320);
        Stage window = onFx(() -> {
            // Connect to a pane that already has its content.
            v.map.setZoomPane(null);
            v.pane.contentProperty().bind(Bindings.valueAt(pages, 0));
            v.map.zoomPaneProperty().bind(Bindings.valueAt(panes, 0));
            v.map.previewModeProperty().bind(Bindings.createObjectBinding(
                    () -> sideWidth.get() > 200 ? PreviewMode.SNAPSHOT : PreviewMode.OUTLINE, sideWidth));
            Stage stage = new Stage();
            stage.setScene(v.root.getScene());
            stage.show();
            return stage;
        });
        try {
            Image first = awaitPreview(v.preview, null);
            runFx(() -> {
                panes.add(new RXZoomPane());
                assertSame(first, v.preview.getImage());
                pages.add(new Rectangle(300, 200));
                assertSame(first, v.preview.getImage());
                sideWidth.set(350);
                assertSame(first, v.preview.getImage());
            });
            PulseTestSupport.waitPulses(100);
            runFx(() -> {
                assertSame(first, v.preview.getImage());
                sideWidth.set(150);
                assertNull(v.preview.getImage());
                sideWidth.set(250);
            });
            awaitPreview(v.preview, first);
        } finally {
            runFx(window::close);
        }
    }

    /** A page that equals any page with the same number, as a value object would. */
    private static final class Page extends Rectangle {
        private final int number;

        Page(int number, double width, double height) {
            super(width, height);
            this.number = number;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Page && ((Page) other).number == number;
        }

        @Override
        public int hashCode() {
            return number;
        }
    }

    @Test
    void anEqualButDifferentNodeRetakesTheSnapshot() throws Exception {
        MapView v = onFx(() -> new MapView(new Page(1, 1600, 900)));
        Stage window = onFx(() -> {
            v.map.setPreviewMode(PreviewMode.SNAPSHOT);
            Stage stage = new Stage();
            stage.setScene(v.root.getScene());
            stage.show();
            return stage;
        });
        try {
            Image first = awaitPreview(v.preview, null);
            runFx(() -> {
                v.pane.setContent(new Page(1, 1600, 900));
                assertNull(v.preview.getImage());
            });
            awaitPreview(v.preview, first);
        } finally {
            runFx(window::close);
        }
    }

    private static final class AlternateSkin extends RXZoomNavigatorSkin {
        AlternateSkin(RXZoomNavigator control) {
            super(control);
        }
    }

    @Test
    void skinReplacedByAnEarlierListenerStaysIdle() throws Exception {
        runFx(() -> {
            RXZoomPane pane = new RXZoomPane(new Rectangle(1600, 900));
            RXZoomNavigator map = new RXZoomNavigator(pane);
            InvalidationListener reskin = observable -> map.setSkin(map.getSkin() instanceof AlternateSkin
                    ? new RXZoomNavigatorSkin(map) : new AlternateSkin(map));
            map.previewModeProperty().addListener((observable, old, value) -> reskin.invalidated(observable));
            map.zoomPaneProperty().addListener(reskin);
            pane.contentProperty().addListener(reskin);
            StackPane root = new StackPane(pane, map);
            new Scene(root, 800, 600);
            root.applyCss();
            root.layout();
            List<Throwable> errors = new ArrayList<>();
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((t, e) -> errors.add(e));
            try {
                map.setPreviewMode(PreviewMode.OUTLINE);
                pane.setContent(new Rectangle(800, 600));
                map.setZoomPane(new RXZoomPane());
            } finally {
                thread.setUncaughtExceptionHandler(previous);
            }
            assertEquals(List.of(), errors);
            assertEquals(1, map.getChildrenUnmodifiable().size());
        });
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

    @Test
    void snapshotWaitsForTheFinalMapSize() throws Exception {
        Pane board = onFx(Pane::new);
        MapView v = onFx(() -> {
            board.setPrefSize(1600, 900);
            MapView view = new MapView(board);
            view.map.setPrefWidth(400);
            view.map.setPreviewMode(PreviewMode.SNAPSHOT);
            return view;
        });
        Stage window = onFx(() -> {
            Stage stage = new Stage();
            stage.setScene(v.root.getScene());
            stage.show();
            return stage;
        });
        try {
            Image wide = awaitPreview(v.preview, null);
            assertEquals(390, wide.getWidth());
            runFx(() -> {
                v.map.setPrefWidth(Region.USE_COMPUTED_SIZE);
                board.setPrefSize(400, 1600);
                v.map.refreshPreview();
            });
            Image tall = awaitPreview(v.preview, wide);
            assertEquals(120, tall.getHeight());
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
