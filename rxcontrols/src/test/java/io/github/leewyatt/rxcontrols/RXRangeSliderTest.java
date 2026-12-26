package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.ripple.StateOverlay;
import io.github.leewyatt.rxcontrols.skins.RXRangeSliderSkin;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.event.EventType;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXRangeSlider} and {@link RXRangeSliderSkin}: default state
 * and CSS metadata, the cross-clamp value model, dual-thumb geometry, the
 * {@code *Changing} drag contract, nearest-thumb track clicks, focused-thumb
 * keyboard routing, accessibility, and disposal.
 */
public class RXRangeSliderTest {

    private static final double EPSILON = 0.0001;
    private static final double PIXEL_TOLERANCE = 1.0;

    /**
     * Starts the JavaFX toolkit.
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
    }

    /**
     * Verifies the style class, the value-model and feedback defaults, and the
     * CSS metadata coverage.
     */
    @Test
    public void defaultStateAndCssMetadata() {
        RXRangeSlider slider = new RXRangeSlider();

        assertEquals(1, slider.getStyleClass().size());
        assertTrue(slider.getStyleClass().contains("rx-range-slider"));

        assertEquals(0.0, slider.getMin(), EPSILON);
        assertEquals(100.0, slider.getMax(), EPSILON);
        assertEquals(0.0, slider.getLowValue(), EPSILON);
        assertEquals(100.0, slider.getHighValue(), EPSILON);
        assertFalse(slider.isLowValueChanging());
        assertFalse(slider.isHighValueChanging());
        assertEquals(RXSliderIndicatorDisplay.DRAGGING, slider.getIndicatorDisplay());
        assertTrue(slider.isAnimated());

        Set<String> properties = RXRangeSlider.getClassCssMetaData().stream()
                .map(metadata -> metadata.getProperty())
                .collect(Collectors.toSet());
        assertTrue(properties.containsAll(Set.of("-fx-orientation", "-fx-block-increment",
                "-fx-major-tick-unit", "-fx-minor-tick-count", "-fx-snap-to-ticks",
                "-fx-show-tick-marks", "-fx-show-tick-labels", "-rx-indicator-display",
                "-rx-indicator-position", "-rx-ripple-enabled", "-rx-state-overlay-enabled",
                "-rx-ripple-fill", "-fx-animated")));
    }

    /**
     * Verifies the 4-arg constructor applies the requested selection against the
     * real {@code [min, max]} bounds, above and below the default range.
     */
    @Test
    public void constructorAppliesSelectionAgainstRealBounds() {
        RXRangeSlider above = new RXRangeSlider(0.0, 1000.0, 200.0, 800.0);
        assertEquals(200.0, above.getLowValue(), EPSILON);
        assertEquals(800.0, above.getHighValue(), EPSILON);

        RXRangeSlider below = new RXRangeSlider(-500.0, -100.0, -400.0, -200.0);
        assertEquals(-400.0, below.getLowValue(), EPSILON);
        assertEquals(-200.0, below.getHighValue(), EPSILON);
    }

    /**
     * Verifies two separate writes inside the default range give the written
     * selection in either order.
     */
    @Test
    public void defaultSelectionTakesTwoWritesInEitherOrder() {
        RXRangeSlider lowFirst = new RXRangeSlider();
        lowFirst.setLowValue(80.0);
        lowFirst.setHighValue(90.0);
        assertEquals(80.0, lowFirst.getLowValue(), EPSILON);
        assertEquals(90.0, lowFirst.getHighValue(), EPSILON);

        RXRangeSlider highFirst = new RXRangeSlider();
        highFirst.setHighValue(10.0);
        highFirst.setLowValue(5.0);
        assertEquals(5.0, highFirst.getLowValue(), EPSILON);
        assertEquals(10.0, highFirst.getHighValue(), EPSILON);
    }

    /**
     * Verifies the values clamp to {@code [min, max]} and never cross over, and
     * that moving min / max re-clamps both.
     */
    @Test
    public void crossClampKeepsValuesInOrder() {
        // Low cannot exceed high.
        RXRangeSlider lowCross = new RXRangeSlider(0.0, 100.0, 25.0, 75.0);
        lowCross.setLowValue(80.0);
        assertEquals(75.0, lowCross.getLowValue(), EPSILON);

        // High cannot drop below low.
        RXRangeSlider highCross = new RXRangeSlider(0.0, 100.0, 25.0, 75.0);
        highCross.setHighValue(10.0);
        assertEquals(25.0, highCross.getHighValue(), EPSILON);

        // Out-of-range values clamp to [min, max].
        RXRangeSlider bounds = new RXRangeSlider();
        bounds.setLowValue(-10.0);
        assertEquals(0.0, bounds.getLowValue(), EPSILON);
        bounds.setHighValue(150.0);
        assertEquals(100.0, bounds.getHighValue(), EPSILON);

        // Moving min / max re-clamps both values.
        RXRangeSlider range = new RXRangeSlider();
        range.setMin(40.0);
        assertEquals(40.0, range.getLowValue(), EPSILON);
        range.setMax(60.0);
        assertEquals(60.0, range.getHighValue(), EPSILON);
    }

    /**
     * Verifies {@code setValues} reaches the given selection from below, from above
     * and from the defaults, and takes its two arguments in either order.
     */
    @Test
    public void setValuesReplacesTheSelectionFromAnywhere() {
        RXRangeSlider up = new RXRangeSlider(0.0, 200.0, 20.0, 60.0);
        up.setValues(80.0, 120.0);
        assertEquals(80.0, up.getLowValue(), EPSILON);
        assertEquals(120.0, up.getHighValue(), EPSILON);

        RXRangeSlider down = new RXRangeSlider(0.0, 200.0, 80.0, 120.0);
        down.setValues(20.0, 60.0);
        assertEquals(20.0, down.getLowValue(), EPSILON);
        assertEquals(60.0, down.getHighValue(), EPSILON);

        RXRangeSlider wide = new RXRangeSlider();
        wide.setMax(1000.0);
        wide.setValues(200.0, 800.0);
        assertEquals(200.0, wide.getLowValue(), EPSILON);
        assertEquals(800.0, wide.getHighValue(), EPSILON);

        RXRangeSlider negative = new RXRangeSlider();
        negative.setMin(-500.0);
        negative.setMax(-100.0);
        negative.setValues(-400.0, -200.0);
        assertEquals(-400.0, negative.getLowValue(), EPSILON);
        assertEquals(-200.0, negative.getHighValue(), EPSILON);

        RXRangeSlider swapped = new RXRangeSlider(0.0, 200.0, 20.0, 60.0);
        swapped.setValues(120.0, 80.0);
        assertEquals(80.0, swapped.getLowValue(), EPSILON);
        assertEquals(120.0, swapped.getHighValue(), EPSILON);
    }

    /**
     * Verifies {@code setValues} keeps both values inside the range and the gap
     * between them.
     */
    @Test
    public void setValuesHoldsTheRangeAndTheGap() {
        RXRangeSlider bounds = new RXRangeSlider(0.0, 200.0, 20.0, 60.0);
        bounds.setValues(-10.0, 500.0);
        assertEquals(0.0, bounds.getLowValue(), EPSILON);
        assertEquals(200.0, bounds.getHighValue(), EPSILON);

        RXRangeSlider gapped = new RXRangeSlider(0.0, 100.0, 20.0, 60.0);
        gapped.setMinGap(20.0);
        gapped.setValues(70.0, 95.0);
        assertEquals(70.0, gapped.getLowValue(), EPSILON);
        assertEquals(95.0, gapped.getHighValue(), EPSILON);
    }

    /**
     * Verifies a pair closer than the gap gives the same result from two different
     * selections: the low value kept, the high value moved up to make room.
     */
    @Test
    public void setValuesCloserThanTheGapIgnoresTheOldSelection() {
        RXRangeSlider fromBelow = new RXRangeSlider(0.0, 100.0, 20.0, 45.0);
        fromBelow.setMinGap(20.0);
        fromBelow.setValues(50.0, 55.0);
        assertEquals(50.0, fromBelow.getLowValue(), EPSILON);
        assertEquals(70.0, fromBelow.getHighValue(), EPSILON);

        RXRangeSlider fromAbove = new RXRangeSlider(0.0, 100.0, 70.0, 95.0);
        fromAbove.setMinGap(20.0);
        fromAbove.setValues(50.0, 55.0);
        assertEquals(50.0, fromAbove.getLowValue(), EPSILON);
        assertEquals(70.0, fromAbove.getHighValue(), EPSILON);

        // No room above the low value: the pair ends against the maximum.
        fromAbove.setValues(95.0, 96.0);
        assertEquals(80.0, fromAbove.getLowValue(), EPSILON);
        assertEquals(100.0, fromAbove.getHighValue(), EPSILON);
    }

