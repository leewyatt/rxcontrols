package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXPlacement;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.PopupControl;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lifecycle, sizing and arrow tests for {@link RXPopupSupport}. The pure state-machine
 * cases run without a shown window; the window-level cases (actual popup window
 * size per width mode, max-height cap, owner-node migration, owner-window
 * listener release) show a real {@link Stage} and are tagged {@code "ui"} so a
 * headless CI can exclude them ({@code -DexcludedGroups=ui}). The cascader
 * end-to-end popup paths are covered in {@code RXCascaderPopupTest}.
 */
public class RXPopupSupportTest {

    private static final String TEST_POPUP_CLASS = "rx-popup-support-test";
    private static final double GAP = 6.0;
    private static final List<String> ARROW_PSEUDO_CLASSES =
            List.of("arrow-top", "arrow-bottom", "arrow-left", "arrow-right");

    private Stage stage;

    /**
     * Starts the JavaFX toolkit so {@link javafx.scene.control.PopupControl} can be
     * constructed, and keeps it alive across window hides.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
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
        // The window-level tests hide real windows; with the default implicit
        // exit, hiding the last one would shut the toolkit down for the fork.
        Platform.setImplicitExit(false);
    }

    /**
     * Hides any leaked test popup and the test stage after each test.
     *
     * @throws InterruptedException if the FX task is interrupted
     */
    @AfterEach
    public void cleanup() throws InterruptedException {
        runOnFx(() -> {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof PopupControl
                        && ((PopupControl) window).getStyleClass().contains(TEST_POPUP_CLASS)) {
                    window.hide();
                }
            }
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== State machine (no shown window) ====================

    @Test
    public void initiallyNotShowing() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            assertNotNull(support.showingProperty(), "showing property should exist");
            assertFalse(support.isShowing(), "a fresh support is not showing");
            assertFalse(support.showingProperty().get(), "showing property is false initially");
        });
    }

    @Test
    public void showWithDetachedAnchorRollsBackAndNotifiesHidden() throws InterruptedException {
        AtomicBoolean hiddenNotified = new AtomicBoolean(false);
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.setOnHidden(() -> hiddenNotified.set(true));
            // A node not attached to a scene cannot host a popup: show must roll the
            // logical showing state back and notify the host via onHidden.
            support.show(new Button("anchor"));
            assertFalse(support.isShowing(), "cannot show against a detached anchor");
        });
        // hiddenNotified is asserted after the FX task drains.
        if (!hiddenNotified.get()) {
            throw new AssertionError("onHidden must fire when show rolls back");
        }
    }

    @Test
    public void showWithUnshownOwnerWindowRollsBackAndNotifiesHidden() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = new Region();
            anchor.setPrefSize(100, 30);
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(anchor), 200, 90));
            // The stage is intentionally never shown: PopupWindow.showImpl silently
            // refuses to show against a non-showing root window.
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hidden = new AtomicInteger();
            support.setOnHidden(hidden::incrementAndGet);
            support.show(anchor);
            assertFalse(support.isShowing(), "show against an un-shown owner window must roll back");
            assertEquals(1, hidden.get(), "the failed show must notify onHidden");
        });
    }

    @Test
    public void nullAnchorShowIsIgnored() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.show(null);
            assertFalse(support.isShowing(), "null anchor is ignored, stays hidden");
        });
    }

    @Test
    public void hideWhenNotShowingIsNoOp() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.hide();
            assertFalse(support.isShowing());
        });
    }

    @Test
    public void configSettersAreSafeWhenHidden() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.setPlacement(RXPlacement.TOP_END);
            support.setPlacement(null);
            support.setOffset(4, 6);
            support.setWidthMode(RXPopupWidthMode.MATCH_ANCHOR_WIDTH);
            support.setWidthMode(null);
            support.setAutoHide(false);
            support.setHideOnEscape(false);
            support.setConsumeAutoHidingEvents(true);
            support.setPopupStyleClass("rx-suggestion-popup");
            support.setPopupStyleClass(null);
            support.setOnHidden(null);
            support.setArrowVisible(true);
            support.setArrowVisible(false);
            support.requestReposition();
            assertFalse(support.isShowing(), "configuration while hidden never shows");
        });
    }

    @Test
    public void setAnchorRebindWhileHiddenIsSafe() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.setAnchor(new Button("first"));
            support.setAnchor(new Button("second"));
            assertFalse(support.isShowing(), "rebinding while hidden never shows");
        });
    }

    @Test
    public void setAnchorSameNodeIsNoOp() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            Button anchor = new Button("anchor");
            support.setAnchor(anchor);
            support.setAnchor(anchor);
            assertFalse(support.isShowing());
        });
    }

    @Test
    public void disposeIsIdempotent() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = new RXPopupSupport(new Region());
            support.dispose();
            support.dispose();
            support.show(new Button("anchor"));
            assertFalse(support.isShowing(), "a disposed support ignores show");
        });
    }

    // ==================== Window-level sizing ====================

    @Test
    @Tag("ui")
    public void preferAnchorWidthWidensPopupWindowToAnchor() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(300);
            RXPopupSupport support = newTestSupport(sizedContent(180, 100));
            // PREFER_ANCHOR_WIDTH is the default width mode.
            support.show(anchor);
            assertTrue(support.isShowing(), "precondition: popup is showing");
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> popupRef.get().getWidth() >= 300 - 0.5,
                () -> "PREFER_ANCHOR_WIDTH must widen the popup window to at least the anchor"
                        + " width, got " + popupRef.get().getWidth());
    }

    @Test
    @Tag("ui")
    public void matchAnchorWidthForcesPopupWindowToAnchorWidth() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(300);
            RXPopupSupport support = newTestSupport(sizedContent(420, 100));
            support.setWidthMode(RXPopupWidthMode.MATCH_ANCHOR_WIDTH);
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> Math.abs(card(popupRef.get()).getWidth() - 300) <= 1.0,
                () -> "MATCH_ANCHOR_WIDTH must force the popup card to the anchor width, got "
                        + card(popupRef.get()).getWidth());
    }

    @Test
    @Tag("ui")
    public void prefContentKeepsPopupWindowAtContentWidth() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(300);
            RXPopupSupport support = newTestSupport(sizedContent(180, 100));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> Math.abs(card(popupRef.get()).getWidth() - (180 + edgeWidth(popupRef.get()))) <= 1.0,
                () -> "PREF_CONTENT keeps the popup card at the content width, got "
                        + card(popupRef.get()).getWidth());
    }

    @Test
    @Tag("ui")
    public void maxHeightCapKeepsPopupWindowOnScreen() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            Region anchor = newShownAnchor(200);
            // Anchor near the middle of the screen with content taller than the
            // whole screen: neither side fits, so the resolved geometry caps.
            stage.setY(screen.getMinY() + screen.getHeight() / 2 - 45);
            RXPopupSupport support = newTestSupport(sizedContent(200, screen.getHeight() * 2));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> {
            PopupControl popup = popupRef.get();
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            return popup.getHeight() < screen.getHeight()
                    && popup.getAnchorY() >= screen.getMinY() - 0.5
                    && popup.getAnchorY() + popup.getHeight() <= screen.getMaxY() + 2.0;
        }, () -> "the max-height cap must shrink the popup window to fit the screen, got height "
                + popupRef.get().getHeight());
    }

    @Test
    @Tag("ui")
    public void screenPointShowsAtDegenerateAnchor() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<double[]> pointRef = new AtomicReference<>();
        runOnFx(() -> {
            Region owner = newShownAnchor(150);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            double px = screen.getMinX() + 200;
            double py = screen.getMinY() + 200;
            pointRef.set(new double[]{px, py});
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            // A zero-size degenerate anchor rect at (px, py): BOTTOM_START opens with
            // the popup's top-left at the point (fits on screen, so no flip / shift).
            support.show(owner, px, py);
            assertTrue(support.isShowing(), "screen-point show shows the popup");
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> {
            PopupControl popup = popupRef.get();
            double[] point = pointRef.get();
            return Math.abs(popup.getAnchorX() - point[0]) <= 1.5
                    && Math.abs(popup.getAnchorY() - point[1]) <= 1.5;
        }, () -> "screen-point popup must anchor at the point, got ("
                + popupRef.get().getAnchorX() + ", " + popupRef.get().getAnchorY() + ")");
    }

    @Test
    @Tag("ui")
    public void screenPointFollowsWindowMove() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Double> beforeX = new AtomicReference<>();
        runOnFx(() -> {
            Region owner = newShownAnchor(150);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(owner, screen.getMinX() + 200, screen.getMinY() + 200);
            assertTrue(support.isShowing(), "precondition: screen-point show");
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
            beforeX.set(popupRef.get().getAnchorX());
            stage.setX(stage.getX() + 40);
        });
        runOnFx(() -> assertEquals(beforeX.get() + 40, popupRef.get().getAnchorX(), 2.0,
                "the point is kept relative to the owner, so a window move carries the popup"));
    }

    @Test
    @Tag("ui")
    public void preferAnchorWidthShrinksWithContent() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Region> contentRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(200);
            Region content = sizedContent(400, 100);
            contentRef.set(content);
            newTestSupport(content).show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> Math.abs(card(popupRef.get()).getWidth() - (400 + edgeWidth(popupRef.get()))) <= 1.0,
                () -> "precondition: popup card at the content width, got " + card(popupRef.get()).getWidth());
        runOnFx(() -> contentRef.get().setPrefWidth(250));
        waitForFxCondition(() -> Math.abs(card(popupRef.get()).getWidth() - (250 + edgeWidth(popupRef.get()))) <= 1.0,
                () -> "the popup card must shrink with the content, got " + card(popupRef.get()).getWidth());
    }

    @Test
    @Tag("ui")
    public void cappedHeightShrinksWithContent() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Region> contentRef = new AtomicReference<>();
        runOnFx(() -> {
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            Region anchor = newShownAnchor(200);
            stage.setY(screen.getMinY() + screen.getHeight() / 2 - 45);
            Region content = sizedContent(200, screen.getHeight() * 2);
            contentRef.set(content);
            RXPopupSupport support = newTestSupport(content);
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
        });
        waitForFxCondition(() -> popupRef.get().getHeight() < Screen.getPrimary().getVisualBounds().getHeight(),
                () -> "precondition: the popup window is capped, got " + popupRef.get().getHeight());
        runOnFx(() -> contentRef.get().setPrefHeight(120));
        waitForFxCondition(() -> Math.abs(card(popupRef.get()).getHeight() - (120 + edgeHeight(popupRef.get()))) <= 1.0,
                () -> "a capped popup card must shrink with the content, got " + card(popupRef.get()).getHeight());
    }

    @Test
    @Tag("ui")
    public void endAlignedContentBelowItsPrefWidthKeepsVisibleEdgeOnAnchor() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<Region> contentRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = sizedContent(200, 30);
            anchor.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(anchor), 500, 100));
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setX(screen.getMinX() + 400);
            stage.setY(screen.getMinY() + 60);
            stage.show();
            Region content = sizedContent(400, 80);
            content.setMaxWidth(240);
            RXPopupSupport support = newTestSupport(content);
            support.setPlacement(RXPlacement.BOTTOM_END);
            support.show(anchor);
            anchorRef.set(anchor);
            contentRef.set(content);
        });
        // The window edge can line up while the content sits centered inside a
        // wider window, so the check is on the content's own bounds.
        waitForFxCondition(() -> Math.abs(screenBounds(contentRef.get()).getMaxX()
                        - screenBounds(anchorRef.get()).getMaxX()) <= 1.5,
                () -> "the visible content's end edge must align with the anchor's, off by "
                        + (screenBounds(contentRef.get()).getMaxX() - screenBounds(anchorRef.get()).getMaxX()));
    }

    @Test
    @Tag("ui")
    public void cardEdgesLineUpWithTheAnchor() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = sizedContent(200, 30);
            anchor.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(anchor), 500, 100));
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setX(screen.getMinX() + 400);
            stage.setY(screen.getMinY() + screen.getHeight() / 2);
            stage.show();
            RXPopupSupport support = newTestSupport(sizedContent(120, 80));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.setPlacement(RXPlacement.TOP_END);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
        });
        // The card's edge (the shell's padding) is part of the measured size: without
        // it an end-aligned card overhangs the anchor and one above overlaps it.
        waitForFxCondition(() -> {
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds anchor = screenBounds(anchorRef.get());
            return Math.abs(card.getMaxX() - anchor.getMaxX()) <= 0.5
                    && Math.abs(card.getMaxY() - anchor.getMinY()) <= 0.5;
        }, () -> "the card must end on the anchor's end edge and sit right above it, got card "
                + screenBounds(card(popupRef.get())) + " for anchor " + screenBounds(anchorRef.get()));
    }

    @Test
    @Tag("ui")
    public void flippedContentBelowItsPrefHeightKeepsVisibleEdgeOnAnchor() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<Region> contentRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(200);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            // Too little room below the anchor: the popup opens above.
            stage.setY(screen.getMaxY() - 200);
            Region content = sizedContent(200, 2000);
            content.setMaxHeight(240);
            RXPopupSupport support = newTestSupport(content);
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(anchor);
            anchorRef.set(anchor);
            contentRef.set(content);
        });
        waitForFxCondition(() -> Math.abs(screenBounds(anchorRef.get()).getMinY()
                        - screenBounds(contentRef.get()).getMaxY()) <= 1.5,
                () -> "the visible content's bottom edge must sit on the anchor's top, off by "
                        + (screenBounds(anchorRef.get()).getMinY() - screenBounds(contentRef.get()).getMaxY()));
    }

    // ==================== Arrow ====================

    @Test
    @Tag("ui")
    public void theArrowIsOffByDefaultAndOffLeavesNoTrace() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<RXPopupSupport> supportRef = new AtomicReference<>();
        AtomicReference<Bounds> plainCard = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            RXPopupSupport support = newTestSupport(sizedContent(180, 100));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.setOffset(0, GAP);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
            supportRef.set(support);
        });
        waitForFxCondition(() -> Math.abs(screenBounds(card(popupRef.get())).getMinY()
                        - (screenBounds(anchorRef.get()).getMaxY() + GAP)) <= 0.5,
                () -> "precondition: the card sits the gap below the anchor");
        runOnFx(() -> {
            Region card = card(popupRef.get());
            assertEquals(1, card.getChildrenUnmodifiable().size(), "the shell holds only the content");
            assertNull(arrow(popupRef.get()), "no arrow node by default");
            assertNoArrowPseudoClass(card);
            plainCard.set(screenBounds(card));
            supportRef.get().setArrowVisible(true);
        });
        waitForFxCondition(() -> arrow(popupRef.get()) != null
                        && screenBounds(card(popupRef.get())).getMinY() > plainCard.get().getMinY() + 0.5,
                () -> "precondition: the arrow pushes the card away from the anchor");
        runOnFx(() -> supportRef.get().setArrowVisible(false));
        waitForFxCondition(() -> screenBounds(card(popupRef.get())).equals(plainCard.get()),
                () -> "turning the arrow off must put the card back exactly, got "
                        + screenBounds(card(popupRef.get())) + " instead of " + plainCard.get());
        runOnFx(() -> {
            Region card = card(popupRef.get());
            assertEquals(1, card.getChildrenUnmodifiable().size(), "the arrow node is removed again");
            assertNull(arrow(popupRef.get()));
            assertNoArrowPseudoClass(card);
            assertEquals(NodeOrientation.INHERIT, popupRef.get().getScene().getRoot().getNodeOrientation(),
                    "the popup root's orientation is put back");
        });
    }

    @Test
    @Tag("ui")
    public void theArrowSitsOnTheTopEdgeBelowTheAnchorAndPointsAtIt() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            RXPopupSupport support = newArrowSupport(sizedContent(180, 100), RXPlacement.BOTTOM_START);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
        });
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return hasArrowPseudoClass(card(popupRef.get()), "arrow-top")
                    && near(arrow.getWidth(), 16) && near(arrow.getHeight(), 8)
                    && near(arrow.getMinY(), anchor.getMaxY() + GAP)
                    && near(arrow.getMaxY(), card.getMinY() + 1)
                    && near(centerX(arrow), centerX(anchor));
        }, () -> describeArrow(anchorRef.get(), popupRef.get()));
    }

    @Test
    @Tag("ui")
    public void theArrowBaseCoversTheWholeOutlineAtAFractionalScale() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            RXPopupSupport support = newArrowSupport(sizedContent(180, 100), RXPlacement.BOTTOM_START);
            support.show(anchor);
            PopupControl popup = findTestPopup();
            // At 1.25 the 1px outline covers one row of device pixels and a quarter
            // of the next; the arrow's base has to reach past both (1.6 = 2 rows).
            popup.setRenderScaleX(1.25);
            popup.setRenderScaleY(1.25);
            popup.getScene().getRoot().applyCss();
            popup.getScene().getRoot().layout();
            Region arrow = arrow(popup);
            assertEquals(1.6, arrow.getLayoutY() + arrow.getHeight(), 1e-6);
        });
    }

    @Test
    @Tag("ui")
    public void theArrowMovesToTheBottomEdgeWhenThePopupFlipsAbove() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setY(screen.getMaxY() - 200);
            RXPopupSupport support = newArrowSupport(sizedContent(180, 300), RXPlacement.BOTTOM_START);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
        });
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return hasArrowPseudoClass(card(popupRef.get()), "arrow-bottom")
                    && near(arrow.getMaxY(), anchor.getMinY() - GAP)
                    && near(arrow.getMinY(), card.getMaxY() - 1)
                    && near(centerX(arrow), centerX(anchor));
        }, () -> describeArrow(anchorRef.get(), popupRef.get()));
    }

    @Test
    @Tag("ui")
    public void theArrowSitsOnTheLeftEdgeOfAPopupOnTheRight() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            RXPopupSupport support = newArrowSupport(sizedContent(180, 100), RXPlacement.RIGHT_START);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
        });
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return hasArrowPseudoClass(card(popupRef.get()), "arrow-left")
                    && near(arrow.getWidth(), 8) && near(arrow.getHeight(), 16)
                    && near(arrow.getMinX(), anchor.getMaxX() + GAP)
                    && near(arrow.getMaxX(), card.getMinX() + 1)
                    && near(centerY(arrow), centerY(anchor));
        }, () -> describeArrow(anchorRef.get(), popupRef.get()));
    }

    @Test
    @Tag("ui")
    public void theArrowKeepsPointingAtTheAnchorWhenTheCardIsShiftedOnScreen() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(40);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setX(screen.getMaxX() - 100);
            RXPopupSupport support = newArrowSupport(sizedContent(300, 100), RXPlacement.BOTTOM_START);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
        });
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return card.getMinX() < anchor.getMinX() - 1
                    && near(centerX(arrow), centerX(anchor));
        }, () -> "the shifted card must keep its arrow on the anchor: "
                + describeArrow(anchorRef.get(), popupRef.get()));
    }

    @Test
    @Tag("ui")
    public void theArrowFollowsAMirroredPopupUnderRightToLeft() throws InterruptedException {
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<RXPopupSupport> supportRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(100);
            stage.getScene().setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            RXPopupSupport support = newArrowSupport(sizedContent(180, 100), RXPlacement.BOTTOM_START);
            support.show(anchor);
            anchorRef.set(anchor);
            popupRef.set(findTestPopup());
            supportRef.set(support);
            assertEquals(NodeOrientation.RIGHT_TO_LEFT, popupRef.get().getScene().getEffectiveNodeOrientation(),
                    "precondition: the popup scene follows the owner window into right-to-left");
            assertEquals(NodeOrientation.RIGHT_TO_LEFT, contentOf(popupRef.get()).getEffectiveNodeOrientation(),
                    "the content keeps the anchor's orientation");
        });
        // START is the anchor's right edge here; the arrow is still on the anchor.
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return hasArrowPseudoClass(card(popupRef.get()), "arrow-top")
                    && near(card.getMaxX(), anchor.getMaxX())
                    && near(arrow.getMinY(), anchor.getMaxY() + GAP)
                    && near(centerX(arrow), centerX(anchor));
        }, () -> describeArrow(anchorRef.get(), popupRef.get()));
        runOnFx(() -> {
            supportRef.get().setPlacement(RXPlacement.RIGHT_START);
            supportRef.get().setOffset(GAP, 0);
        });
        waitForFxCondition(() -> {
            Bounds anchor = screenBounds(anchorRef.get());
            Bounds card = screenBounds(card(popupRef.get()));
            Bounds arrow = screenBounds(arrow(popupRef.get()));
            return hasArrowPseudoClass(card(popupRef.get()), "arrow-left")
                    && near(arrow.getWidth(), 8)
                    && near(arrow.getMinX(), anchor.getMaxX() + GAP)
                    && near(arrow.getMaxX(), card.getMinX() + 1)
                    && near(centerY(arrow), centerY(anchor));
        }, () -> describeArrow(anchorRef.get(), popupRef.get()));
    }

    // ==================== Window-level lifecycle ====================

    @Test
    @Tag("ui")
    public void setAnchorNullWhileShowingRollsBackAndNotifiesHidden() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hidden = new AtomicInteger();
            support.setOnHidden(hidden::incrementAndGet);
            support.show(anchor);
            assertTrue(support.isShowing(), "precondition: popup is showing");
            support.setAnchor(null);
            assertFalse(support.isShowing(), "clearing the anchor while showing must report hidden");
            assertEquals(1, hidden.get(), "exactly one onHidden for the anchor-cleared hide");
        });
    }

    @Test
    @Tag("ui")
    public void showOnDifferentAnchorMigratesOwnerNode() throws InterruptedException {
        runOnFx(() -> {
            Region first = sizedContent(100, 30);
            Region second = sizedContent(100, 30);
            VBox root = new VBox(8, first, second);
            stage = new Stage();
            stage.setScene(new Scene(root, 220, 120));
            stage.show();
            root.applyCss();
            root.layout();
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.show(first);
            PopupControl popup = findTestPopup();
            assertNotNull(popup, "popup window should be present");
            assertSame(first, popup.getOwnerNode(), "precondition: owner is the first anchor");
            support.show(second);
            assertTrue(support.isShowing(), "still logically showing across the migration");
            assertSame(second, popup.getOwnerNode(),
                    "show on another anchor must migrate the framework ownerNode");
        });
    }

    @Test
    @Tag("ui")
    public void hiddenPopupIsReclaimableWhileOwnerWindowLives() throws InterruptedException {
        AtomicReference<WeakReference<RXPopupSupport>> probe = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(120);
            StackPane root = (StackPane) anchor.getParent();
            RXPopupSupport support = newTestSupport(sizedContent(150, 80));
            support.show(anchor);
            assertTrue(support.isShowing(), "precondition: popup is showing");
            support.hide();
            assertFalse(support.isShowing());
            // Drop the anchor too: its listeners legitimately live until a rebind
            // or dispose. What is under test is the owner-window listener set,
            // which must not pin the support island after a hide.
            root.getChildren().remove(anchor);
            probe.set(new WeakReference<>(support));
        });
        // The stage stays showing during the GC probe, so a leaked owner-window
        // listener would keep the support strongly reachable.
        assertReclaimable(probe.get(),
                "a hidden support must not be pinned by its owner window's listeners");
    }

    @Test
    @Tag("ui")
    public void hoverTracksThePointerOverThePopupWindowAndClearsOnHide() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            Region content = sizedContent(120, 60);
            RXPopupSupport support = newTestSupport(content);
            support.show(anchor);
            Scene popupScene = content.getScene();
            assertFalse(support.isHover());

            Event.fireEvent(popupScene, pointer(MouseEvent.MOUSE_ENTERED_TARGET));
            assertTrue(support.isHover(), "entering the window, on the shadow");
            Event.fireEvent(content, pointer(MouseEvent.MOUSE_ENTERED_TARGET));
            Event.fireEvent(content, pointer(MouseEvent.MOUSE_EXITED_TARGET));
            assertTrue(support.isHover(), "moving onto and off a node inside keeps it");
            Event.fireEvent(popupScene, pointer(MouseEvent.MOUSE_EXITED_TARGET));
            assertFalse(support.isHover(), "leaving the window");

            Event.fireEvent(popupScene, pointer(MouseEvent.MOUSE_ENTERED_TARGET));
            support.hide();
            assertFalse(support.isHover(), "a window hidden under the pointer sends no exit");
        });
    }

    @Test
    @Tag("ui")
    public void repositionFollowsWindowMoveAfterReshow() throws InterruptedException {
        AtomicReference<RXPopupSupport> supportRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Double> beforeX = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(200);
            RXPopupSupport support = newTestSupport(sizedContent(150, 80));
            supportRef.set(support);
            support.show(anchor);
            support.hide();
            support.show(anchor);
            assertTrue(support.isShowing(), "precondition: popup re-shown after a hide");
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
            beforeX.set(popupRef.get().getAnchorX());
            stage.setX(stage.getX() + 40);
        });
        runOnFx(() -> assertEquals(beforeX.get() + 40, popupRef.get().getAnchorX(), 2.0,
                "a window move must reposition the popup after a hide + re-show"));
    }

    @Test
    @Tag("ui")
    public void nodeShowAfterScreenPointReinstallsAnchorFollow() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Double> beforeX = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            // Screen-point mode first, then hide, then node mode on the SAME anchor:
            // the node-mode re-show must reinstall the anchor follow-listeners.
            support.show(anchor, screen.getMinX() + 150, screen.getMinY() + 150);
            support.hide();
            support.show(anchor);
            assertTrue(support.isShowing(), "precondition: node-mode re-show");
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
            beforeX.set(popupRef.get().getAnchorX());
            // Move the anchor within its scene: node mode must reposition to follow.
            anchor.setTranslateX(40);
        });
        waitForFxCondition(() -> Math.abs(popupRef.get().getAnchorX() - (beforeX.get() + 40)) <= 2.0,
                () -> "after a point->node transition the popup must follow the anchor's in-scene move, got "
                        + popupRef.get().getAnchorX() + " expected ~" + (beforeX.get() + 40));
    }

    @Test
    @Tag("ui")
    public void popupFollowsRepeatedAnchorAndAncestorMoves() throws InterruptedException {
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        AtomicReference<Pane> holderRef = new AtomicReference<>();
        AtomicReference<Double> startX = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = sizedContent(120, 30);
            anchor.relocate(10, 10);
            Pane holder = new Pane(anchor);
            holder.relocate(20, 20);
            stage = new Stage();
            stage.setScene(new Scene(new Pane(holder), 400, 200));
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setX(screen.getMinX() + 60);
            stage.setY(screen.getMinY() + 60);
            stage.show();
            RXPopupSupport support = newTestSupport(sizedContent(150, 80));
            support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertNotNull(popupRef.get(), "popup window should be present");
            startX.set(popupRef.get().getAnchorX());
            anchorRef.set(anchor);
            holderRef.set(holder);
        });
        // The anchor's bounds / transform properties are deliberately never read
        // here: a read would re-validate them and hide a missed notification.
        moveAndExpectShift(() -> anchorRef.get().setTranslateX(30), popupRef, startX.get(), 30);
        moveAndExpectShift(() -> anchorRef.get().setTranslateX(60), popupRef, startX.get(), 60);
        moveAndExpectShift(() -> holderRef.get().setTranslateX(40), popupRef, startX.get(), 100);
        moveAndExpectShift(() -> holderRef.get().setTranslateX(80), popupRef, startX.get(), 140);
    }

    // ==================== Entrance ====================

    private static final String FADE_ON = ".rx-popup { -rx-animated: true; }";

    @Test
    @Tag("ui")
    public void byDefaultTheWindowShowsAtOnce() throws InterruptedException {
        runOnFx(() -> {
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.show(newShownAnchor(150));
            assertEquals(1.0, findTestPopup().getOpacity(), 1e-9);
        });
    }

    @Test
    @Tag("ui")
    public void animatedTrueInTheOwnerStylesheetFadesTheWindowIn() throws Exception {
        String sheet = stylesheet(FADE_ON);
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            anchor.getScene().getStylesheets().add(sheet);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.show(anchor);
            popupRef.set(findTestPopup());
            assertEquals(0.0, popupRef.get().getOpacity(), 1e-9, "transparent when it opens");
        });
        waitForFxCondition(() -> popupRef.get().getOpacity() == 1.0,
                () -> "the fade ends opaque, got " + popupRef.get().getOpacity());
    }

    @Test
    @Tag("ui")
    public void aZeroDurationShowsTheWindowAtOnce() throws Exception {
        String sheet = stylesheet(".rx-popup { -rx-animated: true; -rx-animation-duration: 0ms; }");
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            anchor.getScene().getStylesheets().add(sheet);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.show(anchor);
            assertEquals(1.0, findTestPopup().getOpacity(), 1e-9);
        });
    }

    @Test
    @Tag("ui")
    public void aHideDuringTheFadeLeavesTheWindowOpaqueAndTheNextOpeningFadesAgain() throws Exception {
        String sheet = stylesheet(FADE_ON);
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            anchor.getScene().getStylesheets().add(sheet);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.show(anchor);
            PopupControl popup = findTestPopup();
            support.hide();
            assertEquals(1.0, popup.getOpacity(), 1e-9, "a hidden window is left opaque");
            support.show(anchor);
            assertEquals(0.0, popup.getOpacity(), 1e-9, "the next opening fades in again");
        });
    }

    @Test
    @Tag("ui")
    public void aRebindWhileShowingDoesNotFadeAgain() throws Exception {
        String sheet = stylesheet(FADE_ON);
        AtomicReference<RXPopupSupport> supportRef = new AtomicReference<>();
        AtomicReference<Region> secondRef = new AtomicReference<>();
        AtomicReference<PopupControl> popupRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            anchor.getScene().getStylesheets().add(sheet);
            Region second = sizedContent(60, 30);
            ((StackPane) anchor.getParent()).getChildren().add(second);
            secondRef.set(second);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            supportRef.set(support);
            support.show(anchor);
            popupRef.set(findTestPopup());
        });
        waitForFxCondition(() -> popupRef.get().getOpacity() == 1.0, () -> "precondition: the fade ended");
        runOnFx(() -> {
            supportRef.get().setAnchor(secondRef.get());
            assertTrue(popupRef.get().isShowing());
            assertEquals(1.0, popupRef.get().getOpacity(), 1e-9);
        });
    }

    @Test
    @Tag("ui")
    public void suppressNextEntranceSkipsOneFade() throws Exception {
        String sheet = stylesheet(FADE_ON);
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            anchor.getScene().getStylesheets().add(sheet);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            support.suppressNextEntrance();
            support.show(anchor);
            PopupControl popup = findTestPopup();
            assertEquals(1.0, popup.getOpacity(), 1e-9, "the suppressed opening shows at once");
            support.hide();
            support.show(anchor);
            assertEquals(0.0, popup.getOpacity(), 1e-9, "only one opening is skipped");
        });
    }

    // ==================== Interrupted shows ====================

    @Test
    @Tag("ui")
    public void aShowingListenerThatHidesOrDisposesEndsTheShow() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport hidden = newTestSupport(sizedContent(120, 60));
            hidden.showingProperty().addListener((obs, was, now) -> {
                if (now) {
                    hidden.hide();
                }
            });
            hidden.show(anchor);
            assertFalse(hidden.isShowing());
            assertNull(findTestPopup(), "no window is left on screen");

            RXPopupSupport disposed = newTestSupport(sizedContent(120, 60));
            disposed.showingProperty().addListener((obs, was, now) -> {
                if (now) {
                    disposed.dispose();
                }
            });
            disposed.show(anchor);
            assertNull(findTestPopup(), "no window is left on screen");
        });
    }

    @Test
    @Tag("ui")
    public void aPointTheOwnerCannotMapLeavesTheShowingPopupOpen() throws InterruptedException {
        runOnFx(() -> {
            Region owner = newShownAnchor(150);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hiddenCalls = new AtomicInteger();
            support.setOnHidden(hiddenCalls::incrementAndGet);
            support.show(owner, screen.getMinX() + 200, screen.getMinY() + 200);
            assertNotNull(findTestPopup());
            owner.setScaleX(0.0);
            support.show(owner, screen.getMinX() + 220, screen.getMinY() + 200);
            assertTrue(support.isShowing());
            assertNotNull(findTestPopup());
            assertEquals(0, hiddenCalls.get());
        });
    }

    // ==================== Showing again while hiding ====================

    /** A show from the hidden callback of hide() opens the window again before hide() returns. */
    @Test
    @Tag("ui")
    public void aShowFromTheHiddenCallbackOpensTheWindowAgain() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hiddenCalls = new AtomicInteger();
            support.setOnHidden(() -> {
                if (hiddenCalls.incrementAndGet() == 1) {
                    support.show(anchor);
                }
            });
            support.show(anchor);
            support.hide();
            assertTrue(support.isShowing());
            assertNotNull(findTestPopup());

            support.hide();
            assertFalse(support.isShowing());
            assertNull(findTestPopup());
            assertEquals(2, hiddenCalls.get());
        });
    }

    /** The same holds for a hide JavaFX starts on the window itself, as auto-hide does. */
    @Test
    @Tag("ui")
    public void aShowFromTheHiddenCallbackOfAWindowSideHideOpensTheWindowAgain() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hiddenCalls = new AtomicInteger();
            support.setOnHidden(() -> {
                if (hiddenCalls.incrementAndGet() == 1) {
                    support.show(anchor);
                }
            });
            support.show(anchor);
            findTestPopup().hide();
            assertTrue(support.isShowing());
            assertNotNull(findTestPopup());

            findTestPopup().hide();
            assertFalse(support.isShowing());
            assertEquals(2, hiddenCalls.get());
        });
    }

    /** A show from the hidden callback onto another anchor leaves the old anchor no say. */
    @Test
    @Tag("ui")
    public void aShowOnAnotherAnchorFromTheHiddenCallbackStaysWhenTheOldAnchorGoes() throws InterruptedException {
        runOnFx(() -> {
            Region first = sizedContent(80, 30);
            Region second = sizedContent(80, 30);
            stage = new Stage();
            stage.setScene(new Scene(new VBox(first, second), 200, 120));
            stage.show();
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
            RXPopupSupport support = newTestSupport(sizedContent(120, 60));
            AtomicInteger hiddenCalls = new AtomicInteger();
            support.setOnHidden(() -> {
                if (hiddenCalls.incrementAndGet() == 1) {
                    support.show(second);
                }
            });
            support.show(first);
            support.hide();
            first.setVisible(false);
            assertTrue(support.isShowing());
            assertNotNull(findTestPopup());
            assertEquals(1, hiddenCalls.get());
        });
    }

    /** A hide or a dispose before the window has opened again cancels the show. */
    @Test
    @Tag("ui")
    public void aHideOrDisposeBeforeTheWindowOpensAgainCancelsTheShow() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            RXPopupSupport hidden = newTestSupport(sizedContent(120, 60));
            AtomicInteger hiddenCalls = new AtomicInteger();
            hidden.setOnHidden(() -> {
                if (hiddenCalls.incrementAndGet() == 1) {
                    hidden.show(anchor);
                    hidden.hide();
                }
            });
            hidden.show(anchor);
            hidden.hide();
            assertFalse(hidden.isShowing());
            assertNull(findTestPopup());
            assertEquals(2, hiddenCalls.get(), "the cancelled show is reported closed");
            hidden.show(anchor);
            assertNotNull(findTestPopup(), "it still opens afterwards");
            hidden.hide();

            RXPopupSupport disposed = newTestSupport(sizedContent(120, 60));
            disposed.setOnHidden(() -> {
                disposed.show(anchor);
                disposed.dispose();
            });
            disposed.show(anchor);
            disposed.hide();
            assertNull(findTestPopup());
        });
    }

    /** A popup in another popup, shown again from its hidden callback, opens on the next turn. */
    @Test
    @Tag("ui")
    public void aChildShownAgainFromItsHiddenCallbackOpensOnTheNextTurn() throws InterruptedException {
        AtomicReference<RXPopupSupport> childRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            Region childAnchor = sizedContent(60, 20);
            RXPopupSupport parent = newTestSupport(new StackPane(childAnchor));
            parent.show(anchor);
            childAnchor.getScene().getRoot().applyCss();
            childAnchor.getScene().getRoot().layout();
            RXPopupSupport child = newTestSupport(sizedContent(80, 40));
            child.setPopupStyleClass("rx-popup-support-test-child");
            AtomicInteger hiddenCalls = new AtomicInteger();
            child.setOnHidden(() -> {
                if (hiddenCalls.incrementAndGet() == 1) {
                    child.show(childAnchor);
                }
            });
            child.show(childAnchor);
            child.hide();
            assertTrue(child.isShowing());
            childRef.set(child);
        });
        waitForFxCondition(() -> childWindowShowing(), () -> "the child popup opens again");
        runOnFx(() -> {
            childRef.get().hide();
            assertFalse(childWindowShowing());
        });
    }

    private static boolean childWindowShowing() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl
                    && ((PopupControl) window).getStyleClass().contains("rx-popup-support-test-child")) {
                return true;
            }
        }
        return false;
    }

    /**
     * A popup shown again from its hidden callback while the popup its anchor is in
     * closes opens nothing and reports itself closed once that popup is gone.
     */
    @Test
    @Tag("ui")
    public void aChildShownAgainWhileItsParentHidesReportsItselfClosed() throws InterruptedException {
        AtomicReference<RXPopupSupport> childRef = new AtomicReference<>();
        AtomicInteger childHiddenCalls = new AtomicInteger();
        runOnFx(() -> {
            Region anchor = newShownAnchor(150);
            Region childAnchor = sizedContent(60, 20);
            RXPopupSupport parent = newTestSupport(new StackPane(childAnchor));
            parent.show(anchor);
            childAnchor.getScene().getRoot().applyCss();
            childAnchor.getScene().getRoot().layout();
            RXPopupSupport child = newTestSupport(sizedContent(80, 40));
            child.setOnHidden(() -> {
                if (childHiddenCalls.incrementAndGet() == 1) {
                    child.show(childAnchor);
                }
            });
            child.show(childAnchor);
            assertTrue(child.isShowing());
            parent.hide();
            childRef.set(child);
        });
        runOnFx(() -> {
            assertFalse(childRef.get().isShowing());
            assertNull(findTestPopup());
            assertEquals(2, childHiddenCalls.get());
        });
    }

    // ==================== Helpers ====================

    private static void moveAndExpectShift(Runnable move, AtomicReference<PopupControl> popupRef,
                                           double startX, double expectedShift) throws InterruptedException {
        runOnFx(move);
        waitForFxCondition(() -> Math.abs(popupRef.get().getAnchorX() - (startX + expectedShift)) <= 1.5,
                () -> "the popup must follow the anchor by " + expectedShift + ", got "
                        + (popupRef.get().getAnchorX() - startX));
    }

    private static Bounds screenBounds(Region node) {
        return node.localToScreen(node.getLayoutBounds());
    }

    // The scene posts one such event per target it enters or exits, each aimed at
    // the target itself; JavaFX turns it into MOUSE_ENTERED / MOUSE_EXITED there.
    private static MouseEvent pointer(EventType<MouseEvent> type) {
        return new MouseEvent(type, 0, 0, 0, 0, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, false, false, false, null);
    }

    private RXPopupSupport newArrowSupport(Region content, RXPlacement placement) {
        RXPopupSupport support = newTestSupport(content);
        support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
        support.setPlacement(placement);
        if (placement.isVertical()) {
            support.setOffset(0, GAP);
        } else {
            support.setOffset(GAP, 0);
        }
        support.setArrowVisible(true);
        return support;
    }

    private static Region arrow(PopupControl popup) {
        for (Node child : card(popup).getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("arrow")) {
                return (Region) child;
            }
        }
        return null;
    }

    private static Region contentOf(PopupControl popup) {
        return (Region) card(popup).getChildrenUnmodifiable().get(0);
    }

    private static boolean hasArrowPseudoClass(Region card, String name) {
        for (String other : ARROW_PSEUDO_CLASSES) {
            if (card.getPseudoClassStates().contains(PseudoClass.getPseudoClass(other)) != other.equals(name)) {
                return false;
            }
        }
        return true;
    }

    private static void assertNoArrowPseudoClass(Region card) {
        for (String name : ARROW_PSEUDO_CLASSES) {
            assertFalse(card.getPseudoClassStates().contains(PseudoClass.getPseudoClass(name)),
                    "no :" + name + " without the arrow");
        }
    }

    private static boolean near(double actual, double expected) {
        return Math.abs(actual - expected) <= 0.5;
    }

    private static double centerX(Bounds bounds) {
        return (bounds.getMinX() + bounds.getMaxX()) / 2.0;
    }

    private static double centerY(Bounds bounds) {
        return (bounds.getMinY() + bounds.getMaxY()) / 2.0;
    }

    private static String describeArrow(Region anchor, PopupControl popup) {
        Region card = card(popup);
        Region arrow = arrow(popup);
        return "anchor " + screenBounds(anchor) + ", card " + screenBounds(card) + ", arrow "
                + (arrow == null ? "none" : screenBounds(arrow) + " rotate " + arrow.getRotate())
                + ", pseudo-classes " + card.getPseudoClassStates();
    }

    private RXPopupSupport newTestSupport(Region content) {
        RXPopupSupport support = new RXPopupSupport(content);
        support.setPopupStyleClass(TEST_POPUP_CLASS);
        return support;
    }

    private static Region sizedContent(double width, double height) {
        Region region = new Region();
        region.setPrefSize(width, height);
        return region;
    }

    private Region newShownAnchor(double width) {
        Region anchor = sizedContent(width, 30);
        anchor.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane root = new StackPane(anchor);
        stage = new Stage();
        stage.setScene(new Scene(root, width + 60, 90));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setX(screen.getMinX() + 60);
        stage.setY(screen.getMinY() + 60);
        stage.show();
        root.applyCss();
        root.layout();
        return anchor;
    }

    // The shell draws the card; the window also holds its shadow, so sizes are
    // checked on the card.
    private static Region card(PopupControl popup) {
        return (Region) popup.getScene().getRoot().lookup(".rx-popup");
    }

    private static double edgeWidth(PopupControl popup) {
        Region card = card(popup);
        return card.snappedLeftInset() + card.snappedRightInset();
    }

    private static double edgeHeight(PopupControl popup) {
        Region card = card(popup);
        return card.snappedTopInset() + card.snappedBottomInset();
    }

    private static String stylesheet(String css) throws IOException {
        Path file = Files.createTempFile("rx-popup-support-test", ".css");
        file.toFile().deleteOnExit();
        Files.writeString(file, css, StandardCharsets.UTF_8);
        return file.toUri().toString();
    }

    private static PopupControl findTestPopup() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl) {
                PopupControl popup = (PopupControl) window;
                if (popup.getStyleClass().contains(TEST_POPUP_CLASS)) {
                    return popup;
                }
            }
        }
        return null;
    }

    /**
     * Polls the condition on the FX thread until it holds or a timeout elapses.
     * Window sizes settle on a layout pulse, not synchronously with reconfigure,
     * so window-size assertions must wait for the pulse.
     */
    private static void waitForFxCondition(BooleanSupplier condition, Supplier<String> message)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000L;
        AtomicBoolean satisfied = new AtomicBoolean(false);
        while (System.currentTimeMillis() < deadline) {
            runOnFx(() -> satisfied.set(condition.getAsBoolean()));
            if (satisfied.get()) {
                return;
            }
            Thread.sleep(25L);
        }
        throw new AssertionError(message.get());
    }

    private static void assertReclaimable(WeakReference<?> reference, String message)
            throws InterruptedException {
        for (int i = 0; i < 50 && reference.get() != null; i++) {
            System.gc();
            Thread.sleep(10L);
        }
        assertNull(reference.get(), message);
    }

    private static void runOnFx(Runnable action) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task did not complete");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError) {
            throw (AssertionError) t;
        }
        if (t != null) {
            throw new AssertionError("FX task failed", t);
        }
    }
}
