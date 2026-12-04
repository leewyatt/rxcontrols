package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import io.github.leewyatt.rxcontrols.internal.ripple.StateOverlay;
import io.github.leewyatt.rxcontrols.internal.slider.SliderGeometry;
import io.github.leewyatt.rxcontrols.skins.RXSliderSkin;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXSlider} and {@link RXSliderSkin}: default state and CSS
 * metadata, value-to-pixel geometry, clamp, and pointer / keyboard interaction
 * semantics (single-value Core, horizontal).
 */
public class RXSliderTest {

    private static final double EPSILON = 0.0001;
    private static final double PIXEL_TOLERANCE = 1.0;

    /**
     * Starts the JavaFX toolkit so scenes can be built and CSS applied.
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
     * Verifies the default style class drops the inherited {@code slider} class,
     * the new property defaults, and the CSS metadata covers the new and
     * inherited properties.
     */
    @Test
    public void defaultStateAndCssMetadata() {
        RXSlider slider = new RXSlider();

        assertEquals(1, slider.getStyleClass().size());
        assertTrue(slider.getStyleClass().contains("rx-slider"));
        assertFalse(slider.getStyleClass().contains("slider"));

        assertEquals(RXSliderIndicatorDisplay.DRAGGING, slider.getIndicatorDisplay());
        assertEquals(RXSliderIndicatorPosition.START, slider.getIndicatorPosition());
        assertEquals(RXRipplePane.DEFAULT_RIPPLE_ENABLED, slider.isRippleEnabled());
        assertEquals(RXRipplePane.DEFAULT_STATE_OVERLAY_ENABLED, slider.isStateOverlayEnabled());
        assertSame(RXRipplePane.DEFAULT_RIPPLE_FILL, slider.getRippleFill());
        assertTrue(slider.isAnimated());

        Set<String> properties = RXSlider.getClassCssMetaData().stream()
                .map(metadata -> metadata.getProperty())
                .collect(Collectors.toSet());
        assertTrue(properties.contains("-rx-indicator-display"));
        assertTrue(properties.contains("-rx-indicator-position"));
        assertTrue(properties.contains("-rx-ripple-enabled"));
        assertTrue(properties.contains("-rx-state-overlay-enabled"));
        assertTrue(properties.contains("-rx-ripple-fill"));
        assertTrue(properties.contains("-rx-animated"));
        assertTrue(properties.contains("-fx-orientation"));
    }

    /**
     * Verifies the value resolves to a CSS color through the ripple-fill token.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void rippleFillResolvesThroughSliderThumbToken() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            assertEquals(Color.web("#0096c9").toString(), slider.getRippleFill().toString());
        });
    }

    /**
     * Verifies value-to-pixel geometry: the thumb center and fill width track
     * the value fraction across the range, at both endpoints and the middle.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void geometryTracksValueFraction() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            Region fill = (Region) slider.lookup(".fill");
            Region thumb = (Region) slider.lookup(".thumb");

            assertGeometry(slider, track, fill, thumb, 0.0, 0.0);
            assertGeometry(slider, track, fill, thumb, 50.0, 0.5);
            assertGeometry(slider, track, fill, thumb, 100.0, 1.0);
        });
    }

    private static void assertGeometry(RXSlider slider, Region track, Region fill,
                                       Region thumb, double value, double fraction) {
        slider.setValue(value);
        slider.layout();
        double expectedFillWidth = fraction * track.getWidth();
        double expectedThumbCenter = track.getLayoutX() + fraction * track.getWidth();
        assertEquals(expectedFillWidth, fill.getWidth(), PIXEL_TOLERANCE);
        assertEquals(expectedThumbCenter, thumb.getLayoutX() + thumb.getWidth() / 2.0, PIXEL_TOLERANCE);
    }

    /**
     * Verifies out-of-range values clamp to {@code [min, max]}.
     */
    @Test
    public void clampsValueToRange() {
        RXSlider slider = new RXSlider(0.0, 100.0, 0.0);
        slider.setValue(150.0);
        assertEquals(100.0, slider.getValue(), EPSILON);
        slider.setValue(-25.0);
        assertEquals(0.0, slider.getValue(), EPSILON);
    }

    /**
     * Verifies the degenerate {@code min == max} span resolves to fraction
     * {@code 0} (and the minimum) instead of {@code NaN}.
     */
    @Test
    public void degenerateSpanResolvesToZeroFraction() {
        assertEquals(0.0, SliderGeometry.valueToFraction(50.0, 10.0, 10.0), EPSILON);
        assertEquals(10.0, SliderGeometry.fractionToValue(0.5, 10.0, 10.0), EPSILON);
    }