    /**
     * Verifies a NaN value is kept, as by the JavaFX slider, and gives way to the
     * next valid value.
     */
    @Test
    public void nanValueIsKeptUntilReplaced() {
        RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 20.0, 60.0);
        slider.setLowValue(Double.NaN);
        assertTrue(Double.isNaN(slider.getLowValue()));
        assertEquals(60.0, slider.getHighValue(), EPSILON);
        slider.setLowValue(30.0);
        assertEquals(30.0, slider.getLowValue(), EPSILON);

        slider.setHighValue(Double.NaN);
        assertTrue(Double.isNaN(slider.getHighValue()));
        assertEquals(30.0, slider.getLowValue(), EPSILON);
        slider.setHighValue(70.0);
        assertEquals(70.0, slider.getHighValue(), EPSILON);

        slider.setValues(40.0, Double.NaN);
        slider.setValues(35.0, 65.0);
        assertEquals(35.0, slider.getLowValue(), EPSILON);
        assertEquals(65.0, slider.getHighValue(), EPSILON);
    }

    /**
     * Verifies {@code setValues} gives the written selection when an old value is
     * NaN or a binding left the two out of order.
     */
    @Test
    public void setValuesReplacesValuesThatAreNotASelection() {
        RXRangeSlider lowNaN = new RXRangeSlider(0.0, 100.0, 20.0, 60.0);
        lowNaN.setLowValue(Double.NaN);
        lowNaN.setValues(70.0, 90.0);
        assertEquals(70.0, lowNaN.getLowValue(), EPSILON);
        assertEquals(90.0, lowNaN.getHighValue(), EPSILON);

        RXRangeSlider bothNaN = new RXRangeSlider(0.0, 100.0, 20.0, 60.0);
        bothNaN.setMinGap(20.0);
        bothNaN.setValues(40.0, Double.NaN);
        bothNaN.setValues(95.0, 96.0);
        assertEquals(80.0, bothNaN.getLowValue(), EPSILON);
        assertEquals(100.0, bothNaN.getHighValue(), EPSILON);

        RXRangeSlider released = new RXRangeSlider(0.0, 100.0, 20.0, 50.0);
        released.lowValueProperty().bind(new SimpleDoubleProperty(90.0));
        released.lowValueProperty().unbind();
        released.setValues(70.0, 80.0);
        assertEquals(70.0, released.getLowValue(), EPSILON);
        assertEquals(80.0, released.getHighValue(), EPSILON);
    }

    /**
     * Verifies {@code setValues} gives the written selection when released bindings
     * left the old values closer than the gap or out of the range.
     */
    @Test
    public void setValuesReplacesValuesLeftTooCloseOrOutOfRange() {
        RXRangeSlider close = new RXRangeSlider(0.0, 100.0, 50.0, 55.0);
        close.lowValueProperty().bind(new SimpleDoubleProperty(50.0));
        close.highValueProperty().bind(new SimpleDoubleProperty(55.0));
        close.setMinGap(20.0);
        close.lowValueProperty().unbind();
        close.highValueProperty().unbind();
        close.setValues(45.0, 80.0);
        assertEquals(45.0, close.getLowValue(), EPSILON);
        assertEquals(80.0, close.getHighValue(), EPSILON);

        RXRangeSlider outside = new RXRangeSlider(0.0, 100.0, 20.0, 60.0);
        outside.highValueProperty().bind(new SimpleDoubleProperty(150.0));
        outside.highValueProperty().unbind();
        outside.setValues(140.0, 150.0);
        assertEquals(100.0, outside.getLowValue(), EPSILON);
        assertEquals(100.0, outside.getHighValue(), EPSILON);
    }

    /**
     * Verifies {@code setValues} sends no value but the new one from a pair the
     * slider holds exactly at a fractional gap.
     */
    @Test
    public void setValuesFromAPairAtTheGapSendsOnlyTheNewValues() {
        RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 40.0, 100.0);
        slider.setMinGap(0.1);
        slider.setLowValue(100.0);
        List<Double> lows = new ArrayList<>();
        List<Double> highs = new ArrayList<>();
        slider.lowValueProperty().addListener((o, old, value) -> lows.add(value.doubleValue()));
        slider.highValueProperty().addListener((o, old, value) -> highs.add(value.doubleValue()));
        slider.setValues(50.0, 60.0);
        assertEquals(List.of(50.0), lows);
        assertEquals(List.of(60.0), highs);
    }

    /**
     * Verifies the FXML forms given in the class documentation load the written
     * selection.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void fxmlFormsFromTheDocumentationLoadTheSelection() throws Exception {
        runOnFx(() -> {
            RXRangeSlider plain = load("""
                    <RXRangeSlider min="0" max="1000" lowValue="200" highValue="800"/>
                    """);
            assertEquals(200.0, plain.getLowValue(), EPSILON);
            assertEquals(800.0, plain.getHighValue(), EPSILON);

            StackPane root = load("""
                    <StackPane xmlns:fx="http://javafx.com/fxml/1">
                        <fx:define>
                            <RXRangeSlider fx:id="priceRange" min="0" max="1000" lowValue="200" highValue="800"/>
                        </fx:define>
                        <fx:reference source="priceRange" prefWidth="300" styleClass="compact, accent"/>
                    </StackPane>
                    """);
            RXRangeSlider referenced = (RXRangeSlider) root.getChildren().get(0);
            assertEquals(200.0, referenced.getLowValue(), EPSILON);
            assertEquals(800.0, referenced.getHighValue(), EPSILON);
            assertEquals(300.0, referenced.getPrefWidth(), EPSILON);
            assertTrue(referenced.getStyleClass().containsAll(List.of("compact", "accent")),
                    "style classes " + referenced.getStyleClass());

            RXRangeSlider withoutValues = load("""
                    <RXRangeSlider min="0" max="1000" prefWidth="300"/>
                    """);
            withoutValues.setValues(200.0, 800.0);
            assertEquals(200.0, withoutValues.getLowValue(), EPSILON);
            assertEquals(800.0, withoutValues.getHighValue(), EPSILON);
        });
    }

    /**
     * Verifies the low / high thumb centers and the fill span track the values.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void geometryTracksBothThumbsAndFill() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            Region fill = (Region) slider.lookup(".fill");
            Region[] thumbs = thumbs(slider);

            double expectedLow = track.getLayoutX() + 0.25 * track.getWidth();
            double expectedHigh = track.getLayoutX() + 0.75 * track.getWidth();
            assertEquals(expectedLow, thumbs[0].getLayoutX() + thumbs[0].getWidth() / 2.0, PIXEL_TOLERANCE);
            assertEquals(expectedHigh, thumbs[1].getLayoutX() + thumbs[1].getWidth() / 2.0, PIXEL_TOLERANCE);
            assertEquals(expectedLow, fill.getLayoutX(), PIXEL_TOLERANCE);
            assertEquals(0.5 * track.getWidth(), fill.getWidth(), PIXEL_TOLERANCE);
        });
    }

    /**
     * Verifies each thumb drag flips its own {@code *Changing} flag, moves its
     * value, and the low thumb clamps at the high value (no cross-over).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void thumbDragsFlipOnlyTheirOwnChangingFlag() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            Region[] thumbs = thumbs(slider);
            Region lowThumb = thumbs[0];
            Region highThumb = thumbs[1];
            double cx = lowThumb.getWidth() / 2.0;
            double cy = lowThumb.getHeight() / 2.0;

            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            assertTrue(slider.isLowValueChanging());
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_DRAGGED,
                    cx + 0.2 * track.getWidth(), cy, MouseButton.PRIMARY, true));
            assertEquals(45.0, slider.getLowValue(), PIXEL_TOLERANCE);
            // A drag that stays below the high value leaves the high flag alone.
            assertFalse(slider.isHighValueChanging());
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_RELEASED,
                    cx + 0.2 * track.getWidth(), cy, MouseButton.PRIMARY, false));
            assertFalse(slider.isLowValueChanging());

            highThumb.fireEvent(mouseAt(highThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            assertTrue(slider.isHighValueChanging());
            highThumb.fireEvent(mouseAt(highThumb, MouseEvent.MOUSE_RELEASED, cx, cy, MouseButton.PRIMARY, false));
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies a track click moves the thumb nearest the clicked value.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void trackClickMovesNearestThumb() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            double mid = track.getHeight() / 2.0;

            pressTrack(track, 0.1 * track.getWidth(), mid);
            assertEquals(10.0, slider.getLowValue(), PIXEL_TOLERANCE);
            assertEquals(75.0, slider.getHighValue(), PIXEL_TOLERANCE);

            pressTrack(track, 0.9 * track.getWidth(), mid);
            assertEquals(90.0, slider.getHighValue(), PIXEL_TOLERANCE);
            assertEquals(10.0, slider.getLowValue(), PIXEL_TOLERANCE);

            // Track clicks are discrete: neither changing flag flips.
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies the keyboard moves the active thumb (the last pressed), and that
     * HOME / END act on that thumb rather than always the high thumb.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void keyboardMovesActiveThumb() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region[] thumbs = thumbs(slider);
            Region lowThumb = thumbs[0];
            Region highThumb = thumbs[1];

            pressRelease(lowThumb);
            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(25.0 + slider.getBlockIncrement(), slider.getLowValue(), EPSILON);
            assertEquals(75.0, slider.getHighValue(), EPSILON);

            slider.fireEvent(key(KeyCode.HOME));
            assertEquals(0.0, slider.getLowValue(), EPSILON);
            assertEquals(75.0, slider.getHighValue(), EPSILON);

            pressRelease(highThumb);
            slider.fireEvent(key(KeyCode.END));
            assertEquals(100.0, slider.getHighValue(), EPSILON);
            assertEquals(0.0, slider.getLowValue(), EPSILON);

            // Keyboard moves are discrete: neither changing flag flips.
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies that under right-to-left orientation the horizontal arrows swap
     * for the active thumb: LEFT increments and RIGHT decrements.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void rtlKeyboardSwapsActiveThumbDirection() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            slider.layout();
            Region lowThumb = thumbs(slider)[0];

            pressRelease(lowThumb);
            slider.fireEvent(key(KeyCode.LEFT));
            assertEquals(25.0 + slider.getBlockIncrement(), slider.getLowValue(), EPSILON);
            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(25.0, slider.getLowValue(), EPSILON);
        });
    }

    /**
     * Verifies {@code snapToTicks} snaps the dragged value on release and snaps
     * the keyboard step (at least one tick) for the active thumb.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void snapToTicksSnapsRangeKeyboardAndRelease() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setMinorTickCount(0);
            slider.setSnapToTicks(true);
            slider.setBlockIncrement(5.0);
            Region track = (Region) slider.lookup(".track");
            Region lowThumb = thumbs(slider)[0];
            double cx = lowThumb.getWidth() / 2.0;
            double cy = lowThumb.getHeight() / 2.0;

            slider.setLowValue(0.0);
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_DRAGGED,
                    cx + 0.30 * track.getWidth(), cy, MouseButton.PRIMARY, true));
            assertEquals(30.0, slider.getLowValue(), PIXEL_TOLERANCE);
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_RELEASED,
                    cx + 0.30 * track.getWidth(), cy, MouseButton.PRIMARY, false));
            assertEquals(25.0, slider.getLowValue(), EPSILON);

            slider.setLowValue(0.0);
            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(25.0, slider.getLowValue(), EPSILON);
        });
    }

    /**
     * Verifies a runtime tick-visibility toggle keeps both thumbs and the fill.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void ticksToggleKeepingBothThumbs() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            assertEquals(2, slider.lookupAll(".thumb").size());

            slider.setShowTickMarks(true);
            slider.setShowTickLabels(true);
            assertEquals(2, slider.lookupAll(".thumb").size());
            assertNotNull(slider.lookup(".fill"));

            slider.setShowTickMarks(false);
            slider.setShowTickLabels(false);
            assertEquals(2, slider.lookupAll(".thumb").size());
            assertNotNull(slider.lookup(".fill"));
        });
    }

    /**
     * Verifies accessibility: the control reports range bounds / value /
     * orientation, and each thumb has the THUMB role and reports its own value.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void accessibilityReportsRangeValues() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            assertEquals(AccessibleRole.SLIDER, slider.getAccessibleRole());
            assertEquals(0.0, (Double) slider.queryAccessibleAttribute(AccessibleAttribute.MIN_VALUE), EPSILON);
            assertEquals(100.0, (Double) slider.queryAccessibleAttribute(AccessibleAttribute.MAX_VALUE), EPSILON);
            assertEquals(Orientation.HORIZONTAL, slider.queryAccessibleAttribute(AccessibleAttribute.ORIENTATION));

            Region[] thumbs = thumbs(slider);
            assertEquals(AccessibleRole.THUMB, thumbs[0].getAccessibleRole());
            assertEquals(AccessibleRole.THUMB, thumbs[1].getAccessibleRole());
            assertEquals(25.0, (Double) thumbs[0].queryAccessibleAttribute(AccessibleAttribute.VALUE), EPSILON);
            assertEquals(75.0, (Double) thumbs[1].queryAccessibleAttribute(AccessibleAttribute.VALUE), EPSILON);
        });
    }

    /**
     * Verifies a non-positive major tick unit is coerced to the default.
     */
    @Test
    public void majorTickUnitCoercesNonPositive() {
        RXRangeSlider slider = new RXRangeSlider();
        slider.setMajorTickUnit(-5.0);
        assertEquals(25.0, slider.getMajorTickUnit(), EPSILON);
        slider.setMajorTickUnit(0.0);
        assertEquals(25.0, slider.getMajorTickUnit(), EPSILON);
    }

    /**
     * Verifies disposal unhooks the thumb handlers (a press after dispose does
     * not flip a {@code *Changing} flag) and tolerates a second dispose.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void disposeUnhooksHandlersAndIsIdempotent() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = new RXRangeSlider();
            RXRangeSliderSkin skin = new RXRangeSliderSkin(slider);
            slider.setSkin(skin);
            StackPane root = new StackPane(slider);
            new Scene(root, 300.0, 130.0);
            root.applyCss();
            layout(slider, 200.0, 30.0);
            Region lowThumb = thumbs(slider)[0];

            skin.dispose();

            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED,
                    lowThumb.getWidth() / 2.0, lowThumb.getHeight() / 2.0, MouseButton.PRIMARY, true));
            assertFalse(slider.isLowValueChanging());

            skin.dispose();
        });
    }

    /**
     * Verifies {@code minGap} keeps the values at least the gap apart (low
     * capped at {@code high - gap}, high floored at {@code low + gap}).
     */
    @Test
    public void minGapKeepsValuesApart() {
        RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 25.0, 75.0);
        slider.setMinGap(20.0);

        slider.setLowValue(70.0);
        assertEquals(55.0, slider.getLowValue(), EPSILON);

        slider.setHighValue(60.0);
        assertEquals(75.0, slider.getHighValue(), EPSILON);

        // The gap also holds when a max change boundary-clamps a stale value.
        RXRangeSlider boundary = new RXRangeSlider(0.0, 200.0, 85.0, 150.0);
        boundary.setMinGap(20.0);
        boundary.setMax(100.0);
        assertEquals(80.0, boundary.getLowValue(), EPSILON);
        assertEquals(100.0, boundary.getHighValue(), EPSILON);
    }

    /**
     * Verifies an inverted range ({@code min > max}) is tolerated by the
     * cross-clamp (no exception from the public setters) and that restoring a
     * valid range re-orders the values.
     */
    @Test
    public void invertedRangeIsLenientAndRecovers() {
        RXRangeSlider slider = new RXRangeSlider();
        // min > max must not throw from the cross-clamp (lenient, like the model).
        slider.setMin(150.0);
        slider.setLowValue(40.0);
        slider.setHighValue(60.0);

        // Restoring a valid range re-clamps the values into range and in order.
        slider.setMin(0.0);
        assertTrue(slider.getHighValue() - slider.getLowValue() >= 0.0);
        assertTrue(slider.getLowValue() >= slider.getMin());
        assertTrue(slider.getHighValue() <= slider.getMax());
    }

    /**
     * Verifies dragging the active band moves both values together (flagging
     * both {@code *Changing}) under a grab cursor that closes while dragging, and
     * that disabling {@code rangeDragEnabled} makes the fill mouse-transparent.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void bandDragMovesBothValuesWhenDraggable() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            Region fill = (Region) slider.lookup(".fill");
            assertFalse(fill.isMouseTransparent());
            assertEquals(Cursor.OPEN_HAND, fill.getCursor());

            double fx = fill.getWidth() / 2.0;
            double fy = fill.getHeight() / 2.0;
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED, fx, fy, MouseButton.PRIMARY, true));
            assertTrue(slider.isLowValueChanging());
            assertTrue(slider.isHighValueChanging());
            assertTrue(isRangeDragging(slider));
            slider.applyCss();
            assertEquals(Cursor.CLOSED_HAND, slider.getCursor());
            assertEquals(Cursor.CLOSED_HAND, fill.getCursor());

            // A drag of 0.2*trackLength moves both by exactly 20 only if the
            // delta is divided by the track length (not the wider control).
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_DRAGGED,
                    fx + 0.2 * track.getWidth(), fy, MouseButton.PRIMARY, true));
            assertEquals(45.0, slider.getLowValue(), EPSILON);
            assertEquals(95.0, slider.getHighValue(), EPSILON);

            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_RELEASED,
                    fx + 0.2 * track.getWidth(), fy, MouseButton.PRIMARY, false));
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
            assertFalse(isRangeDragging(slider));
            slider.applyCss();
            assertEquals(Cursor.OPEN_HAND, fill.getCursor());

            slider.setRangeDragEnabled(false);
            assertTrue(fill.isMouseTransparent());
        });
    }

    /**
     * Verifies the two value indicators merge into one {@code low – high} bubble
     * when the thumbs are close and split apart when they are far.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void indicatorsMergeWhenThumbsAreClose() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region indicator = (Region) slider.lookup(".value-indicator");
            Label label = (Label) indicator.lookup(".label");

            slider.setLowValue(10.0);
            slider.setHighValue(90.0);
            slider.layout();
            assertEquals("10", label.getText());

            slider.setLowValue(48.0);
            slider.setHighValue(52.0);
            slider.layout();
            assertEquals("48 – 52", label.getText());

            // Pull them apart again: the shared bubble splits back to "10".
            slider.setLowValue(10.0);
            slider.setHighValue(90.0);
            slider.layout();
            assertEquals("10", label.getText());
        });
    }

    /**
     * Verifies the merge force-hides the high indicator even under the
     * {@code ALWAYS} display policy (otherwise the second bubble would float).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void mergeHidesHighIndicatorUnderAlways() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setAnimated(false);
            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);

            slider.setLowValue(10.0);
            slider.setHighValue(90.0);
            slider.layout();
            Region[] indicators = indicators(slider);
            assertTrue(indicators[0].isVisible());
            assertTrue(indicators[1].isVisible());

            slider.setLowValue(48.0);
            slider.setHighValue(52.0);
            slider.layout();
            assertTrue(indicators[0].isVisible());
            assertFalse(indicators[1].isVisible());
        });
    }

    /**
     * Verifies {@code minGap} is enforced while dragging a thumb toward the
     * other.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void minGapHoldsWhileDragging() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setMinGap(20.0);
            Region track = (Region) slider.lookup(".track");
            Region lowThumb = thumbs(slider)[0];
            double cx = lowThumb.getWidth() / 2.0;
            double cy = lowThumb.getHeight() / 2.0;

            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_DRAGGED,
                    cx + 0.8 * track.getWidth(), cy, MouseButton.PRIMARY, true));
            assertEquals(55.0, slider.getLowValue(), EPSILON);
            assertTrue(slider.getHighValue() - slider.getLowValue() >= 20.0 - EPSILON);
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_RELEASED,
                    cx + 0.8 * track.getWidth(), cy, MouseButton.PRIMARY, false));
        });
    }

    /**
     * Verifies a vertical range slider inverts the value axis (the high value
     * sits above the low value) and that dragging the low thumb down decreases
     * the low value.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void verticalRangeInvertsAndDrags() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 25.0, 75.0);
            slider.setOrientation(Orientation.VERTICAL);
            slider.setSkin(new RXRangeSliderSkin(slider));
            StackPane root = new StackPane(slider);
            new Scene(root, 130.0, 300.0);
            root.applyCss();
            layout(slider, 30.0, 200.0);

            List<Region> sorted = slider.lookupAll(".thumb").stream()
                    .map(node -> (Region) node)
                    .sorted(Comparator.comparingDouble(Region::getLayoutY).reversed())
                    .collect(Collectors.toList());
            Region lowThumb = sorted.get(0);
            Region highThumb = sorted.get(1);
            assertTrue(highThumb.getLayoutY() < lowThumb.getLayoutY());

            Region track = (Region) slider.lookup(".track");
            double cx = lowThumb.getWidth() / 2.0;
            double cy = lowThumb.getHeight() / 2.0;
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_DRAGGED,
                    cx, cy + 0.15 * track.getHeight(), MouseButton.PRIMARY, true));
            assertEquals(10.0, slider.getLowValue(), PIXEL_TOLERANCE);
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_RELEASED,
                    cx, cy + 0.15 * track.getHeight(), MouseButton.PRIMARY, false));

            // Dragging the band up increases both values (inverted axis).
            slider.setLowValue(30.0);
            slider.setHighValue(60.0);
            slider.layout();
            Region fill = (Region) slider.lookup(".fill");
            double fcx = fill.getWidth() / 2.0;
            double fcy = fill.getHeight() / 2.0;
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED, fcx, fcy, MouseButton.PRIMARY, true));
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_DRAGGED,
                    fcx, fcy - 0.1 * track.getHeight(), MouseButton.PRIMARY, true));
            assertEquals(40.0, slider.getLowValue(), PIXEL_TOLERANCE);
            assertEquals(70.0, slider.getHighValue(), PIXEL_TOLERANCE);
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_RELEASED,
                    fcx, fcy - 0.1 * track.getHeight(), MouseButton.PRIMARY, false));
        });
    }

    /**
     * Verifies a decimal range shows decimals in the value bubble.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void decimalRangeShowsFractionDigits() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            String sep = String.valueOf(DecimalFormatSymbols.getInstance().getDecimalSeparator());
            slider.setMax(1.0);
            slider.setLowValue(0.12);
            slider.setHighValue(0.9);
            slider.layout();
            Label label = (Label) indicators(slider)[0].lookup(".label");
            assertEquals("0" + sep + "12", label.getText());
        });
    }

    /**
     * Verifies secondary-button presses on the track, a thumb and the draggable band
     * neither move the values nor start a drag.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void secondaryPressLeavesTheValues() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            double lowBefore = slider.getLowValue();
            double highBefore = slider.getHighValue();
            Node hitArea = slider.getChildrenUnmodifiable().get(0);
            hitArea.fireEvent(mouseAt(hitArea, MouseEvent.MOUSE_PRESSED,
                    2.0, 15.0, MouseButton.SECONDARY, false));
            assertEquals(lowBefore, slider.getLowValue(), EPSILON);
            assertEquals(highBefore, slider.getHighValue(), EPSILON);

            Region lowThumb = thumbs(slider)[0];
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, 2.0, 2.0, MouseButton.SECONDARY, false));
            assertFalse(slider.isLowValueChanging());

            Region fill = (Region) slider.lookup(".fill");
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED,
                    fill.getWidth() / 2.0, fill.getHeight() / 2.0, MouseButton.SECONDARY, false));
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies removing the skin mid-drag ends the changing flag.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void removingTheSkinMidDragEndsValueChanging() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region lowThumb = thumbs(slider)[0];
            lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, 2.0, 2.0, MouseButton.PRIMARY, true));
            assertTrue(slider.isLowValueChanging());
            slider.setSkin(null);
            assertFalse(slider.isLowValueChanging());
        });
    }

    /**
     * Verifies removing the skin mid band drag ends both changing flags and the
     * {@code :range-dragging} state.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void removingTheSkinMidBandDragEndsBothFlags() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region fill = (Region) slider.lookup(".fill");
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED,
                    fill.getWidth() / 2.0, fill.getHeight() / 2.0, MouseButton.PRIMARY, true));
            assertTrue(slider.isLowValueChanging());
            assertTrue(slider.isHighValueChanging());
            assertTrue(isRangeDragging(slider));
            slider.setSkin(null);
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
            assertFalse(isRangeDragging(slider));
        });
    }

    /** Verifies under HOVER each thumb shows its own bubble, and a merged bubble shows for either thumb. */
    @Test
    public void hoverShowsTheHoveredThumbsIndicator() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setAnimated(false);
            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.HOVER);
            slider.setLowValue(10.0);
            slider.setHighValue(90.0);
            slider.layout();
            Region[] bubbles = indicators(slider);
            Region high = roleThumb(slider, false);
            double cx = high.getWidth() / 2.0;
            double cy = high.getHeight() / 2.0;

            high.fireEvent(mouseAt(high, MouseEvent.MOUSE_ENTERED, cx, cy, MouseButton.NONE, false));
            assertFalse(bubbles[0].isVisible());
            assertTrue(bubbles[1].isVisible());

            slider.setLowValue(88.0);
            slider.layout();
            Region merged = slider.lookupAll(".value-indicator").stream()
                    .map(node -> (Region) node)
                    .filter(Node::isVisible)
                    .findFirst()
                    .orElseThrow();
            assertEquals(1L, slider.lookupAll(".value-indicator").stream().filter(Node::isVisible).count());
            assertTrue(((Label) merged.lookup(".label")).getText().contains("–"));
        });
    }

    private static boolean isRangeDragging(Node slider) {
        return slider.getPseudoClassStates().contains(PseudoClass.getPseudoClass("range-dragging"));
    }

    /**
     * Verifies the minimum length leaves a track two thumbs long.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void minimumLengthLeavesATrackTwoThumbsLong() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            double thumb = thumbs(slider)[0].prefWidth(-1.0);
            assertEquals(3.0 * thumb, slider.minWidth(-1.0), EPSILON);
            layout(slider, slider.minWidth(-1.0), 30.0);
            // The track's ends snap to pixels; an em thumb is fractional at most font sizes.
            assertEquals(2.0 * thumb, ((Region) slider.lookup(".track")).getWidth(), 1.0);
        });
    }

    /**
     * Verifies a disabled range slider fades.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void disabledRangeSliderFades() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setDisable(true);
            slider.getParent().applyCss();
            assertEquals(0.4, slider.getOpacity(), EPSILON);
        });
    }

    // ==================== Crossing ====================

    /**
     * Verifies a thumb drag passes the other thumb and back within one gesture; focus
     * and the active halo follow the role the dragged value holds, both changing
     * flags stay up until the release, and nothing reports a commit mid-drag.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void thumbDragCrossesTheOtherThumbAndBack() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setLowValue(20.0);
            slider.setHighValue(60.0);
            slider.layout();
            Region track = (Region) slider.lookup(".track");
            Region lowThumb = roleThumb(slider, true);
            Region highThumb = roleThumb(slider, false);
            List<String> flagChanges = recordFlags(slider);
            double w = track.getWidth();

            // Pointer positions are track points: the pressed node keeps the gesture
            // but moves with its role, so its local coordinates would drift.
            pointerOnTrack(lowThumb, track, MouseEvent.MOUSE_PRESSED, 0.2 * w, true);
            pointerOnTrack(lowThumb, track, MouseEvent.MOUSE_DRAGGED, 0.8 * w, true);
            slider.layout();
            assertEquals(60.0, slider.getLowValue(), PIXEL_TOLERANCE);
            assertEquals(80.0, slider.getHighValue(), PIXEL_TOLERANCE);
            assertTrue(slider.isLowValueChanging());
            assertTrue(slider.isHighValueChanging());
            assertSame(highThumb, slider.getScene().getFocusOwner());
            assertTrue(haloOf(slider, highThumb).getTargetOpacity() > 0.0);
            assertEquals(0.0, haloOf(slider, lowThumb).getTargetOpacity(), EPSILON);

            // Back below the value it passed: the dragged value takes the low role again.
            pointerOnTrack(lowThumb, track, MouseEvent.MOUSE_DRAGGED, 0.1 * w, true);
            slider.layout();
            assertEquals(10.0, slider.getLowValue(), PIXEL_TOLERANCE);
            assertEquals(60.0, slider.getHighValue(), PIXEL_TOLERANCE);
            assertSame(lowThumb, slider.getScene().getFocusOwner());
            assertTrue(haloOf(slider, lowThumb).getTargetOpacity() > 0.0);
            assertEquals(0.0, haloOf(slider, highThumb).getTargetOpacity(), EPSILON);
            assertFalse(flagChanges.stream().anyMatch(change -> change.endsWith("false")),
                    "no flag falls mid-drag: " + flagChanges);

            pointerOnTrack(lowThumb, track, MouseEvent.MOUSE_RELEASED, 0.1 * w, false);
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies coincident thumbs at either end pull apart with a drag of the front
     * thumb toward the free side.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void coincidentThumbsAtTheEndsPullApart() throws Exception {
        runOnFx(() -> {
            for (double end : new double[] {100.0, 0.0}) {
                RXRangeSlider slider = scened(200.0, 30.0);
                // Move the value nearer the end first, so the other one is not held back.
                if (end > 0.0) {
                    slider.setHighValue(end);
                    slider.setLowValue(end);
                } else {
                    slider.setLowValue(end);
                    slider.setHighValue(end);
                }
                slider.layout();
                Region track = (Region) slider.lookup(".track");
                Region front = frontThumb(slider);
                double cx = front.getWidth() / 2.0;
                double cy = front.getHeight() / 2.0;
                double dx = (end > 0.0 ? -0.3 : 0.3) * track.getWidth();
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_DRAGGED, cx + dx, cy, MouseButton.PRIMARY, true));
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_RELEASED, cx + dx, cy, MouseButton.PRIMARY, false));
                assertEquals(30.0, slider.getHighValue() - slider.getLowValue(), PIXEL_TOLERANCE, "end " + end);
            }
        });
    }

    /**
     * Verifies the keyboard steps a thumb onto the other value without swapping
     * roles, then past it, moving focus to the thumb that now holds the value; HOME
     * and END cross the same way.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void keyboardCrossesAtTheOtherValue() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setLowValue(50.0);
            slider.setHighValue(60.0);
            Region lowThumb = roleThumb(slider, true);
            Region highThumb = roleThumb(slider, false);
            pressRelease(lowThumb);

            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(60.0, slider.getLowValue(), EPSILON);
            assertSame(lowThumb, slider.getScene().getFocusOwner(), "equal values keep the role");

            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(60.0, slider.getLowValue(), EPSILON);
            assertEquals(70.0, slider.getHighValue(), EPSILON);
            assertSame(highThumb, slider.getScene().getFocusOwner());

            slider.fireEvent(key(KeyCode.HOME));
            assertEquals(0.0, slider.getLowValue(), EPSILON);
            assertEquals(60.0, slider.getHighValue(), EPSILON);
            assertSame(lowThumb, slider.getScene().getFocusOwner());
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies a crossing drag ends by snapping, sorting and writing the final pair
     * before the flags fall, on release and when the slider is disabled mid-drag;
     * a snap may send the value back across.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void crossingDragCommitSeesTheSnappedPair() throws Exception {
        runOnFx(() -> {
            for (boolean disableMidDrag : new boolean[] {false, true}) {
                RXRangeSlider slider = scened(200.0, 30.0);
                slider.setLowValue(25.0);
                slider.setHighValue(52.0);
                slider.setMinorTickCount(0);
                slider.setSnapToTicks(true);
                slider.layout();
                List<String> committed = new ArrayList<>();
                slider.highValueChangingProperty().addListener((obs, was, now) -> {
                    if (!now) {
                        committed.add(slider.getLowValue() + "/" + slider.getHighValue());
                    }
                });
                Region track = (Region) slider.lookup(".track");
                Region lowThumb = roleThumb(slider, true);
                double cx = lowThumb.getWidth() / 2.0;
                double cy = lowThumb.getHeight() / 2.0;
                lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
                lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_DRAGGED,
                        cx + 0.29 * track.getWidth(), cy, MouseButton.PRIMARY, true));
                assertEquals(52.0, slider.getLowValue(), PIXEL_TOLERANCE);
                assertEquals(54.0, slider.getHighValue(), PIXEL_TOLERANCE);
                if (disableMidDrag) {
                    slider.setDisable(true);
                } else {
                    lowThumb.fireEvent(mouseAt(lowThumb, MouseEvent.MOUSE_RELEASED,
                            cx + 0.29 * track.getWidth(), cy, MouseButton.PRIMARY, false));
                }
                // 54 snaps to 50, below the passed 52: the value goes back to the low role.
                assertEquals(List.of("50.0/52.0"), committed, "disabled mid-drag: " + disableMidDrag);
                assertFalse(slider.isLowValueChanging());
            }
        });
    }

    /**
     * Verifies a track press picks the nearest thumb without flipping a flag, and a
     * drag from there crosses the other thumb like a thumb drag.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void trackPressDragCrossesTheOtherThumb() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setLowValue(20.0);
            slider.setHighValue(60.0);
            slider.layout();
            Region track = (Region) slider.lookup(".track");
            double mid = track.getHeight() / 2.0;
            Node hitArea = slider.getChildrenUnmodifiable().get(0);

            pressTrack(track, 0.2 * track.getWidth(), mid);
            assertFalse(slider.isLowValueChanging(), "a press alone stays discrete");
            Point2D to = hitArea.sceneToLocal(track.localToScene(0.8 * track.getWidth(), mid));
            hitArea.fireEvent(mouseAt(hitArea, MouseEvent.MOUSE_DRAGGED, to.getX(), to.getY(),
                    MouseButton.PRIMARY, true));
            assertEquals(60.0, slider.getLowValue(), PIXEL_TOLERANCE);
            assertEquals(80.0, slider.getHighValue(), PIXEL_TOLERANCE);
            assertTrue(slider.isLowValueChanging());
            assertTrue(slider.isHighValueChanging());
            hitArea.fireEvent(mouseAt(hitArea, MouseEvent.MOUSE_RELEASED, to.getX(), to.getY(),
                    MouseButton.PRIMARY, false));
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies that with a small positive gap the overlapping thumbs still pull apart
     * either way: a drag of the front thumb toward the other hands it to the other.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void tinyMinGapOverlapPullsApartEitherWay() throws Exception {
        runOnFx(() -> {
            for (double direction : new double[] {-1.0, 1.0}) {
                RXRangeSlider slider = scened(200.0, 30.0);
                slider.setMinGap(0.1);
                slider.setLowValue(50.0);
                slider.setHighValue(50.1);
                slider.layout();
                Region track = (Region) slider.lookup(".track");
                Region front = frontThumb(slider);
                double cx = front.getWidth() / 2.0;
                double cy = front.getHeight() / 2.0;
                double dx = direction * 0.2 * track.getWidth();
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_DRAGGED, cx + dx, cy, MouseButton.PRIMARY, true));
                assertTrue(slider.isLowValueChanging() || slider.isHighValueChanging());
                front.fireEvent(mouseAt(front, MouseEvent.MOUSE_RELEASED, cx + dx, cy, MouseButton.PRIMARY, false));
                assertEquals(20.1, slider.getHighValue() - slider.getLowValue(), PIXEL_TOLERANCE,
                        "direction " + direction);
                assertFalse(slider.isLowValueChanging());
                assertFalse(slider.isHighValueChanging());
            }
        });
    }

    /**
     * Verifies both halos lie below both thumbs, the last used thumb and its halo stack
     * above the other ones, and the value bubbles above every thumb.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void lastUsedThumbStacksOnTop() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region lowThumb = roleThumb(slider, true);
            Region highThumb = roleThumb(slider, false);
            for (Region used : new Region[] {highThumb, lowThumb}) {
                Region other = used == lowThumb ? highThumb : lowThumb;
                pressRelease(used);
                slider.layout();
                assertTrue(used.getViewOrder() < other.getViewOrder());
                assertTrue(other.getViewOrder() < haloOf(slider, used).getViewOrder());
                assertTrue(haloOf(slider, used).getViewOrder() < haloOf(slider, other).getViewOrder());
                for (Node bubble : slider.lookupAll(".value-indicator")) {
                    assertTrue(bubble.getViewOrder() < used.getViewOrder());
                }
                assertSame(used, frontThumb(slider));
            }
        });
    }

    /**
     * Verifies a band drag keeps its span with a gap, both ways: neither value is
     * clamped against the other's stale position on the way.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void bandDragKeepsItsSpanWithAGap() throws Exception {
        runOnFx(() -> {
            for (double direction : new double[] {1.0, -1.0}) {
                RXRangeSlider slider = scened(200.0, 30.0);
                // A span exactly the gap: writing the trailing value first would clamp it.
                slider.setMinGap(20.0);
                slider.setLowValue(40.0);
                slider.setHighValue(60.0);
                slider.layout();
                Region track = (Region) slider.lookup(".track");
                Region fill = (Region) slider.lookup(".fill");
                double fx = fill.getWidth() / 2.0;
                double fy = fill.getHeight() / 2.0;
                double dx = direction * 0.2 * track.getWidth();
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED, fx, fy, MouseButton.PRIMARY, true));
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_DRAGGED, fx + dx, fy, MouseButton.PRIMARY, true));
                assertEquals(40.0 + direction * 20.0, slider.getLowValue(), PIXEL_TOLERANCE);
                assertEquals(60.0 + direction * 20.0, slider.getHighValue(), PIXEL_TOLERANCE);
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_RELEASED, fx + dx, fy, MouseButton.PRIMARY, false));
            }
        });
    }

    /**
     * Verifies a band drag snaps both values before its flags fall.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void bandDragCommitSeesTheSnappedPair() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setMinorTickCount(0);
            slider.setSnapToTicks(true);
            List<String> committed = new ArrayList<>();
            slider.lowValueChangingProperty().addListener((obs, was, now) -> {
                if (!now) {
                    committed.add(slider.getLowValue() + "/" + slider.getHighValue());
                }
            });
            Region track = (Region) slider.lookup(".track");
            Region fill = (Region) slider.lookup(".fill");
            double fx = fill.getWidth() / 2.0;
            double fy = fill.getHeight() / 2.0;
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED, fx, fy, MouseButton.PRIMARY, true));
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_DRAGGED,
                    fx + 0.1 * track.getWidth(), fy, MouseButton.PRIMARY, true));
            fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_RELEASED,
                    fx + 0.1 * track.getWidth(), fy, MouseButton.PRIMARY, false));
            assertEquals(List.of("25.0/75.0"), committed);
        });
    }

    /**
     * Verifies that with a gap, overlapping thumbs that still have room move the
     * pressed thumb toward the other one and stop it at the gap, without a hand-off.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void overlapWithRoomMovesThePressedThumb() throws Exception {
        runOnFx(() -> {
            for (boolean pressLow : new boolean[] {true, false}) {
                RXRangeSlider slider = scened(200.0, 30.0);
                slider.setMinGap(1.0);
                slider.setLowValue(49.0);
                slider.setHighValue(54.0);
                slider.layout();
                Region track = (Region) slider.lookup(".track");
                Region pressed = roleThumb(slider, pressLow);
                pressRelease(pressed);
                slider.layout();
                assertSame(pressed, frontThumb(slider));
                double cx = pressed.getWidth() / 2.0;
                double cy = pressed.getHeight() / 2.0;
                double toward = pressLow ? 1.0 : -1.0;
                pressed.fireEvent(mouseAt(pressed, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
                pressed.fireEvent(mouseAt(pressed, MouseEvent.MOUSE_DRAGGED,
                        cx + toward * 0.02 * track.getWidth(), cy, MouseButton.PRIMARY, true));
                assertEquals(pressLow ? 51.0 : 49.0, slider.getLowValue(), PIXEL_TOLERANCE, "low pressed: " + pressLow);
                assertEquals(pressLow ? 54.0 : 52.0, slider.getHighValue(), PIXEL_TOLERANCE, "low pressed: " + pressLow);
                pressed.fireEvent(mouseAt(pressed, MouseEvent.MOUSE_DRAGGED,
                        cx + toward * 0.2 * track.getWidth(), cy, MouseButton.PRIMARY, true));
                assertEquals(pressLow ? 53.0 : 49.0, slider.getLowValue(), EPSILON, "low pressed: " + pressLow);
                assertEquals(pressLow ? 54.0 : 50.0, slider.getHighValue(), EPSILON, "low pressed: " + pressLow);
                assertEquals(pressLow, slider.isLowValueChanging());
                assertEquals(!pressLow, slider.isHighValueChanging());
                pressed.fireEvent(mouseAt(pressed, MouseEvent.MOUSE_RELEASED,
                        cx + toward * 0.2 * track.getWidth(), cy, MouseButton.PRIMARY, false));
            }
        });
    }

    /**
     * Verifies a band drag release with a gap snaps both values even when the gap held
     * one back against the other's unsnapped value, in both directions, and keeps the
     * gap when no snapped pair fits it.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void bandDragReleaseSnapsBothValuesWithinTheGap() throws Exception {
        runOnFx(() -> {
            // {start low, start high, drag in value units, committed pair}
            Object[][] cases = {
                {30.0, 50.0, -6.0, "25.0/50.0"},
                {30.0, 60.0, 8.0, "50.0/75.0"},
                {40.0, 60.0, 0.0, "40.0/60.0"},
            };
            for (Object[] c : cases) {
                RXRangeSlider slider = scened(200.0, 30.0);
                slider.setMinGap(20.0);
                slider.setLowValue((Double) c[0]);
                slider.setHighValue((Double) c[1]);
                slider.setMinorTickCount(0);
                slider.setSnapToTicks(true);
                slider.layout();
                List<String> committed = new ArrayList<>();
                slider.lowValueChangingProperty().addListener((obs, was, now) -> {
                    if (!now) {
                        committed.add(slider.getLowValue() + "/" + slider.getHighValue());
                    }
                });
                Region track = (Region) slider.lookup(".track");
                Region fill = (Region) slider.lookup(".fill");
                double fx = fill.getWidth() / 2.0;
                double fy = fill.getHeight() / 2.0;
                double dx = (Double) c[2] / 100.0 * track.getWidth();
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_PRESSED, fx, fy, MouseButton.PRIMARY, true));
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_DRAGGED, fx + dx, fy, MouseButton.PRIMARY, true));
                fill.fireEvent(mouseAt(fill, MouseEvent.MOUSE_RELEASED, fx + dx, fy, MouseButton.PRIMARY, false));
                assertEquals(List.of(c[3]), committed, c[0] + "/" + c[1] + " by " + c[2]);
            }
        });
    }

    /**
     * Verifies a key press that crosses the other value commits once, with the final
     * pair, under the documented commit rule.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void crossingKeyCommitsTheFinalPairOnce() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setLowValue(50.0);
            slider.setHighValue(55.0);
            pressRelease(roleThumb(slider, true));
            List<String> commits = new ArrayList<>();
            Runnable commitIfIdle = () -> {
                if (!slider.isLowValueChanging() && !slider.isHighValueChanging()) {
                    commits.add(slider.getLowValue() + "/" + slider.getHighValue());
                }
            };
            slider.lowValueChangingProperty().addListener((obs, was, now) -> commitIfIdle.run());
            slider.highValueChangingProperty().addListener((obs, was, now) -> commitIfIdle.run());
            slider.lowValueProperty().addListener((obs, was, now) -> commitIfIdle.run());
            slider.highValueProperty().addListener((obs, was, now) -> commitIfIdle.run());

            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(List.of("55.0/60.0"), commits);
            assertFalse(slider.isLowValueChanging());
            assertFalse(slider.isHighValueChanging());
        });
    }

    /**
     * Verifies the tick marks between the two values carry {@code :filled} and follow
     * the values.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void ticksBetweenTheValuesAreFilled() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setMajorTickUnit(25.0);
            slider.setMinorTickCount(0);
            slider.setShowTickMarks(true);
            slider.setLowValue(25.0);
            slider.setHighValue(60.0);
            slider.layout();
            assertEquals(List.of(false, true, true, false, false), filledTicks(slider));

            slider.setHighValue(100.0);
            slider.setLowValue(50.0);
            assertEquals(List.of(false, false, true, true, true), filledTicks(slider));
        });
    }

    private static List<Boolean> filledTicks(Node slider) {
        return slider.lookupAll(".tick-mark").stream()
                .sorted(Comparator.comparingDouble(Node::getLayoutX))
                .map(mark -> mark.getPseudoClassStates().contains(PseudoClass.getPseudoClass("filled")))
                .collect(Collectors.toList());
    }

    /**
     * Verifies each separate bubble's caret points at its own thumb and the merged
     * bubble's caret points between the thumbs.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void caretsPointAtTheirThumbsOrBetweenWhenMerged() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            slider.setAnimated(false);
            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);
            slider.setLowValue(0.0);
            slider.setHighValue(100.0);
            slider.layout();
            Region lowThumb = roleThumb(slider, true);
            Region highThumb = roleThumb(slider, false);
            Region[] bubbles = indicators(slider);
            assertEquals(centerX(lowThumb), centerX(bubbles[0].lookup(".caret")), PIXEL_TOLERANCE);
            assertEquals(centerX(highThumb), centerX(bubbles[1].lookup(".caret")), PIXEL_TOLERANCE);

            slider.setHighValue(52.0);
            slider.setLowValue(48.0);
            slider.layout();
            Node shared = indicators(slider)[0].lookup(".caret");
            assertEquals((centerX(lowThumb) + centerX(highThumb)) / 2.0, centerX(shared), PIXEL_TOLERANCE);
        });
    }

    /**
     * Verifies on a vertical range slider, on both sides and mirrored in a
     * right-to-left orientation, each caret sits on the bubble edge facing the track
     * and lines up with its thumb at both ends.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void verticalCaretsFaceTheTrackAndPointAtTheirThumbs() throws Exception {
        runOnFx(() -> {
            for (NodeOrientation orientation : new NodeOrientation[] {
                    NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT}) {
                for (RXSliderIndicatorPosition position : RXSliderIndicatorPosition.values()) {
                    RXRangeSlider slider = scened(30.0, 200.0);
                    slider.setOrientation(Orientation.VERTICAL);
                    slider.setNodeOrientation(orientation);
                    slider.setAnimated(false);
                    slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);
                    slider.setIndicatorPosition(position);
                    slider.setLowValue(0.0);
                    slider.setHighValue(100.0);
                    layout(slider, 30.0, 200.0);
                    // START is left of the track, END right; a right-to-left orientation mirrors them.
                    boolean bubbleOnLeft = (position == RXSliderIndicatorPosition.START)
                            == (orientation == NodeOrientation.LEFT_TO_RIGHT);
                    String where = orientation + " " + position;
                    for (Node bubble : slider.lookupAll(".value-indicator")) {
                        Bounds body = bubble.localToScene(bubble.getLayoutBounds());
                        Node caret = bubble.lookup(".caret");
                        Bounds tip = caret.localToScene(caret.getBoundsInLocal());
                        assertEquals(bubbleOnLeft ? body.getMaxX() : body.getMinX(),
                                bubbleOnLeft ? tip.getMinX() : tip.getMaxX(), PIXEL_TOLERANCE, where);
                        double nearest = Double.MAX_VALUE;
                        for (Node thumb : slider.lookupAll(".thumb")) {
                            Bounds knob = thumb.localToScene(thumb.getBoundsInLocal());
                            nearest = Math.min(nearest, Math.abs(knob.getCenterY() - tip.getCenterY()));
                        }
                        assertEquals(0.0, nearest, PIXEL_TOLERANCE, where);
                    }
                }
            }
        });
    }

    private static double centerX(Node node) {
        return node.localToScene(node.getBoundsInLocal()).getCenterX();
    }

    // ==================== Modifier keys, focus hand-off, accessibility ====================

    @Test
    public void modifiedKeysAreLeftToTheApplication() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            AtomicInteger reachedParent = new AtomicInteger();
            slider.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> reachedParent.incrementAndGet());

            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.RIGHT, false, true));
            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.LEFT, true, false));
            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.END, false, true));

            assertEquals(25.0, slider.getLowValue(), EPSILON);
            assertEquals(75.0, slider.getHighValue(), EPSILON);
            assertEquals(3, reachedParent.get());
        });
    }

    @Test
    public void focusOnTheControlMovesToTheActiveThumb() throws Exception {
        runOnFx(() -> {
            FocusableRangeSlider slider = new FocusableRangeSlider();
            slider.setSkin(new RXRangeSliderSkin(slider));
            StackPane root = new StackPane(slider);
            new Scene(root, 300.0, 130.0);
            root.applyCss();
            layout(slider, 200.0, 30.0);

            slider.requestFocus();

            assertSame(roleThumb(slider, true), slider.getScene().getFocusOwner());
        });
    }

    @Test
    public void focusTakenBeforeTheSkinExistsMovesToTheActiveThumb() throws Exception {
        runOnFx(() -> {
            FocusableRangeSlider slider = new FocusableRangeSlider();
            StackPane root = new StackPane(slider);
            new Scene(root, 300.0, 130.0);
            slider.requestFocus();

            root.applyCss();
            layout(slider, 200.0, 30.0);

            assertSame(roleThumb(slider, true), slider.getScene().getFocusOwner());
        });
    }

    @Test
    public void thumbsAnswerAccessibilityActions() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            Region lowThumb = roleThumb(slider, true);
            Region highThumb = roleThumb(slider, false);
            double step = slider.getBlockIncrement();

            lowThumb.executeAccessibleAction(AccessibleAction.INCREMENT);
            assertEquals(25.0 + step, slider.getLowValue(), EPSILON);
            highThumb.executeAccessibleAction(AccessibleAction.DECREMENT);
            assertEquals(75.0 - step, slider.getHighValue(), EPSILON);
            highThumb.executeAccessibleAction(AccessibleAction.SET_VALUE, 90.0);
            assertEquals(90.0, slider.getHighValue(), EPSILON);

            slider.executeAccessibleAction(AccessibleAction.SET_VALUE, 10.0);
            assertEquals(10.0, slider.getLowValue(), EPSILON, "the control acts on the low thumb");
            assertEquals(90.0, slider.getHighValue(), EPSILON);
        });
    }

    @Test
    public void controlActionsWriteTheValueTheControlReportsAfterTheHighThumbWasUsed() throws Exception {
        runOnFx(() -> {
            RXRangeSlider slider = scened(200.0, 30.0);
            pressRelease(roleThumb(slider, false));
            double step = slider.getBlockIncrement();

            slider.executeAccessibleAction(AccessibleAction.INCREMENT);
            assertEquals(25.0 + step, slider.getLowValue(), EPSILON, "INCREMENT on the control moves the low value");
            assertEquals(75.0, slider.getHighValue(), EPSILON);
            assertEquals(25.0 + step, (Double) slider.queryAccessibleAttribute(AccessibleAttribute.VALUE),
                    EPSILON, "the control reads back the value it just stepped");

            slider.executeAccessibleAction(AccessibleAction.SET_VALUE, 65.0);
            assertEquals(65.0, slider.getLowValue(), EPSILON, "SET_VALUE on the control moves the low value");
            assertEquals(75.0, slider.getHighValue(), EPSILON);
            assertEquals(65.0, (Double) slider.queryAccessibleAttribute(AccessibleAttribute.VALUE), EPSILON,
                    "the control reads back the value it just set");
        });
    }

    // An unshown scene never sets isFocused(); Node.setFocused is protected, so a
    // test-side subclass makes requestFocus behave as in a focused window.
    private static final class FocusableRangeSlider extends RXRangeSlider {

        FocusableRangeSlider() {
            super(0.0, 100.0, 25.0, 75.0);
        }

        @Override
        public void requestFocus() {
            super.requestFocus();
            if (getScene() != null && getScene().getFocusOwner() == this) {
                setFocused(true);
            }
        }
    }

    // ==================== Helpers ====================

    /** Returns the thumb node that holds the low or the high value. */
    private static Region roleThumb(RXRangeSlider slider, boolean low) {
        String side = low ? "lower" : "upper";
        return slider.lookupAll(".thumb").stream()
                .filter(node -> node.getPseudoClassStates().stream()
                        .anyMatch(pseudo -> pseudo.getPseudoClassName().equals(side)))
                .map(node -> (Region) node)
                .findFirst()
                .orElseThrow();
    }

    /**
     * Returns the thumb a press at a shared point picks: the lower view order, then
     * the later child, as JavaFX paints and picks.
     */
    private static Region frontThumb(RXRangeSlider slider) {
        List<Node> children = slider.getChildrenUnmodifiable();
        return slider.lookupAll(".thumb").stream()
                .map(node -> (Region) node)
                .min(Comparator.comparingDouble(Region::getViewOrder)
                        .thenComparing(Comparator.comparingInt((Region node) -> children.indexOf(node)).reversed()))
                .orElseThrow();
    }

    /** Returns the halo centered on the given thumb. */
    private static StateOverlay haloOf(RXRangeSlider slider, Region thumb) {
        double center = thumb.getBoundsInParent().getCenterX();
        return slider.lookupAll(".state-overlay").stream()
                .map(node -> (StateOverlay) node)
                .min(Comparator.comparingDouble(halo -> Math.abs(halo.getBoundsInParent().getCenterX() - center)))
                .orElseThrow();
    }

    /**
     * Fires a pointer event at a point on the track, delivered to the node that holds
     * the gesture, as a real pointer at that place would be.
     */
    private static void pointerOnTrack(Region target, Region track, EventType<MouseEvent> type,
                                       double trackX, boolean primaryDown) {
        Point2D local = target.sceneToLocal(track.localToScene(trackX, track.getHeight() / 2.0));
        target.fireEvent(mouseAt(target, type, local.getX(), local.getY(), MouseButton.PRIMARY, primaryDown));
    }

    /** Records every changing-flag transition as {@code low:true}, {@code high:false} and so on. */
    private static List<String> recordFlags(RXRangeSlider slider) {
        List<String> changes = new ArrayList<>();
        slider.lowValueChangingProperty().addListener((obs, was, now) -> changes.add("low:" + now));
        slider.highValueChangingProperty().addListener((obs, was, now) -> changes.add("high:" + now));
        return changes;
    }

    /** Returns the two value-indicator nodes ordered {@code [low, high]} by layout x. */
    private static Region[] indicators(RXRangeSlider slider) {
        List<Region> list = slider.lookupAll(".value-indicator").stream()
                .map(node -> (Region) node)
                .sorted(Comparator.comparingDouble(Region::getLayoutX))
                .collect(Collectors.toList());
        return new Region[]{list.get(0), list.get(1)};
    }

    private static RXRangeSlider scened(double width, double height) {
        RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 25.0, 75.0);
        slider.setSkin(new RXRangeSliderSkin(slider));
        StackPane root = new StackPane(slider);
        new Scene(root, width + 100.0, height + 100.0);
        root.applyCss();
        layout(slider, width, height);
        return slider;
    }

    /** Returns the two thumb nodes ordered {@code [low, high]} by layout x. */
    private static Region[] thumbs(RXRangeSlider slider) {
        List<Region> list = slider.lookupAll(".thumb").stream()
                .map(node -> (Region) node)
                .sorted(Comparator.comparingDouble(Region::getLayoutX))
                .collect(Collectors.toList());
        return new Region[]{list.get(0), list.get(1)};
    }

    private static void pressRelease(Region thumb) {
        double cx = thumb.getWidth() / 2.0;
        double cy = thumb.getHeight() / 2.0;
        thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
        thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED, cx, cy, MouseButton.PRIMARY, false));
    }

    /**
     * Presses at a point on the track. The track is mouse-transparent, so the press
     * lands on the hit area beneath it, as a real pointer press would.
     */
    private static void pressTrack(Region track, double x, double y) {
        Node hitArea = track.getParent().getChildrenUnmodifiable().get(0);
        Point2D local = hitArea.sceneToLocal(track.localToScene(x, y));
        hitArea.fireEvent(mouseAt(hitArea, MouseEvent.MOUSE_PRESSED, local.getX(), local.getY(),
                MouseButton.PRIMARY, true));
    }


    private static MouseEvent mouseAt(Node target, EventType<MouseEvent> type,
                                      double localX, double localY, MouseButton button, boolean primaryDown) {
        Point2D scene = target.localToScene(localX, localY);
        return new MouseEvent(type, localX, localY, scene.getX(), scene.getY(), button, 1,
                false, false, false, false,
                primaryDown, false, false,
                false, false, true,
                new PickResult(target, scene.getX(), scene.getY()));
    }

    private static KeyEvent key(KeyCode code) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false);
    }

    private static KeyEvent chord(EventType<KeyEvent> type, KeyCode code, boolean shift, boolean control) {
        return new KeyEvent(type, "", "", code, shift, control, false, false);
    }

    private static void layout(Region region, double width, double height) {
        region.resize(width, height);
        region.requestLayout();
        region.layout();
    }

    private static <T> T load(String body) {
        String fxml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <?import io.github.leewyatt.rxcontrols.RXRangeSlider?>
                <?import javafx.scene.layout.StackPane?>
                """ + body;
        try {
            return new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void runOnFx(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception) {
            throw (Exception) error;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
