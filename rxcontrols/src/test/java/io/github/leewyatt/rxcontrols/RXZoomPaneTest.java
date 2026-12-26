package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.skins.RXZoomPaneSkin;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies viewport geometry against real content transforms and input routing. */
class RXZoomPaneTest {

    private static final double EPSILON = 1e-5;

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXZoomPane pane(Node content) {
        RXZoomPane pane = new RXZoomPane(content);
        pane.setManaged(false);
        new Scene(new Group(pane), 800, 600);
        pane.applyCss();
        pane.resize(800, 600);
        pane.layout();
        return pane;
    }

    @Test
    void fitZoomAndRoundTripWithInsets() throws Exception {
        runFx(() -> {
            Rectangle node = new Rectangle(1600, 900);
            RXZoomPane pane = pane(node);
            pane.setPadding(new Insets(7, 5, 3, 11));
            pane.resize(816, 610);
            pane.layout();
            RXZoomPane.View fit = pane.getView();
            assertEquals(new Rectangle2D(11, 7, 800, 600), fit.viewportBounds());
            assertEquals(fit.contentBounds(), fit.visibleBounds());
            assertEquals(0.5, fit.zoom());
            Point2D cursor = new Point2D(560, 210);
            Point2D mark = new Point2D(1120, 270);
            assertEquals(mark, fit.toContent(cursor));
            pane.zoomTo(1, cursor);
            assertEquals(cursor, pane.getView().toViewport(mark));
            assertEquals(new Rectangle2D(560, 60, 800, 600), pane.getView().visibleBounds());
            assertEquals(cursor.add(11, 7), pane.sceneToLocal(node.localToScene(mark)));
            pane.fitToViewport();
            pane.zoomTo(0.6, cursor);
            assertEquals(192, pane.getView().toViewport(mark).getY(), EPSILON);
            pane.fitToViewport();
            pane.zoomTo(1, new Point2D(660, 20));
            assertEquals(fit.center(), pane.getView().center());
        });
    }

