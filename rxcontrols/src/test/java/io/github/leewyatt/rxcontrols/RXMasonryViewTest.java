package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXMasonryViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.MasonryViewAccess;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import javafx.animation.Interpolator;
import javafx.application.Platform;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.event.Event;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skeleton tests for {@link RXMasonryView}: default property values, the lenient
 * geometry contract, the breakpoint API, CSS metadata, scrolling handshake and the
 * empty render (placeholder / {@code :empty}) before the rendering phase adds
 * virtualization.
 */
public class RXMasonryViewTest {

    private static final double EPSILON = 1.0e-6;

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

    // ==================== Defaults ====================

    @Test
    public void defaultStateAndStyleClass() {
        RXMasonryView<String> view = new RXMasonryView<>();

        assertTrue(view.getStyleClass().contains("rx-masonry-view"));
        assertEquals(AccessibleRole.LIST_VIEW, view.getAccessibleRole());
        assertTrue(view.isFocusTraversable());

        assertEquals(260.0, view.getColumnWidth(), EPSILON);
        assertEquals(8.0, view.getHgap(), EPSILON);
        assertEquals(8.0, view.getVgap(), EPSILON);
        assertEquals(0, view.getColumnCount());
        assertEquals(3, view.getPrefColumns());
        assertEquals(0, view.getMaxColumns());
        assertTrue(view.isFillWidth());
        assertEquals(Pos.TOP_LEFT, view.getAlignment());
        assertSame(RXBreakpointProfile.GRID_24_XXXL, view.getBreakpointProfile());
        assertEquals(200.0, view.getEstimatedCellHeight(), EPSILON);
        assertTrue(view.isAnimated());
        assertEquals(Duration.millis(200.0), view.getAnimationDuration());
        assertEquals(Interpolator.EASE_BOTH, view.getAnimationInterpolator());
        assertEquals(0, RXMasonryView.AUTO_COLUMNS);

        assertNotNull(view.getItems());
        assertTrue(view.getItems().isEmpty());
        assertNull(view.getCellFactory());
        assertNull(view.getCellHeightProvider());
        assertNull(view.getColumnSpanFactory());
        assertNull(view.getPlaceholder());
        assertNull(view.getActiveBreakpoint());
        assertEquals(0, view.getActualColumnCount());
        assertEquals(-1, view.getFirstVisibleIndex());
        assertEquals(-1, view.getLastVisibleIndex());
    }

    @Test
    public void defaultSelectionModelIsSingleIndexedModel() {
        MultipleSelectionModel<String> model = new RXMasonryView<String>().getSelectionModel();
        assertNotNull(model);
        assertInstanceOf(RXIndexedSelectionModel.class, model);
        assertSame(SelectionMode.SINGLE, model.getSelectionMode());
    }

    // ==================== Lenient geometry ====================

    @Test
    public void lenientSizingValuesAreAcceptedNotRejected() {
        RXMasonryView<String> view = new RXMasonryView<>();
        view.setColumnWidth(-5.0);
        view.setColumnWidth(Double.NaN);
        view.setEstimatedCellHeight(-1.0);
        view.setHgap(Double.POSITIVE_INFINITY);
        view.setVgap(-4.0);

        // No exception; the lenient values round-trip and are coerced only at layout.
        assertTrue(Double.isNaN(view.getColumnWidth()));
        assertEquals(-1.0, view.getEstimatedCellHeight(), EPSILON);
        assertEquals(-4.0, view.getVgap(), EPSILON);
    }

    // ==================== RXBreakpoint API ====================

    @Test
    public void breakpointOverridesRoundTrip() {
        RXMasonryView<String> view = new RXMasonryView<>();
        view.setMd(3);
        view.setBreakpointColumns(RXBreakpoint.LG, 4);
        view.setXl(RXMasonryView.AUTO_COLUMNS);

        assertEquals(3, view.getMd());
        assertEquals(4, view.getBreakpointColumns(RXBreakpoint.LG));
        assertEquals(0, view.getXl());
        assertNull(view.getSm());

        assertEquals(3, view.getBreakpointColumnOverrides().get(RXBreakpoint.MD));
        assertThrows(UnsupportedOperationException.class,
                () -> view.getBreakpointColumnOverrides().put(RXBreakpoint.SM, 2));

        view.setMd(null);
        assertNull(view.getMd());
    }

