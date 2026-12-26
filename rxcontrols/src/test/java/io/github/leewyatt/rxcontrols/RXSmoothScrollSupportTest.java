package io.github.leewyatt.rxcontrols;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for wheel scrolling and programmatic navigation on JavaFX
 * {@link ScrollPane} instances.
 */
public class RXSmoothScrollSupportTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    @Test
    public void installReplacementDisposesOldHandle() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            pump(host(pane, 200.0, 200.0));

            RXSmoothScroller first = RXSmoothScrollSupport.install(pane);
            RXSmoothScroller second = RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            assertTrue(first.isDisposed(), "replacement disposes the old handle");
            assertFalse(second.isDisposed(), "new handle is live");
            assertTrue(RXSmoothScrollSupport.isInstalled(pane));
        });
    }

    @Test
    public void installOptionsSetInitialMode() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            pump(host(pane, 200.0, 200.0));

            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().mode(RXSmoothScrollMode.TARGET).build());

            assertEquals(RXSmoothScrollMode.TARGET, scroller.getMode());
        });
    }

    // ==================== Programmatic scrolling ====================

    @Test
    public void pixelCommandsPreserveUntouchedAxesAndClampAtBothEnds() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(1200, 1000);
            pump(host(pane, 320, 200));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setReducedMotion(true);
            scroller.setWheelMultiplier(2);

            scroller.scrollTo(300, 500);
            scroller.scrollBy(-100, 100);
            assertOffsets(pane, 200, 600);
            scroller.scrollTo(250);
            scroller.scrollBy(100);
            assertOffsets(pane, 200, 350);
            scroller.scrollBy(Double.NaN, -500);
            assertOffsets(pane, 200, 0);
            scroller.scrollToBottom();
            assertEquals(pane.getVmax(), pane.getVvalue());
            scroller.scrollToTop();
            assertOffsets(pane, 200, 0);
        });
    }

    @Test
    public void pixelCommandsHonorBindingOrientationAndAxis() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(1200, 1000);
            pane.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            pane.getContent().setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            pump(host(pane, 320, 200));
            pane.vvalueProperty().bind(new SimpleDoubleProperty(0.0));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setEnabled(false);
            scroller.scrollTo(100, 200);
            double travel = pane.getContent().getLayoutBounds().getWidth() - pane.getViewportBounds().getWidth();
            assertEquals(1 - 100 / travel, pane.getHvalue(), 0.0001);
            assertEquals(0.0, pane.getVvalue());
            assertTrue(pane.vvalueProperty().isBound());

            pane.vvalueProperty().unbind();
            scroller.setAxis(RXScrollAxis.HORIZONTAL);
            scroller.scrollBy(200);
            assertEquals(0.0, pane.getVvalue());
            assertEquals(1 - 100 / travel, pane.getHvalue(), 0.0001);
        });
    }

    @Test
    public void requestsAccumulateOnlyWhileACommandIsPending() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(1200, 1000);
            pump(host(pane, 320, 200));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.scrollBy(100);
            scroller.scrollBy(100);
            assertOffsets(pane, 0, 0);
            // Resolve the pending target synchronously before another pulse can run.
            scroller.setDuration(Duration.ZERO);
            scroller.scrollBy(-20);
            assertOffsets(pane, 0, 180);

            scroller.setDuration(Duration.millis(300));
            scroller.scrollTo(500);
            scroller.stop();
            scroller.setDuration(null);
            scroller.scrollBy(50);
            assertOffsets(pane, 0, 230);
        });
    }

    @Test
    public void inertiaLeavesCommandRunningAndFreshWheelTakesOverAtTheBoundary() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(1200, 1000);
            StackPane root = host(pane, 320, 200);
            pump(root);
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setMode(RXSmoothScrollMode.TARGET);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());
            scroller.scrollTo(300, 500);
            pane.getContent().fireEvent(scroll(0, -8, false, false, true));
            assertOffsets(pane, 0, 0);
            assertEquals(0, bubbled.get());

            pane.getContent().fireEvent(scroll(0, 40, false));
            assertEquals(1, bubbled.get(), "the first upward step chains at the visible top");
            scroller.setDuration(Duration.ZERO);
            scroller.scrollBy(10, 10);
            assertOffsets(pane, 310, 10);
        });
    }

    @Test
    public void nodeAlignmentUsesTransformedBoundsRelativeToTheContentOrigin() throws Exception {
        onFx(() -> {
            Rectangle item = new Rectangle(80, 40);
            item.relocate(80, 550);
            item.setScaleY(1.5);
            Group section = new Group(item);
            section.setTranslateY(110);
            ScrollPane pane = new ScrollPane(new Group(new Rectangle(-30, -80, 1200, 1000), section));
            pane.setRotate(18);
            pump(host(pane, 320, 200));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setDuration(Duration.ZERO);
            double height = pane.getViewportBounds().getHeight();

            scroller.scrollTo(item, RXScrollAlignment.START);
            assertOffsets(pane, 110, 730);
            scroller.scrollTo(item, RXScrollAlignment.CENTER);
            assertOffsets(pane, 0, 760 - height / 2);
            scroller.scrollTo(item, RXScrollAlignment.END);
            assertOffsets(pane, 0, 790 - height);
            scroller.scrollTo(item);
            assertOffsets(pane, 0, 790 - height);
        });
    }

    @Test
    public void nearestDoesNotOscillateOnAnOversizedSection() throws Exception {
        onFx(() -> {
            Rectangle section = new Rectangle(0, 300, 80, 400);
            ScrollPane pane = new ScrollPane(new Group(new Rectangle(180, 1000), section));
            pump(host(pane, 320, 200));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setDuration(Duration.ZERO);
            scroller.scrollTo(section);
            assertOffsets(pane, 0, 300);
            scroller.scrollTo(400);
            scroller.scrollTo(section, null);
            assertOffsets(pane, 0, 400);
            scroller.scrollToBottom();
            scroller.scrollTo(section);
            scroller.scrollTo(section);
            assertOffsets(pane, 0, 700 - pane.getViewportBounds().getHeight());
        });
    }

    @Test
    public void commandsIgnoreForeignTargetsAndDoNotOutliveTheirContent() throws Exception {
        onFx(() -> {
            Rectangle child = new Rectangle(150, 800);
            ScrollPane inner = new ScrollPane(child);
            ScrollPane pane = new ScrollPane(new Group(new Rectangle(180, 1000), inner));
            StackPane root = host(pane, 320, 200);
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
            scroller.setDuration(Duration.ZERO);
            scroller.scrollTo(300);
            pump(root);
            assertOffsets(pane, 0, 0);
            scroller.scrollTo(200);
            scroller.scrollTo(child, RXScrollAlignment.START);
            scroller.scrollTo(new Rectangle(50, 50));
            assertOffsets(pane, 0, 200);

            scroller.setDuration(Duration.millis(300));
            scroller.scrollTo(600);
            pane.setContent(new Rectangle(180, 1000));
            pump(root);
            scroller.setDuration(Duration.ZERO);
            scroller.scrollBy(50);
            assertOffsets(pane, 0, 250);
            scroller.dispose();
            scroller.scrollToTop();
            assertOffsets(pane, 0, 250);
        });
    }

    private static void assertOffsets(ScrollPane pane, double x, double y) {
        double width = pane.getContent().getLayoutBounds().getWidth() - pane.getViewportBounds().getWidth();
        double height = pane.getContent().getLayoutBounds().getHeight() - pane.getViewportBounds().getHeight();
        assertEquals(x, pane.getHvalue() * Math.max(0, width), 0.0001);
        assertEquals(y, pane.getVvalue() * Math.max(0, height), 0.0001);
    }

    // ==================== Wheel scrolling ====================

    @Test
    public void verticalWheelUpdatesVvalueAndConsumes() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent event = scroll(0.0, -80.0, false);
            pane.getContent().fireEvent(event);

            assertEquals(0, bubbled.get(), "smooth support consumes used wheel input");
            assertTrue(pane.getVvalue() > pane.getVmin(), "vvalue moved down");
        });
    }

    @Test
    public void defaultMomentumWheelAdvancesAfterPulse() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);

            pane.getContent().fireEvent(scroll(0.0, -120.0, false));

            assertEquals(pane.getVmin(), pane.getVvalue(), 0.0001,
                    "default momentum does not jump during event dispatch");
            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(220.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getVvalue() > paneRef.get().getVmin(),
                    "default momentum advances on later pulses");
        });
    }

    @Test
    public void hiddenScrollBarsStillScrollSmoothly() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 800.0);
            pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            pane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            pane.getContent().fireEvent(scroll(0.0, -120.0, false));
            pane.getContent().fireEvent(scroll(-120.0, 0.0, false));

            // Like OpenJFX, NEVER only hides a bar: the content still scrolls on that axis,
            // here through the smooth path rather than the skin's immediate jump.
            assertEquals(0, bubbled.get());
            assertEquals(pane.getVmin(), pane.getVvalue(), 0.0001, "no immediate vertical jump");
            assertEquals(pane.getHmin(), pane.getHvalue(), 0.0001, "no immediate horizontal jump");
            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(220.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getVvalue() > paneRef.get().getVmin(), "vertical momentum advances");
            assertTrue(paneRef.get().getHvalue() > paneRef.get().getHmin(), "horizontal momentum advances");
        });
    }

    @Test
    public void adapterValueWritesDoNotCancelMomentum() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 1600.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);

            pane.getContent().fireEvent(scroll(0.0, -120.0, false));

            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(80.0);

        AtomicReference<Double> firstValue = new AtomicReference<>();
        onFx(() -> {
            pump(rootRef.get());
            firstValue.set(paneRef.get().getVvalue());
            assertTrue(firstValue.get() > paneRef.get().getVmin(), "momentum has started");
        });

        waitForFx(180.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getVvalue() > firstValue.get(),
                    "adapter-owned value writes do not stop momentum");
        });
    }

    // A click goes to the node under both the press and the release: a scroll still running
    // would move the content under the pointer in between.
    @Test
    public void aPressHoldsARunningScrollStill() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        AtomicReference<Double> atPress = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 3200.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);
            pane.getContent().fireEvent(scroll(0.0, -360.0, false));
            paneRef.set(pane);
            rootRef.set(root);
        });
        waitForFx(80.0);
        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getVvalue() > paneRef.get().getVmin(), "precondition: the scroll is running");
            Node content = paneRef.get().getContent();
            Point2D point = content.localToScene(4.0, 4.0);
            content.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, point.getX(), point.getY(), point.getX(),
                    point.getY(), MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true,
                    false, false, new PickResult(content, point.getX(), point.getY())));
            atPress.set(paneRef.get().getVvalue());
        });
        waitForFx(200.0);
        onFx(() -> {
            pump(rootRef.get());
            assertEquals(atPress.get(), paneRef.get().getVvalue(), 0.0, "the press stopped the scroll");
        });
    }

    @Test
    public void externalVvalueChangeStopsMomentum() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 1600.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);

            pane.getContent().fireEvent(scroll(0.0, -120.0, false));

            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(80.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getVvalue() > paneRef.get().getVmin(), "momentum has started");
            paneRef.get().setVvalue(0.65);
        });

        waitForFx(180.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(0.65, paneRef.get().getVvalue(), 0.0001,
                    "external value writes cancel the active momentum");
        });
    }

    @Test
    public void externalHvalueChangeStopsMomentum() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(1600.0, 200.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane);

            pane.getContent().fireEvent(scroll(-120.0, 0.0, false));

            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(80.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(paneRef.get().getHvalue() > paneRef.get().getHmin(), "momentum has started");
            paneRef.get().setHvalue(0.65);
        });

        waitForFx(180.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(0.65, paneRef.get().getHvalue(), 0.0001,
                    "external value writes cancel the active momentum");
        });
    }

    @Test
    public void axisChangeStopsMomentumOnDisabledAxis() throws Exception {
        AtomicReference<ScrollPane> paneRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 200.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);

            pane.getContent().fireEvent(scroll(-120.0, 0.0, false));
            scroller.setAxis(RXScrollAxis.VERTICAL);

            paneRef.set(pane);
            rootRef.set(root);
        });

        waitForFx(220.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(paneRef.get().getHmin(), paneRef.get().getHvalue(), 0.0001,
                    "horizontal momentum is stopped when horizontal scrolling is disabled");
        });
    }

    @Test
    public void horizontalAndDiagonalWheelUpdateIndependentAxes() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            pane.getContent().fireEvent(scroll(-60.0, 0.0, false));
            assertTrue(pane.getHvalue() > pane.getHmin(), "horizontal delta moves hvalue");
            double hAfterHorizontal = pane.getHvalue();

            pane.getContent().fireEvent(scroll(-60.0, -60.0, false));
            assertTrue(pane.getHvalue() > hAfterHorizontal, "diagonal delta continues moving hvalue");
            assertTrue(pane.getVvalue() > pane.getVmin(), "diagonal delta moves vvalue");
        });
    }

    @Test
    public void shiftWheelMapsVerticalDeltaToHorizontal() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 200.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            pane.getContent().fireEvent(scroll(0.0, -80.0, true));

            assertTrue(pane.getHvalue() > pane.getHmin(), "Shift+wheel moves horizontally");
            assertEquals(pane.getVmin(), pane.getVvalue(), 0.0001, "vertical value is not changed");
        });
    }

    @Test
    public void customValueRangeMapsToPixelOffset() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            pane.setVmin(10.0);
            pane.setVmax(20.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            pane.getContent().fireEvent(scroll(0.0, -80.0, false));

            assertTrue(pane.getVvalue() > 10.0, "custom range moves away from vmin");
            assertTrue(pane.getVvalue() < 20.0, "custom range stays within vmax");
        });
    }

    @Test
    public void boundVvalueIsNotWritable() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            pane.vvalueProperty().bind(new SimpleDoubleProperty(pane.getVmin()));
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            pane.getContent().fireEvent(scroll(0.0, -80.0, false));

            assertEquals(pane.getVmin(), pane.getVvalue(), 0.0001);
        });
    }

    @Test
    public void fitToWidthMakesHorizontalAxisUnwritable() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 200.0);
            pane.setFitToWidth(true);
            ((Region) pane.getContent()).setMinWidth(0.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            pane.getContent().fireEvent(scroll(-80.0, 0.0, false));

            assertEquals(1, bubbled.get(), "fit-to-width content cannot absorb horizontal wheel input");
            assertEquals(pane.getHmin(), pane.getHvalue(), 0.0001);
        });
    }

    @Test
    public void directTouchBypassesSmoothSupport() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());
            AtomicReference<Boolean> consumedAtEventNode = new AtomicReference<>();
            pane.getContent().getParent().addEventHandler(ScrollEvent.SCROLL,
                    event -> consumedAtEventNode.set(event.isConsumed()));

            pane.getContent().fireEvent(scroll(0.0, -80.0, false, true));

            assertEquals(Boolean.FALSE, consumedAtEventNode.get(),
                    "smooth support leaves direct touch unconsumed for the native ScrollPane skin");
        });
    }

    @Test
    public void contentSwapMovesHandlerToNewContentParent() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());
            Node oldContent = pane.getContent();
            Region newContent = new Region();
            newContent.setPrefSize(200.0, 800.0);
            newContent.setMinSize(200.0, 800.0);

            pane.setContent(newContent);
            pump(root);
            oldContent.fireEvent(scroll(0.0, -80.0, false));
            assertEquals(pane.getVmin(), pane.getVvalue(), 0.0001,
                    "the detached old content no longer drives the pane");

            newContent.fireEvent(scroll(0.0, -80.0, false));

            assertTrue(pane.getVvalue() > pane.getVmin(), "the new content parent drives the pane");
        });
    }

    @Test
    public void rtlHorizontalOffsetUsesReverseOrientation() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(800.0, 200.0);
            pane.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            pane.getContent().setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            pane.setHvalue(pane.getHmax());
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder().duration(Duration.ZERO).build());

            pane.getContent().fireEvent(scroll(-80.0, 0.0, false));

            assertTrue(pane.getHvalue() < pane.getHmax(),
                    "in reverse orientation, increasing pixel offset lowers hvalue");
        });
    }

    @Test
    public void chainReleasesBoundaryEventToParent() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder()
                            .duration(Duration.ZERO)
                            .boundaryPolicy(RXScrollBoundaryPolicy.CHAIN)
                            .build());
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent event = scroll(0.0, 80.0, false);
            pane.getContent().fireEvent(event);

            assertFalse(event.isConsumed(), "top boundary chains to parent");
            assertEquals(1, bubbled.get());
        });
    }

    @Test
    public void nestedChainKeepsMiddleInputInsideAndHandsBoundaryToParent() throws Exception {
        onFx(() -> {
            ScrollPane inner = scrollPane(200.0, 800.0);
            inner.setPrefSize(200.0, 200.0);
            inner.setMinSize(200.0, 200.0);
            inner.setMaxSize(200.0, 200.0);
            Region spacer = new Region();
            spacer.setPrefSize(200.0, 600.0);
            spacer.setMinSize(200.0, 600.0);
            VBox outerContent = new VBox(inner, spacer);
            outerContent.setPrefSize(200.0, 800.0);
            outerContent.setMinSize(200.0, 800.0);
            ScrollPane outer = new ScrollPane(outerContent);
            StackPane root = host(outer, 200.0, 200.0);
            pump(root);
            inner.applyCss();
            inner.layout();
            assertNotNull(inner.getContent().getParent(), "inner content parent is ready");
            RXSmoothScrollOptions options = RXSmoothScrollOptions.builder()
                    .duration(Duration.ZERO)
                    .wheelMultiplier(4.0)
                    .boundaryPolicy(RXScrollBoundaryPolicy.CHAIN)
                    .build();
            RXSmoothScrollSupport.install(inner, options);
            RXSmoothScrollSupport.install(outer, options);

            inner.setVvalue(0.5);
            double outerBefore = outer.getVvalue();
            ScrollEvent innerEvent = scroll(0.0, -80.0, false);
            inner.getContent().fireEvent(innerEvent);

            assertEquals(inner.getVmax(), inner.getVvalue(), 0.0001, "inner applies the installed multiplier first");
            assertEquals(outerBefore, outer.getVvalue(), 0.0001, "outer does not move while inner can absorb");

            inner.setVvalue(inner.getVmax());
            outer.setVvalue(outer.getVmin());
            ScrollEvent boundaryEvent = scroll(0.0, -80.0, false);
            inner.getContent().fireEvent(boundaryEvent);

            assertEquals(inner.getVmax(), inner.getVvalue(), 0.0001, "inner stays at its boundary");
            assertTrue(outer.getVvalue() > outer.getVmin(), "outer receives the chained scroll");
        });
    }

    @Test
    public void containConsumesBoundaryEvent() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder()
                            .duration(Duration.ZERO)
                            .boundaryPolicy(RXScrollBoundaryPolicy.CONTAIN)
                            .build());
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent event = scroll(0.0, 80.0, false);
            pane.getContent().fireEvent(event);

            assertEquals(0, bubbled.get());
        });
    }

    @Test
    public void uninstallRemovesContainHandler() throws Exception {
        onFx(() -> {
            ScrollPane pane = scrollPane(200.0, 800.0);
            StackPane root = host(pane, 200.0, 200.0);
            pump(root);
            RXSmoothScrollSupport.install(pane,
                    RXSmoothScrollOptions.builder()
                            .duration(Duration.ZERO)
                            .boundaryPolicy(RXScrollBoundaryPolicy.CONTAIN)
                            .build());
            assertTrue(RXSmoothScrollSupport.uninstall(pane));
            assertFalse(RXSmoothScrollSupport.isInstalled(pane));
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent event = scroll(0.0, 80.0, false);
            pane.getContent().fireEvent(event);

            assertFalse(event.isConsumed(), "after uninstall the support handler is gone");
            assertEquals(1, bubbled.get());
        });
    }

    @Test
    public void contentNullIsInstallableAndUninstallable() throws Exception {
        onFx(() -> {
            ScrollPane pane = new ScrollPane();
            pump(host(pane, 200.0, 200.0));
            RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);

            assertTrue(RXSmoothScrollSupport.isInstalled(pane));
            assertNotNull(scroller);
            scroller.dispose();
            assertFalse(RXSmoothScrollSupport.isInstalled(pane));
        });
    }

    private static ScrollPane scrollPane(double contentWidth, double contentHeight) {
        Region content = new Region();
        content.setPrefSize(contentWidth, contentHeight);
        content.setMinSize(contentWidth, contentHeight);
        ScrollPane pane = new ScrollPane(content);
        pane.setFitToWidth(false);
        pane.setFitToHeight(false);
        return pane;
    }

    private static StackPane host(Node node, double w, double h) {
        StackPane root = new StackPane(node);
        new Scene(root, w, h);
        root.resize(w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static void waitForFx(double millis) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(event -> latch.countDown());
            pause.play();
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Timed out waiting for JavaFX pulse");
        }
    }

    private static ScrollEvent scroll(double deltaX, double deltaY, boolean shift) {
        return scroll(deltaX, deltaY, shift, false);
    }

    private static ScrollEvent scroll(double deltaX, double deltaY, boolean shift, boolean direct) {
        return scroll(deltaX, deltaY, shift, direct, false);
    }

    private static ScrollEvent scroll(double deltaX, double deltaY, boolean shift, boolean direct, boolean inertia) {
        return new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                shift, false, false, false,
                direct, inertia,
                deltaX, deltaY, deltaX, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
    }

    private static void onFx(Runnable body) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception exception) {
            throw exception;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