    @Test
    void manualZoomAndFitFollowDifferentResizeRules() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new Rectangle(1600, 900));
            pane.zoomTo(1);
            pane.centerOn(new Point2D(1040, 480));
            pane.resize(600, 600);
            pane.layout();
            RXZoomPane.View manual = pane.getView();
            assertEquals(1, manual.zoom());
            assertEquals(new Point2D(1040, 480), manual.center());
            pane.resize(0, 0);
            pane.layout();
            assertNull(pane.getView());
            pane.resize(600, 600);
            pane.layout();
            assertEquals(manual, pane.getView());
            pane.zoomTo(0.375);
            assertTrue(pane.getView().fitting());
            pane.resize(800, 600);
            pane.layout();
            assertEquals(0.5, pane.getView().zoom());
        });
    }

    @Test
    void reversingAZoomStepRestoresFitAcrossResize() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new Rectangle(1800, 1000));
            pane.zoomIn();
            pane.zoomOut();
            assertTrue(pane.getView().fitting());
            pane.resize(400, 300);
            pane.layout();
            assertEquals(pane.getView().contentBounds(), pane.getView().visibleBounds());
        });
    }

    @Test
    void zoomsOutToAQuarterOfFitAndKeepsThatZoomOnResize() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new Rectangle(1600, 900));
            pane.zoomTo(0.01);
            RXZoomPane.View small = pane.getView();
            assertFalse(small.fitting());
            assertEquals(0.5, small.fitZoom());
            assertEquals(0.125, small.minZoom());
            assertEquals(0.125, small.zoom());
            assertEquals(small.contentBounds(), small.visibleBounds());
            pane.centerOn(Point2D.ZERO);
            assertEquals(new Point2D(800, 450), pane.getView().center());
            pane.zoomTo(0.2);
            pane.resize(600, 600);
            pane.layout();
            assertEquals(0.2, pane.getView().zoom());
            pane.fitToViewport();
            assertEquals(0.375, pane.getView().zoom());

            RXZoomPane icon = pane(new Rectangle(200, 150));
            icon.zoomOut();
            assertEquals(0.8, icon.getView().zoom(), EPSILON);
        });
    }

    @Test
    void stepsAndWheelPauseAtFitInBothDirections() throws Exception {
        runFx(() -> {
            Rectangle node = new Rectangle(1600, 900);
            RXZoomPane pane = pane(node);
            pane.zoomTo(0.55);
            pane.zoomOut();
            assertTrue(pane.getView().fitting());
            pane.zoomOut();
            assertEquals(0.4, pane.getView().zoom(), EPSILON);
            pane.zoomTo(0.45);
            pane.zoomIn();
            assertTrue(pane.getView().fitting());
            pane.zoomTo(0.55);
            wheel(node, true, false);
            assertTrue(pane.getView().fitting());
            wheel(node, true, false);
            assertEquals(0.4, pane.getView().zoom(), EPSILON);
            pane.zoomTo(0.55);
            pane.zoomTo(0.45);
            assertEquals(0.45, pane.getView().zoom());
        });
    }

    @Test
    void maxZoomLimitsTheViewButNeverPreventsFit() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new Rectangle(1600, 900));
            pane.zoomTo(6);
            pane.centerOn(new Point2D(700, 400));
            pane.setMaxZoom(2);
            assertEquals(2, pane.getView().zoom());
            assertEquals(new Point2D(700, 400), pane.getView().center());
            pane.zoomIn();
            assertEquals(2, pane.getView().zoom());
            pane.fitToViewport();
            pane.setMaxZoom(0.2);
            assertTrue(pane.getView().fitting());
            assertEquals(0.5, pane.getView().zoom());
            assertEquals(0.5, pane.getView().maxZoom());
            pane.zoomIn();
            assertTrue(pane.getView().fitting());
            for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
                pane.setMaxZoom(invalid);
                assertEquals(8, pane.getView().maxZoom());
            }
        });
    }

    @Test
    void limitsBothAxesAndIgnoresInvalidInputs() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new Rectangle(200, 150));
            assertEquals(1, pane.getView().zoom());
            pane.zoomTo(100);
            assertEquals(8, pane.getView().zoom());
            pane.centerOn(Point2D.ZERO);
            assertEquals(new Rectangle2D(0, 0, 100, 75), pane.getView().visibleBounds());
            pane.centerOn(new Point2D(300, 300));
            assertEquals(new Rectangle2D(100, 75, 100, 75), pane.getView().visibleBounds());
            RXZoomPane.View before = pane.getView();
            pane.zoomTo(0);
            pane.zoomTo(Double.NaN);
            pane.zoomTo(1, new Point2D(Double.NaN, 0));
            pane.centerOn(new Point2D(0, Double.POSITIVE_INFINITY));
            assertSame(before, pane.getView());
        });
    }

    private static RXZoomPane.View open(RXZoomPane pane, Node content) {
        pane.setContent(content);
        pane.layout();
        return pane.getView();
    }

    @Test
    void newContentOpensCenteredAtTheInitialZoom() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(null);
            pane.setInitialZoom(1.5);
            RXZoomPane.View opened = open(pane, new Rectangle(1600, 900));
            assertEquals(1.5, opened.zoom());
            assertEquals(new Point2D(800, 450), opened.center());
            assertFalse(opened.fitting());
            pane.zoomTo(3);
            RXZoomPane.View zoomed = pane.getView();
            pane.setInitialZoom(2);
            assertSame(zoomed, pane.getView());
            assertEquals(2, open(pane, new Rectangle(1600, 900)).zoom());
        });
    }

    @Test
    void initialZoomIsClampedAndInvalidValuesFit() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(null);
            pane.setInitialZoom(100);
            assertEquals(8, open(pane, new Rectangle(1600, 900)).zoom());
            pane.setInitialZoom(1e-300);
            assertEquals(0.125, open(pane, new Rectangle(1600, 900)).zoom());
            pane.setMaxZoom(0.2);
            pane.setInitialZoom(100);
            assertTrue(open(pane, new Rectangle(1600, 900)).fitting());
            pane.setMaxZoom(8);
            pane.setInitialZoom(Math.nextUp(0.5));
            assertTrue(open(pane, new Rectangle(1600, 900)).fitting());
            pane.setInitialZoom(1);
            RXZoomPane.View icon = open(pane, new Rectangle(200, 150));
            assertTrue(icon.fitting());
            assertEquals(1, icon.zoom());
            pane.resize(100, 75);
            pane.layout();
            assertEquals(0.5, pane.getView().zoom());
            pane.resize(800, 600);
            for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY,
                    Double.NEGATIVE_INFINITY}) {
                pane.setInitialZoom(invalid);
                RXZoomPane.View fit = open(pane, new Rectangle(1600, 900));
                assertTrue(fit.fitting());
                assertEquals(0.5, fit.zoom());
                assertEquals(invalid, pane.getInitialZoom());
            }
        });
    }

    @Test
    void shownContentKeepsItsPositionInsteadOfReopening() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(null);
            pane.setInitialZoom(1.5);
            open(pane, new Rectangle(1600, 900));
            pane.zoomTo(3);
            RXZoomPane.View zoomed = pane.getView();
            pane.resize(0, 0);
            pane.layout();
            assertNull(pane.getView());
            pane.resize(800, 600);
            pane.layout();
            assertEquals(zoomed, pane.getView());
            pane.setSkin(new RXZoomPaneSkin(pane) { });
            pane.layout();
            assertEquals(zoomed, pane.getView());
            pane.fitToViewport();
            pane.resize(0, 0);
            pane.layout();
            pane.resize(800, 600);
            pane.layout();
            assertTrue(pane.getView().fitting());
        });
    }

    @Test
    void fitRequestedBeforeLayoutAppliesToThatContentOnly() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(null);
            pane.setInitialZoom(1.5);
            pane.setContent(new Rectangle(1600, 900));
            pane.fitToViewport();
            pane.layout();
            assertTrue(pane.getView().fitting());
            pane.setContent(new Rectangle(1600, 900));
            pane.fitToViewport();
            assertEquals(1.5, open(pane, new Rectangle(1600, 900)).zoom());
        });
    }

    @Test
    void boundReplacementAndDelayedImageResetGeometry() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(null);
            assertNull(pane.getView());
            assertEquals(RXZoomPane.WheelZoom.SHORTCUT, pane.getWheelZoom());
            ImageView photo = new ImageView();
            SimpleObjectProperty<Node> source = new SimpleObjectProperty<>(photo);
            pane.contentProperty().bind(source);
            pane.layout();
            assertNull(pane.getView());
            photo.setImage(new WritableImage(1600, 900));
            pane.layout();
            assertEquals(0.5, pane.getView().zoom());
            pane.zoomIn();
            assertFalse(pane.getView().fitting());
            source.set(new Rectangle(450, 800));
            assertNull(photo.getParent());
            assertNull(pane.getView());
            pane.layout();
            assertEquals(0.75, pane.getView().zoom());
            source.set(null);
            assertNull(pane.getView());
            assertTrue(pane.contentProperty().isBound());
        });
    }

    @Test
    void recomputedBindingWithTheSameContentKeepsTheView() throws Exception {
        runFx(() -> {
            Rectangle page = new Rectangle(1600, 900);
            ObservableList<Node> pages = FXCollections.observableArrayList(page);
            SimpleIntegerProperty index = new SimpleIntegerProperty();
            RXZoomPane pane = pane(null);
            pane.contentProperty().bind(Bindings.valueAt(pages, index));
            pane.layout();
            pane.zoomTo(2);
            pane.centerOn(new Point2D(1100, 550));
            RXZoomPane.View before = pane.getView();
            AtomicInteger moves = new AtomicInteger();
            page.parentProperty().addListener(observable -> moves.incrementAndGet());
            pages.add(new Rectangle(300, 200));
            assertSame(before, pane.getView());
            pane.layout();
            assertSame(before, pane.getView());
            assertEquals(0, moves.get());
            index.set(1);
            assertNull(page.getParent());
            pane.layout();
            assertTrue(pane.getView().fitting());
            assertEquals(300, pane.getView().contentBounds().getWidth());
        });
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
    void anEqualButDifferentNodeStillReplacesTheContent() throws Exception {
        runFx(() -> {
            Page first = new Page(1, 1600, 900);
            Page reloaded = new Page(1, 1600, 900);
            RXZoomPane pane = pane(first);
            pane.zoomTo(2);
            pane.setContent(reloaded);
            assertNull(first.getParent());
            assertNotNull(reloaded.getParent());
            pane.layout();
            assertTrue(pane.getView().fitting());
        });
    }

    @Test
    void skinReplacedByAnEarlierContentListenerStaysIdle() throws Exception {
        runFx(() -> {
            Rectangle photo = new Rectangle(1600, 900);
            Rectangle diagram = new Rectangle(800, 600);
            RXZoomPane pane = new RXZoomPane(photo);
            pane.contentProperty().addListener(observable -> pane.setSkin(new RXZoomPaneSkin(pane) { }));
            pane.setManaged(false);
            new Scene(new Group(pane));
            pane.applyCss();
            pane.resize(800, 600);
            pane.layout();
            List<Throwable> errors = new ArrayList<>();
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((t, e) -> errors.add(e));
            try {
                pane.setContent(diagram);
            } finally {
                thread.setUncaughtExceptionHandler(previous);
            }
            assertEquals(List.of(), errors);
            assertNull(photo.getParent());
            assertNotNull(diagram.getParent());
            pane.layout();
            assertEquals(800, pane.getView().contentBounds().getWidth());
        });
    }

    @Test
    void zoomDoesNotReflowContentOrTakeOverItsProperties() throws Exception {
        runFx(() -> {
            Pane board = new Pane();
            board.setPrefSize(1600, 900);
            board.setLayoutX(-30);
            board.setTranslateX(5);
            Rectangle mask = new Rectangle(1600, 900);
            board.setClip(mask);
            Rotate rotation = new Rotate(90);
            board.getTransforms().add(rotation);
            RXZoomPane pane = pane(board);
            assertEquals(new Rectangle2D(-925, 0, 900, 1600), pane.getView().contentBounds());
            pane.zoomIn();
            pane.layout();
            assertEquals(1600, board.getWidth());
            assertEquals(900, board.getHeight());
            board.setPrefWidth(1800);
            pane.layout();
            assertEquals(1800, pane.getView().contentBounds().getHeight());
            board.setTranslateX(35);
            pane.layout();
            assertEquals(-895, pane.getView().contentBounds().getMinX());
            pane.setContent(null);
            assertNull(board.getParent());
            assertSame(rotation, board.getTransforms().get(0));
            assertSame(mask, board.getClip());
            assertEquals(-30, board.getLayoutX());
        });
    }

    @Test
    void targetsNestedNodesAndLeavesIndependentViewportsAlone() throws Exception {
        runFx(() -> {
            Rectangle card = new Rectangle(200, 100);
            Group section = new Group(card);
            section.setLayoutX(1100);
            section.setTranslateY(520);
            Button button = new Button("Row");
            ScrollPane inner = new ScrollPane(button);
            Pane board = new Pane(section, inner);
            board.setPrefSize(1600, 900);
            RXZoomPane pane = pane(board);
            pane.zoomTo(1);
            pane.centerOn(card);
            assertEquals(new Point2D(1200, 570), pane.getView().center());
            assertEquals(1, pane.getView().zoom());
            pane.zoomTo(card);
            assertEquals(3.76, pane.getView().zoom(), EPSILON);
            assertEquals(24, pane.sceneToLocal(card.localToScene(0, 0)).getX(), EPSILON);
            RXZoomPane.View before = pane.getView();
            board.getChildren().remove(section);
            pane.zoomTo(card);
            pane.centerOn(button);
            assertSame(before, pane.getView());
        });
    }

    @Test
    void movingFocusRevealsOnlyTheHiddenPartAndCommandsKeepFocus() throws Exception {
        runFx(() -> {
            Button target = new Button("Details");
            target.setPrefSize(100, 40);
            target.relocate(1300, 230);
            Pane board = new Pane(target);
            board.setPrefSize(1600, 900);
            RXZoomPane pane = pane(board);
            pane.zoomTo(1);
            pane.centerOn(Point2D.ZERO);
            target.requestFocus();
            assertSame(target, pane.getScene().getFocusOwner());
            assertEquals(new Rectangle2D(600, 0, 800, 600), pane.getView().visibleBounds());
            pane.zoomTo(target);
            assertSame(target, pane.getScene().getFocusOwner());
            assertTrue(pane.getView().zoom() > 1);
        });
    }

    @Test
    void onlyClaimedWheelEventsStopAtTheViewport() throws Exception {
        runFx(() -> {
            Pane content = new Pane();
            content.setPrefSize(1600, 900);
            RXZoomPane pane = pane(content);
            AtomicInteger received = new AtomicInteger();
            content.addEventHandler(ScrollEvent.SCROLL, e -> received.incrementAndGet());
            pane.zoomTo(1);
            wheel(content, false, false);
            assertEquals(1, received.get());
            wheel(content, true, false);
            assertEquals(0.8, pane.getView().zoom(), EPSILON);
            pane.setWheelZoom(RXZoomPane.WheelZoom.ALWAYS);
            wheel(content, false, true);
            assertEquals(0.8, pane.getView().zoom(), EPSILON);
            pane.fitToViewport();
            wheel(content, false, false);
            assertEquals(1, received.get());
            pane.setWheelZoom(RXZoomPane.WheelZoom.NEVER);
            wheel(content, true, false);
            assertEquals(2, received.get());
        });
    }

    private static void wheel(Node target, boolean shortcut, boolean inertia) {
        target.fireEvent(new ScrollEvent(ScrollEvent.SCROLL, 400, 300, 400, 300,
                false, shortcut, false, shortcut, false, inertia, 0, -40, 0, 0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
    }

    @Test
    void everySecondOfManyQuickClicksAlternatesBetweenDetailAndFit() throws Exception {
        runFx(() -> {
            RXZoomPane pane = pane(new ImageView(new WritableImage(1600, 900)));
            List<Double> zooms = new ArrayList<>();
            for (int click = 1; click <= 8; click++) {
                mouse(pane, MouseEvent.MOUSE_PRESSED, click);
                // The scene makes the click event itself.
                mouse(pane, MouseEvent.MOUSE_RELEASED, click);
                zooms.add(pane.getView().zoom());
            }
            assertEquals(List.of(0.5, 1.0, 1.0, 0.5, 0.5, 1.0, 1.0, 0.5), zooms);
        });
    }

    private static void mouse(RXZoomPane pane, EventType<MouseEvent> type, int clicks) {
        SceneHelper.processMouseEvent(pane.getScene(), new MouseEvent(type, 400, 300, 400, 300, MouseButton.PRIMARY,
                clicks, false, false, false, false, type == MouseEvent.MOUSE_PRESSED, false, false, false, false,
                true, null));
    }

    @Test
    void changingSkinKeepsPositionAndReleasesContentOnDisposal() throws Exception {
        runFx(() -> {
            Rectangle node = new Rectangle(1600, 900);
            RXZoomPane pane = pane(node);
            pane.zoomTo(1);
            pane.centerOn(new Point2D(900, 400));
            RXZoomPane.View before = pane.getView();
            Node parent = node.getParent();
            RXZoomPaneSkin replacement = new RXZoomPaneSkin(pane) { };
            assertSame(parent, node.getParent());
            pane.setSkin(replacement);
            pane.layout();
            assertNotSame(parent, node.getParent());
            assertEquals(before, pane.getView());
            pane.setSkin(null);
            assertNull(node.getParent());
            assertNull(pane.getView());
        });
    }
}
