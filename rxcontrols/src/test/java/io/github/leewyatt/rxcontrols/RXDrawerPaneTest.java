package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXDrawerPane.DrawerMode;

import javafx.animation.Interpolator;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Skin;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXDrawerPane} and its skin, covering the core surface: slots,
 * {@code showing} as the single source of truth, show/close/toggle, overlay
 * translate sliding (snap and real-Timeline paths), the four directions,
 * pseudo-classes, the self-clip, and disposal.
 */
public class RXDrawerPaneTest {

    private static final double EPSILON = 1.0e-6;
    private static final double WIDTH = 400.0;
    private static final double HEIGHT = 300.0;
    private static final double THICKNESS = 200.0;

    private static final PseudoClass SHOWING = PseudoClass.getPseudoClass("showing");
    private static final PseudoClass LEFT = PseudoClass.getPseudoClass("left");
    private static final PseudoClass RIGHT = PseudoClass.getPseudoClass("right");
    private static final PseudoClass TOP = PseudoClass.getPseudoClass("top");
    private static final PseudoClass BOTTOM = PseudoClass.getPseudoClass("bottom");

    /**
     * Starts the JavaFX toolkit so the skin and {@code Timeline.play()} can run.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    // ==================== Defaults & API ====================

    @Test
    public void defaultsMatchTheContract() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            assertEquals(Side.RIGHT, pane.getSide());
            assertTrue(pane.isAnimated());
            assertEquals(Duration.millis(220.0), pane.getAnimationDuration());
            assertEquals(Interpolator.EASE_BOTH, pane.getAnimationInterpolator());
            assertFalse(pane.isShowing());
            assertNull(pane.getContent());
            assertNull(pane.getDrawerContent());
            assertTrue(pane.isBackdropVisible());
            assertTrue(pane.isCloseOnBackdropClick());
            assertTrue(pane.isCloseOnEscape());
        });
    }

    @Test
    public void sideNullDegradesToDefault() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            // Lenient: null is not rejected; it is stored and the effective side falls
            // back to the default everywhere (pseudo-class and skin geometry).
            pane.setSide(null);
            assertNull(pane.getSide(), "null is stored, not rejected");
            assertTrue(pane.getPseudoClassStates().contains(RIGHT), "effective side is the default");
        });
    }

    @Test
    public void boundNullSideDegradesToDefault() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            ObjectProperty<Side> source = new SimpleObjectProperty<>(Side.LEFT);
            pane.sideProperty().bind(source);
            assertEquals(Side.LEFT, pane.getSide());
            assertTrue(pane.getPseudoClassStates().contains(LEFT));

            // A bound source going null cannot be reverted: it must not throw back
            // into the source mutation, and both the pseudo-class and the geometry
            // must fall to the default side rather than going stale or crashing.
            source.set(null);
            assertFalse(pane.getPseudoClassStates().contains(LEFT), ":left clears");
            assertTrue(pane.getPseudoClassStates().contains(RIGHT), "effective side is the default");

            pane.setAnimated(false);
            attach(pane);
            Region drawer = drawerPanel(pane);
            pane.show();
            assertEquals(0.0, drawer.getTranslateX(), EPSILON, "default-side geometry stays sane");
        });
    }

    @Test
    public void negativeAnimationDurationDisablesAnimation() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setPrefDrawerWidth(THICKNESS);
            // Lenient: a negative duration is accepted (no throw); at the use site a
            // non-positive duration simply disables animation (the slide snaps).
            pane.setAnimationDuration(Duration.millis(-10.0));
            assertEquals(Duration.millis(-10.0), pane.getAnimationDuration(), "negative is stored, not rejected");
            attach(pane);
            Region drawer = drawerPanel(pane);
            pane.show();
            assertEquals(0.0, drawer.getTranslateX(), EPSILON, "non-positive duration snaps (no animation)");
        });
    }

    @Test
    public void cssMetadataExposesDrawerProperties() throws Exception {
        runOnFx(() -> {
            Set<String> customProperties = RXDrawerPane.getClassCssMetaData().stream()
                    .filter(meta -> !Control.getClassCssMetaData().contains(meta))
                    .map(CssMetaData<? extends Styleable, ?>::getProperty)
                    .collect(Collectors.toSet());
            assertEquals(Set.of(
                    "-rx-side",
                    "-rx-drawer-mode",
                    "-fx-animated",
                    "-rx-animation-duration",
                    "-rx-backdrop-visible"), customProperties);
        });
    }

    @Test
    public void cssAppliesStyleableDrawerProperties() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setStyle("-rx-side: left;"
                    + "-rx-drawer-mode: push;"
                    + "-fx-animated: false;"
                    + "-rx-animation-duration: 75ms;"
                    + "-rx-backdrop-visible: false;");

            attach(pane);

            assertEquals(Side.LEFT, pane.getSide());
            assertEquals(DrawerMode.PUSH, pane.getDrawerMode());
            assertFalse(pane.isAnimated());
            assertEquals(Duration.millis(75.0), pane.getAnimationDuration());
            assertFalse(pane.isBackdropVisible());
        });
    }

    // ==================== Slots & layering ====================

    @Test
    public void slotsMountContentAndDrawerContent() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            Label content = new Label("content");
            Label drawerContent = new Label("drawer");
            pane.setContent(content);
            pane.setDrawerContent(drawerContent);
            attach(pane);

            assertTrue(isDescendant(content, pane), "content is mounted");
            Region drawer = drawerPanel(pane);
            assertTrue(isDescendant(drawerContent, drawer),
                    "drawerContent is mounted inside the .drawer-wrapper panel");
            assertTrue(drawer.getChildrenUnmodifiable().contains(drawerContent),
                    "drawerContent is mounted directly in the drawer panel");
        });
    }

    @Test
    public void drawerLayerIsAboveContentLayer() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            attach(pane);
            // The skin's children are content (bottom) → backdrop (middle) → drawer (top).
            assertEquals(3, pane.getChildrenUnmodifiable().size());
            Node middle = pane.getChildrenUnmodifiable().get(1);
            Node top = pane.getChildrenUnmodifiable().get(2);
            assertTrue(middle instanceof RXBackdrop, "backdrop is the middle layer");
            assertTrue(middle.getStyleClass().contains("rx-backdrop"), "backdrop keeps its own style class");
            assertTrue(top.getStyleClass().contains("drawer-wrapper"), "drawer wrapper is the top layer");
        });
    }

    // ==================== show / close / toggle ====================

    @Test
    public void openAndCloseDriveShowingAndTranslate() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            assertTrue(pane.isShowing());
            assertEquals(0.0, drawer.getTranslateX(), EPSILON, "open parks at the edge");

            pane.close();
            assertFalse(pane.isShowing());
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "closed pushes off the right");
        });
    }

    @Test
    public void toggleFlipsShowing() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            attach(pane);

            pane.toggle();
            assertTrue(pane.isShowing());
            pane.toggle();
            assertFalse(pane.isShowing());
        });
    }

    @Test
    public void toggleWhileSlidingReverses() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            pane.setAnimated(true);
            pane.setAnimationDuration(Duration.millis(500.0));
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            assertTrue(pane.isShowing());
            // Mid-slide toggle reverses from the request, not from the translate.
            pane.toggle();
            assertFalse(pane.isShowing());
            // Settle deterministically: the superseded open Timeline must not corrupt
            // the final pose — the reversal lands fully closed.
            pane.setAnimated(false);
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "reversal lands closed");
        });
    }

    @Test
    public void showingIsReadOnlyAndDrivenByOpenClose() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            attach(pane);
            Region drawer = drawerPanel(pane);

            // showing is exposed read-only (like ComboBoxBase): no public writer or
            // binding, only show()/close()/toggle() drive it.
            assertFalse(pane.showingProperty() instanceof Property, "showing is exposed read-only");

            pane.show();
            assertTrue(pane.isShowing());
            assertEquals(0.0, drawer.getTranslateX(), EPSILON, "open parks at the edge");
            pane.close();
            assertFalse(pane.isShowing());
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "closed pushes off the right");
        });
    }

    // ==================== Four directions ====================

    @Test
    public void closedTranslateSignAndMagnitudeFollowSide() throws Exception {
        runOnFx(() -> {
            assertClosedTranslate(Side.RIGHT, 200.0, true, +200.0);
            assertClosedTranslate(Side.LEFT, 200.0, true, -200.0);
            assertClosedTranslate(Side.BOTTOM, 150.0, false, +150.0);
            assertClosedTranslate(Side.TOP, 150.0, false, -150.0);
        });
    }

    private void assertClosedTranslate(Side side, double thickness, boolean horizontal, double expected) {
        RXDrawerPane pane = new RXDrawerPane();
        pane.setAnimated(false);
        pane.setSide(side);
        if (horizontal) {
            pane.setPrefDrawerWidth(thickness);
        } else {
            pane.setPrefDrawerHeight(thickness);
        }
        attach(pane);
        Region drawer = drawerPanel(pane);

        pane.show();
        assertEquals(0.0, horizontal ? drawer.getTranslateX() : drawer.getTranslateY(), EPSILON,
                side + " open offset is zero");

        pane.close();
        double actual = horizontal ? drawer.getTranslateX() : drawer.getTranslateY();
        assertEquals(expected, actual, EPSILON, side + " closed offset");
    }

    @Test
    public void directionPseudoClassFollowsSideWithoutLayout() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            assertTrue(pane.getPseudoClassStates().contains(RIGHT));

            pane.setSide(Side.LEFT);
            assertTrue(pane.getPseudoClassStates().contains(LEFT));
            assertFalse(pane.getPseudoClassStates().contains(RIGHT));

            pane.setSide(Side.TOP);
            assertTrue(pane.getPseudoClassStates().contains(TOP));
            assertFalse(pane.getPseudoClassStates().contains(LEFT));

            pane.setSide(Side.BOTTOM);
            assertTrue(pane.getPseudoClassStates().contains(BOTTOM));
            assertFalse(pane.getPseudoClassStates().contains(TOP));
        });
    }

    @Test
    public void showingPseudoClassReflectsShowing() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            attach(pane);
            assertFalse(pane.getPseudoClassStates().contains(SHOWING));

            pane.show();
            assertTrue(pane.getPseudoClassStates().contains(SHOWING));

            pane.close();
            assertFalse(pane.getPseudoClassStates().contains(SHOWING));
        });
    }

    @Test
    public void showingPseudoClassActivatesImmediatelyWhenAnimated() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setAnimationDuration(Duration.millis(500.0));
            attach(pane);

            // :showing tracks the request, so it flips the instant show()/close() is
            // called — not when the slide finishes.
            pane.show();
            assertTrue(pane.getPseudoClassStates().contains(SHOWING));
            pane.close();
            assertFalse(pane.getPseudoClassStates().contains(SHOWING));
        });
    }

    // ==================== Thickness / content sizing ====================

    @Test
    public void computedThicknessFitsDrawerContent() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setAnimated(false);
            // prefDrawerWidth left at USE_COMPUTED_SIZE: the panel fits the content.
            Region content = new Region();
            content.setMinWidth(600.0);
            content.setPrefWidth(600.0);
            content.setMaxWidth(600.0);
            pane.setDrawerContent(content);
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            pane.layout();
            assertEquals(600.0, drawer.getWidth(), EPSILON, "panel fits the content, not the 320 default");
            pane.close();
            assertEquals(600.0, drawer.getTranslateX(), EPSILON, "closed offset matches the panel width");
        });
    }

    @Test
    public void explicitThicknessPinsButNeverTruncatesBelowContentMin() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setAnimated(false);
            Region content = new Region();
            content.setMinWidth(500.0);
            pane.setDrawerContent(content);
            attach(pane);
            Region drawer = drawerPanel(pane);

            // An explicit width below the content min is floored at the min (no truncation).
            pane.setPrefDrawerWidth(360.0);
            pane.show();
            pane.layout();
            assertEquals(500.0, drawer.getWidth(), EPSILON, "thickness floored at the content min");

            // An explicit width above the content min pins exactly.
            pane.close();
            pane.setPrefDrawerWidth(700.0);
            pane.show();
            pane.layout();
            assertEquals(700.0, drawer.getWidth(), EPSILON, "explicit width wider than the min pins");
        });
    }

    @Test
    public void thicknessIsCappedByDrawerContentMax() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setAnimated(false);
            pane.setPrefDrawerWidth(900.0);
            Region content = new Region();
            content.setMaxWidth(400.0);
            pane.setDrawerContent(content);
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            pane.layout();
            assertEquals(400.0, drawer.getWidth(), EPSILON, "thickness capped at the content max");
        });
    }

    @Test
    public void closedTranslateTracksDrawerContentSizeChange() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setAnimated(false);
            Region narrow = new Region();
            narrow.setMinWidth(300.0);
            narrow.setPrefWidth(300.0);
            narrow.setMaxWidth(300.0);
            pane.setDrawerContent(narrow);
            attach(pane);
            Region drawer = drawerPanel(pane);
            assertEquals(300.0, drawer.getTranslateX(), EPSILON, "closed offset parks the initial panel off-screen");

            // Swapping to a wider content while closed must re-snap the closed pose, so
            // the panel stays fully off-screen instead of exposing a sliver.
            Region wide = new Region();
            wide.setMinWidth(700.0);
            wide.setPrefWidth(700.0);
            wide.setMaxWidth(700.0);
            pane.setDrawerContent(wide);
            pane.layout();
            assertEquals(700.0, drawer.getWidth(), EPSILON, "panel grew to the new content width");
            assertEquals(700.0, drawer.getTranslateX(), EPSILON,
                    "closed offset re-snaps to the new width (panel fully off-screen)");
        });
    }

    @Test
    public void closedTranslateTracksSameNodePrefChange() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setAnimated(false);
            Region content = new Region();
            content.setMinWidth(300.0);
            content.setPrefWidth(300.0);
            content.setMaxWidth(300.0);
            pane.setDrawerContent(content);
            attach(pane);
            Region drawer = drawerPanel(pane);
            assertEquals(300.0, drawer.getTranslateX(), EPSILON, "closed offset matches the initial content width");

            // Resize the SAME content node (no swap) while closed: the layout-level
            // thickness check must still re-snap the closed pose.
            content.setMinWidth(700.0);
            content.setPrefWidth(700.0);
            content.setMaxWidth(700.0);
            pane.layout();
            assertEquals(700.0, drawer.getWidth(), EPSILON, "panel grew to the resized content width");
            assertEquals(700.0, drawer.getTranslateX(), EPSILON,
                    "closed offset re-snaps after a same-node resize");
        });
    }

    // ==================== Clip ====================

    @Test
    public void clipTracksPaneSizeInLocalCoordinates() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            attach(pane);
            assertTrue(pane.getClip() instanceof Rectangle, "pane has a rectangular clip");
            Rectangle clip = (Rectangle) pane.getClip();
            assertEquals(0.0, clip.getX(), EPSILON);
            assertEquals(0.0, clip.getY(), EPSILON);
            assertEquals(pane.getWidth(), clip.getWidth(), EPSILON);
            assertEquals(pane.getHeight(), clip.getHeight(), EPSILON);

            pane.resize(WIDTH + 120.0, HEIGHT + 60.0);
            pane.layout();
            assertEquals(WIDTH + 120.0, clip.getWidth(), EPSILON);
            assertEquals(HEIGHT + 60.0, clip.getHeight(), EPSILON);
        });
    }

    // ==================== Real animation path ====================

    @Test
    public void animatedOpenSlidesToTheEdge() throws Exception {
        AtomicReference<Region> drawerRef = new AtomicReference<>();
        CountDownLatch arrived = new CountDownLatch(1);
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setPrefDrawerWidth(THICKNESS);
            pane.setAnimationDuration(Duration.millis(60.0));
            attach(pane);
            Region drawer = drawerPanel(pane);
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "starts closed");
            // finalizeOpen() parks the panel at exactly 0; the tween only reaches
            // there on its final frame, so wait for that rather than any midpoint.
            drawer.translateXProperty().addListener((obs, oldX, newX) -> {
                if (newX.doubleValue() == 0.0) {
                    arrived.countDown();
                }
            });
            pane.show();
            // Intent flips immediately; the Timeline carries the translate to zero.
            assertTrue(pane.isShowing());
            drawerRef.set(drawer);
        });
        assertTrue(arrived.await(3, TimeUnit.SECONDS), "animated open slides to the edge");
        runOnFx(() -> assertEquals(0.0, drawerRef.get().getTranslateX(), EPSILON));
    }

    @Test
    public void disablingAnimationMidSlideDoesNotSnapAndAppliesNext() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setPrefDrawerWidth(THICKNESS);
            pane.setAnimationDuration(Duration.millis(500.0));
            AtomicBoolean opened = new AtomicBoolean(false);
            pane.setOnShown(e -> opened.set(true));
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            // Disabling animation mid-slide no longer force-settles the running slide:
            // the open Timeline is still in flight, so SHOWN has not fired.
            pane.setAnimated(false);
            assertFalse(opened.get(), "disabling animation mid-slide does not settle the running slide");

            // The new setting applies to the next transition: the close is instant.
            pane.close();
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "next transition is instant once disabled");
        });
    }

    @Test
    public void zeroDurationMidSlideDoesNotSnapAndAppliesNext() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setPrefDrawerWidth(THICKNESS);
            pane.setAnimationDuration(Duration.millis(500.0));
            AtomicBoolean opened = new AtomicBoolean(false);
            pane.setOnShown(e -> opened.set(true));
            attach(pane);
            Region drawer = drawerPanel(pane);

            pane.show();
            // Dropping the duration to ZERO mid-slide does not settle the running slide either.
            pane.setAnimationDuration(Duration.ZERO);
            assertFalse(opened.get(), "zero duration mid-slide does not settle the running slide");

            // ZERO duration disables animation for the next transition: the close is instant.
            pane.close();
            assertEquals(THICKNESS, drawer.getTranslateX(), EPSILON, "next transition is instant at zero duration");
        });
    }

    // ==================== Dispose / scene removal ====================

    @Test
    public void disposeClearsClipAndIsClean() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            attach(pane);
            pane.show();
            pane.close();

            Skin<?> skin = pane.getSkin();
            assertNotNull(skin);
            skin.dispose();
            assertNull(pane.getClip(), "dispose releases the clip");
        });
    }

    @Test
    public void switchingToAnotherSkinClassRemovesOnlyTheOldSkinsNodesAndClip() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = rightDrawer();
            Label content = new Label("content");
            Label drawerContent = new Label("drawer");
            pane.setContent(content);
            pane.setDrawerContent(drawerContent);
            attach(pane);
            pane.show();

            ReplacementSkin.install(pane).assertOldSkinCleanedUp();
            assertNull(content.getParent(), "the content is released");
            assertNull(drawerContent.getParent(), "the drawer content is released");
        });
    }

    @Test
    public void sceneRemovalSettlesTheSlide() throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setSide(Side.RIGHT);
            pane.setPrefDrawerWidth(THICKNESS);
            pane.setAnimationDuration(Duration.millis(500.0));
            Scene scene = new Scene(pane);
            pane.resize(WIDTH, HEIGHT);
            pane.applyCss();
            pane.layout();
            Region drawer = drawerPanel(pane);

            pane.show();
            assertTrue(pane.isShowing());
            // Detaching mid-slide stops the Timeline and settles to the open pose.
            scene.setRoot(new Region());
            assertEquals(0.0, drawer.getTranslateX(), EPSILON);
        });
    }

    // ==================== Helpers ====================

    private static RXDrawerPane rightDrawer() {
        RXDrawerPane pane = new RXDrawerPane();
        pane.setSide(Side.RIGHT);
        pane.setPrefDrawerWidth(THICKNESS);
        pane.setAnimated(false);
        return pane;
    }

    private static Region drawerPanel(RXDrawerPane pane) {
        Region drawer = (Region) pane.lookup(".drawer-wrapper");
        assertNotNull(drawer, "drawer wrapper exists");
        return drawer;
    }

    private static void attach(RXDrawerPane pane) {
        new Scene(pane);
        pane.resize(WIDTH, HEIGHT);
        pane.applyCss();
        pane.layout();
    }

    private static boolean isDescendant(Node node, Parent ancestor) {
        Node current = node;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        Throwable thrown = error.get();
        if (thrown instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (thrown != null) {
            throw new RuntimeException(thrown);
        }
    }
}
