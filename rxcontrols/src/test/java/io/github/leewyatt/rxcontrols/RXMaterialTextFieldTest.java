package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXMaterialTextFieldSkin;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAttribute;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.transform.Scale;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless unit tests for {@link RXMaterialTextField} and its skin: property
 * plumbing, invalid / floated pseudo-classes, CSS metadata, the band
 * height contract (label + line + supporting, each counted once; min &lt;= pref == max),
 * the label-band baseline shift, label width clamping to the editor inner width,
 * labelFloatScale robustness to non-finite / negative values,
 * prompt-text label fallback, accessible name, hit-test correctness, snapped
 * animation end-values, and the built-in clear button (presence by editable +
 * clearable, opacity following text, stable reserved width, pickability,
 * coexistence with a trailing node, and click-to-clear). The snap-vs-animate
 * gate while showing lives in {@link RXMaterialTextFieldUITest}.
 */
public class RXMaterialTextFieldTest {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");
    private static final PseudoClass FLOATED = PseudoClass.getPseudoClass("floated");

    /**
     * Starts the toolkit and pins Modena so {@code -rx-*} tokens (which alias
     * {@code -fx-*}) resolve deterministically.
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
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    // ==================== Property plumbing ====================

    @Test
    public void defaultsAndPlumbing() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            assertTrue(field.isFloatingLabel());
            assertTrue(field.isAnimated());
            assertTrue(field.isClearable());
            assertFalse(field.isInvalid());
            assertEquals(Duration.millis(180.0), field.getAnimationDuration());
            assertEquals(0.85, field.getLabelFloatScale(), 0.0);
            assertEquals(4.0, field.getLabelGap(), 0.0);
            assertEquals(4.0, field.getSupportingGap(), 0.0);
            assertEquals("", field.getLabelText());
            assertEquals(Insets.EMPTY, field.getTextPadding());

            field.setLabelText("Name");
            field.setHelperText("required");
            field.setErrorText("too short");
            field.setFloatingLabel(false);
            field.setAnimated(false);
            field.setAnimationDuration(Duration.millis(90));
            field.setLabelFloatScale(0.7);
            field.setClearable(false);
            Label leading = new Label("@");
            field.setLeading(leading);
            Label trailing = new Label("x");
            field.setTrailing(trailing);
            Insets padding = new Insets(0, 4, 0, 6);
            field.setTextPadding(padding);

            assertEquals("Name", field.getLabelText());
            assertEquals("required", field.getHelperText());
            assertEquals("too short", field.getErrorText());
            assertFalse(field.isFloatingLabel());
            assertFalse(field.isAnimated());
            assertEquals(Duration.millis(90), field.getAnimationDuration());
            assertEquals(0.7, field.getLabelFloatScale(), 0.0);
            assertFalse(field.isClearable());
            assertEquals(leading, field.getLeading());
            assertEquals(trailing, field.getTrailing());
            assertEquals(padding, field.getTextPadding());
        });
    }

    @Test
    public void sameNodeMigratesBetweenSlots() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            Label icon = new Label("@");
            field.setTrailing(icon);
            field.setLeading(icon);
            assertNull(field.getTrailing(), "same node must migrate out of the opposite slot");
            assertSame(icon, field.getLeading());
            field.setTrailing(icon);
            assertNull(field.getLeading());
            assertSame(icon, field.getTrailing());
        });
    }

    @Test
    public void sameNodeMigratesThroughTheLabelGraphic() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            Label icon = new Label("@");
            field.setLeading(icon);
            field.setLabelGraphic(icon);
            assertNull(field.getLeading());
            assertSame(icon, field.getLabelGraphic());
            field.setTrailing(icon);
            assertNull(field.getLabelGraphic());
            assertSame(icon, field.getTrailing());
        });
    }

    // ==================== Label graphic ====================

    @Test
    public void labelGraphicRidesInTheFloatingLabel() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setLabelFloatScale(0.5);
            inScene(field);
            Label label = floatingLabel(field);
            double plainWidth = label.getWidth();

            Region icon = new Region();
            icon.setPrefSize(12, 12);
            field.setLabelGraphic(icon);
            field.getScene().getRoot().applyCss();
            field.getScene().getRoot().layout();
            assertSame(label, icon.getParent());
            assertTrue(label.getWidth() > plainWidth, "the field relays out the wider label");

            field.setText("Ada");
            field.getScene().getRoot().layout();
            assertEquals(6.0, icon.localToScene(icon.getLayoutBounds()).getHeight(), 0.01,
                    "the graphic scales with the floated label");

            field.setLabelGraphic(null);
            field.getScene().getRoot().layout();
            assertNull(icon.getParent());
            assertEquals(plainWidth, label.getWidth(), 0.01);
        });
    }

    @Test
    public void disposeReleasesTheLabelGraphic() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            Region icon = tinyNode();
            field.setLabelGraphic(icon);
            inScene(field);
            assertNotNull(icon.getParent());

            field.setSkin(null);
            assertNull(icon.getParent());
        });
    }

    @Test
    public void unattachedSkinLeavesTheLabelGraphicAlone() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            Region icon = tinyNode();
            field.setLabelGraphic(icon);
            inScene(field);
            Label live = floatingLabel(field);

            new RXMaterialTextFieldSkin(field);
            field.setLabelGraphic(null);
            field.setLabelGraphic(icon);
            field.getScene().getRoot().applyCss();
            field.getScene().getRoot().layout();
            assertSame(live, icon.getParent());
        });
    }

    @Test
    public void skinReplacementCarriesTheLabelGraphic() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            Region icon = tinyNode();
            field.setLabelGraphic(icon);
            inScene(field);

            double widthWithGraphic = floatingLabel(field).getWidth();

            field.setSkin(new RXMaterialTextFieldSkin(field) { });
            field.getScene().getRoot().applyCss();
            field.getScene().getRoot().layout();
            Label label = floatingLabel(field);
            assertSame(icon, label.getGraphic());
            assertSame(label, icon.getParent());
            assertEquals(widthWithGraphic, label.getWidth(), 0.01);
        });
    }

    // ==================== Pseudo-classes ====================

    @Test
    public void invalidDrivesPseudoClass() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            assertFalse(field.getPseudoClassStates().contains(INVALID));
            field.setInvalid(true);
            assertTrue(field.getPseudoClassStates().contains(INVALID));
            field.setInvalid(false);
            assertFalse(field.getPseudoClassStates().contains(INVALID));
        });
    }

    @Test
    public void floatedReflectsTextAndFloatingLabelToggle() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);

            // floatingLabel on, empty, unfocused -> resting (not floated).
            assertFalse(field.getPseudoClassStates().contains(FLOATED));

            // non-empty text floats the label without needing focus.
            field.setText("x");
            field.applyCss();
            field.layout();
            assertTrue(field.getPseudoClassStates().contains(FLOATED));

            // floatingLabel off -> always floated (static top label).
            field.setText("");
            field.setFloatingLabel(false);
            field.applyCss();
            field.layout();
            assertTrue(field.getPseudoClassStates().contains(FLOATED));
        });
    }

    // ==================== CSS metadata ====================

    @Test
    public void cssMetadataExposesMaterialStyleables() {
        Set<String> names = RXMaterialTextField.getClassCssMetaData().stream()
                .map(CssMetaData::getProperty)
                .collect(Collectors.toSet());
        assertTrue(names.contains("-rx-floating-label"), names::toString);
        assertTrue(names.contains("-rx-label-gap"), names::toString);
        assertTrue(names.contains("-rx-supporting-gap"), names::toString);
        assertTrue(names.contains("-rx-animated"), names::toString);
        assertTrue(names.contains("-rx-animation-duration"), names::toString);
        assertTrue(names.contains("-rx-label-float-scale"), names::toString);
        assertTrue(names.contains("-rx-text-padding"), names::toString);

        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            assertEquals(RXMaterialTextField.getClassCssMetaData(), field.getControlCssMetaData());
        });
    }

    // ==================== Structure ====================

    @Test
    public void skinBuildsDecorationNodes() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field);

            assertNotNull(floatingLabel(field), "floating label node missing");
            assertEquals("Name", floatingLabel(field).getText());
            assertNotNull(field.lookup(".activation-line"), "activation line missing");
            assertNotNull(field.lookup(".accent-line"), "accent line missing");
            assertNotNull(field.lookup(".supporting"), "supporting row missing");

            Region accent = (Region) field.lookup(".accent-line");
            assertEquals(0.0, accent.getOpacity(), 0.0, "accent line should be hidden when unfocused");
        });
    }

    // ==================== Animation end values ====================

    @Test
    public void labelSnapsBetweenRestingAndFloatedEndValues() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setLabelFloatScale(0.7);
            inScene(field);
            Label label = floatingLabel(field);
            Scale scale = scaleOf(label);
            assertNotNull(scale, "label scale transform missing");

            // empty + unfocused -> resting end value
            assertEquals(0.0, label.getTranslateY(), 0.001, "resting label must not be translated");
            assertEquals(1.0, scale.getX(), 0.001, "resting label must be full scale");

            // non-empty floats the label (no focus needed) -> floated end value
            field.setText("hello");
            field.applyCss();
            field.layout();
            assertTrue(label.getTranslateY() < 0.0,
                    "floated label must move up; translateY=" + label.getTranslateY());
            assertEquals(0.7, scale.getX(), 0.001, "floated scale must equal labelFloatScale");
            assertEquals(0.7, scale.getY(), 0.001);
        });
    }

    @Test
    public void floatingLabelDisabledKeepsLabelFloated() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setFloatingLabel(false);
            inScene(field);
            Label label = floatingLabel(field);
            assertTrue(label.getTranslateY() < 0.0,
                    "floatingLabel=false must keep the label in the floated position");
            assertEquals(field.getLabelFloatScale(), scaleOf(label).getX(), 0.001);
        });
    }

    @Test
    public void accentLineIsCollapsedWhenUnfocused() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            Region accent = (Region) field.lookup(".accent-line");
            assertNotNull(accent, "accent line missing");
            assertEquals(0.0, accent.getOpacity(), 0.001, "accent line must be hidden when unfocused");
            assertEquals(0.05, scaleOf(accent).getX(), 0.001,
                    "accent line must be horizontally collapsed when unfocused");
        });
    }

    @Test
    public void skinFallbacksMatchControlDefaults() {
        // The skin keeps private FALLBACK_* copies of the controls' defaults for
        // null / non-finite property values. Pin them behaviorally: a field whose
        // gaps / float scale are NaN (and duration null) must render exactly like
        // a default field. The duration fallback itself has no headless-observable
        // value (only the animation end state is observable), so this also just
        // exercises the null-duration path.
        runOnFx(() -> {
            RXMaterialTextField reference = new RXMaterialTextField();
            reference.setLabelText("Name");
            reference.setHelperText("Help");
            reference.setText("hello");
            inScene(reference);

            RXMaterialTextField fallback = new RXMaterialTextField();
            fallback.setLabelText("Name");
            fallback.setHelperText("Help");
            fallback.setText("hello");
            fallback.setLabelGap(Double.NaN);
            fallback.setSupportingGap(Double.NaN);
            fallback.setLabelFloatScale(Double.NaN);
            fallback.setAnimationDuration(null);
            inScene(fallback);

            assertEquals(reference.prefHeight(-1), fallback.prefHeight(-1), 0.001,
                    "NaN gaps must fall back to the controls' defaults");
            assertEquals(scaleOf(floatingLabel(reference)).getX(),
                    scaleOf(floatingLabel(fallback)).getX(), 0.001,
                    "a NaN labelFloatScale must fall back to the control default");
        });
    }

    // The snap-vs-animate gate while showing (animated flag / duration<=0) lives in
    // the @Tag("ui") RXMaterialTextFieldUITest. The focus-driven states — the focus
    // branch of :floated and the accent-line expansion to scaleX=1 / opacity=1 — are
    // verified manually / via TestFX (design §19); headless focus is unreliable.

    // ==================== Height bands ====================

    @Test
    public void labelBandReservesHeight() {
        runOnFx(() -> {
            RXMaterialTextField noLabel = inScene(new RXMaterialTextField());
            RXMaterialTextField withLabel = new RXMaterialTextField();
            withLabel.setLabelText("Name");
            inScene(withLabel);
            assertTrue(withLabel.prefHeight(-1) > noLabel.prefHeight(-1),
                    "a floating label must reserve a top band");
            assertTrue(withLabel.minHeight(-1) > noLabel.minHeight(-1),
                    "the label band must also be reflected in min height");
        });
    }

    @Test
    public void supportingBandReservesHeight() {
        runOnFx(() -> {
            RXMaterialTextField noHelper = new RXMaterialTextField();
            noHelper.setLabelText("Name");
            inScene(noHelper);
            RXMaterialTextField withHelper = new RXMaterialTextField();
            withHelper.setLabelText("Name");
            withHelper.setHelperText("required");
            inScene(withHelper);
            assertTrue(withHelper.prefHeight(-1) > noHelper.prefHeight(-1),
                    "helper text must reserve a supporting band");
        });
    }

    @Test
    public void maxHeightTracksBandInclusivePrefHeight() {
        runOnFx(() -> {
            RXMaterialTextField bare = inScene(new RXMaterialTextField());
            RXMaterialTextField banded = new RXMaterialTextField();
            banded.setLabelText("Name");
            banded.setHelperText("required");
            inScene(banded);

            double bandedMax = banded.maxHeight(-1);
            // max must equal pref (a field does not grow vertically) ...
            assertEquals(banded.prefHeight(-1), bandedMax, 0.01,
                    "max height must equal pref height");
            // ... be finite (not the SkinBase Double.MAX_VALUE default) ...
            assertTrue(bandedMax < 10_000, "max height must be finite, not MAX_VALUE");
            // ... and be band-inclusive: a labelled+helper field is taller than a bare one,
            // so the bands genuinely flow through into max (not just into pref).
            assertTrue(bandedMax > bare.maxHeight(-1),
                    "label + supporting bands must be reflected in max height");
        });
    }

    @Test
    public void minHeightNeverExceedsPrefOrMaxHeight() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field);

            double min = field.minHeight(-1);
            double pref = field.prefHeight(-1);
            double max = field.maxHeight(-1);
            assertTrue(min <= pref, "min " + min + " must not exceed pref " + pref);
            assertTrue(pref <= max, "pref " + pref + " must not exceed max " + max);
            // The user-visible consequence: a managed parent with spare space
            // lays the field out at its pref height, not above it. Parents ceil
            // the resize (Region.snapSize), so allow [pref, ceil(pref)].
            double h = field.getHeight();
            assertTrue(h >= pref - 0.001 && h <= Math.ceil(pref) + 0.001,
                    "settled height " + h + " must be pref " + pref + " snapped up");
        });
    }

    @Test
    public void baselineOffsetShiftsByLabelBand() {
        runOnFx(() -> {
            RXMaterialTextField noLabel = inScene(new RXMaterialTextField());
            RXMaterialTextField withLabel = new RXMaterialTextField();
            withLabel.setLabelText("Name");
            inScene(withLabel);

            double baselineDelta = withLabel.getBaselineOffset() - noLabel.getBaselineOffset();
            double bandDelta = withLabel.prefHeight(-1) - noLabel.prefHeight(-1);
            assertTrue(baselineDelta > 0, "the label band must push the baseline down");
            assertEquals(bandDelta, baselineDelta, 0.5,
                    "the baseline must shift by exactly the label band");
        });
    }

    @Test
    public void longLabelClampsToEditorInnerWidth() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setMaxWidth(140);
            field.setLabelText("An exceedingly long floating label that cannot possibly fit here");
            inScene(field, 320, 160);

            Label label = floatingLabel(field);
            assertNotNull(label, "floating label missing");
            assertTrue(label.prefWidth(-1) > field.getWidth(),
                    "precondition: label text must be wider than the field");
            // Resting state (empty, unfocused): scale is 1, boundsInParent is honest.
            assertTrue(label.getBoundsInParent().getMaxX() <= field.getWidth() + 1.0,
                    "label must not paint past the control's right edge");
            assertTrue(label.getWidth() < label.prefWidth(-1),
                    "the label node must be resized below its pref so Label ellipsizes");
            // The default field reserves a right wrapper (clear affordance); the
            // clamp must stop short of it, not merely inside the control edge.
            Region trailingWrapper = (Region) field.lookup(".trailing-slot");
            assertNotNull(trailingWrapper, "default field reserves a right wrapper");
            assertTrue(label.getBoundsInParent().getMaxX()
                            <= trailingWrapper.getBoundsInParent().getMinX() + 1.0,
                    "label must clamp to the editor inner width, short of the right wrapper");
        });
    }

    @Test
    public void labelFloatScaleToleratesNonFiniteAndNegativeValues() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            double defaultPref = field.prefHeight(-1);

            field.setLabelFloatScale(Double.NaN);
            double nanPref = field.prefHeight(-1);
            assertTrue(Double.isFinite(nanPref), "NaN scale must not poison pref height");
            assertEquals(defaultPref, nanPref, 0.001, "NaN scale must fall back to the default");

            field.setLabelFloatScale(Double.POSITIVE_INFINITY);
            double infPref = field.prefHeight(-1);
            assertTrue(Double.isFinite(infPref), "infinite scale must not poison pref height");
            assertEquals(defaultPref, infPref, 0.001, "infinite scale must fall back to the default");

            field.setLabelFloatScale(0.0);
            double zeroPref = field.prefHeight(-1);
            assertTrue(zeroPref < defaultPref, "scale 0 must collapse the label band");

            field.setLabelFloatScale(-1.0);
            double negPref = field.prefHeight(-1);
            assertEquals(zeroPref, negPref, 0.001,
                    "a negative scale must clamp to 0 exactly (no negative band leak)");
        });
    }

    @Test
    public void disabledLabelIsNotDoubleDimmed() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            field.setDisable(true);
            field.applyCss();
            assertEquals(1.0, floatingLabel(field).getOpacity(), 0.001,
                    "modena's .label:disabled dim must be countered so the label"
                            + " does not multiply with the control-level dim");
        });
    }

    @Test
    public void cssDrivesAllMaterialStyleables() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setStyle("-rx-floating-label: false; -rx-animated: false;"
                    + " -rx-animation-duration: 250ms; -rx-label-float-scale: 0.9;"
                    + " -rx-label-gap: 9; -rx-supporting-gap: 7;"
                    + " -rx-text-padding: 1 2 3 4;");
            inScene(field);
            assertFalse(field.isFloatingLabel(), "-rx-floating-label must reach the property");
            assertFalse(field.isAnimated(), "-rx-animated must reach the property");
            assertEquals(Duration.millis(250), field.getAnimationDuration(),
                    "-rx-animation-duration must reach the property");
            assertEquals(0.9, field.getLabelFloatScale(), 0.001,
                    "-rx-label-float-scale must reach the property");
            assertEquals(9.0, field.getLabelGap(), 0.001, "-rx-label-gap must reach the property");
            assertEquals(7.0, field.getSupportingGap(), 0.001,
                    "-rx-supporting-gap must reach the property");
            assertEquals(new Insets(1, 2, 3, 4), field.getTextPadding(),
                    "-rx-text-padding must reach the property");

            RXMaterialTextField bound = new RXMaterialTextField();
            bound.animatedProperty().bind(new SimpleBooleanProperty(true));
            bound.setStyle("-rx-animated: false;");
            inScene(bound);
            assertTrue(bound.isAnimated(), "a bound property must not be overwritten by CSS");
        });
    }

    @Test
    public void nullTextPaddingBehavesAsEmpty() {
        runOnFx(() -> {
            // Compare against an explicit EMPTY (both USER origin): the UA
            // default is no longer EMPTY — it carries the text-to-line bottom gap.
            RXMaterialTextField empty = new RXMaterialTextField();
            empty.setTextPadding(Insets.EMPTY);
            inScene(empty);
            RXMaterialTextField nulled = new RXMaterialTextField();
            nulled.setTextPadding(null);
            inScene(nulled);
            assertNull(nulled.getTextPadding(), "the getter stays pass-through (B2)");
            assertEquals(empty.prefHeight(-1), nulled.prefHeight(-1), 0.001,
                    "null textPadding must lay out exactly like Insets.EMPTY");
        });
    }

    @Test
    public void bottomTextPaddingSuppliesTheTextToLineGap() {
        runOnFx(() -> {
            RXMaterialTextField ua = new RXMaterialTextField();
            ua.setClearable(false); // base tier: no :has-trailing
            inScene(ua);
            RXMaterialTextField zeroed = new RXMaterialTextField();
            zeroed.setClearable(false);
            zeroed.setTextPadding(Insets.EMPTY);
            inScene(zeroed);
            assertTrue(zeroed.prefHeight(-1) < ua.prefHeight(-1),
                    "the text-to-line gap must come from the UA -rx-text-padding bottom"
                            + " inset (a USER override without a bottom value removes it)");
        });
    }

    @Test
    public void textPaddingTiersAllCarryTheBottomGap() {
        runOnFx(() -> {
            RXMaterialTextField base = tierField(false, false);
            RXMaterialTextField left = tierField(true, false);
            RXMaterialTextField right = tierField(false, true);
            RXMaterialTextField both = tierField(true, true);
            double expected = base.prefHeight(-1);
            assertEquals(expected, left.prefHeight(-1), 0.001,
                    ":has-leading must re-carry the bottom gap (the shorthand overwrites the base rule)");
            assertEquals(expected, right.prefHeight(-1), 0.001,
                    ":has-trailing must re-carry the bottom gap");
            assertEquals(expected, both.prefHeight(-1), 0.001,
                    "the combined tier must re-carry the bottom gap");
        });
    }

    @Test
    public void gapPropertiesDriveBands() {
        runOnFx(() -> {
            RXMaterialTextField narrow = new RXMaterialTextField();
            narrow.setLabelText("Name");
            narrow.setHelperText("required");
            narrow.setLabelGap(0);
            narrow.setSupportingGap(0);
            inScene(narrow);
            RXMaterialTextField wide = new RXMaterialTextField();
            wide.setLabelText("Name");
            wide.setHelperText("required");
            wide.setLabelGap(8);
            wide.setSupportingGap(8);
            inScene(wide);

            assertEquals(narrow.prefHeight(-1) + 16.0, wide.prefHeight(-1), 0.001,
                    "each gap property must flow into its band exactly once");

            wide.setLabelGap(-5);
            wide.setSupportingGap(Double.NaN);
            assertEquals(narrow.prefHeight(-1) + 4.0, wide.prefHeight(-1), 0.001,
                    "negative gaps clamp to 0 and non-finite gaps fall back to the 4px default");
        });
    }

    @Test
    public void invalidToggleKeepsSupportingBandStable() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            field.setErrorText("too short");
            inScene(field);
            double before = field.prefHeight(-1);
            field.setInvalid(true);
            field.applyCss();
            field.layout();
            double after = field.prefHeight(-1);
            assertEquals(before, after, 0.01,
                    "switching helper<->error must not resize the field (band stays reserved, counted once)");
        });
    }

    // ==================== Label fallback + accessibility ====================

    @Test
    public void labelFallsBackToPromptText() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setPromptText("Search");
            inScene(field);
            assertEquals("Search", floatingLabel(field).getText(),
                    "blank labelText must fall back to promptText as the label source");

            field.setLabelText("Query");
            field.applyCss();
            field.layout();
            assertEquals("Query", floatingLabel(field).getText(),
                    "explicit labelText must win over promptText");

            field.setLabelText(null);
            field.applyCss();
            field.layout();
            assertEquals("Search", floatingLabel(field).getText(),
                    "null labelText must fall back to promptText like blank does");
        });
    }

    @Test
    public void blankPromptTextIsNotALabelSource() {
        runOnFx(() -> {
            RXMaterialTextField noSource = inScene(new RXMaterialTextField());
            RXMaterialTextField blankPrompt = new RXMaterialTextField();
            blankPrompt.setPromptText("   ");
            inScene(blankPrompt);

            // Symmetric with blank labelText: a whitespace prompt must not
            // reserve a label band, show a label, or become the accessible name.
            assertEquals(noSource.prefHeight(-1), blankPrompt.prefHeight(-1), 0.001,
                    "a blank promptText must not reserve a label band");
            assertFalse(floatingLabel(blankPrompt).isVisible(),
                    "a blank promptText must not show a floating label");
            assertNull(blankPrompt.getAccessibleText(),
                    "a blank promptText must not become the accessible name");
        });
    }

    @Test
    public void accessibleNameComesFromLabel() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            // Regression: a user-bound accessibleText must survive skin creation
            // and label changes (the skin used to setAccessibleText and throw here).
            field.accessibleTextProperty().bind(new SimpleStringProperty("user-owned"));
            inScene(field);
            field.setLabelText("Email");
            field.applyCss();
            field.layout();

            assertEquals("user-owned", field.getAccessibleText(),
                    "accessibleText stays user-owned; the skin must not write it");
            Object labeledBy = field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY);
            assertInstanceOf(Label.class, labeledBy,
                    "the control must be LABELED_BY the floating label");
            assertEquals("Email", ((Label) labeledBy).getText());
        });
    }

    @Test
    public void labeledByAppearsOnlyWithALabelSource() {
        runOnFx(() -> {
            RXMaterialTextField field = inScene(new RXMaterialTextField());
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "no label source -> no LABELED_BY relation");

            field.setPromptText("   ");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "a blank promptText must not create a LABELED_BY relation");

            field.setLabelText("Email");
            assertInstanceOf(Label.class,
                    field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "a label source appearing later must stamp the relation");

            field.setLabelText("");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "clearing the label source must withdraw the relation");
        });
    }

    @Test
    public void externalLabelForIsNotClobbered() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            Label external = new Label("External");
            external.setLabelFor(field);
            inScene(field);

            assertEquals(external, field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "attaching without an internal label source must not steal LABELED_BY");

            field.setSkin(null);
            assertEquals(external, field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "dispose must not wipe an external label's relation");
        });
    }

    @Test
    public void internalLabelForNeverOutlivesTheSkin() {
        runOnFx(() -> {
            // Internal stamps first, an external label then overwrites the single
            // slot. Teardown must still detach the internal label's own labelFor
            // wiring — Label.labelFor keeps a mnemonic listener on the control
            // (unconditional, even with mnemonicParsing off), so skipping it
            // would leak the dead label into the live control. The slot is
            // cleared, not restored: the combination is unsupported.
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            Label internal = floatingLabel(field);
            assertEquals(internal, field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY));

            Label external = new Label("External");
            external.setLabelFor(field);
            assertEquals(external, field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "precondition: the external label overwrote the single slot");

            field.setSkin(null);
            assertNull(internal.getLabelFor(),
                    "the dead internal label must not keep labelFor (a mnemonic listener) on the control");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "unsupported combination: teardown clears the slot, no restore");
        });
    }

    @Test
    public void externalThenInternalLabelForFollowsTheLastWriter() {
        runOnFx(() -> {
            // External stamps first, the internal label source then takes the
            // single slot (last writer wins); teardown clears it.
            RXMaterialTextField field = new RXMaterialTextField();
            Label external = new Label("External");
            external.setLabelFor(field);
            field.setLabelText("Name");
            inScene(field);
            Label internal = floatingLabel(field);
            assertEquals(internal, field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "an internal label source takes the single slot from the external label");

            field.setSkin(null);
            assertNull(internal.getLabelFor(), "internal labelFor must be cleared on dispose");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY));
        });
    }

    @Test
    public void skinReplacementKeepsLabeledByRelation() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Email");
            inScene(field);
            assertInstanceOf(Label.class,
                    field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY));

            // Real (cross-class) swap: the old skin's teardown runs AFTER the
            // new skin's constructor, so the stamp must happen on attach.
            field.setSkin(new RXMaterialTextFieldSkin(field) { });

            Object labeledBy = field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY);
            assertInstanceOf(Label.class, labeledBy,
                    "a real skin swap must hand LABELED_BY over, not wipe it");
            assertEquals("Email", ((Label) labeledBy).getText());
        });
    }

    @Test
    public void disposeDetachesUserTrailingAndLabelFor() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            Label trailing = new Label("x");
            field.setTrailing(trailing);
            inScene(field);
            assertNotNull(trailing.getParent(), "trailing node must be attached while skinned");

            field.setSkin(null);
            assertNull(trailing.getParent(),
                    "dispose must fully detach the user trailing node (no dead HBox parent)");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY),
                    "dispose must clear the LABELED_BY relation");
        });
    }

    // ==================== Hit-test ====================

    @Test
    public void getIndexMapsHitsAcrossTheEditorLine() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("Hello World");
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field, 320, 160);

            Node textNode = editorTextNode(field);
            assertNotNull(textNode, "editor text node not found");
            assertNotNull(field.getSkin(), "skin not created");
            RXMaterialTextFieldSkin skin = (RXMaterialTextFieldSkin) field.getSkin();

            // getIndex expects control-local coordinates (as MouseEvent delivers).
            // Convert the editor text node's geometry into the control's frame.
            Bounds tb = textNode.getBoundsInLocal();
            Point2D centerScene = textNode.localToScene(tb.getMinX() + tb.getWidth() / 2.0,
                    tb.getMinY() + tb.getHeight() / 2.0);
            double y = field.sceneToLocal(centerScene).getY();
            double textLeftLocal = field.sceneToLocal(textNode.localToScene(tb.getMinX(), 0)).getX();

            int atStart = skin.getIndex(textLeftLocal + 1, y).getInsertionIndex();
            int nearMid = skin.getIndex(textLeftLocal + tb.getWidth() / 2.0, y).getInsertionIndex();
            int atEnd = skin.getIndex(textLeftLocal + tb.getWidth() + 40, y).getInsertionIndex();

            assertEquals(0, atStart, "click at the text start must map to index 0");
            assertTrue(nearMid > atStart && nearMid < atEnd,
                    "a mid click must land strictly between start and end; mid=" + nearMid);
            assertEquals("Hello World".length(), atEnd,
                    "a click past the text end must map to the last insertion index");
        });
    }

    @Test
    public void floatingLabelAlignsWithEditorTextWhenLeadingPresent() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("value");
            field.setLabelText("Name");
            Region leading = new Region();
            leading.setMinSize(20, 20);
            leading.setPrefSize(20, 20);
            leading.setMaxSize(20, 20);
            field.setLeading(leading);
            inScene(field, 320, 160);

            Label label = floatingLabel(field);
            Node textNode = editorTextNode(field);
            assertNotNull(label, "floating label missing");
            assertNotNull(textNode, "editor text node missing");

            double labelX = field.sceneToLocal(label.localToScene(0, 0)).getX();
            double textX = field.sceneToLocal(textNode.localToScene(0, 0)).getX();
            // Without the editorLeadingOffset() fix the label would sit ~one left-inset
            // (~7px) to the right of the editor text; the fix collapses that gap.
            assertEquals(textX, labelX, 2.0,
                    "with a leading node, the floating label must start where the editor text starts");
        });
    }

    // ==================== Clear button ====================

    @Test
    public void clearButtonOpacityFollowsText() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            StackPane clear = clearButton(field);
            assertNotNull(clear, "clear button must be present when editable + clearable");
            assertTrue(clear.isManaged(), "clear button reserves space while the affordance is active");
            assertEquals(0.0, clear.getOpacity(), 0.001, "empty field -> clear faded out");

            field.setText("abc");
            assertEquals(1.0, clear.getOpacity(), 0.001, "non-empty field -> clear visible");

            field.setText("");
            assertEquals(0.0, clear.getOpacity(), 0.001, "cleared field -> clear faded out again");
        });
    }

    @Test
    public void cssResizedDecorationsRelayoutTheField() {
        runOnFx(() -> {
            StatefulField field = new StatefulField();
            field.setLabelText("Name");
            field.setHelperText("Helper");
            StackPane root = new StackPane(field);
            Scene scene = new Scene(root, 300, 200);
            scene.getStylesheets().add("data:text/css;base64," + Base64.getEncoder().encodeToString((
                    ".rx-material-text-field:thick > .activation-line { -fx-pref-height: 5px; }"
                            + ".rx-material-text-field:thick > .supporting { -fx-font-size: 24px; }")
                    .getBytes(StandardCharsets.UTF_8)));
            root.applyCss();
            root.layout();
            Region line = (Region) field.lookup(".activation-line");
            Node supporting = field.lookup(".supporting");
            double supportingHeight = supporting.getLayoutBounds().getHeight();

            // Only CSS changes: nothing else asks the field for a new layout.
            field.setState(THICK, true);
            root.applyCss();
            root.layout();
            assertEquals(5.0, line.getHeight(), 0.01, "the thicker activation line is laid out");
            assertTrue(supporting.getLayoutBounds().getHeight() > supportingHeight,
                    "the larger supporting text gets a taller band");
        });
    }

    @Test
    public void clearButtonAbsentWhileTheTextIsBound() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            field.textProperty().bind(new SimpleStringProperty("abc"));
            assertNull(clearButton(field), "clear() cannot change bound text, so no clear button is offered");
            assertFalse(field.getPseudoClassStates().contains(PseudoClass.getPseudoClass("has-trailing")),
                    "the empty trailing slot is released");
        });
    }

    @Test
    public void clearButtonAbsentWhenNotEditableOrNotClearable() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("abc");
            field.setLabelText("Name");
            inScene(field);
            assertNotNull(clearButton(field), "precondition: clear present");

            field.setEditable(false);
            assertNull(clearButton(field), "non-editable field must not offer a clear button");

            field.setEditable(true);
            field.setClearable(false);
            assertNull(clearButton(field), "clearable=false removes the clear button");
        });
    }

    @Test
    public void clearButtonCoexistsWithTrailing() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("abc");
            field.setLabelText("Name");
            Label trailing = new Label("T");
            field.setTrailing(trailing);
            inScene(field);

            StackPane clear = clearButton(field);
            assertNotNull(clear, "clear button must coexist with a user trailing node");
            assertEquals(1.0, clear.getOpacity(), 0.001, "non-empty -> clear visible alongside trailing node");
            assertNotNull(trailing.getParent(), "user trailing node must remain in the scene graph");
            // Both share the same trailing container; neither overwrites the other.
            assertEquals(trailing.getParent(), clear.getParent(),
                    "user trailing and clear button share the internal trailing container");
            HBox container = (HBox) clear.getParent();
            assertTrue(container.getChildren().indexOf(trailing) < container.getChildren().indexOf(clear),
                    "user trailing node must precede the built-in clear button");
        });
    }

    @Test
    public void clearButtonNotPickableWhenEmpty() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            StackPane clear = clearButton(field);
            assertNotNull(clear);
            assertTrue(clear.isMouseTransparent(),
                    "an empty field's faded clear button must not intercept editor clicks");
            field.setText("abc");
            assertFalse(clear.isMouseTransparent(),
                    "a non-empty field's visible clear button must be pickable");
        });
    }

    @Test
    public void clearButtonReservesStableWidthAcrossEmptyToNonEmpty() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field, 320, 120);
            Region trailingWrapper = (Region) field.lookup(".trailing-slot");
            assertNotNull(trailingWrapper, "active clear button must reserve a right wrapper");
            double emptyWidth = trailingWrapper.getWidth();
            assertTrue(emptyWidth > 0.0, "the clear button reserves space while active");

            field.setText("abc");
            field.applyCss();
            field.layout();
            assertEquals(emptyWidth, trailingWrapper.getWidth(), 0.5,
                    "empty<->non-empty must not change the reserved width (no jump)");
        });
    }

    @Test
    public void deactivatingClearReclaimsWidthWithTrailingPresent() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("abc");
            field.setLabelText("Name");
            field.setTrailing(new Label("T"));
            inScene(field, 320, 120);
            double withClear = field.prefWidth(-1);

            field.setClearable(false);
            double withoutClear = field.prefWidth(-1);
            assertTrue(withoutClear < withClear,
                    "deactivating the clear button must reclaim its reserved width even with a "
                            + "trailing node present (withClear=" + withClear + " withoutClear=" + withoutClear + ")");
        });
    }

    @Test
    public void clickingClearButtonEmptiesTheField() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("secret");
            field.setLabelText("Name");
            inScene(field);
            StackPane clear = clearButton(field);
            assertNotNull(clear);
            clear.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
                    MouseButton.PRIMARY, 1, false, false, false, false,
                    true, false, false, false, false, true, null));
            assertEquals("", field.getText(), "clicking the clear button must empty the field");
        });
    }

    // ==================== Supporting ====================

    @Test
    public void supportingSwitchesBetweenHelperAndError() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            field.setErrorText("too short");
            inScene(field);
            Label supporting = (Label) field.lookup(".supporting");
            assertNotNull(supporting, "supporting label missing");

            // valid -> helper text shown
            assertTrue(supporting.isVisible(), "valid: supporting visible");
            assertEquals("required", supporting.getText(), "valid: shows helper text");

            // invalid + errorText -> error text replaces helper in the same label
            field.setInvalid(true);
            assertTrue(supporting.isVisible(), "invalid: supporting visible");
            assertEquals("too short", supporting.getText(), "invalid: shows error text");

            // invalid + no errorText -> falls back to helper text (turns red via :invalid CSS)
            field.setErrorText("");
            assertTrue(supporting.isVisible(), "invalid without errorText: supporting visible");
            assertEquals("required", supporting.getText(),
                    "invalid without errorText: shows helper text");
        });
    }

    // ==================== Icon alignment / readonly ====================

    @Test
    public void clearButtonIsVerticallyCenteredOnEditorLine() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("hello");
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field, 320, 140);
            StackPane clear = clearButton(field);
            Node textNode = editorTextNode(field);
            assertNotNull(clear);
            assertNotNull(textNode);
            assertEquals(centerYInControl(field, textNode), centerYInControl(field, clear), 4.0,
                    "the built-in clear icon must sit on the editor text line, not in a band");
        });
    }

    @Test
    public void readonlyPseudoClassIsManagedByTextInputControl() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            PseudoClass readonly = PseudoClass.getPseudoClass("readonly");
            // The control does not declare :readonly; TextInputControl flips it from editable.
            assertFalse(field.getPseudoClassStates().contains(readonly));
            field.setEditable(false);
            assertTrue(field.getPseudoClassStates().contains(readonly),
                    "non-editable field must expose :readonly (auto-managed by TextInputControl)");
            field.setEditable(true);
            assertFalse(field.getPseudoClassStates().contains(readonly));
        });
    }

    @Test
    public void hasSideNodePseudoClassesReflectEffectiveSlots() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            inScene(field);
            PseudoClass hasLeft = PseudoClass.getPseudoClass("has-leading");
            PseudoClass hasRight = PseudoClass.getPseudoClass("has-trailing");

            assertFalse(field.getPseudoClassStates().contains(hasLeft), "no leading node -> no :has-leading");
            field.setLeading(new Label("@"));
            assertTrue(field.getPseudoClassStates().contains(hasLeft), "leading node -> :has-leading");

            // The built-in trailing affordance container is the effective trailing slot,
            // so a default (editable + clearable) field has :has-trailing.
            assertTrue(field.getPseudoClassStates().contains(hasRight),
                    "active clear affordance occupies the trailing slot -> :has-trailing");
            field.setClearable(false);
            assertFalse(field.getPseudoClassStates().contains(hasRight),
                    "no trailing node and no clear affordance -> no :has-trailing");
            field.setTrailing(new Label("x"));
            assertTrue(field.getPseudoClassStates().contains(hasRight),
                    "user trailing node -> :has-trailing");
        });
    }

    // ==================== Dispose ====================

    @Test
    public void disposeDetachesListeners() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field);
            Label label = floatingLabel(field);
            assertNotNull(label, "floating label missing");
            assertEquals("Name", label.getText());

            field.getSkin().dispose();

            // After dispose the skin's listeners must be detached: mutating the
            // observed properties must NOT reach the now-orphaned decoration.
            // (Mutating text is avoided — it trips JFX TextFieldSkin's own
            // post-dispose internals, unrelated to this skin's cleanup.)
            field.setLabelText("Changed");
            field.setHelperText("other");
            field.setInvalid(true);
            assertEquals("Name", label.getText(),
                    "the label-source listener must be detached after dispose");
        });
    }

    @Test
    public void disposeRemovesDecorationNodesFromControl() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setLabelText("Name");
            field.setHelperText("required");
            inScene(field);
            assertEquals(1, field.lookupAll(".activation-line").size(), "decoration not installed");

            // The decoration nodes are added to the control's (shared) children;
            // SkinBase.dispose() does not clear them, so the skin must remove what
            // it added — otherwise the nodes linger if the control later installs
            // another skin. (Mirrors RXFieldBaseSkin's wrapper release.)
            field.getSkin().dispose();

            assertEquals(0, field.lookupAll(".activation-line").size(),
                    "dispose must remove the activation line it added");
            assertEquals(0, field.lookupAll(".accent-line").size(),
                    "dispose must remove the accent line it added");
            assertEquals(0, field.lookupAll(".supporting").size(),
                    "dispose must remove the supporting row it added");
        });
    }

    // ==================== Helpers ====================

    private static Label floatingLabel(RXMaterialTextField field) {
        // The floating label is the control's direct-child ".label"; the supporting
        // text carries ".supporting" (its default ".label" is stripped), so the
        // inSupporting guard is belt-and-suspenders against any nested graphic label.
        for (Node node : field.lookupAll(".label")) {
            if (node instanceof Label label && !inSupporting(node)) {
                return label;
            }
        }
        return null;
    }

    private static boolean inSupporting(Node node) {
        for (Node p = node.getParent(); p != null; p = p.getParent()) {
            if (p.getStyleClass().contains("supporting")) {
                return true;
            }
        }
        return false;
    }

    private static final PseudoClass THICK = PseudoClass.getPseudoClass("thick");

    /** A field whose test-only pseudo-class drives a scene stylesheet rule. */
    private static final class StatefulField extends RXMaterialTextField {
        void setState(PseudoClass state, boolean on) {
            pseudoClassStateChanged(state, on);
        }
    }

