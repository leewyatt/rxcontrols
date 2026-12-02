package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXDigit;
import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXSegmentedProgressBar;
import io.github.leewyatt.rxcontrols.RXSegmentedStepIndicator;
import io.github.leewyatt.rxcontrols.RXSkeleton;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.RXTimelineItem;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Control;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Shape;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless acceptance for the AtlantaFX bridge ({@link RXAtlantaFXThemeBridge} and
 * {@code rx-controls-atlantafx.css}) under a real {@link PrimerLight} Application UA:
 * each {@code -rx-*} role token resolves to its mapped AtlantaFX functional token, real
 * controls follow it, and the scene-level install / uninstall contract holds.
 * Completeness under every AtlantaFX theme is covered by {@code RXAtlantaFXCompatTest},
 * popup propagation by the window-dependent {@code RXAtlantaFXThemeBridgePopupTest}.
 */
public class RXAtlantaFXThemeBridgeTest {

    private static final String BASELINE_CSS =
            "/io/github/leewyatt/rxcontrols/theme/rx-controls.css";
    private static final String BRIDGE_CSS =
            "/io/github/leewyatt/rxcontrols/theme/rx-controls-atlantafx.css";

    /** Resting plus every AtlantaFX button state that rewrites the host background. */
    private static final List<String> STATE_COMBINATIONS =
            List.of("", "hover", "armed", "focused", "focused+hover", "focused+armed");

    /** Any class selector: the token lists also hold the internal popup shell's {@code .popup-card}. */
    private static final Pattern ROOT_SELECTOR_PATTERN = Pattern.compile("\\.([a-z][a-z0-9-]*)");

    private static final Color ACCENT_EMPHASIS = Color.web("#0969da");

    /** Exact {@code -rx-*} -> resolved Primer-light value (excludes the two derive tokens). */
    private static final Map<String, Color> EXPECTED = new LinkedHashMap<>();

    /** Derive-based tokens: asserted to resolve to a color distinct from the base accent. */
    private static final List<String> DERIVED = List.of("primary-hover", "primary-active");

    static {
        EXPECTED.put("primary", Color.web("#0969da"));          // -color-accent-emphasis
        EXPECTED.put("primary-bg", Color.web("#ddf4ff"));       // -color-accent-subtle
        EXPECTED.put("on-primary", Color.web("#ffffff"));       // -color-fg-emphasis
        EXPECTED.put("success", Color.web("#2da44e"));          // -color-success-emphasis
        EXPECTED.put("warning", Color.web("#bf8700"));          // -color-warning-emphasis
        EXPECTED.put("danger", Color.web("#cf222e"));           // -color-danger-emphasis
        EXPECTED.put("info", Color.web("#6e7781"));             // -color-neutral-emphasis
        EXPECTED.put("surface", Color.web("#ffffff"));          // -color-bg-default
        EXPECTED.put("surface-variant", Color.web("#f6f8fa"));  // -color-bg-subtle
        EXPECTED.put("on-surface", Color.web("#24292f"));       // -color-fg-default
        EXPECTED.put("on-surface-secondary", Color.web("#57606a")); // -color-fg-muted
        EXPECTED.put("on-surface-disabled", Color.web("#6e7781"));  // -color-fg-subtle
        EXPECTED.put("outline", Color.web("#d0d7de"));          // -color-border-default
        EXPECTED.put("outline-variant", Color.web("#d0d7de"));  // -color-border-muted
        EXPECTED.put("focus", Color.web("#0969da"));            // -color-accent-emphasis
        EXPECTED.put("selection", Color.rgb(84, 174, 255, 0.4)); // -color-accent-muted
        EXPECTED.put("highlight", Color.rgb(212, 167, 44, 0.4)); // -color-warning-muted
        EXPECTED.put("state-overlay-color", Color.web("#24292f")); // -color-fg-default
    }

    /**
     * Modena base palette the bridge supplies for RxControls rules still using raw
     * {@code -fx-*} (AtlantaFX defines none of these) -> resolved Primer-light value.
     */
    private static final Map<String, Color> COMPAT = new LinkedHashMap<>();

