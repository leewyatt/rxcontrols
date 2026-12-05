package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXLrcLineEvent;
import io.github.leewyatt.rxcontrols.lrc.LrcDocument;
import io.github.leewyatt.rxcontrols.lrc.LrcLine;
import io.github.leewyatt.rxcontrols.lrc.LrcParser;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the PR-2 RXLrcView control API and line click event contract.
 */
public class RXLrcViewTest {

    private static final double EPSILON = 0.0001;

    /**
     * Starts the JavaFX toolkit before loading Control subclasses.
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

    @Test
    public void defaultsAndCssMetadataUseNewApi() {
        RXLrcView view = new RXLrcView();

        assertTrue(view.getStyleClass().contains("rx-lrc-view"));
        assertNull(view.getDocument());
        assertEquals(Duration.ZERO, view.getCurrentTime());
        assertEquals(Duration.ZERO, view.getTimeOffset());
        assertEquals(-1, view.getCurrentLineIndex());
        assertNull(view.getCurrentLine());
        assertTrue(view.isAnimated());
        assertTrue(view.isDragBrowseEnabled());
        assertTrue(view.isWheelBrowseEnabled());
        assertEquals(RXLrcView.DEFAULT_BROWSE_RECOVER_DELAY, view.getBrowseRecoverDelay());
        assertFalse(view.isFocusTraversable());

        Label placeholder = assertInstanceOf(Label.class, view.getPlaceholder());
        assertTrue(placeholder.getStyleClass().contains("placeholder"));

        List<String> cssProperties = view.getControlCssMetaData().stream()
                .map(CssMetaData::getProperty)
                .toList();
        assertTrue(cssProperties.contains("-rx-animation-duration"));
        assertTrue(cssProperties.contains("-rx-current-line-position"));
        assertTrue(cssProperties.contains("-rx-line-spacing"));
        assertTrue(cssProperties.contains("-rx-current-line-scale"));
    }

    @Test
    public void manualBrowseApiIsPassThrough() {
        RXLrcView view = new RXLrcView();

        view.setDragBrowseEnabled(false);
        view.setWheelBrowseEnabled(false);
        view.setBrowseRecoverDelay(null);

        assertFalse(view.isDragBrowseEnabled());
        assertFalse(view.isWheelBrowseEnabled());
        assertNull(view.getBrowseRecoverDelay());

        view.setBrowseRecoverDelay(Duration.seconds(1.25));

        assertEquals(Duration.seconds(1.25), view.getBrowseRecoverDelay());
    }

    @Test
    public void currentLineDerivesFromDocumentCurrentTimeAndOffset() {
        RXLrcView view = new RXLrcView();
        LrcDocument document = LrcParser.parse("""
                [00:01.00]A
                [00:03.00]B
                """).document();

        view.setDocument(document);
        view.setCurrentTime(Duration.millis(500.0));
        assertEquals(-1, view.getCurrentLineIndex());
        assertNull(view.getCurrentLine());

        view.setCurrentTime(Duration.millis(1000.0));
        assertEquals(0, view.getCurrentLineIndex());
        assertEquals("A", view.getCurrentLine().text());

        view.setCurrentTime(Duration.millis(2500.0));
        view.setTimeOffset(Duration.millis(600.0));
        assertEquals(1, view.getCurrentLineIndex());
        assertEquals("B", view.getCurrentLine().text());

        view.setTimeOffset(null);
        assertEquals(0, view.getCurrentLineIndex());

        view.setCurrentTime(Duration.UNKNOWN);
        assertEquals(-1, view.getCurrentLineIndex());
        assertNull(view.getCurrentLine());
    }

    @Test
    public void setLyricsThinConvenienceSetsParsedDocument() {
        RXLrcView view = new RXLrcView();

        view.setLyrics("[00:01.00]A");

        assertNotNull(view.getDocument());
        assertEquals("A", view.getDocument().lines().get(0).text());
    }

    @Test
    public void emptyPseudoClassTracksDocumentState() {
        RXLrcView view = new RXLrcView();

        assertTrue(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));

        view.setDocument(LrcParser.parse("""
                [00:01.00]A
                [00:03.00]B
                """).document());

        assertTrue(!view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));

        view.setDocument(null);

        assertTrue(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));
    }

    @Test
    public void lineEventTypeHierarchyMatchesContract() {
        RXLrcView view = new RXLrcView();
        LrcLine line = LrcParser.parse("[00:01.00]A").document().lines().get(0);

        RXLrcLineEvent event = new RXLrcLineEvent(
                view, RXLrcLineEvent.LINE_CLICKED, line, 0, line.time());

        assertEquals(RXLrcLineEvent.ANY, RXLrcLineEvent.LINE_CLICKED.getSuperType());
        assertEquals("RX_LRC_LINE", RXLrcLineEvent.ANY.getName());
        assertSame(view, event.getLrcView());
        assertSame(line, event.getLine());
        assertEquals(0, event.getIndex());
        assertEquals(line.time(), event.getTime());
    }

    @Test
    public void onLineClickedPropertyInstallsEventHandler() {
        RXLrcView view = new RXLrcView();
        LrcLine line = LrcParser.parse("[00:01.00]A").document().lines().get(0);
        RXLrcLineEvent event = new RXLrcLineEvent(
                view, RXLrcLineEvent.LINE_CLICKED, line, 0, line.time());
        AtomicReference<RXLrcLineEvent> eventRef = new AtomicReference<>();

        view.setOnLineClicked(eventRef::set);
        view.fireEvent(event);

        assertSame(event, eventRef.get());
    }

    @Test
    public void dragDisabledDoesNotBrowseOrConsume() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setDragBrowseEnabled(false);
        Pane content = content(view);
        Node viewport = viewport(view);
        double before = content.getTranslateY();

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        MouseEvent drag = mouseEvent(MouseEvent.MOUSE_DRAGGED, 120.0);
        viewport.fireEvent(drag);

        assertEquals(before, content.getTranslateY(), EPSILON);
        assertFalse(drag.isConsumed());
    }

    @Test
    public void dragBrowseKeepsDisplayStableAcrossCurrentLineChange() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean dragBubbled = new AtomicBoolean(false);
        view.addEventHandler(MouseEvent.MOUSE_DRAGGED, event -> dragBubbled.set(true));

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        MouseEvent drag = mouseEvent(MouseEvent.MOUSE_DRAGGED, 120.0);
        viewport.fireEvent(drag);
        double browsedTranslate = content.getTranslateY();

        view.setCurrentTime(Duration.seconds(8.0));

        assertFalse(dragBubbled.get());
        assertEquals(browsedTranslate, content.getTranslateY(), EPSILON);
    }

    @Test
    public void dragContinuesSmoothlyAfterTheCurrentLineChanges() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        Pane content = content(view);
        Node viewport = viewport(view);

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 120.0));
        view.setCurrentTime(Duration.seconds(8.0));
        double browsedTranslate = content.getTranslateY();
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 121.0));

        assertEquals(browsedTranslate + 1.0, content.getTranslateY(), EPSILON);
    }

    @Test
    public void pressHeldStillAcrossALineChangeStillDrags() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(false);
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean dragBubbled = new AtomicBoolean(false);
        view.addEventHandler(MouseEvent.MOUSE_DRAGGED, event -> dragBubbled.set(true));

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        view.setCurrentTime(Duration.seconds(8.0));
        double scrolledTranslate = content.getTranslateY();
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 120.0));

        assertFalse(dragBubbled.get());
        assertEquals(scrolledTranslate + 40.0, content.getTranslateY(), EPSILON);
    }

    @Test
    public void releaseWithZeroRecoverDelayReturnsToCurrentLineImmediately() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setBrowseRecoverDelay(Duration.ZERO);
        Pane content = content(view);
        Node viewport = viewport(view);
        double before = content.getTranslateY();

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 45.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_RELEASED, 45.0));

        assertEquals(before, content.getTranslateY(), EPSILON);
    }

    @Test
    public void invalidRecoverDelayFallsBackToIdleDelay() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setBrowseRecoverDelay(Duration.UNKNOWN);
        Pane content = content(view);
        Node viewport = viewport(view);
        double before = content.getTranslateY();

        try {
            viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
            viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 45.0));
            viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_RELEASED, 45.0));

            assertTrue(Math.abs(content.getTranslateY() - before) > EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void wheelDisabledDoesNotBrowseOrConsume() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setWheelBrowseEnabled(false);
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean scrollBubbled = new AtomicBoolean(false);
        view.addEventHandler(ScrollEvent.SCROLL, event -> scrollBubbled.set(true));
        double before = content.getTranslateY();

        ScrollEvent scroll = scrollEvent(-35.0);
        viewport.fireEvent(scroll);

        assertEquals(before, content.getTranslateY(), EPSILON);
        assertTrue(scrollBubbled.get());
    }

    @Test
    public void wheelBrowseChangesTranslateAndConsumesEvent() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setBrowseRecoverDelay(Duration.UNKNOWN);
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean scrollBubbled = new AtomicBoolean(false);
        view.addEventHandler(ScrollEvent.SCROLL, event -> scrollBubbled.set(true));
        double before = content.getTranslateY();

        try {
            ScrollEvent scroll = scrollEvent(-35.0);
            viewport.fireEvent(scroll);

            assertFalse(scrollBubbled.get());
            assertTrue(Math.abs(content.getTranslateY() - before) > EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void wheelAtFirstLineLeavesUpwardScrollToParent() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.ZERO);
        assertWheelChainsWithoutBrowsing(view, 35.0);
    }

    @Test
    public void wheelAtLastLineLeavesDownwardScrollToParent() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(14.0));
        assertWheelChainsWithoutBrowsing(view, -35.0);
    }

    @Test
    public void wheelPastFirstLineStopsThereThenLeavesScrollToParent() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(2.0));
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean scrollBubbled = new AtomicBoolean(false);
        view.addEventHandler(ScrollEvent.SCROLL, event -> scrollBubbled.set(true));
        double before = content.getTranslateY();

        try {
            viewport.fireEvent(scrollEvent(500.0));

            assertFalse(scrollBubbled.get(), "the input that reaches the first line is used");
            double atFirstLine = content.getTranslateY();
            assertTrue(atFirstLine > before + EPSILON);

            viewport.fireEvent(scrollEvent(35.0));

            assertTrue(scrollBubbled.get(), "further input at the first line goes to the parent");
            assertEquals(atFirstLine, content.getTranslateY(), EPSILON);

            scrollBubbled.set(false);
            viewport.fireEvent(scrollEvent(-35.0));

            assertFalse(scrollBubbled.get(), "input back toward the lyrics is used again");
            assertTrue(content.getTranslateY() < atFirstLine - EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void wheelAtFirstLineStillReachesParentAfterRelayout() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(2.0));
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean scrollBubbled = new AtomicBoolean(false);
        view.addEventHandler(ScrollEvent.SCROLL, event -> scrollBubbled.set(true));

        try {
            viewport.fireEvent(scrollEvent(500.0));
            // The relayout re-derives the browse offset, which can round a hair inside the bound.
            resizeRoot(view, 260.0, 300.0);
            double atFirstLine = content.getTranslateY();

            viewport.fireEvent(scrollEvent(35.0));

            assertTrue(scrollBubbled.get());
            assertEquals(atFirstLine, content.getTranslateY(), EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void wheelStopsAtFirstLineWithoutRubberBand() {
        RXLrcView instant = createLaidOutView(longDocument(), Duration.seconds(2.0));
        RXLrcView animated = createLaidOutView(longDocument(), Duration.seconds(2.0));
        animated.setAnimated(true);

        try {
            viewport(instant).fireEvent(scrollEvent(500.0));
            viewport(animated).fireEvent(scrollEvent(500.0));

            // Without animation any overshoot is pulled back at once; with it, an overshoot
            // would still show here, before the rebound runs.
            assertEquals(content(instant).getTranslateY(), content(animated).getTranslateY(), EPSILON);
        } finally {
            instant.getSkin().dispose();
            animated.getSkin().dispose();
        }
    }

    @Test
    public void wheelBrowsingLetsLineEmphasisFinish() throws InterruptedException {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.millis(200.0));
        Pane content = content(view);
        Node viewport = viewport(view);

        try {
            view.setCurrentTime(Duration.seconds(6.0));
            viewport.fireEvent(scrollEvent(-35.0));
            waitForFxMillis(600.0);

            int index = view.getCurrentLineIndex();
            assertEquals(view.getCurrentLineScale(), content.getChildren().get(index).getScaleX(), EPSILON);
            assertEquals(1.0, content.getChildren().get(index - 1).getScaleX(), EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    private static void assertWheelChainsWithoutBrowsing(RXLrcView view, double deltaY) {
        Pane content = content(view);
        Node viewport = viewport(view);
        AtomicBoolean scrollBubbled = new AtomicBoolean(false);
        view.addEventHandler(ScrollEvent.SCROLL, event -> scrollBubbled.set(true));
        double before = content.getTranslateY();

        try {
            viewport.fireEvent(scrollEvent(deltaY));

            assertTrue(scrollBubbled.get());
            assertEquals(before, content.getTranslateY(), EPSILON);

            // Not browsing: the view still follows playback without waiting for a recovery.
            view.setCurrentTime(Duration.seconds(6.0));
            relayout(view);
            assertCurrentLineCenterAt(view, view.getCurrentLinePosition());
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void emptyPlaceholderCanDragAndReboundsToCenter() {
        RXLrcView view = createLaidOutView(LrcDocument.empty(), Duration.ZERO);
        Node placeholder = placeholder(view);
        Node viewport = viewport(view);

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 130.0));

        assertTrue(Math.abs(placeholder.getTranslateY()) > EPSILON);

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_RELEASED, 130.0));

        assertEquals(0.0, placeholder.getTranslateY(), EPSILON);
    }

    @Test
    public void emptyWheelDoesNotConsumeParentScroll() {
        RXLrcView view = createLaidOutView(LrcDocument.empty(), Duration.ZERO);
        Node viewport = viewport(view);

        ScrollEvent scroll = scrollEvent(-35.0);
        viewport.fireEvent(scroll);

        assertFalse(scroll.isConsumed());
    }

    @Test
    public void currentLinePositionUsesCenterAnchorAndUpdatesOnNextLayout() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));

        view.setCurrentLinePosition(0.0);
        relayout(view);
        assertCurrentLineCenterAt(view, 0.0);

        view.setCurrentLinePosition(0.5);
        relayout(view);
        assertCurrentLineCenterAt(view, 0.5);

        view.setCurrentLinePosition(1.0);
        relayout(view);
        assertCurrentLineCenterAt(view, 1.0);
    }

    @Test
    public void resizePreservesCurrentLinePositionAnchor() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setCurrentLinePosition(0.5);
        relayout(view);
        assertCurrentLineCenterAt(view, 0.5);

        resizeRoot(view, 260.0, 260.0);

        assertCurrentLineCenterAt(view, 0.5);
    }

    @Test
    public void lineSpacingChangeReanchorsCurrentLine() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));

        view.setLineSpacing(22.0);
        relayout(view);

        assertCurrentLineCenterAt(view, 0.45);
    }

    @Test
    public void currentLineScaleChangeAppliesWithoutLayoutMetricChange() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        Node currentLine = currentLineNode(view);

        view.setCurrentLineScale(1.25);

        assertEquals(1.25, currentLine.getScaleX(), EPSILON);
        assertEquals(1.25, currentLine.getScaleY(), EPSILON);
    }

    @Test
    public void documentReplacementClearsManualBrowseOffset() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setBrowseRecoverDelay(Duration.UNKNOWN);
        Pane content = content(view);
        Node viewport = viewport(view);
        double before = content.getTranslateY();

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 45.0));
        assertTrue(Math.abs(content.getTranslateY() - before) > EPSILON);

        view.setDocument(alternateDocument());
        relayout(view);

        assertCurrentLineCenterAt(view, 0.45);
    }

    @Test
    public void lineNodesKeepViewportWidthAndWrapLongText() {
        RXLrcView view = createLaidOutView(wrappingDocument(), Duration.seconds(2.0));
        Pane content = content(view);
        Node viewport = viewport(view);
        Node shortLine = content.getChildren().get(0);
        Node longLine = content.getChildren().get(1);

        assertEquals(viewport.getLayoutBounds().getWidth(),
                shortLine.getLayoutBounds().getWidth(), EPSILON);
        assertEquals(viewport.getLayoutBounds().getWidth(),
                longLine.getLayoutBounds().getWidth(), EPSILON);
        assertTrue(longLine.getLayoutBounds().getHeight()
                > shortLine.getLayoutBounds().getHeight());
        assertCurrentLineCenterAt(view, 0.45);
    }

    @Test
    public void recoverAnimationContinuesAfterCurrentLineChange() throws InterruptedException {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.millis(80.0));
        view.setBrowseRecoverDelay(Duration.ZERO);
        Pane content = content(view);
        Node viewport = viewport(view);
        double before = content.getTranslateY();

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 45.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_RELEASED, 45.0));
        assertTrue(Math.abs(content.getTranslateY() - before) > EPSILON);

        view.setCurrentTime(Duration.seconds(8.0));
        waitForFxMillis(180.0);

        assertCurrentLineCenterAt(view, 0.45);
    }

    @Test
    public void initialCurrentLineHasCurrentPseudoClassWhenDocumentSetBeforeSkin() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));

        Node current = content(view).getChildren().get(view.getCurrentLineIndex());

        assertTrue(current.getPseudoClassStates().contains(PseudoClass.getPseudoClass("current")));
        assertEquals(1.1, current.getScaleX(), EPSILON);
    }

    @Test
    public void snapAppliesScaleAndGapShiftsInstantly() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setCurrentLineScale(1.5);
        Pane content = content(view);

        view.setCurrentTime(Duration.seconds(6.0));

        int index = view.getCurrentLineIndex();
        Node current = content.getChildren().get(index);
        Node above = content.getChildren().get(index - 1);
        Node below = content.getChildren().get(index + 1);
        double expansion = (1.5 - 1.0) * current.getLayoutBounds().getHeight() / 2.0;
        assertEquals(1.5, current.getScaleX(), EPSILON);
        assertEquals(1.5, current.getScaleY(), EPSILON);
        assertEquals(0.0, current.getTranslateY(), EPSILON);
        assertEquals(-expansion, above.getTranslateY(), EPSILON);
        assertEquals(expansion, below.getTranslateY(), EPSILON);
        assertEquals(1.0, above.getScaleX(), EPSILON);
    }

    @Test
    public void largeScaleWithZeroSpacingDoesNotOverlapNeighbours() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setLineSpacing(0.0);
        view.setCurrentLineScale(1.5);
        relayout(view);
        Pane content = content(view);

        int index = view.getCurrentLineIndex();
        Node current = content.getChildren().get(index);
        Node above = content.getChildren().get(index - 1);
        Node below = content.getChildren().get(index + 1);
        assertTrue(above.getBoundsInParent().getMaxY()
                <= current.getBoundsInParent().getMinY() + 0.5);
        assertTrue(current.getBoundsInParent().getMaxY()
                <= below.getBoundsInParent().getMinY() + 0.5);
    }

    @Test
    public void currentLineScaleChangeUpdatesGapShiftsInstantly() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        Pane content = content(view);
        int index = view.getCurrentLineIndex();
        Node current = content.getChildren().get(index);
        Node above = content.getChildren().get(index - 1);
        Node below = content.getChildren().get(index + 1);

        view.setCurrentLineScale(1.5);

        double expansion = (1.5 - 1.0) * current.getLayoutBounds().getHeight() / 2.0;
        assertEquals(-expansion, above.getTranslateY(), EPSILON);
        assertEquals(expansion, below.getTranslateY(), EPSILON);
    }

    @Test
    public void animatedEmphasisDoesNotJumpToTargetScale() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.seconds(30.0));
        Pane content = content(view);
        int previousIndex = view.getCurrentLineIndex();

        try {
            view.setCurrentTime(Duration.seconds(6.0));

            Node current = content.getChildren().get(view.getCurrentLineIndex());
            Node previous = content.getChildren().get(previousIndex);
            assertTrue(current.getScaleX() < 1.05);
            assertTrue(previous.getScaleX() > 1.05);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void animatedEmphasisReachesScaleAndShiftTargets() throws InterruptedException {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.millis(80.0));
        view.setCurrentLineScale(1.5);
        Pane content = content(view);

        try {
            view.setCurrentTime(Duration.seconds(6.0));
            waitForFxMillis(250.0);

            int index = view.getCurrentLineIndex();
            Node current = content.getChildren().get(index);
            Node above = content.getChildren().get(index - 1);
            Node below = content.getChildren().get(index + 1);
            double expansion = (1.5 - 1.0) * current.getLayoutBounds().getHeight() / 2.0;
            assertEquals(1.5, current.getScaleX(), EPSILON);
            assertEquals(1.0, above.getScaleX(), EPSILON);
            assertEquals(-expansion, above.getTranslateY(), EPSILON);
            assertEquals(expansion, below.getTranslateY(), EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void seekJumpSnapsEmphasisImmediately() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.ZERO);
        view.setAnimated(true);
        view.setAnimationDuration(Duration.seconds(30.0));
        Pane content = content(view);

        view.setCurrentTime(Duration.seconds(8.0));

        int index = view.getCurrentLineIndex();
        Node current = content.getChildren().get(index);
        Node above = content.getChildren().get(index - 1);
        double expansion = (1.1 - 1.0)
                * current.getLayoutBounds().getHeight() / 2.0;
        assertEquals(1.1, current.getScaleX(), EPSILON);
        assertEquals(0.0, current.getTranslateY(), EPSILON);
        assertEquals(-expansion, above.getTranslateY(), EPSILON);
    }

    @Test
    public void browseCurrentLineChangeAppliesEmphasisWithoutScroll() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setBrowseRecoverDelay(Duration.UNKNOWN);
        Pane content = content(view);
        Node viewport = viewport(view);

        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_PRESSED, 80.0));
        viewport.fireEvent(mouseEvent(MouseEvent.MOUSE_DRAGGED, 45.0));
        double browsedTranslate = content.getTranslateY();

        try {
            view.setCurrentTime(Duration.seconds(8.0));

            assertEquals(browsedTranslate, content.getTranslateY(), EPSILON);
            Node current = content.getChildren().get(view.getCurrentLineIndex());
            assertEquals(1.1, current.getScaleX(), EPSILON);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void noOpRelayoutKeepsRunningAnimationsAlive() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.seconds(30.0));
        Pane content = content(view);

        try {
            view.setCurrentTime(Duration.seconds(6.0));
            view.requestLayout();
            relayout(view);

            Node current = content.getChildren().get(view.getCurrentLineIndex());
            assertTrue(current.getScaleX() < 1.05);
            double centerY = content.getTranslateY()
                    + current.getLayoutY()
                    + current.getLayoutBounds().getHeight() / 2.0;
            double anchorY = viewport(view).getLayoutBounds().getHeight()
                    * 0.45;
            assertTrue(Math.abs(centerY - anchorY) > 5.0);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void geometryChangingRelayoutSnapsRunningAnimations() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setAnimated(true);
        view.setAnimationDuration(Duration.seconds(30.0));
        Pane content = content(view);

        try {
            view.setCurrentTime(Duration.seconds(6.0));
            view.setLineSpacing(20.0);
            relayout(view);

            Node current = content.getChildren().get(view.getCurrentLineIndex());
            assertEquals(1.1, current.getScaleX(), EPSILON);
            assertCurrentLineCenterAt(view, 0.45);
        } finally {
            view.getSkin().dispose();
        }
    }

    @Test
    public void documentReplacementResetsLineTransforms() {
        RXLrcView view = createLaidOutView(longDocument(), Duration.seconds(4.0));
        view.setCurrentLineScale(1.5);

        view.setDocument(alternateDocument());
        relayout(view);

        Pane content = content(view);
        int index = view.getCurrentLineIndex();
        for (int i = 0; i < content.getChildren().size(); i++) {
            Node node = content.getChildren().get(i);
            double expectedScale = i == index ? 1.5 : 1.0;
            assertEquals(expectedScale, node.getScaleX(), EPSILON);
        }
        assertEquals(0.0, content.getChildren().get(index).getTranslateY(), EPSILON);
    }

    private static LrcDocument longDocument() {
        return LrcParser.parse("""
                [00:00.00]Line 1
                [00:02.00]Line 2
                [00:04.00]Line 3
                [00:06.00]Line 4
                [00:08.00]Line 5
                [00:10.00]Line 6
                [00:12.00]Line 7
                [00:14.00]Line 8
                """).document();
    }

    private static LrcDocument alternateDocument() {
        return LrcParser.parse("""
                [00:00.00]Intro
                [00:02.00]Verse
                [00:04.00]Hook
                [00:06.00]Bridge
                [00:08.00]Outro
                """).document();
    }

    private static LrcDocument wrappingDocument() {
        return LrcParser.parse("""
                [00:00.00]Short
                [00:02.00]This is a deliberately long lyric line that should wrap inside the viewport width instead of expanding the line node beyond the viewport.
                [00:04.00]After
                """).document();
    }

    private static RXLrcView createLaidOutView(LrcDocument document, Duration currentTime) {
        RXLrcView view = new RXLrcView();
        view.setAnimated(false);
        view.setDocument(document);
        view.setCurrentTime(currentTime);
        StackPane root = new StackPane(view);
        new Scene(root, 260.0, 180.0);
        root.resize(260.0, 180.0);
        root.applyCss();
        root.layout();
        return view;
    }

    private static Pane content(RXLrcView view) {
        return assertInstanceOf(Pane.class, view.lookup(".content"));
    }

    private static Node viewport(RXLrcView view) {
        Node viewport = view.lookup(".viewport");
        assertNotNull(viewport);
        return viewport;
    }

    private static Node placeholder(RXLrcView view) {
        Node placeholder = view.lookup(".placeholder");
        assertNotNull(placeholder);
        return placeholder;
    }

    private static Node currentLineNode(RXLrcView view) {
        Pane content = content(view);
        int index = view.getCurrentLineIndex();
        assertTrue(index >= 0 && index < content.getChildren().size());
        return content.getChildren().get(index);
    }

    private static void assertCurrentLineCenterAt(RXLrcView view, double ratio) {
        Pane content = content(view);
        Node viewport = viewport(view);
        Node line = currentLineNode(view);
        double centerY = content.getTranslateY()
                + line.getLayoutY()
                + line.getLayoutBounds().getHeight() / 2.0;
        double expectedY = viewport.getLayoutBounds().getHeight() * ratio;
        assertEquals(expectedY, centerY, 0.75);
    }

    private static void relayout(RXLrcView view) {
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
    }

    private static void resizeRoot(RXLrcView view, double width, double height) {
        view.getScene().getRoot().resize(width, height);
        relayout(view);
    }

    private static void waitForFxMillis(double millis) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(event -> latch.countDown());
            pause.play();
        });
        if (!latch.await(3, TimeUnit.SECONDS)) {
            throw new AssertionError("Timed out waiting for JavaFX pulse");
        }
    }

    private static MouseEvent mouseEvent(EventType<MouseEvent> eventType, double y) {
        boolean primaryDown = eventType == MouseEvent.MOUSE_PRESSED
                || eventType == MouseEvent.MOUSE_DRAGGED;
        return new MouseEvent(eventType, 20.0, y, 20.0, y,
                MouseButton.PRIMARY, 1,
                false, false, false, false,
                primaryDown, false, false,
                false, false, false,
                new PickResult(null, 20.0, y));
    }

    private static ScrollEvent scrollEvent(double deltaY) {
        return new ScrollEvent(ScrollEvent.SCROLL,
                20.0, 80.0, 20.0, 80.0,
                false, false, false, false,
                false, false,
                0.0, deltaY, 0.0, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
    }
}