    private static StackPane clearButton(RXMaterialTextField field) {
        Node node = field.lookup(".builtin-clear-button");
        return node instanceof StackPane stackPane ? stackPane : null;
    }

    private static double centerYInControl(Node control, Node node) {
        Bounds local = node.getBoundsInLocal();
        double topY = control.sceneToLocal(node.localToScene(0, local.getMinY())).getY();
        double bottomY = control.sceneToLocal(node.localToScene(0, local.getMaxY())).getY();
        return (topY + bottomY) / 2.0;
    }

    private static Scale scaleOf(Node node) {
        return node.getTransforms().stream()
                .filter(Scale.class::isInstance)
                .map(Scale.class::cast)
                .findFirst()
                .orElse(null);
    }

    private static Node editorTextNode(RXMaterialTextField field) {
        for (Node node : field.lookupAll(".text")) {
            if (node.layoutXProperty().isBound()) {
                return node;
            }
        }
        return null;
    }

    private static RXMaterialTextField tierField(boolean leading, boolean trailing) {
        RXMaterialTextField field = new RXMaterialTextField();
        field.setClearable(false);
        if (leading) {
            field.setLeading(tinyNode());
        }
        if (trailing) {
            field.setTrailing(tinyNode());
        }
        return inScene(field);
    }