    @Test
    public void breakpointSettersRejectNullAndNegative() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertThrows(NullPointerException.class, () -> view.setBreakpointColumns(null, 2));
        assertThrows(IllegalArgumentException.class, () -> view.setBreakpointColumns(RXBreakpoint.MD, -1));
    }

    @Test
    public void activeBreakpointDrivesPseudoClass() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertNull(view.getActiveBreakpoint());

        RXBreakpoint md = RXBreakpoint.MD;
        MasonryViewAccess.setActiveBreakpoint(view, md);
        assertSame(md, view.getActiveBreakpoint());
        assertTrue(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("md")));

        MasonryViewAccess.setActiveBreakpoint(view, null);
        assertNull(view.getActiveBreakpoint());
        assertFalse(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("md")));
    }

    // ==================== CSS metadata ====================

    @Test
    public void classCssMetadataExposesStyleableProperties() {
        List<CssMetaData<? extends Styleable, ?>> metadata = RXMasonryView.getClassCssMetaData();
        assertTrue(hasProperty(metadata, "-rx-column-width"));
        assertTrue(hasProperty(metadata, "-fx-hgap"));
        assertTrue(hasProperty(metadata, "-fx-vgap"));
        assertTrue(hasProperty(metadata, "-rx-column-count"));
        assertTrue(hasProperty(metadata, "-fx-pref-columns"));
        assertTrue(hasProperty(metadata, "-rx-max-columns"));
        assertTrue(hasProperty(metadata, "-rx-fill-width"));
        assertTrue(hasProperty(metadata, "-rx-alignment"));
        assertTrue(hasProperty(metadata, "-fx-animated"));
        assertTrue(hasProperty(metadata, "-rx-animation-duration"));

        RXMasonryView<String> view = new RXMasonryView<>();
        assertSame(metadata, view.getControlCssMetaData());
        assertTrue(metadata.containsAll(Control.getClassCssMetaData()));
        assertThrows(UnsupportedOperationException.class, metadata::clear);
    }

    @Test
    public void userAgentStylesheetIsPresent() {
        assertNotNull(new RXMasonryView<>().getUserAgentStylesheet());
    }

    // ==================== Scrolling handshake ====================

    @Test
    public void scrollToArmsAndClearsPendingScroll() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertFalse(MasonryViewAccess.hasPendingScroll(view));

        view.scrollTo(7, RXScrollAlignment.CENTER);
        assertTrue(MasonryViewAccess.hasPendingScroll(view));
        assertEquals(7, MasonryViewAccess.pendingScrollIndexOf(view));
        assertSame(RXScrollAlignment.CENTER, MasonryViewAccess.pendingScrollAlignmentOf(view));

        MasonryViewAccess.clearPendingScroll(view);
        assertFalse(MasonryViewAccess.hasPendingScroll(view));

        // A null alignment falls back to NEAREST, matching the single-argument overload.
        view.scrollTo(2, null);
        assertSame(RXScrollAlignment.NEAREST, MasonryViewAccess.pendingScrollAlignmentOf(view));
    }

    @Test
    public void scrollByAccumulatesAndClears() {
        RXMasonryView<String> view = new RXMasonryView<>();
        view.scrollBy(120.0);
        view.scrollBy(-20.0);
        assertTrue(MasonryViewAccess.hasPendingScroll(view));
        assertEquals(-1, MasonryViewAccess.pendingScrollIndexOf(view), "relative scroll uses the -1 sentinel");
        assertEquals(100.0, MasonryViewAccess.pendingScrollDeltaOf(view), 1e-9, "deltas accumulate before a layout pass");
        MasonryViewAccess.clearPendingScroll(view);
        assertEquals(0.0, MasonryViewAccess.pendingScrollDeltaOf(view), 1e-9);
        assertEquals(-1, MasonryViewAccess.pendingScrollIndexOf(view));
    }

    @Test
    public void scrollByDropsNonFiniteDeltas() {
        RXMasonryView<String> view = new RXMasonryView<>();
        view.scrollBy(Double.NaN);
        view.scrollBy(Double.POSITIVE_INFINITY);
        view.scrollBy(Double.NEGATIVE_INFINITY);
        assertFalse(MasonryViewAccess.hasPendingScroll(view), "non-finite deltas are dropped, not armed");
        assertEquals(0.0, MasonryViewAccess.pendingScrollDeltaOf(view), 1e-9);
        view.scrollBy(40.0);
        assertEquals(40.0, MasonryViewAccess.pendingScrollDeltaOf(view), 1e-9, "a later finite delta still works");
    }

    @Test
    public void selectionModeConvenienceDelegatesToTheModel() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertSame(SelectionMode.SINGLE, view.getSelectionMode());
        view.setSelectionMode(SelectionMode.MULTIPLE);
        assertSame(SelectionMode.MULTIPLE, view.getSelectionModel().getSelectionMode());
        view.setSelectionModel(null);
        assertNull(view.getSelectionMode(), "no model -> null mode");
    }

    @Test
    public void reportsMultipleSelectionToAccessibility() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertEquals(Boolean.FALSE, view.queryAccessibleAttribute(AccessibleAttribute.MULTIPLE_SELECTION));
        view.setSelectionMode(SelectionMode.MULTIPLE);
        assertEquals(Boolean.TRUE, view.queryAccessibleAttribute(AccessibleAttribute.MULTIPLE_SELECTION));
    }

    // ==================== On action ====================

    @Test
    public void onActionPropertyIsLazyAndStable() {
        RXMasonryView<String> view = new RXMasonryView<>();
        assertNull(view.getOnAction());
        assertSame(view.onActionProperty(), view.onActionProperty());
    }

    @Test
    public void onActionHandlerReceivesFiredEvent() throws Exception {
        AtomicReference<RXMasonryViewActionEvent<String>> received = new AtomicReference<>();
        runOnFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>(
                    javafx.collections.FXCollections.observableArrayList("a", "b"));
            view.setOnAction(received::set);
            Event.fireEvent(view, new RXMasonryViewActionEvent<>(view, "b", 1));
        });
        RXMasonryViewActionEvent<String> event = received.get();
        assertNotNull(event);
        assertEquals("b", event.getItem());
        assertEquals(1, event.getIndex());
        assertSame(RXMasonryViewActionEvent.ACTION, event.getEventType());
    }

    // ==================== Empty render ====================

    @Test
    public void emptyViewLaysOutInSceneWithoutError() throws Exception {
        runOnFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            Scene scene = new Scene(view, 400.0, 300.0);
            view.applyCss();
            view.layout();
            assertNotNull(view.getSkin());
            assertNotNull(scene);
            // Empty view toggles the :empty pseudo-class.
            assertTrue(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));
        });
    }

    @Test
    public void placeholderShownOnlyWhenEmpty() throws Exception {
        runOnFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            Region placeholder = new StackPane();
            view.setPlaceholder(placeholder);
            Scene scene = new Scene(view, 400.0, 300.0);
            view.applyCss();
            view.layout();
            assertSame(scene, view.getScene());
            assertTrue(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));

            view.getItems().add("one");
            view.applyCss();
            view.layout();
            assertFalse(view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("empty")));
        });
    }

    // ==================== Helpers ====================

    private static boolean hasProperty(List<CssMetaData<? extends Styleable, ?>> metadata, String property) {
        return metadata.stream().anyMatch(meta -> property.equals(meta.getProperty()));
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