    /**
     * Verifies a thumb drag sets {@code valueChanging} true, moves the value by
     * the drag fraction, and clears {@code valueChanging} on release.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void thumbDragChangesValueAndFlagsValueChanging() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");
            Region thumb = (Region) slider.lookup(".thumb");
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            assertTrue(slider.isValueChanging());

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_DRAGGED,
                    cx + 0.5 * track.getWidth(), cy, MouseButton.PRIMARY, true));
            assertEquals(50.0, slider.getValue(), EPSILON);

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED,
                    cx + 0.5 * track.getWidth(), cy, MouseButton.PRIMARY, false));
            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies a track click jumps to the clicked fraction without flipping
     * {@code valueChanging} (discrete commit).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void trackClickJumpsWithoutValueChanging() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region track = (Region) slider.lookup(".track");

            pressTrack(track, 0.25 * track.getWidth(), track.getHeight() / 2.0);

            assertEquals(25.0, slider.getValue(), EPSILON);
            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies keyboard interaction adjusts the value by block increment and to
     * the bounds, all without flipping {@code valueChanging}.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void keyboardAdjustsValueWithoutValueChanging() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setValue(50.0);

            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(50.0 + slider.getBlockIncrement(), slider.getValue(), EPSILON);

            slider.fireEvent(key(KeyCode.LEFT));
            assertEquals(50.0, slider.getValue(), EPSILON);

            slider.fireEvent(key(KeyCode.HOME));
            assertEquals(slider.getMin(), slider.getValue(), EPSILON);

            slider.fireEvent(key(KeyCode.END));
            assertEquals(slider.getMax(), slider.getValue(), EPSILON);

            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies skin disposal unhooks the interaction handlers (a thumb press
     * after dispose neither flips {@code valueChanging} nor touches the
     * now-detached skinnable) and tolerates a second dispose.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void disposeUnhooksHandlersAndIsIdempotent() throws Exception {
        runOnFx(() -> {
            RXSlider slider = new RXSlider();
            RXSliderSkin skin = new RXSliderSkin(slider);
            slider.setSkin(skin);
            StackPane root = new StackPane(slider);
            new Scene(root, 300.0, 130.0);
            root.applyCss();
            layout(slider, 200.0, 30.0);
            Region thumb = (Region) slider.lookup(".thumb");

            skin.dispose();

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED,
                    thumb.getWidth() / 2.0, thumb.getHeight() / 2.0, MouseButton.PRIMARY, true));
            assertFalse(slider.isValueChanging());

            skin.dispose();
        });
    }

    /**
     * Verifies the value indicator display tri-state: hidden while idle under
     * {@code DRAGGING}, shown while interacting, always shown under
     * {@code ALWAYS}, and never shown under {@code NEVER}. Uses
     * {@code animated=false} so the transitions are immediate.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void indicatorDisplayTriState() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setAnimated(false);
            Region indicator = (Region) slider.lookup(".value-indicator");

            assertFalse(indicator.isVisible());

            slider.setValueChanging(true);
            assertTrue(indicator.isVisible());

            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);
            slider.setValueChanging(false);
            assertTrue(indicator.isVisible());

            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.NEVER);
            slider.setValueChanging(true);
            assertFalse(indicator.isVisible());
        });
    }

    /** Verifies a hovered thumb shows the bubble only under HOVER, and leaving it hides the bubble. */
    @Test
    public void hoverShowsTheIndicatorOnlyUnderHover() throws Exception {
        AtomicReference<Region> indicatorRef = new AtomicReference<>();
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setAnimated(false);
            Region indicator = (Region) slider.lookup(".value-indicator");
            indicatorRef.set(indicator);
            Region thumb = (Region) slider.lookup(".thumb");
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_ENTERED, cx, cy, MouseButton.NONE, false));
            assertFalse(indicator.isVisible());
            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.HOVER);
            assertTrue(indicator.isVisible());
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_EXITED, cx, cy, MouseButton.NONE, false));
            assertTrue(indicator.isVisible());
        });
        // The hide waits out a short grace interval.
        Thread.sleep(500);
        runOnFx(() -> assertFalse(indicatorRef.get().isVisible()));
    }

    /**
     * Verifies the thumb state-layer halo: hover lights it, exit clears it, a
     * drag drives the deeper dragged tier, disabling the state overlay gates it
     * off, and the ripple fill colors it.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void haloRespondsToHoverDragGateAndFill() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            StateOverlay halo = (StateOverlay) slider.lookup(".state-overlay");
            Region thumb = (Region) slider.lookup(".thumb");

            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_ENTERED,
                    thumb.getWidth() / 2.0, thumb.getHeight() / 2.0, MouseButton.NONE, false));
            double hover = halo.getTargetOpacity();
            assertTrue(hover > 0.0);

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_EXITED,
                    thumb.getWidth() / 2.0, thumb.getHeight() / 2.0, MouseButton.NONE, false));
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);

            slider.setValueChanging(true);
            assertTrue(halo.getTargetOpacity() > hover);

            slider.setStateOverlayEnabled(false);
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);

            slider.setStateOverlayEnabled(true);
            assertTrue(halo.getTargetOpacity() > 0.0);

            slider.setRippleFill(Color.RED);
            assertEquals(Color.RED, halo.getBackground().getFills().get(0).getFill());
        });
    }

    /**
     * Verifies the optional bounded press ink starts a ripple on thumb press and
     * is gated by {@code rippleEnabled} (turning it off also clears live ripples).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void inkPressGatedByRippleEnabled() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            RippleLayer ink = (RippleLayer) slider.lookup(".ripple-layer");
            Region thumb = (Region) slider.lookup(".thumb");
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            assertEquals(1, inkRippleCount(ink));
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED, cx, cy, MouseButton.PRIMARY, false));

            slider.setRippleEnabled(false);
            assertEquals(0, inkRippleCount(ink));

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            assertEquals(0, inkRippleCount(ink));
        });
    }

    /**
     * Verifies the indicator text uses the rounded value by default and the
     * {@code labelFormatter} when one is set.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void indicatorTextUsesFormatterElseRoundedValue() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region indicator = (Region) slider.lookup(".value-indicator");
            Label label = (Label) indicator.lookup(".label");

            slider.setValue(42.4);
            assertEquals("42", label.getText());

            slider.setLabelFormatter(new StringConverter<>() {
                @Override
                public String toString(Double value) {
                    return value + "%";
                }

                @Override
                public Double fromString(String text) {
                    return 0.0;
                }
            });
            slider.setValue(50.0);
            assertEquals("50.0%", label.getText());
        });
    }

    /**
     * Verifies a decimal range shows decimals in the bubble and the tick labels, and
     * the bubble follows a range change.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void decimalRangeShowsFractionDigits() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 60.0);
            Label label = (Label) slider.lookup(".value-indicator").lookup(".label");
            String sep = String.valueOf(DecimalFormatSymbols.getInstance().getDecimalSeparator());

            slider.setMax(1.0);
            slider.setValue(0.37);
            assertEquals("0" + sep + "37", label.getText());

            slider.setMajorTickUnit(0.25);
            slider.setShowTickLabels(true);
            assertEquals(Set.of("0", "0" + sep + "25", "0" + sep + "5", "0" + sep + "75", "1"),
                    visibleTickLabelTexts(slider));

            slider.setMajorTickUnit(25.0);
            slider.setMax(100.0);
            assertEquals("0", label.getText());
        });
    }

    /**
     * Verifies the falling edge of {@code valueChanging} already sees the snapped
     * value, on release, when the slider is disabled mid-drag and when the skin is
     * removed mid-drag, and the gesture changes nothing after it.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void dragCommitSeesTheSnappedValue() throws Exception {
        runOnFx(() -> {
            for (String ending : new String[] {"release", "disable", "remove skin"}) {
                RXSlider slider = scenedSlider(200.0, 30.0);
                slider.setSnapToTicks(true);
                slider.setMinorTickCount(0);
                List<Double> committed = new ArrayList<>();
                List<Double> afterCommit = new ArrayList<>();
                slider.valueChangingProperty().addListener((obs, was, now) -> {
                    if (!now) {
                        committed.add(slider.getValue());
                    }
                });
                slider.valueProperty().addListener((obs, oldValue, newValue) -> {
                    if (!committed.isEmpty()) {
                        afterCommit.add(newValue.doubleValue());
                    }
                });
                Region thumb = (Region) slider.lookup(".thumb");
                Region track = (Region) slider.lookup(".track");
                double cx = thumb.getWidth() / 2.0;
                double cy = thumb.getHeight() / 2.0;
                thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
                thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_DRAGGED,
                        cx + 0.3 * track.getWidth(), cy, MouseButton.PRIMARY, true));
                assertEquals(30.0, slider.getValue(), EPSILON);
                if (ending.equals("disable")) {
                    slider.setDisable(true);
                } else if (ending.equals("remove skin")) {
                    slider.setSkin(null);
                } else {
                    thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED,
                            cx + 0.3 * track.getWidth(), cy, MouseButton.PRIMARY, false));
                }
                assertEquals(List.of(25.0), committed, ending);
                assertEquals(List.of(), afterCommit, ending);
            }
        });
    }

    /**
     * Verifies focus shows its halo and indicator only once a key reaches the focused
     * slider, not on focus alone or after a pointer click; a pointer press hides them
     * again, and a slider that loses focus starts over without them.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void focusCueShowsOnlyForTheKeyboard() throws Exception {
        runOnFx(() -> {
            FocusableSlider slider = new FocusableSlider();
            slider.setSkin(new RXSliderSkin(slider));
            Region other = new Region();
            other.setFocusTraversable(true);
            StackPane root = new StackPane(other, slider);
            new Scene(root, 300.0, 130.0);
            root.applyCss();
            layout(slider, 200.0, 30.0);
            slider.setAnimated(false);
            StateOverlay halo = (StateOverlay) slider.lookup(".state-overlay");
            Region indicator = (Region) slider.lookup(".value-indicator");
            Region thumb = (Region) slider.lookup(".thumb");
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;

            slider.requestFocus();
            assertTrue(slider.isFocused());
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);
            assertFalse(indicator.isVisible());

            slider.fireEvent(key(KeyCode.RIGHT));
            assertTrue(halo.getTargetOpacity() > 0.0);
            assertTrue(indicator.isVisible());

            // The indicator hides after a short grace once the press ends; the halo drops at once.
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED, cx, cy, MouseButton.PRIMARY, false));
            assertTrue(slider.isFocused());
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);

            slider.fireEvent(key(KeyCode.RIGHT));
            assertTrue(halo.getTargetOpacity() > 0.0);
            other.requestFocus();
            assertFalse(slider.isFocused());
            slider.requestFocus();
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);
        });
    }

    /**
     * Verifies arrow, Home and End chords are left to the application's accelerators:
     * the value stays and the key is not consumed.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void modifiedKeysAreLeftToTheApplication() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setValue(50.0);
            AtomicInteger reachedParent = new AtomicInteger();
            slider.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> reachedParent.incrementAndGet());

            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.RIGHT, false, true));
            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.LEFT, true, false));
            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.HOME, false, true));

            assertEquals(50.0, slider.getValue(), EPSILON);
            assertEquals(3, reachedParent.get());
        });
    }

    /**
     * Verifies a modifier or a shortcut chord after a pointer click does not show the
     * focus cue; a plain key does.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void shortcutChordDoesNotShowTheFocusCue() throws Exception {
        runOnFx(() -> {
            FocusableSlider slider = new FocusableSlider();
            slider.setSkin(new RXSliderSkin(slider));
            StackPane root = new StackPane(slider);
            new Scene(root, 300.0, 130.0);
            root.applyCss();
            layout(slider, 200.0, 30.0);
            slider.setAnimated(false);
            StateOverlay halo = (StateOverlay) slider.lookup(".state-overlay");
            slider.requestFocus();

            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.CONTROL, false, true));
            slider.fireEvent(chord(KeyEvent.KEY_PRESSED, KeyCode.S, false, true));
            slider.fireEvent(chord(KeyEvent.KEY_RELEASED, KeyCode.S, false, true));
            slider.fireEvent(chord(KeyEvent.KEY_RELEASED, KeyCode.CONTROL, false, false));
            assertEquals(0.0, halo.getTargetOpacity(), EPSILON);

            slider.fireEvent(key(KeyCode.RIGHT));
            assertTrue(halo.getTargetOpacity() > 0.0);
        });
    }

    /** Verifies the thumb, halo and value bubble caret are sized in em, so they follow the font size. */
    @Test
    public void thumbSizesFollowTheFontSize() throws Exception {
        runOnFx(() -> {
            RXSlider control = new RXSlider();
            StackPane root = new StackPane(control);
            root.setStyle("-fx-font-size: 24px;");
            new Scene(root);
            root.applyCss();
            final double font = 24.0;
            assertEmSize(control.lookup(".thumb"), 1.166667 * font, 1.166667 * font);
            assertEmSize(control.lookup(".state-overlay"), 2.333333 * font, 2.333333 * font);
            assertEmSize(control.lookup(".value-indicator > .caret"), 0.666667 * font, 0.416667 * font);
        });
    }

    private static void assertEmSize(Node node, double width, double height) {
        Region region = (Region) node;
        assertEquals(width, region.prefWidth(-1), 1.0);
        assertEquals(height, region.prefHeight(-1), 1.0);
    }

    // An unshown scene never sets isFocused(); Node.setFocused is protected, so a
    // test-side subclass makes requestFocus behave as in a focused window.
    private static final class FocusableSlider extends RXSlider {

        @Override
        public void requestFocus() {
            super.requestFocus();
            if (getScene() != null && getScene().getFocusOwner() == this) {
                setFocused(true);
            }
        }
    }

    /**
     * Verifies the fill is drawn thicker than the track and centered on it, and the
     * tick marks the fill covers carry {@code :filled}.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void fillIsThickerAndMarksTheTicksItCovers() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setMajorTickUnit(25.0);
            slider.setMinorTickCount(0);
            slider.setShowTickMarks(true);
            slider.setValue(50.0);
            slider.layout();
            Region track = (Region) slider.lookup(".track");
            Region fill = (Region) slider.lookup(".fill");
            assertTrue(fill.getHeight() > track.getHeight());
            assertEquals(track.getLayoutY() + track.getHeight() / 2.0,
                    fill.getLayoutY() + fill.getHeight() / 2.0, PIXEL_TOLERANCE);
            assertEquals(List.of(true, true, true, false, false), filledTicks(slider));

            slider.setValue(80.0);
            assertEquals(List.of(true, true, true, true, false), filledTicks(slider));
        });
    }

    private static List<Boolean> filledTicks(Node slider) {
        return slider.lookupAll(".tick-mark").stream()
                .sorted(Comparator.comparingDouble(Node::getLayoutX))
                .map(mark -> mark.getPseudoClassStates().contains(PseudoClass.getPseudoClass("filled")))
                .collect(Collectors.toList());
    }

    /**
     * Verifies secondary-button presses on the track and the thumb neither move the
     * value nor start a drag.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void secondaryPressLeavesTheValue() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setValue(50.0);
            Node hitArea = slider.getChildrenUnmodifiable().get(0);
            hitArea.fireEvent(mouseAt(hitArea, MouseEvent.MOUSE_PRESSED,
                    0.9 * hitArea.getLayoutBounds().getWidth(), 15.0, MouseButton.SECONDARY, false));
            assertEquals(50.0, slider.getValue(), EPSILON);

            Region thumb = (Region) slider.lookup(".thumb");
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, 2.0, 2.0, MouseButton.SECONDARY, false));
            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies removing the skin mid-drag ends {@code valueChanging}.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void removingTheSkinMidDragEndsValueChanging() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region thumb = (Region) slider.lookup(".thumb");
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, 2.0, 2.0, MouseButton.PRIMARY, true));
            assertTrue(slider.isValueChanging());
            slider.setSkin(null);
            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies the minimum length leaves a track two thumbs long.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void minimumLengthLeavesATrackTwoThumbsLong() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            double thumb = slider.lookup(".thumb").prefWidth(-1.0);
            assertEquals(3.0 * thumb, slider.minWidth(-1.0), EPSILON);
            layout(slider, slider.minWidth(-1.0), 30.0);
            // The track's ends snap to pixels; an em thumb is fractional at most font sizes.
            assertEquals(2.0 * thumb, ((Region) slider.lookup(".track")).getWidth(), 1.0);
        });
    }

    /**
     * Verifies a disabled slider fades.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void disabledSliderFades() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setDisable(true);
            slider.getParent().applyCss();
            assertEquals(0.4, slider.getOpacity(), EPSILON);
        });
    }

    /**
     * Verifies {@code indicatorPosition} places the bubble on the correct side
     * of the thumb and flips the caret rotation.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void indicatorPositionFlipsCaret() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region indicator = (Region) slider.lookup(".value-indicator");
            Region caret = (Region) indicator.lookup(".caret");
            Region thumb = (Region) slider.lookup(".thumb");

            slider.setIndicatorPosition(RXSliderIndicatorPosition.START);
            slider.layout();
            assertTrue(indicator.getLayoutY() < thumb.getLayoutY());
            assertEquals(0.0, caret.getRotate(), EPSILON);

            slider.setIndicatorPosition(RXSliderIndicatorPosition.END);
            slider.layout();
            assertTrue(indicator.getLayoutY() > thumb.getLayoutY());
            assertEquals(180.0, caret.getRotate(), EPSILON);
        });
    }

    /**
     * Verifies the tick value sequences: the major and the all-tick (minor)
     * positions, the minor-count-zero case, and the degenerate guards.
     */
    @Test
    public void tickValueSequences() {
        assertArrayEquals(new double[]{0.0, 25.0, 50.0, 75.0, 100.0},
                SliderGeometry.majorTickValues(0.0, 100.0, 25.0), EPSILON);

        double[] all = SliderGeometry.tickValues(0.0, 100.0, 25.0, 3);
        assertEquals(17, all.length);
        assertEquals(6.25, all[1], EPSILON);
        assertEquals(100.0, all[16], EPSILON);

        assertEquals(5, SliderGeometry.tickValues(0.0, 100.0, 25.0, 0).length);
        assertEquals(0, SliderGeometry.majorTickValues(10.0, 10.0, 25.0).length);
        assertEquals(0, SliderGeometry.tickValues(0.0, 100.0, 0.0, 3).length);
    }

    /**
     * Verifies tick marks and labels toggle visibility without losing the thumb
     * across the runtime toggle, and the major-label count matches the major tick
     * positions.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void ticksToggleVisibilityKeepingThumb() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Node thumb = slider.lookup(".thumb");
            Node halo = slider.lookup(".state-overlay");
            Node indicator = slider.lookup(".value-indicator");
            assertNotNull(thumb);

            assertEquals(0, visibleCount(slider, ".tick-mark"));
            assertEquals(0, visibleCount(slider, ".tick-label"));

            slider.setShowTickMarks(true);
            assertEquals(17, visibleCount(slider, ".tick-mark"));

            slider.setShowTickLabels(true);
            assertEquals(5, visibleCount(slider, ".tick-label"));

            // A runtime model change rebuilds the ticks via setAll; the original
            // base node instances (thumb, halo, indicator) must survive.
            slider.setMinorTickCount(1);
            assertEquals(9, visibleCount(slider, ".tick-mark"));
            assertSame(thumb, slider.lookup(".thumb"));
            assertSame(halo, slider.lookup(".state-overlay"));
            assertSame(indicator, slider.lookup(".value-indicator"));

            slider.setShowTickMarks(false);
            assertEquals(0, visibleCount(slider, ".tick-mark"));
        });
    }

    /**
     * Verifies tick labels render the rounded value by default and re-render
     * through the {@code labelFormatter} (the §7 "formatter feeds tick labels"
     * contract).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void tickLabelsUseFormatter() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setShowTickLabels(true);

            assertTrue(visibleTickLabelTexts(slider).contains("100"));

            slider.setLabelFormatter(new StringConverter<>() {
                @Override
                public String toString(Double value) {
                    return "#" + Math.round(value);
                }

                @Override
                public Double fromString(String text) {
                    return 0.0;
                }
            });
            assertTrue(visibleTickLabelTexts(slider).contains("#100"));
        });
    }

    /**
     * Verifies {@code snapToTicks} snaps a keyboard step (at least one tick) and
     * snaps the value to the nearest tick on drag release.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void snapToTicksSnapsKeyboardStepAndRelease() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setMinorTickCount(0);
            slider.setSnapToTicks(true);
            slider.setBlockIncrement(5.0);

            slider.setValue(0.0);
            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(25.0, slider.getValue(), EPSILON);

            Region track = (Region) slider.lookup(".track");
            Region thumb = (Region) slider.lookup(".thumb");
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;
            slider.setValue(0.0);

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_DRAGGED,
                    cx + 0.30 * track.getWidth(), cy, MouseButton.PRIMARY, true));
            assertEquals(30.0, slider.getValue(), PIXEL_TOLERANCE);

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED,
                    cx + 0.30 * track.getWidth(), cy, MouseButton.PRIMARY, false));
            assertEquals(25.0, slider.getValue(), EPSILON);
        });
    }

    /**
     * Verifies a vertical slider inverts the value axis (max at the top, min at
     * the bottom), that dragging the thumb down decreases the value, and that the
     * indicator sits left for {@code START} and right for {@code END}, mirrored
     * on screen in a right-to-left orientation.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void verticalInvertsAndDrags() throws Exception {
        runOnFx(() -> {
            RXSlider slider = new RXSlider();
            slider.setOrientation(Orientation.VERTICAL);
            slider.setSkin(new RXSliderSkin(slider));
            StackPane root = new StackPane(slider);
            new Scene(root, 130.0, 300.0);
            root.applyCss();
            layout(slider, 30.0, 200.0);
            Region track = (Region) slider.lookup(".track");
            Region thumb = (Region) slider.lookup(".thumb");

            slider.setValue(100.0);
            slider.layout();
            assertEquals(track.getLayoutY(), thumb.getLayoutY() + thumb.getHeight() / 2.0, PIXEL_TOLERANCE);
            slider.setValue(0.0);
            slider.layout();
            assertEquals(track.getLayoutY() + track.getHeight(),
                    thumb.getLayoutY() + thumb.getHeight() / 2.0, PIXEL_TOLERANCE);

            slider.setValue(50.0);
            slider.layout();
            double cx = thumb.getWidth() / 2.0;
            double cy = thumb.getHeight() / 2.0;
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED, cx, cy, MouseButton.PRIMARY, true));
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_DRAGGED, cx, cy + 0.25 * track.getHeight(),
                    MouseButton.PRIMARY, true));
            assertEquals(25.0, slider.getValue(), PIXEL_TOLERANCE);
            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_RELEASED, cx, cy + 0.25 * track.getHeight(),
                    MouseButton.PRIMARY, false));

            // A track click near the top yields a high value (inverted axis).
            pressTrack(track, track.getWidth() / 2.0, 0.25 * track.getHeight());
            assertEquals(75.0, slider.getValue(), EPSILON);

            // The bubble sits to one side (START -> left) of the thumb, its caret on the
            // right edge pointing at it.
            slider.layout();
            Region caret = (Region) slider.lookup(".caret");
            Region indicator = (Region) slider.lookup(".value-indicator");
            assertTrue(indicator.getLayoutX() + indicator.getWidth() <= thumb.getLayoutX() + PIXEL_TOLERANCE);
            assertTrue(caret.isVisible());
            assertEquals(bodyBounds(indicator).getMaxX(), screenBounds(caret).getMinX(), PIXEL_TOLERANCE);
            assertTrue(screenBounds(caret).getHeight() > screenBounds(caret).getWidth());

            // END puts it on the right; a right-to-left orientation mirrors both sides on screen.
            slider.setIndicatorPosition(RXSliderIndicatorPosition.END);
            slider.layout();
            assertTrue(screenMinX(indicator) >= screenMaxX(thumb) - PIXEL_TOLERANCE);
            slider.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            slider.layout();
            assertTrue(screenMaxX(indicator) <= screenMinX(thumb) + PIXEL_TOLERANCE);
            slider.setIndicatorPosition(RXSliderIndicatorPosition.START);
            slider.layout();
            assertTrue(screenMinX(indicator) >= screenMaxX(thumb) - PIXEL_TOLERANCE);
        });
    }

    /**
     * Verifies the caret sits on the body edge facing the track, with no gap, and
     * points at the thumb center at both ends and in between, on both sides of a
     * horizontal and a vertical slider; near an end the bubble overflows the slider
     * just enough for that.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void caretPointsAtTheThumbNearTheEnds() throws Exception {
        runOnFx(() -> {
            for (Orientation orientation : Orientation.values()) {
                boolean vertical = orientation == Orientation.VERTICAL;
                RXSlider slider = vertical ? scenedSlider(30.0, 200.0) : scenedSlider(200.0, 30.0);
                slider.setOrientation(orientation);
                slider.setAnimated(false);
                slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);
                if (vertical) {
                    layout(slider, 30.0, 200.0);
                }
                Region indicator = (Region) slider.lookup(".value-indicator");
                Region caret = (Region) slider.lookup(".caret");
                Region thumb = (Region) slider.lookup(".thumb");
                for (RXSliderIndicatorPosition position : RXSliderIndicatorPosition.values()) {
                    slider.setIndicatorPosition(position);
                    boolean start = position == RXSliderIndicatorPosition.START;
                    for (double value : new double[] {0.0, 50.0, 100.0}) {
                        slider.setValue(value);
                        slider.layout();
                        Bounds body = bodyBounds(indicator);
                        Bounds tip = screenBounds(caret);
                        Bounds knob = screenBounds(thumb);
                        String where = orientation + " " + position + " at " + value;
                        if (vertical) {
                            assertEquals(start ? body.getMaxX() : body.getMinX(),
                                    start ? tip.getMinX() : tip.getMaxX(), PIXEL_TOLERANCE, where);
                            assertEquals(knob.getCenterY(), tip.getCenterY(), PIXEL_TOLERANCE, where);
                        } else {
                            assertEquals(start ? body.getMaxY() : body.getMinY(),
                                    start ? tip.getMinY() : tip.getMaxY(), PIXEL_TOLERANCE, where);
                            assertEquals(knob.getCenterX(), tip.getCenterX(), PIXEL_TOLERANCE, where);
                        }
                    }
                }
            }
        });
    }

    /**
     * Verifies the caret keeps clear of uneven corner radii the way the background
     * draws them (a corner may exceed half the edge when the other one is small), and
     * the bubble overflows each end only as far as that end's corner needs.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void caretKeepsClearOfUnevenCorners() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setAnimated(false);
            slider.setIndicatorDisplay(RXSliderIndicatorDisplay.ALWAYS);
            slider.setLabelFormatter(new StringConverter<>() {
                @Override
                public String toString(Double value) {
                    return "value " + value.intValue();
                }

                @Override
                public Double fromString(String text) {
                    return 0.0;
                }
            });
            Region indicator = (Region) slider.lookup(".value-indicator");
            // Top-left, top-right, bottom-right, bottom-left: the caret's bottom edge has
            // a 70% corner on the left and a 10% one on the right.
            indicator.setStyle("-fx-background-radius: 0 0 10% 70%;");
            Region caret = (Region) slider.lookup(".caret");
            Region thumb = (Region) slider.lookup(".thumb");
            Bounds control = slider.localToScene(slider.getLayoutBounds());

            slider.setValue(0.0);
            slider.applyCss();
            slider.layout();
            Bounds body = bodyBounds(indicator);
            Bounds tip = screenBounds(caret);
            assertEquals(screenBounds(thumb).getCenterX(), tip.getCenterX(), PIXEL_TOLERANCE);
            assertTrue(tip.getMinX() >= body.getMinX() + 0.7 * body.getWidth() - PIXEL_TOLERANCE);

            slider.setValue(100.0);
            slider.layout();
            body = bodyBounds(indicator);
            tip = screenBounds(caret);
            assertEquals(screenBounds(thumb).getCenterX(), tip.getCenterX(), PIXEL_TOLERANCE);
            assertTrue(body.getMaxX() - tip.getMaxX() >= 0.1 * body.getWidth() - PIXEL_TOLERANCE);
            // The small right corner needs only a few pixels past the end, not the left one's reach.
            double thumbToEnd = control.getMaxX() - screenBounds(thumb).getCenterX();
            double rightReach = 0.1 * body.getWidth() + tip.getWidth() / 2.0;
            assertEquals(control.getMaxX() + rightReach - thumbToEnd, body.getMaxX(), PIXEL_TOLERANCE);
        });
    }

    private static Bounds screenBounds(Node node) {
        return node.localToScene(node.getBoundsInLocal());
    }

    // The bubble body alone: its local bounds would include the caret.
    private static Bounds bodyBounds(Node indicator) {
        return indicator.localToScene(indicator.getLayoutBounds());
    }

    private static double screenMinX(Node node) {
        return node.localToScene(node.getBoundsInLocal()).getMinX();
    }

    private static double screenMaxX(Node node) {
        return node.localToScene(node.getBoundsInLocal()).getMaxX();
    }

    /**
     * Verifies that disabling the slider mid-drag ends the gesture: the
     * {@code valueChanging} flag is cleared even though no release arrives at the
     * now-disabled node.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void disablingMidDragEndsTheGesture() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            Region thumb = (Region) slider.lookup(".thumb");
            slider.setValue(50.0);
            slider.layout();

            thumb.fireEvent(mouseAt(thumb, MouseEvent.MOUSE_PRESSED,
                    thumb.getWidth() / 2.0, thumb.getHeight() / 2.0, MouseButton.PRIMARY, true));
            assertTrue(slider.isValueChanging());

            slider.setDisable(true);
            assertFalse(slider.isValueChanging());
        });
    }

    /**
     * Verifies that under right-to-left orientation the horizontal arrows swap:
     * LEFT increments and RIGHT decrements (the mirror of the LTR contract).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void rtlKeyboardSwapsHorizontalDirection() throws Exception {
        runOnFx(() -> {
            RXSlider slider = scenedSlider(200.0, 30.0);
            slider.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            slider.setValue(50.0);

            slider.fireEvent(key(KeyCode.LEFT));
            assertEquals(50.0 + slider.getBlockIncrement(), slider.getValue(), EPSILON);
            slider.fireEvent(key(KeyCode.RIGHT));
            assertEquals(50.0, slider.getValue(), EPSILON);
        });
    }

    // ==================== Helpers ====================

    private static long visibleCount(RXSlider slider, String selector) {
        return slider.lookupAll(selector).stream().filter(Node::isVisible).count();
    }

    private static Set<String> visibleTickLabelTexts(RXSlider slider) {
        return slider.lookupAll(".tick-label").stream()
                .filter(Node::isVisible)
                .map(node -> ((Label) node).getText())
                .collect(Collectors.toSet());
    }

    private static long inkRippleCount(RippleLayer ink) {
        return ink.getChildrenUnmodifiable().stream().filter(node -> node instanceof Circle).count();
    }

    private static RXSlider scenedSlider(double width, double height) {
        RXSlider slider = new RXSlider();
        slider.setSkin(new RXSliderSkin(slider));
        StackPane root = new StackPane(slider);
        new Scene(root, width + 100.0, height + 100.0);
        root.applyCss();
        layout(slider, width, height);
        return slider;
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


    /**
     * Builds a mouse event whose scene coordinates are derived from the target's
     * local coordinates, so dispatch recomputes the same local x/y the skin
     * reads, independent of where the slider sits in the scene.
     */
    private static MouseEvent mouseAt(Node target, EventType<MouseEvent> type,
                                      double localX, double localY, MouseButton button, boolean primaryDown) {
        Point2D scene = target.localToScene(localX, localY);
        // PickResult takes scene coordinates; dispatch derives the local x/y the
        // skin reads from it, so passing local coordinates here would mislocate
        // the press whenever the node is not at the scene origin.
        return new MouseEvent(type, localX, localY, scene.getX(), scene.getY(), button, 1,
                false, false, false, false,
                primaryDown, false, false,
                false, false, true,
                new PickResult(target, scene.getX(), scene.getY()));
    }

    private static KeyEvent key(KeyCode code) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                false, false, false, false);
    }

    private static KeyEvent chord(EventType<KeyEvent> type, KeyCode code, boolean shift, boolean control) {
        return new KeyEvent(type, "", "", code, shift, control, false, false);
    }

    private static void layout(Region region, double width, double height) {
        region.resize(width, height);
        region.requestLayout();
        region.layout();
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