    static {
        COMPAT.put("-fx-base", Color.web("#ffffff"));                  // -color-bg-default
        COMPAT.put("-fx-color", Color.web("#ffffff"));                 // -color-bg-default
        COMPAT.put("-fx-control-inner-background", Color.web("#ffffff")); // -color-bg-default
        COMPAT.put("-fx-hover-base", Color.web("#f6f8fa"));            // -color-bg-subtle
        COMPAT.put("-fx-pressed-base", Color.web("#f6f8fa"));          // -color-bg-inset
        COMPAT.put("-fx-text-base-color", Color.web("#24292f"));       // -color-fg-default
        COMPAT.put("-fx-text-inner-color", Color.web("#24292f"));      // -color-fg-default
        COMPAT.put("-fx-mid-text-color", Color.web("#57606a"));        // -color-fg-muted
        COMPAT.put("-fx-box-border", Color.web("#d0d7de"));            // -color-border-default
        COMPAT.put("-fx-text-box-border", Color.web("#d0d7de"));       // -color-border-default
        COMPAT.put("-fx-accent", Color.web("#0969da"));                // -color-accent-emphasis
        COMPAT.put("-fx-focus-color", Color.web("#0969da"));           // -color-accent-emphasis
        COMPAT.put("-fx-faint-focus-color", Color.rgb(84, 174, 255, 0.4)); // -color-accent-muted
    }