    private static Region tinyNode() {
        Region node = new Region();
        node.setMinSize(1, 1);
        node.setPrefSize(1, 1);
        node.setMaxSize(1, 1);
        return node;
    }

    private static RXMaterialTextField inScene(RXMaterialTextField field) {
        return inScene(field, 300, 200);
    }

    private static RXMaterialTextField inScene(RXMaterialTextField field, double w, double h) {
        StackPane root = new StackPane(field);
        new Scene(root, w, h);
        root.applyCss();
        root.layout();
        return field;
    }

    @Test
    public void builtInClearIconRulesSkipAnApplicationClearButton() {
        runOnFx(() -> {
            // An application that turns the built-in clear button off and puts its own,
            // named the same way, in the trailing slot beside where the built-in one sits.
            RXMaterialTextField field = new RXMaterialTextField();
            field.setClearable(false);
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            StackPane button = new StackPane(icon);
            button.getStyleClass().add("clear-button");
            field.setTrailing(button);
            new Scene(new StackPane(field), 300, 80);
            field.applyCss();
            assertNull(icon.getShape(), "the built-in X is not drawn on the application's icon");
            assertNull(button.getBackground(), "the built-in button chrome stays off the application's button");
            assertEquals(Insets.EMPTY, button.getPadding(), "the built-in button padding stays off the application's button");
        });
    }

    private static void runOnFx(Runnable body) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("FX task did not complete in time");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for FX task", e);
        }
        Throwable t = failure.get();
        if (t instanceof RuntimeException runtimeException) {
            throw runtimeException;
        }
        if (t instanceof Error error) {
            throw error;
        }
        if (t != null) {
            throw new AssertionError(t);
        }
    }
}
