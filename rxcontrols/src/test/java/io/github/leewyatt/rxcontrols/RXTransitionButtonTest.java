package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionContext;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import io.github.leewyatt.rxcontrols.skins.RXTransitionButtonSkin;
import io.github.leewyatt.rxcontrols.utils.RXOS;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Paint;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the RXTransitionButton control API, the trigger-driven face state
 * machine, the hand-wired button behavior, and skin lifecycle.
 */
public class RXTransitionButtonTest {

    private static final boolean MAC = RXOS.isMacOS();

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
        // Hiding the last test stage must not shut the toolkit down.
        Platform.setImplicitExit(false);
    }

    // ==================== Control API ====================

    @Test
    public void defaultsAndCssMetadataMatchContract() {
        RXTransitionButton button = new RXTransitionButton("Hi");

        assertTrue(button.getStyleClass().contains("rx-transition-button"));
        assertTrue(button.getStyleClass().contains("button"));
        assertNull(button.getAlternateContent());
        assertInstanceOf(AnimSlide.class, button.getAnimation());
        assertEquals(RXAnimatedButton.DEFAULT_ANIMATION_TRIGGER, button.getAnimationTrigger());
        assertEquals(RXAnimatedButton.DEFAULT_ANIMATION_DURATION, button.getAnimationDuration());
        assertFalse(button.isTransitioning());
        assertTrue(button.isFocusTraversable());

        boolean triggerStyleable = false;
        boolean durationStyleable = false;
        boolean hoverOverlayStyleable = false;
        for (CssMetaData<?, ?> metaData : button.getCssMetaData()) {
            if ("-rx-animation-trigger".equals(metaData.getProperty())) {
                triggerStyleable = true;
            }
            if ("-rx-animation-duration".equals(metaData.getProperty())) {
                durationStyleable = true;
            }
            if ("-rx-ripple-state-overlay-enabled".equals(metaData.getProperty())) {
                hoverOverlayStyleable = true;
            }
            assertFalse("-rx-translation-dir".equals(metaData.getProperty()));
        }
        assertTrue(triggerStyleable);
        assertTrue(durationStyleable);
        assertTrue(hoverOverlayStyleable);
    }

    @Test
    public void userAgentDisablesHoverOverlayAndAuthorCssCanEnableIt() {
        RXTransitionButton button = new RXTransitionButton("Hi");
        StackPane root = new StackPane(button);
        new Scene(root);

        root.applyCss();

        assertFalse(button.isStateOverlayEnabled());

        button.setStyle("-rx-ripple-state-overlay-enabled: true;");
        root.applyCss();

        assertTrue(button.isStateOverlayEnabled());
    }

    @Test
    public void userAgentHoverOverlaySuppressionReachesRippleLayer() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));

        try {
            RippleLayer layer = (RippleLayer) button.getChildrenUnmodifiable().get(0);

            button.fireEvent(mouseEntered(button));

            assertEquals(0.0, layer.getOverlayTargetOpacity(), 1.0e-12);
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void frontLabelMirrorsLabeledApiWithoutMnemonics() {
        RXTransitionButton button = laidOutButton("Front", null);
        button.setMnemonicParsing(true);

        try {
            Label front = frontLabel(button);
            assertEquals("Front", front.getText());
            assertFalse(front.isMnemonicParsing());

            button.setText("Changed");
            assertEquals("Changed", front.getText());

            Label icon = new Label("icon");
            button.setGraphic(icon);
            assertSame(icon, front.getGraphic());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void labelPaddingWidensTheFrontFaceLikeAButton() {
        RXTransitionButton button = new RXTransitionButton("Label");
        Button plain = new Button("Label");
        StackPane root = new StackPane(new HBox(button, plain));
        new Scene(root, 400.0, 200.0);
        root.applyCss();
        double before = button.prefWidth(-1);
        double plainBefore = plain.prefWidth(-1);

        try {
            button.setStyle("-fx-label-padding: 0 20 0 20;");
            plain.setStyle("-fx-label-padding: 0 20 0 20;");
            root.applyCss();

            assertEquals(40.0, plain.prefWidth(-1) - plainBefore, 0.5);
            assertEquals(40.0, button.prefWidth(-1) - before, 0.5);
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void alternateLabelKeepsThemeTextFillOnFocus() {
        Label alternate = new Label("Alt");
        RXTransitionButton button = laidOutButton("Front", alternate);

        try {
            Paint resting = alternate.getTextFill();
            button.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
            button.getParent().applyCss();

            assertEquals(resting, alternate.getTextFill());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void disabledFrontFaceIsNotDimmedTwice() {
        RXTransitionButton button = laidOutButton("Front", null);

        try {
            button.setDisable(true);
            button.getParent().applyCss();

            assertEquals(1.0, frontLabel(button).getOpacity());
        } finally {
            button.getSkin().dispose();
        }
    }

    // ==================== Face State Machine (PRESSED trigger) ====================

    @Test
    public void pressedTriggerSwapsFacesAndPlaysBackOnDisarm() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);

        try {
            button.arm();
            assertEquals(1, recording.contexts.size());
            assertEquals(TransitionDirection.FORWARD, recording.contexts.get(0).getDirection());
            assertTrue(button.isTransitioning());

            button.disarm();
            assertEquals(1, recording.jumpToEndCalls);
            assertEquals(2, recording.contexts.size());
            assertEquals(TransitionDirection.BACKWARD, recording.contexts.get(1).getDirection());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void triggerWithoutAlternateContentKeepsTheFrontFace() {
        RXTransitionButton button = laidOutButton("Front", null);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);

        try {
            button.arm();
            assertEquals(0, recording.contexts.size());
            assertFalse(button.isTransitioning());
            assertSame(frontLabel(button), visibleFaceContent(button));

            button.disarm();
            assertEquals(0, recording.contexts.size());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void clearingShownAlternateContentReturnsToTheFrontFace() {
        Label alternate = new Label("Back");
        RXTransitionButton button = laidOutButton("Front", alternate);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setAnimation(null);
        button.arm();
        assertSame(alternate, visibleFaceContent(button));

        try {
            button.setAlternateContent(null);

            assertSame(frontLabel(button), visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void alternateContentSetWhileTriggeredIsShown() {
        RXTransitionButton button = laidOutButton("Front", null);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setAnimation(null);
        button.arm();
        Label alternate = new Label("Back");

        try {
            button.setAlternateContent(alternate);

            assertSame(alternate, visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void clearingAlternateContentDuringATransitionEndsOnTheFrontFace() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.arm();
        assertTrue(button.isTransitioning());

        try {
            button.setAlternateContent(null);

            assertFalse(button.isTransitioning());
            assertSame(frontLabel(button), visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void triggerChangedWhenAnInterruptedTransitionEndsIsTheFaceShown() {
        Label alternate = new Label("Back");
        RXTransitionButton button = laidOutButton("Front", alternate);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setAnimation(new RecordingAnimation(Duration.seconds(30.0)));
        button.arm();
        boolean[] armed = {true};
        button.transitioningProperty().addListener((observable, was, is) -> {
            if (armed[0] && !is) {
                armed[0] = false;
                button.arm();
            }
        });

        try {
            button.disarm();

            assertTrue(button.isArmed());
            assertSame(alternate, visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void skinRemovedWhenAnInterruptedTransitionEndsLeavesNoAnimationRunning()
            throws InterruptedException {
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        List<Throwable> errors = new ArrayList<>();
        runOnFx(() -> {
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler saved = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((t, e) -> errors.add(e));
            try {
                RXTransitionButton button = laidOutButton("Front", new Label("Back"));
                button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
                button.setAnimation(recording);
                button.arm();
                button.transitioningProperty().addListener((observable, was, is) -> {
                    if (!is) {
                        button.setSkin(null);
                    }
                });

                button.disarm();

                for (Animation animation : recording.animations) {
                    assertEquals(Animation.Status.STOPPED, animation.getStatus());
                }
            } finally {
                recording.animations.forEach(Animation::stop);
                thread.setUncaughtExceptionHandler(saved);
            }
        });
        assertEquals(List.of(), errors);
    }

    @Test
    public void durationContractMatchesAnimatedButtonBase() {
        // null duration falls back to the default and still animates
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.setAnimationDuration(null);

        try {
            button.arm();
            assertEquals(1, recording.contexts.size());
            assertEquals(RXAnimatedButton.DEFAULT_ANIMATION_DURATION,
                    recording.contexts.get(0).getDuration());
        } finally {
            button.getSkin().dispose();
        }

        // ZERO disables the animation: direct cut
        button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.setAnimationDuration(Duration.ZERO);

        try {
            button.arm();
            assertEquals(0, recording.contexts.size());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void directCutToAlternateFaceSeatsContentNotBlank() {
        // A direct-cut face switch (here forced by a ZERO duration) targets the
        // alternate page, which is off-stage until the first switch. The cut
        // must re-seat it: cutting to a detached page would render the button
        // blank instead of showing the alternate face.
        Label alternate = new Label("Back");
        RXTransitionButton button = laidOutButton("Front", alternate);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setAnimationDuration(Duration.ZERO);

        try {
            button.arm();
            assertFalse(button.isTransitioning());
            assertSame(alternate, visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void sizesToHiddenFaceWithoutFlip() {
        // Regression: the hidden alternate face must be styled (and therefore
        // measured) before any hover/flip. The inline -fx-pref-width only takes
        // effect once CSS is applied to a node in a scene, so a detached
        // alternate page would measure narrow and the button would render
        // narrow until the first flip attached it. With both faces always
        // attached, the wider hidden face drives the preferred width up front.
        Label alternate = new Label("Back");
        alternate.setStyle("-fx-pref-width: 300px;");
        RXTransitionButton button = laidOutButton("Hi", alternate);

        try {
            assertFalse(button.isHover());
            assertTrue(button.prefWidth(-1) >= 300.0,
                    "button should size to the wider hidden face, was " + button.prefWidth(-1));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void wrapTextHeightFollowsWidthHint() {
        // Regression: RXTransitionButton inherits Labeled.getContentBias() ==
        // HORIZONTAL when wrapText is true, so a parent measures it with
        // prefHeight(realWidth). The skin must forward that width hint to the
        // faces; otherwise the wrapText label is measured single-line and the
        // multi-line text is clipped. Comparing two prefHeight calls is
        // font-independent: a narrow width forces more wrapping, hence a
        // taller preferred height than a very wide width.
        RXTransitionButton button =
                laidOutButton("The quick brown fox jumps over the lazy dog", null);
        button.setWrapText(true);

        try {
            double narrowHeight = button.prefHeight(60.0);
            double wideHeight = button.prefHeight(10000.0);
            assertTrue(narrowHeight > wideHeight,
                    "narrow width should wrap taller (" + narrowHeight
                            + ") than wide width (" + wideHeight + ")");
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void alternateFaceContentBiasIsAdvertisedAndForwarded() {
        // The button's own text does not wrap (wrapText false), so
        // Labeled.getContentBias() is null; the alternate face is a wrapText
        // multi-word label whose bias is HORIZONTAL. The control must merge the
        // two faces and advertise HORIZONTAL, or a parent would never query
        // height-from-width and the wrapped alternate face would be clipped.
        Label alternate = new Label("The quick brown fox jumps over the lazy dog");
        alternate.setWrapText(true);
        RXTransitionButton button = laidOutButton("Hi", alternate);

        try {
            assertFalse(button.isWrapText());
            assertEquals(Orientation.HORIZONTAL, button.getContentBias());

            double narrowHeight = button.prefHeight(60.0);
            double wideHeight = button.prefHeight(10000.0);
            assertTrue(narrowHeight > wideHeight,
                    "alternate wrapped face should make narrow width taller ("
                            + narrowHeight + ") than wide width (" + wideHeight + ")");
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void playAnimationRoundTripsWithTriggerNone() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.NONE);
        RecordingAnimation recording = new RecordingAnimation(Duration.ZERO);
        button.setAnimation(recording);

        try {
            button.playAnimation();

            // Synchronously completing legs: forward then converge back
            assertEquals(2, recording.contexts.size());
            assertEquals(TransitionDirection.FORWARD, recording.contexts.get(0).getDirection());
            assertEquals(TransitionDirection.BACKWARD, recording.contexts.get(1).getDirection());
            assertFalse(button.isTransitioning());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void playAnimationReturnLegKeepsAlternateFaceVisible() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.NONE);
        button.setAnimation(new RecordingAnimation(Duration.ZERO));
        RecordingAnimation slow = new RecordingAnimation(Duration.seconds(30.0));
        button.transitioningProperty().addListener((observable, was, is) -> {
            if (!is) {
                button.setAnimation(slow);
            }
        });

        try {
            button.playAnimation();

            assertEquals(1, slow.contexts.size());
            assertTrue(button.isTransitioning());
            assertTrue(slow.contexts.get(0).getCurrentPage().isVisible());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void playAnimationHasNoEffectWhenDisabled() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.NONE);
        RecordingAnimation recording = new RecordingAnimation(Duration.ZERO);
        button.setAnimation(recording);
        button.setDisable(true);

        try {
            button.playAnimation();
            assertEquals(0, recording.contexts.size());
        } finally {
            button.getSkin().dispose();
        }
    }

    // ==================== Button Behavior ====================

    @Test
    public void mousePressArmsAndReleaseFires() {
        RXTransitionButton button = laidOutButton("Front", null);
        AtomicInteger fired = new AtomicInteger();
        button.setOnAction(event -> fired.incrementAndGet());

        try {
            Event.fireEvent(button, mouseEvent(MouseEvent.MOUSE_PRESSED));
            assertTrue(button.isArmed());

            Event.fireEvent(button, mouseEvent(MouseEvent.MOUSE_RELEASED));
            assertFalse(button.isArmed());
            assertEquals(1, fired.get());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void spaceArmsAndFiresOnRelease() {
        RXTransitionButton button = laidOutButton("Front", null);
        AtomicInteger fired = new AtomicInteger();
        button.setOnAction(event -> fired.incrementAndGet());

        try {
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_PRESSED, KeyCode.SPACE));
            assertTrue(button.isArmed());

            Event.fireEvent(button, keyEvent(KeyEvent.KEY_RELEASED, KeyCode.SPACE));
            assertFalse(button.isArmed());
            assertEquals(1, fired.get());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void enterActivatesOnlyOnNonMacPlatforms() {
        RXTransitionButton button = laidOutButton("Front", null);
        AtomicInteger fired = new AtomicInteger();
        button.setOnAction(event -> fired.incrementAndGet());

        try {
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_PRESSED, KeyCode.ENTER));
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_RELEASED, KeyCode.ENTER));
            assertEquals(MAC ? 0 : 1, fired.get());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void spaceConsumptionBlocksSceneAccelerators() {
        // Behavioral assertion: event dispatch works on copies, so the
        // original event's consumed flag is not reliable. If the skin
        // consumes SPACE, a SPACE scene accelerator must never run.
        RXTransitionButton button = new RXTransitionButton("Front");
        StackPane root = new StackPane(button);
        Scene scene = new Scene(root, 200.0, 100.0);
        root.applyCss();
        root.layout();

        AtomicInteger fired = new AtomicInteger();
        AtomicInteger acceleratorRuns = new AtomicInteger();
        button.setOnAction(event -> fired.incrementAndGet());
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.SPACE),
                acceleratorRuns::incrementAndGet);

        try {
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_PRESSED, KeyCode.SPACE));
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_RELEASED, KeyCode.SPACE));

            assertEquals(1, fired.get());
            assertEquals(0, acceleratorRuns.get());
        } finally {
            button.getSkin().dispose();
        }
    }

    // The default-button accelerator only fires for a button in a showing
    // window, so the two accelerator tests below need a real stage.
    @Test
    public void enterOnFocusedButtonExcludesDefaultButton() throws InterruptedException {
        runOnFx(() -> {
            RXTransitionButton focused = new RXTransitionButton("Focused");
            RXTransitionButton defaultButton = new RXTransitionButton("Default");
            defaultButton.setDefaultButton(true);
            StackPane root = new StackPane();
            root.getChildren().addAll(focused, defaultButton);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 200.0, 100.0));
            stage.show();

            AtomicInteger focusedFired = new AtomicInteger();
            AtomicInteger defaultFired = new AtomicInteger();
            focused.setOnAction(event -> focusedFired.incrementAndGet());
            defaultButton.setOnAction(event -> defaultFired.incrementAndGet());

            try {
                Event.fireEvent(focused, keyEvent(KeyEvent.KEY_PRESSED, KeyCode.ENTER));
                Event.fireEvent(focused, keyEvent(KeyEvent.KEY_RELEASED, KeyCode.ENTER));

                if (MAC) {
                    // ENTER is not an activation key on Mac: the event bubbles to
                    // the scene accelerators and fires the default button once
                    // (accelerators match KEY_PRESSED only).
                    assertEquals(0, focusedFired.get());
                    assertEquals(1, defaultFired.get());
                } else {
                    // The focused button consumes ENTER, so only it fires.
                    assertEquals(1, focusedFired.get());
                    assertEquals(0, defaultFired.get());
                }
            } finally {
                focused.getSkin().dispose();
                defaultButton.getSkin().dispose();
                stage.hide();
            }
        });
    }

    @Test
    public void modifiedActivationKeyIsLeftToSceneAccelerators() {
        RXTransitionButton button = laidOutButton("Front", null);
        AtomicInteger fired = new AtomicInteger();
        AtomicInteger acceleratorRuns = new AtomicInteger();
        button.setOnAction(event -> fired.incrementAndGet());
        button.getScene().getAccelerators().put(
                new KeyCodeCombination(KeyCode.SPACE, KeyCombination.CONTROL_DOWN),
                acceleratorRuns::incrementAndGet);
        AtomicInteger releasesBubbled = new AtomicInteger();
        button.getParent().addEventHandler(KeyEvent.KEY_RELEASED, event -> releasesBubbled.incrementAndGet());

        try {
            Event.fireEvent(button, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.SPACE,
                    false, true, false, false));
            assertFalse(button.isArmed());
            Event.fireEvent(button, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.SPACE,
                    false, true, false, false));

            assertEquals(0, fired.get());
            assertEquals(1, acceleratorRuns.get());
            assertEquals(1, releasesBubbled.get(), "the modified release stays unconsumed");

            // A plain press followed by a modified release still activates.
            Event.fireEvent(button, keyEvent(KeyEvent.KEY_PRESSED, KeyCode.SPACE));
            Event.fireEvent(button, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.SPACE,
                    false, true, false, false));
            assertEquals(1, fired.get());
            assertEquals(1, releasesBubbled.get(), "the release that ends the press is consumed");
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void defaultAcceleratorSkipsButtonInsideHiddenAncestor() throws InterruptedException {
        runOnFx(() -> {
            RXTransitionButton button = new RXTransitionButton("Front");
            AtomicInteger fired = new AtomicInteger();
            button.setOnAction(event -> fired.incrementAndGet());
            button.setDefaultButton(true);
            Scene scene = new Scene(new StackPane(button), 200.0, 100.0);
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();

            try {
                scene.getRoot().setVisible(false);
                scene.getAccelerators().get(new KeyCodeCombination(KeyCode.ENTER)).run();
                assertEquals(0, fired.get());

                scene.getRoot().setVisible(true);
                scene.getAccelerators().get(new KeyCodeCombination(KeyCode.ENTER)).run();
                assertEquals(1, fired.get());
            } finally {
                button.getSkin().dispose();
                stage.hide();
            }
        });
    }

    @Test
    public void replacementSkinKeepsItsNodes() {
        RXTransitionButton button = laidOutButton("Front", null);

        // A skin of the installed class is ignored by setSkin, hence the subclass.
        button.setSkin(new RXTransitionButtonSkin(button) {
        });

        try {
            assertEquals(2, button.getChildrenUnmodifiable().size());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void ignoredSkinOfTheInstalledClassAddsNothing() {
        Label alternate = new Label("Back");
        RXTransitionButton button = laidOutButton("Front", alternate);
        button.setDefaultButton(true);
        Scene scene = button.getScene();
        Parent alternatePage = alternate.getParent();

        RXTransitionButtonSkin ignored = new RXTransitionButtonSkin(button);
        button.setSkin(ignored);

        assertNotSame(ignored, button.getSkin());
        assertEquals(2, button.getChildrenUnmodifiable().size());
        assertSame(alternatePage, alternate.getParent());
        assertEquals(1, button.lookupAll(".front-caption").size());

        button.setSkin(null);

        assertFalse(scene.getAccelerators().containsKey(new KeyCodeCombination(KeyCode.ENTER)));
    }

    @Test
    public void ignoredSkinOfTheInstalledClassCanBeCollected() throws InterruptedException {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));

        WeakReference<RXTransitionButtonSkin> ignored = installIgnoredSkin(button);

        try {
            for (int i = 0; i < 50 && ignored.get() != null; i++) {
                System.gc();
                Thread.sleep(10L);
            }
            assertNull(ignored.get(), "an ignored skin must not stay reachable from the button");
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void disposingASkinThatWasNeverInstalledLeavesTheButtonAlone() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.setDefaultButton(true);
        KeyCodeCombination enter = new KeyCodeCombination(KeyCode.ENTER);
        Runnable accelerator = button.getScene().getAccelerators().get(enter);

        new RXTransitionButtonSkin(button).dispose();

        try {
            assertEquals(0, recording.disposeCalls);
            assertSame(accelerator, button.getScene().getAccelerators().get(enter));
            assertEquals(2, button.getChildrenUnmodifiable().size());
            button.arm();
            assertTrue(button.isTransitioning());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void skinInstalledWhileTriggeredShowsTheAlternateFace() {
        Label alternate = new Label("Back");
        RXTransitionButton button = new RXTransitionButton("Front");
        button.setAlternateContent(alternate);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.arm();

        layOut(button);

        try {
            assertSame(alternate, visibleFaceContent(button));
            assertEquals(0, recording.contexts.size());
            assertFalse(button.isTransitioning());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void replacementSkinInstalledWhileTriggeredKeepsTheAlternateFace() {
        Label alternate = new Label("Back");
        RXTransitionButton button = laidOutButton("Front", alternate);
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setAnimation(null);
        button.arm();
        assertSame(alternate, visibleFaceContent(button));

        // A skin of the installed class is ignored by setSkin, hence the subclass.
        button.setSkin(new RXTransitionButtonSkin(button) {
        });

        try {
            assertSame(alternate, visibleFaceContent(button));
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void removingTheSkinReleasesAlternateContentAndGraphic() {
        Label alternate = new Label("Back");
        Label icon = new Label("icon");
        RXTransitionButton button = new RXTransitionButton("Front", icon);
        button.setAlternateContent(alternate);
        layOut(button);
        assertSame(frontLabel(button), icon.getParent());

        button.setSkin(null);

        assertNull(alternate.getParent());
        assertNull(icon.getParent());
    }

    @Test
    public void replacementSkinTakesTheGraphicOver() {
        Label icon = new Label("icon");
        RXTransitionButton button = new RXTransitionButton("Front", icon);
        layOut(button);

        // A skin of the installed class is ignored by setSkin, hence the subclass.
        button.setSkin(new RXTransitionButtonSkin(button) {
        });
        layOut(button);

        try {
            assertSame(frontLabel(button), icon.getParent());
            assertTrue(icon.getParent().isVisible());
            assertSame(icon, frontLabel(button).getGraphic());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void mouseEventsStayWithTheButtonLikeAButton() {
        RXTransitionButton button = laidOutButton("Front", null);
        List<MouseEvent> received = new ArrayList<>();
        button.getParent().addEventHandler(MouseEvent.MOUSE_CLICKED, received::add);

        try {
            Event.fireEvent(button, new MouseEvent(MouseEvent.MOUSE_CLICKED, 1.0, 1.0, 1.0, 1.0,
                    MouseButton.PRIMARY, 1, false, false, false, false, false, false, false,
                    false, false, true, new PickResult(button, 1.0, 1.0)));

            assertEquals(0, received.size());
        } finally {
            button.getSkin().dispose();
        }
    }

    @Test
    public void playRippleStartsARipple() {
        RXTransitionButton button = laidOutButton("Front", null);

        try {
            RippleLayer layer = (RippleLayer) button.getChildrenUnmodifiable().get(0);
            int before = layer.getChildrenUnmodifiable().size();

            button.playRipple();

            assertTrue(layer.getChildrenUnmodifiable().size() > before);
        } finally {
            button.getSkin().dispose();
        }
    }

    // Focus-loss disarm (SPACE held, then focus moves away) cannot be unit
    // tested in this headless harness: Node.focused reflects
    // "focus owner AND window focused", and without a focused window it never
    // becomes true, so the skin's focus listener cannot fire. Covered by
    // manual showcase verification.

    @Test
    public void defaultAndCancelButtonsRegisterSceneAccelerators() {
        RXTransitionButton button = new RXTransitionButton("Front");
        StackPane root = new StackPane(button);
        Scene scene = new Scene(root, 200.0, 100.0);
        root.applyCss();
        root.layout();

        try {
            KeyCodeCombination enter = new KeyCodeCombination(KeyCode.ENTER);
            KeyCodeCombination escape = new KeyCodeCombination(KeyCode.ESCAPE);

            button.setDefaultButton(true);
            assertTrue(scene.getAccelerators().containsKey(enter));
            button.setCancelButton(true);
            assertTrue(scene.getAccelerators().containsKey(escape));

            button.setDefaultButton(false);
            assertFalse(scene.getAccelerators().containsKey(enter));

            button.getSkin().dispose();
            assertFalse(scene.getAccelerators().containsKey(escape));
        } finally {
            if (button.getSkin() != null) {
                button.getSkin().dispose();
            }
        }
    }

    // ==================== Dispose ====================

    @Test
    public void disposeReleasesAnimationAndListeners() {
        RXTransitionButton button = laidOutButton("Front", new Label("Back"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        RecordingAnimation recording = new RecordingAnimation(Duration.seconds(30.0));
        button.setAnimation(recording);
        button.arm();
        assertEquals(1, recording.contexts.size());

        button.getSkin().dispose();

        assertEquals(1, recording.disposeCalls);
        assertFalse(button.isTransitioning());
        button.disarm();
        assertEquals(1, recording.contexts.size());
    }

    // ==================== Helpers ====================

    private static RXTransitionButton laidOutButton(String text, Node alternateContent) {
        RXTransitionButton button = new RXTransitionButton(text);
        button.setAlternateContent(alternateContent);
        layOut(button);
        return button;
    }

    // Lays the button out in its own scene, or again in the scene it is in.
    private static void layOut(RXTransitionButton button) {
        StackPane root = button.getParent() instanceof StackPane parent ? parent : new StackPane(button);
        if (root.getScene() == null) {
            new Scene(root, 200.0, 100.0);
        }
        root.resize(200.0, 100.0);
        root.applyCss();
        root.layout();
    }

    private static WeakReference<RXTransitionButtonSkin> installIgnoredSkin(RXTransitionButton button) {
        RXTransitionButtonSkin skin = new RXTransitionButtonSkin(button);
        button.setSkin(skin);
        assertNotSame(skin, button.getSkin());
        return new WeakReference<>(skin);
    }

    private static Label frontLabel(RXTransitionButton button) {
        return assertInstanceOf(Label.class,
                ((StackPane) button.lookup(".page")).getChildren().get(0));
    }

    private static Node visibleFaceContent(RXTransitionButton button) {
        StackPane content = assertInstanceOf(StackPane.class, button.lookup(".pages"));
        for (Node node : content.getChildren()) {
            if (node.isVisible() && node.getStyleClass().contains("page")) {
                StackPane page = assertInstanceOf(StackPane.class, node);
                return page.getChildren().isEmpty() ? null : page.getChildren().get(0);
            }
        }
        return null;
    }

    private static void runOnFx(Runnable body) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX thread did not run the test body");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }

    private static MouseEvent mouseEvent(javafx.event.EventType<MouseEvent> type) {
        return new MouseEvent(type, 0.0, 0.0, 0.0, 0.0, MouseButton.PRIMARY, 1,
                false, false, false, false,
                true, false, false,
                false, false, false, null);
    }

    private static MouseEvent mouseEntered(Node target) {
        return new MouseEvent(MouseEvent.MOUSE_ENTERED,
                10.0, 10.0, 10.0, 10.0,
                MouseButton.NONE, 0,
                false, false, false, false,
                false, false, false,
                false, false, true,
                new PickResult(target, 10.0, 10.0));
    }

    private static KeyEvent keyEvent(javafx.event.EventType<KeyEvent> type, KeyCode code) {
        return new KeyEvent(type, "", "", code, false, false, false, false);
    }

    // ==================== Recording animation ====================

    private static class RecordingAnimation implements PageAnimation {

        final List<TransitionContext> contexts = new ArrayList<>();
        final List<Animation> animations = new ArrayList<>();
        int jumpToEndCalls;
        int disposeCalls;

        private final Duration playDuration;
        private Animation running;
        private Runnable finishAction;

        RecordingAnimation(Duration playDuration) {
            this.playDuration = playDuration;
        }

        @Override
        public Animation getAnimation(TransitionContext context) {
            contexts.add(context);
            Node outgoing = context.getCurrentPage();
            Node incoming = context.getNextPage();
            incoming.setVisible(true);

            Runnable finish = () -> {
                if (outgoing != null) {
                    outgoing.setVisible(false);
                }
                incoming.setVisible(true);
            };
            finishAction = finish;

            PauseTransition pause = new PauseTransition(playDuration);
            pause.setOnFinished(event -> finish.run());
            running = pause;
            animations.add(pause);
            return pause;
        }

        @Override
        public void jumpToEnd() {
            jumpToEndCalls++;
            if (running != null) {
                running.stop();
                running = null;
            }
            if (finishAction != null) {
                finishAction.run();
                finishAction = null;
            }
        }

        @Override
        public void clearEffects(TransitionContext context) {
        }

        @Override
        public void dispose() {
            disposeCalls++;
            if (running != null) {
                running.stop();
                running = null;
            }
        }
    }
}