    /**
     * Starts the toolkit and installs an AtlantaFX Application UA so the bridge's
     * {@code -color-*} references resolve.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void setup() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
    }

    /** Restores the shared-JVM default so later CSS tests that expect Modena pass. */
    @AfterAll
    public static void restore() {
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    // ==================== Drift guard ====================

    /**
     * The bridge's control-root selector list must be the same set as the
     * baseline's: a new control root added to one but not the other (its tokens
     * would not follow / would be stale) fails here.
     */
    @Test
    public void bridgeScopeCoversTheBaselineControlRoots() {
        String baseline = readResource(BASELINE_CSS);
        Set<String> roots = tokenRuleRoots(baseline, null);
        Set<String> bridgeRoots = tokenRuleRoots(baseline, "rx-theme-atlantafx");

        assertTrue(roots.size() >= 40,
                "baseline token block scan found only " + roots.size() + " roots; parse is probably broken: " + roots);
        assertEquals(roots, bridgeRoots,
                "the .rx-theme-atlantafx scope must cover exactly the baseline control roots");
    }

    // ==================== Full mapping ====================

    /**
     * Every {@code -rx-*} role token resolves through the scene-level bridge to its
     * mapped AtlantaFX functional-token value; the two derive tokens resolve to a
     * distinct color.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void everyRoleTokenResolvesToItsAtlantaFxFunctionalToken() throws Exception {
        Map<String, Region> probes = new LinkedHashMap<>();
        for (String token : EXPECTED.keySet()) {
            probes.put(token, probe(token));
        }
        for (String token : DERIVED) {
            probes.put(token, probe(token));
        }
        // Reference probes carry the exact derive() expressions the bridge must
        // apply, so the two derive tokens are pinned to the JavaFX-computed result
        // version-independently (catches a wrong percentage/sign/base or a dropped
        // derive — not just "some color other than the base accent").
        Region refHover = referenceProbe("derive(-color-accent-emphasis, 8%)");
        Region refActive = referenceProbe("derive(-color-accent-emphasis, -10%)");

        runOnFx(() -> {
            StackPane host = new StackPane();
            host.getChildren().addAll(probes.values());
            host.getChildren().addAll(refHover, refActive);
            Scene scene = new Scene(host, 200, 200);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
        });

        EXPECTED.forEach((token, expected) ->
                assertEquals(expected, background(probes.get(token)),
                        "-rx-" + token + " should resolve to its AtlantaFX functional token"));

        Color refHoverColor = background(refHover);
        Color refActiveColor = background(refActive);
        assertNotNull(refHoverColor, "reference derive(-color-accent-emphasis, 8%) did not resolve");
        assertNotNull(refActiveColor, "reference derive(-color-accent-emphasis, -10%) did not resolve");

        Color hover = background(probes.get("primary-hover"));
        Color active = background(probes.get("primary-active"));
        assertEquals(refHoverColor, hover,
                "-rx-primary-hover must equal derive(-color-accent-emphasis, 8%)");
        assertEquals(refActiveColor, active,
                "-rx-primary-active must equal derive(-color-accent-emphasis, -10%)");
        assertTrue(!hover.equals(active),
                "hover (+8%) and active (-10%) must derive to different colors");
    }

    // ==================== Real consumers ====================

    /**
     * Real controls follow the bridge through their actual styled properties:
     * {@code RXFillButton} fill (accent), {@code RXButton} ripple (state overlay),
     * and an {@code RXTimelineView} success dot (success).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void realControlsFollowTheBridge() throws Exception {
        AtomicReference<Color> fill = new AtomicReference<>();
        AtomicReference<Paint> ripple = new AtomicReference<>();
        AtomicReference<Color> successDot = new AtomicReference<>();

        runOnFx(() -> {
            RXFillButton fillButton = new RXFillButton("Go");
            RXButton plain = new RXButton("Go");
            RXTimelineItem done = new RXTimelineItem("Done");
            done.setType(RXTimelineItem.Type.SUCCESS);
            RXTimelineView timeline = new RXTimelineView(done);

            StackPane host = new StackPane(fillButton, plain, timeline);
            Scene scene = new Scene(host, 360, 220);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();

            Region region = (Region) fillButton.lookup(".fill-region");
            assertNotNull(region, "fill-region not found");
            fill.set(background(region));
            ripple.set(plain.getRippleFill());

            Node dot = timeline.lookup(".dot");
            assertNotNull(dot, "timeline dot not found");
            successDot.set(background((Region) dot));
        });

        assertEquals(ACCENT_EMPHASIS, fill.get(),
                "RXFillButton fill -> -rx-primary -> AtlantaFX accent");
        assertEquals(Color.web("#24292f"), ripple.get(),
                "RXButton ripple -> -rx-state-overlay-color -> -color-fg-default");
        assertEquals(Color.web("#2da44e"), successDot.get(),
                "RXTimelineView success dot -> -rx-success -> -color-success-emphasis");
    }

    /**
     * Under the bridge, {@code RXTextView} text follows {@code -rx-on-surface}.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void textViewFollowsOnSurfaceUnderTheBridge() throws Exception {
        AtomicReference<Paint> textFill = new AtomicReference<>();
        runOnFx(() -> {
            RXTextView textView = new RXTextView("hello");
            StackPane host = new StackPane(textView);
            Scene scene = new Scene(host, 200, 80);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
            textFill.set(textView.getTextFill());
        });
        assertEquals(Color.web("#24292f"), textFill.get(),
                "RXTextView text must follow -rx-on-surface -> -color-fg-default under the bridge");
    }

    /**
     * Check box, radio button and switch labels follow {@code -rx-on-surface} under the bridge.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void toggleLabelsFollowOnSurfaceUnderTheBridge() throws Exception {
        Map<String, Paint> textFills = new LinkedHashMap<>();
        runOnFx(() -> {
            List<Labeled> toggles = List.of(
                    new RXCheckBox("check"), new RXRadioButton("radio"), new RXSwitchButton("switch"));
            StackPane host = new StackPane(toggles.toArray(new Node[0]));
            Scene scene = new Scene(host, 200, 80);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
            for (Labeled toggle : toggles) {
                textFills.put(toggle.getClass().getSimpleName(), toggle.getTextFill());
            }
        });
        assertEquals(3, textFills.size());
        textFills.forEach((name, fill) -> assertEquals(Color.web("#24292f"), fill,
                name + " label must follow -rx-on-surface -> -color-fg-default under the bridge"));
    }

    /**
     * Under the bridge, segmented tracks follow {@code -rx-outline}, lit digit segments
     * follow {@code -rx-on-surface}, and unlit digit segments stay undrawn.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void unfilledTracksAndDigitSegmentsFollowTokensUnderTheBridge() throws Exception {
        Map<String, Paint> fills = new LinkedHashMap<>();
        runOnFx(() -> {
            RXSegmentedProgressBar bar = new RXSegmentedProgressBar();
            RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator();
            RXDigit digit = new RXDigit();
            StackPane host = new StackPane(bar, steps, digit);
            Scene scene = new Scene(host, 300, 120);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
            fills.put("progress bar track", trackFill(bar));
            fills.put("step indicator track", trackFill(steps));
            fills.put("digit unlit", ((Shape) digit.lookup(".segment.middle")).getFill());
            fills.put("digit lit", digit.getLitFill());
        });
        assertEquals(Color.web("#d0d7de"), fills.get("progress bar track"),
                "progress bar track -> -color-border-default");
        assertEquals(Color.web("#d0d7de"), fills.get("step indicator track"),
                "step indicator track -> -color-border-default");
        assertNull(fills.get("digit unlit"), "digit unlit is not drawn");
        assertEquals(Color.web("#24292f"), fills.get("digit lit"),
                "digit lit -> -color-fg-default");
    }

    /**
     * Under the bridge, completed step titles follow {@code -rx-on-surface} and upcoming
     * ones keep {@code -rx-on-surface-secondary} instead of the lighter Modena gray.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void stepTitlesFollowTokensUnderTheBridge() throws Exception {
        Map<String, Paint> fills = new LinkedHashMap<>();
        runOnFx(() -> {
            RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(3);
            steps.setSelectedIndex(1);
            steps.setTitleFactory(i -> new Label("Step " + i));
            StackPane host = new StackPane(steps);
            Scene scene = new Scene(host, 300, 120);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
            List<Node> titles = new ArrayList<>(steps.lookupAll(".rx-segmented-step-indicator > .title-slot"));
            fills.put("completed", ((Labeled) ((Parent) titles.get(0)).getChildrenUnmodifiable().get(0)).getTextFill());
            fills.put("upcoming", ((Labeled) ((Parent) titles.get(2)).getChildrenUnmodifiable().get(0)).getTextFill());
        });
        assertEquals(Color.web("#24292f"), fills.get("completed"), "completed title -> -color-fg-default");
        assertEquals(Color.web("#57606a"), fills.get("upcoming"), "upcoming title -> -color-fg-muted");
    }

    /**
     * Under the bridge, the {@code RXHighlightTextView} keyword background follows {@code -rx-highlight}.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void highlightFillFollowsHighlightTokenUnderTheBridge() throws Exception {
        AtomicReference<Paint> highlightFill = new AtomicReference<>();
        runOnFx(() -> {
            RXHighlightTextView view = new RXHighlightTextView("hello");
            StackPane host = new StackPane(view);
            Scene scene = new Scene(host, 200, 80);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            highlightFill.set(view.getHighlightFill());
        });
        assertEquals(Color.rgb(212, 167, 44, 0.4), highlightFill.get(),
                "RXHighlightTextView keyword background must follow -rx-highlight -> -color-warning-muted under the bridge");
    }

    /**
     * Under the bridge, text colors set in code on a lone {@code RXTextView} are kept.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void loneTextViewKeepsCodeSetColorsUnderTheBridge() throws Exception {
        Map<String, Paint> fills = new LinkedHashMap<>();
        runOnFx(() -> {
            RXTextView textView = new RXTextView("hello");
            textView.setTextFill(Color.RED);
            textView.setSelectedTextFill(Color.BLUE);
            StackPane host = new StackPane(textView);
            Scene scene = new Scene(host, 200, 80);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            fills.put("text", textView.getTextFill());
            fills.put("selected text", textView.getSelectedTextFill());
        });
        assertEquals(Color.RED, fills.get("text"), "text fill set in code");
        assertEquals(Color.BLUE, fills.get("selected text"), "selected text fill set in code");
    }

    /**
     * Under the bridge, the default skeleton base follows its default rule and a base color set in code is kept on a skeleton alone in its scene.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void skeletonBaseColorUnderTheBridge() throws Exception {
        Map<String, Paint> fills = new LinkedHashMap<>();
        Region reference = probeFx(
                "ladder(-rx-surface, -rx-surface-variant 45%, derive(-rx-surface-variant, -8%) 46%)");
        runOnFx(() -> {
            RXSkeleton plain = new RXSkeleton();
            RXSkeleton coded = new RXSkeleton();
            coded.setBaseColor(Color.RED);
            // One scene each: on JavaFX 17-23 a default sibling's cached style overrides values set in code.
            for (StackPane host : new StackPane[]{new StackPane(plain, reference), new StackPane(coded)}) {
                RXAtlantaFXThemeBridge.install(new Scene(host, 200, 80));
                host.applyCss();
            }
            fills.put("default", plain.getBaseColor());
            fills.put("code-set", coded.getBaseColor());
        });
        assertEquals(reference.getBackground().getFills().get(0).getFill(), fills.get("default"),
                "default base follows the baseline rule on Primer Light");
        assertEquals(Color.RED, fills.get("code-set"), "base color set in code");
    }

    /**
     * Under the bridge, a text color set in code survives next to a default sibling in the same scene.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void codeSetTextFillSurvivesNextToADefaultSiblingUnderTheBridge() throws Exception {
        AtomicReference<Paint> textFill = new AtomicReference<>();
        runOnFx(() -> {
            RXCheckBox plain = new RXCheckBox("plain");
            RXCheckBox coded = new RXCheckBox("coded");
            coded.setTextFill(Color.RED);
            StackPane host = new StackPane(plain, coded);
            Scene scene = new Scene(host, 200, 80);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            textFill.set(coded.getTextFill());
        });
        assertEquals(Color.RED, textFill.get(),
                "a text fill set in code must survive a default sibling under the bridge");
    }

    // ==================== Scene bridge contract ====================

    /**
     * Installing twice adds the stylesheet and the scope class once, and one uninstall
     * removes both.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void installIsIdempotent() throws Exception {
        runOnFx(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 100, 100);
            RXAtlantaFXThemeBridge.install(scene);
            RXAtlantaFXThemeBridge.install(scene);
            assertEquals(1, count(scene.getStylesheets(), RXAtlantaFXThemeBridge.getStylesheet()), "stylesheet once");
            assertEquals(1, count(root.getStyleClass(), RXAtlantaFXThemeBridge.getScopeClass()), "scope class once");

            RXAtlantaFXThemeBridge.uninstall(scene);
            assertBridgeGone(scene, root);
        });
    }

    /**
     * Uninstalling a scene that was never bridged changes nothing, and uninstalling twice is safe.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void uninstallIsIdempotent() throws Exception {
        runOnFx(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 100, 100);
            RXAtlantaFXThemeBridge.uninstall(scene);
            assertBridgeGone(scene, root);
            RXAtlantaFXThemeBridge.install(scene);
            RXAtlantaFXThemeBridge.uninstall(scene);
            RXAtlantaFXThemeBridge.uninstall(scene);
            assertBridgeGone(scene, root);
        });
    }

    /**
     * Repeated switching between AtlantaFX and Modena leaves no stylesheet, class or
     * scene property behind, and each install follows the theme again.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void switchingBackAndForthLeavesNothingBehind() throws Exception {
        AtomicReference<Color> bridged = new AtomicReference<>();
        AtomicReference<Color> modena = new AtomicReference<>();
        runOnFx(() -> {
            RXFillButton button = new RXFillButton("go");
            StackPane root = new StackPane(button);
            Scene scene = new Scene(root, 200, 100);
            int baselineProperties = scene.getProperties().size();
            try {
                for (int round = 0; round < 3; round++) {
                    RXAtlantaFXThemeBridge.install(scene);
                    root.applyCss();
                    bridged.set(fillRegionColor(button));
                    Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
                    RXAtlantaFXThemeBridge.uninstall(scene);
                    root.applyCss();
                    modena.set(fillRegionColor(button));
                    Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                }
                assertBridgeGone(scene, root);
                assertEquals(baselineProperties, scene.getProperties().size(), "no scene property left behind");
            } finally {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            }
        });
        assertEquals(ACCENT_EMPHASIS, bridged.get(), "bridged fill follows AtlantaFX");
        assertEquals(Color.web("#0096c9").toString(), modena.get().toString(), "unbridged fill is the default brand color");
    }

    /**
     * Swapping the scene root keeps the bridge on the new root and clears the old one.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void swappingTheRootKeepsTheBridge() throws Exception {
        AtomicReference<Color> fill = new AtomicReference<>();
        runOnFx(() -> {
            StackPane oldRoot = new StackPane();
            Scene scene = new Scene(oldRoot, 200, 100);
            RXAtlantaFXThemeBridge.install(scene);
            RXFillButton button = new RXFillButton("go");
            StackPane newRoot = new StackPane(button);
            scene.setRoot(newRoot);
            newRoot.applyCss();
            fill.set(fillRegionColor(button));
            assertTrue(newRoot.getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()), "new root marked");
            assertFalse(oldRoot.getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()), "old root cleared");

            RXAtlantaFXThemeBridge.uninstall(scene);
            assertBridgeGone(scene, newRoot);
            scene.setRoot(new StackPane());
            assertFalse(scene.getRoot().getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()),
                    "no root listener left after uninstall");
        });
        assertEquals(ACCENT_EMPHASIS, fill.get(), "a control under the swapped root follows AtlantaFX");
    }

    /**
     * A sub-scene found at install time is bridged, and uninstall clears it even after
     * it has left the scene.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void subScenesAreBridgedAndClearedAfterDetaching() throws Exception {
        AtomicReference<Color> fill = new AtomicReference<>();
        runOnFx(() -> {
            RXFillButton button = new RXFillButton("go");
            StackPane subRoot = new StackPane(button);
            SubScene subScene = new SubScene(subRoot, 200, 100);
            StackPane root = new StackPane(subScene);
            Scene scene = new Scene(root, 200, 100);
            RXAtlantaFXThemeBridge.install(scene);
            root.applyCss();
            subRoot.applyCss();
            fill.set(fillRegionColor(button));
            assertTrue(subRoot.getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()), "sub-scene root marked");

            root.getChildren().remove(subScene);
            RXAtlantaFXThemeBridge.uninstall(scene);
            assertFalse(subRoot.getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()),
                    "a detached sub-scene root is cleared on uninstall");
        });
        assertEquals(ACCENT_EMPHASIS, fill.get(), "a control inside the sub-scene follows AtlantaFX");
    }

    /**
     * A scope class the application put on the root itself survives uninstall.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void scopeClassAddedByTheApplicationSurvivesUninstall() throws Exception {
        runOnFx(() -> {
            StackPane root = new StackPane();
            root.getStyleClass().add(RXAtlantaFXThemeBridge.getScopeClass());
            Scene scene = new Scene(root, 100, 100);
            RXAtlantaFXThemeBridge.install(scene);
            RXAtlantaFXThemeBridge.uninstall(scene);
            assertEquals(1, count(root.getStyleClass(), RXAtlantaFXThemeBridge.getScopeClass()),
                    "the application's own scope class stays");
        });
    }

    /** A null scene is rejected. */
    @Test
    public void nullSceneIsRejected() {
        assertThrows(NullPointerException.class, () -> RXAtlantaFXThemeBridge.install(null));
        assertThrows(NullPointerException.class, () -> RXAtlantaFXThemeBridge.uninstall(null));
    }

    private static int count(List<String> values, String value) {
        int found = 0;
        for (String item : values) {
            if (item.equals(value)) {
                found++;
            }
        }
        return found;
    }

    private static void assertBridgeGone(Scene scene, Parent root) {
        assertFalse(scene.getStylesheets().contains(RXAtlantaFXThemeBridge.getStylesheet()), "stylesheet removed");
        assertFalse(root.getStyleClass().contains(RXAtlantaFXThemeBridge.getScopeClass()), "scope class removed");
    }

    // ==================== Modena compat layer ====================

    /**
     * The bridge supplies the Modena base palette AtlantaFX omits, so each raw
     * {@code -fx-*} that RxControls component rules still reference resolves to its
     * AtlantaFX counterpart instead of failing.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void modenaCompatLayerResolvesRawFxColors() throws Exception {
        Map<String, Region> probes = new LinkedHashMap<>();
        for (String var : COMPAT.keySet()) {
            probes.put(var, probeFx(var));
        }

        runOnFx(() -> {
            StackPane host = new StackPane();
            host.getChildren().addAll(probes.values());
            Scene scene = new Scene(host, 200, 200);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
        });

        COMPAT.forEach((var, expected) ->
                assertEquals(expected, background(probes.get(var)),
                        var + " should resolve to its AtlantaFX counterpart under the bridge"));
    }

    /**
     * The cascader — whose display rules still use raw {@code -fx-*} — logs CSS
     * resolution failures under a bare AtlantaFX UA; with the bridge applied the
     * compat layer resolves them, so no rx-controls.css conversion failure is
     * logged (the demo's invisible-cascader regression).
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void cascaderDisplayResolvesUnderTheBridge() throws Exception {
        List<String> messages = captureCss(() -> {
            RXCascader<String> cascader = new RXCascader<>();
            cascader.getRootItems().add(new RXCascaderItem<>("a"));
            StackPane host = new StackPane(cascader);
            Scene scene = new Scene(host, 320, 120);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
        });

        List<String> failures = rxControlsResolutionFailures(messages);
        assertTrue(failures.isEmpty(),
                "rx-controls.css still has unresolved colors under the bridge (compat layer "
                        + "is missing a -fx-* var):\n" + String.join("\n", failures));
    }

    /**
     * A fill button pressed while filling is both {@code :armed} (AtlantaFX sets a
     * themed, light-theme-dark text there) and {@code :filling} (rx-controls sets
     * on-primary). The scoped {@code :filling} rule outranks AtlantaFX, so the label
     * stays readable on the dark fill.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void fillButtonArmedTextStaysOnPrimaryUnderTheBridge() throws Exception {
        AtomicReference<Paint> textFill = new AtomicReference<>();

        runOnFx(() -> {
            // Reproduce the cascade on one node: .button (AtlantaFX :armed text rule)
            // + .rx-fill-button:filling (the scoped on-primary text rule).
            Label probe = new Label("x");
            probe.getStyleClass().addAll("button", "rx-fill-button");
            probe.pseudoClassStateChanged(PseudoClass.getPseudoClass("filling"), true);
            probe.pseudoClassStateChanged(PseudoClass.getPseudoClass("armed"), true);
            // Inside a real control root: a plain node gets no control user-agent stylesheet.
            StackPane host = new StackPane(new RXBox(probe));
            Scene scene = new Scene(host, 120, 60);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            host.layout();
            textFill.set(probe.getTextFill());
        });

        assertEquals(Color.web("#ffffff"), textFill.get(),
                "a filling+armed fill button must keep -rx-on-primary text (else AtlantaFX "
                        + "':armed' wins and the label goes dark on the fill)");
    }

    /**
     * AtlantaFX recolors {@code .button} text on {@code :hover}, {@code :focused} and
     * {@code :armed} and fades it to 0.9 opacity on {@code :hover}; the flat buttons keep
     * their own text color (the line button takes its line color when focused) and full
     * opacity in every one of those states.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void flatButtonsKeepTheirTextAndOpacityInEveryAtlantaFxState() throws Exception {
        assertTextAndOpacityInEveryState("rx-fill-button", () -> new RXFillButton("x"), state -> ACCENT_EMPHASIS);
        assertTextAndOpacityInEveryState("rx-line-button", () -> new RXLineButton("x"),
                state -> state.contains("focused") ? ACCENT_EMPHASIS : Color.web("#24292f"));
    }

    /**
     * Focusing a flat button leaves its insets (and with them the sweep, line and ripple
     * areas) in place; disabled still fades.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void flatButtonsKeepTheirInsetsWhenFocusedAndFadeWhenDisabled() throws Exception {
        assertFocusKeepsInsetsAndDisabledFades(() -> new RXFillButton("x"));
        assertFocusKeepsInsetsAndDisabledFades(() -> new RXLineButton("x"));
    }

    /**
     * AtlantaFX repaints the button body on {@code :hover}, {@code :armed},
     * {@code :focused} and the focused pairs, all of which outrank the baseline control
     * roots. The bridge must hold both flat buttons at a single transparent fill in every
     * one of those states, because their sweep and ripple clips mirror the host background
     * fill list and a second layer would change the clipped geometry.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void flatButtonsStayOneTransparentFillInEveryAtlantaFxState() throws Exception {
        assertSingleTransparentFillInEveryState("rx-fill-button", () -> new RXFillButton("x"));
        assertSingleTransparentFillInEveryState("rx-line-button", () -> new RXLineButton("x"));
    }

    // ==================== Helpers ====================

    private static Paint trackFill(Node control) {
        Region track = (Region) control.lookup(".track");
        return track.getBackground().getFills().get(0).getFill();
    }

    private static void assertTextAndOpacityInEveryState(String name, Supplier<Control> factory,
                                                         Function<String, Color> expectedText)
            throws Exception {
        for (String state : STATE_COMBINATIONS) {
            AtomicReference<Paint> text = new AtomicReference<>();
            AtomicReference<Double> opacity = new AtomicReference<>();
            runOnFx(() -> {
                Control control = factory.get();
                StackPane host = new StackPane(control);
                Scene scene = new Scene(host, 160.0, 60.0);
                RXAtlantaFXThemeBridge.install(scene);
                host.applyCss();
                for (String pseudo : state.split("\\+")) {
                    if (!pseudo.isEmpty()) {
                        control.pseudoClassStateChanged(PseudoClass.getPseudoClass(pseudo), true);
                    }
                }
                host.applyCss();
                text.set(((Labeled) control).getTextFill());
                opacity.set(control.getOpacity());
            });

            String where = name + " [" + (state.isEmpty() ? "resting" : state) + "]";
            assertEquals(expectedText.apply(state), text.get(), where + " text");
            assertEquals(1.0, opacity.get(), 0.0001, where + " opacity");
        }
    }

    private static void assertFocusKeepsInsetsAndDisabledFades(Supplier<Control> factory) throws Exception {
        AtomicReference<Insets> resting = new AtomicReference<>();
        AtomicReference<Insets> focused = new AtomicReference<>();
        AtomicReference<Double> disabledOpacity = new AtomicReference<>();
        runOnFx(() -> {
            Control control = factory.get();
            StackPane host = new StackPane(control);
            Scene scene = new Scene(host, 160.0, 60.0);
            RXAtlantaFXThemeBridge.install(scene);
            host.applyCss();
            resting.set(control.getInsets());
            control.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
            host.applyCss();
            focused.set(control.getInsets());
            control.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), false);
            control.setDisable(true);
            host.applyCss();
            disabledOpacity.set(control.getOpacity());
        });

        assertEquals(resting.get(), focused.get(), "focus must not change the insets");
        assertEquals(0.4, disabledOpacity.get(), 0.0001, "disabled opacity");
    }

    private static void assertSingleTransparentFillInEveryState(String name,
                                                                Supplier<Control> factory)
            throws Exception {
        for (String state : STATE_COMBINATIONS) {
            AtomicReference<Background> background = new AtomicReference<>();
            runOnFx(() -> {
                Control control = factory.get();
                StackPane host = new StackPane(control);
                Scene scene = new Scene(host, 160.0, 60.0);
                RXAtlantaFXThemeBridge.install(scene);
                host.applyCss();
                for (String pseudo : state.split("\\+")) {
                    if (!pseudo.isEmpty()) {
                        control.pseudoClassStateChanged(PseudoClass.getPseudoClass(pseudo), true);
                    }
                }
                host.applyCss();
                host.layout();
                background.set(control.getBackground());
            });

            String where = name + " [" + (state.isEmpty() ? "resting" : state) + "]";
            List<BackgroundFill> fills = background.get().getFills();
            assertEquals(1, fills.size(), where + " must keep exactly one background fill");
            BackgroundFill fill = fills.get(0);
            assertEquals(Color.TRANSPARENT, fill.getFill(), where + " must stay transparent");
            assertEquals(Insets.EMPTY, fill.getInsets(), where + " must keep zero insets");
            assertEquals(4.0, fill.getRadii().getTopLeftHorizontalRadius(), 0.0001,
                    where + " must keep the clip radius");
        }
    }

    /** A real control root: the role tokens live in the control user-agent stylesheet. */
    private static Region probe(String token) {
        RXBox box = new RXBox();
        box.setStyle("-fx-background-color: -rx-" + token + ";");
        return box;
    }

    private static Region referenceProbe(String paint) {
        Region region = new Region();
        region.setStyle("-fx-background-color: " + paint + ";");
        return region;
    }

    /** A real control root: the compat colors live in the control user-agent stylesheet. */
    private static Region probeFx(String var) {
        RXBox box = new RXBox();
        box.setStyle("-fx-background-color: " + var + ";");
        return box;
    }

    private static List<String> rxControlsResolutionFailures(List<String> messages) {
        List<String> out = new ArrayList<>();
        for (String message : messages) {
            boolean failure = message.contains("while converting value for")
                    || message.contains("while resolving lookups for")
                    || message.contains("Could not resolve");
            if (failure && message.contains("rx-controls.css")) {
                out.add(message);
            }
        }
        return out;
    }

    private static List<String> captureCss(Runnable fxBody) throws Exception {
        CollectingHandler handler = new CollectingHandler();
        handler.setLevel(Level.ALL);
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            runOnFx(fxBody);
        } finally {
            root.removeHandler(handler);
        }
        return handler.messages;
    }

    private static final class CollectingHandler extends Handler {
        private final List<String> messages = new CopyOnWriteArrayList<>();

        @Override
        public void publish(LogRecord record) {
            if (record != null && record.getMessage() != null) {
                messages.add(record.getMessage());
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    private static Color fillRegionColor(RXFillButton button) {
        Node region = button.lookup(".fill-region");
        return region instanceof Region ? background((Region) region) : null;
    }

    private static Color background(Region region) {
        if (region.getBackground() == null || region.getBackground().getFills().isEmpty()) {
            return null;
        }
        Paint fill = region.getBackground().getFills().get(0).getFill();
        return fill instanceof Color ? (Color) fill : null;
    }

    /** Control roots of the token rule; {@code scopeClass} null selects the unscoped baseline rule. */
    private static Set<String> tokenRuleRoots(String css, String scopeClass) {
        // Strip comments, then locate the rule the token layer DEFINES (the one
        // whose body assigns -rx-primary) and harvest its class selectors. Matches
        // the position-independent approach used by RxControlsThemeBaselineTest.
        String stripped = css.replaceAll("(?s)/\\*.*?\\*/", " ");
        String selectorText = null;
        int from = 0;
        while (true) {
            int open = stripped.indexOf('{', from);
            if (open < 0) {
                break;
            }
            int close = stripped.indexOf('}', open);
            if (close < 0) {
                break;
            }
            if (stripped.substring(open + 1, close).contains("-rx-primary:")) {
                int prevClose = stripped.lastIndexOf('}', open);
                String text = stripped.substring(prevClose < 0 ? 0 : prevClose + 1, open);
                boolean scoped = text.contains(".rx-theme-");
                if (scopeClass == null ? !scoped : text.contains("." + scopeClass)) {
                    selectorText = text;
                    break;
                }
            }
            from = close + 1;
        }
        assertNotNull(selectorText, "token rule not found for scope " + scopeClass);
        Set<String> selectors = new TreeSet<>();
        Matcher matcher = ROOT_SELECTOR_PATTERN.matcher(selectorText);
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!name.startsWith("rx-theme-")) {
                selectors.add(name);
            }
        }
        return selectors;
    }

    private static String readResource(String path) {
        try (InputStream in = RXAtlantaFXThemeBridgeTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " not found on classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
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
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof AssertionError) {
            throw (AssertionError) error;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
