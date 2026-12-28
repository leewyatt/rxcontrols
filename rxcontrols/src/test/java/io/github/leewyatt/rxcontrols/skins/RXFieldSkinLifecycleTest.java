package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXDecimalField;
import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXTextField;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FX integration tests for {@link RXFieldBaseSkin} and its subclasses, covering
 * the construct → populate slots → skin-replacement → dispose lifecycle. These
 * lock in the shared {@link RXSkinDisposer} cleanup: side-node wrappers are
 * released on dispose, skin replacement re-parents side nodes without leaking,
 * and the password skin tears down its extra resources cleanly.
 */
public class RXFieldSkinLifecycleTest {

    private static final PseudoClass HAS_LEADING = PseudoClass.getPseudoClass("has-leading");
    private static final PseudoClass FLOATED = PseudoClass.getPseudoClass("floated");

    /**
     * Starts the JavaFX toolkit before constructing skins.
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

    /**
     * Verifies the base skin wraps both side nodes and releases them on
     * dispose (the disposer's wrapper-release task runs).
     */
    @Test
    public void disposeReleasesSideNodeWrappers() {
        runOnFx(() -> {
            RXTextField field = new RXTextField();
            Label left = new Label("L");
            Label right = new Label("R");
            field.setLeading(left);
            field.setTrailing(right);

            RXTextFieldSkin skin = new RXTextFieldSkin(field);
            field.setSkin(skin);

            assertInstanceOf(StackPane.class, left.getParent());
            assertTrue(((StackPane) left.getParent()).getStyleClass().contains("leading-slot"));
            assertInstanceOf(StackPane.class, right.getParent());
            assertTrue(((StackPane) right.getParent()).getStyleClass().contains("trailing-slot"));

            skin.dispose();

            // releaseSlot cleared the slots, detaching the user nodes.
            assertNull(left.getParent());
            assertNull(right.getParent());
        });
    }

    /**
     * Verifies replacing the skin re-parents an existing side node into the new
     * skin's wrapper, and that the slot setters still work afterwards. This is
     * the path the base skin's wrapper-release task exists to protect.
     */
    @Test
    public void skinReplacementReparentsSideNode() {
        runOnFx(() -> {
            RXTextField field = new RXTextField();
            Label left = new Label("L");
            field.setLeading(left);

            field.setSkin(new RXTextFieldSkin(field));
            assertNotNull(left.getParent());
            Node oldWrapper = left.getParent();

            // JFX17's Control.skin setter SHORT-CIRCUITS a replacement of the
            // same skin class (the new instance is neither installed nor
            // disposed), so the swap must use a distinct class to be real.
            field.setSkin(new RXTextFieldSkin(field) { });
            assertInstanceOf(StackPane.class, left.getParent(),
                    "the side node must be re-parented into the new skin's wrapper");
            assertNotSame(oldWrapper, left.getParent(),
                    "a real swap must build a new wrapper");
            long wrapperCount = field.getChildrenUnmodifiable().stream()
                    .filter(n -> n.getStyleClass().contains("leading-slot"))
                    .count();
            assertEquals(1, wrapperCount, "no ghost wrapper from the old skin may remain");

            Label replacement = new Label("L2");
            field.setLeading(replacement);
            assertNotNull(replacement.getParent());
            assertNull(left.getParent());
            // A leaked old-skin listener would resurrect a ghost wrapper here.
            long wrappersAfterSetLeft = field.getChildrenUnmodifiable().stream()
                    .filter(n -> n.getStyleClass().contains("leading-slot"))
                    .count();
            assertEquals(1, wrappersAfterSetLeft,
                    "old-skin listeners must stay dead after dispose");
        });
    }

    /**
     * Verifies a skin that is built but never installed leaves the side nodes in
     * the installed skin, also when a slot changes afterwards.
     */
    @Test
    public void uninstalledSkinLeavesSideNodesAlone() {
        runOnFx(() -> {
            RXTextField field = new RXTextField();
            Label left = new Label("L");
            Label right = new Label("R");
            field.setLeading(left);
            field.setTrailing(right);
            field.setSkin(new RXTextFieldSkin(field));
            Node leftWrapper = left.getParent();
            Node rightWrapper = right.getParent();

            // Same class as the installed skin: JFX17 ignores this setSkin.
            field.setSkin(new RXTextFieldSkin(field));
            assertSame(leftWrapper, left.getParent());
            assertSame(rightWrapper, right.getParent());

            field.setLeading(null);
            field.setLeading(left);
            assertEquals(1, field.getChildrenUnmodifiable().stream()
                    .filter(n -> n.getStyleClass().contains("leading-slot"))
                    .count());
        });
    }

    /**
     * Verifies an uninstalled Material skin leaves the user trailing node in the
     * installed skin's trailing box.
     */
    @Test
    public void uninstalledMaterialSkinLeavesSideNodesAlone() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            Label left = new Label("L");
            Label right = new Label("R");
            field.setLeading(left);
            field.setTrailing(right);
            field.setSkin(new RXMaterialTextFieldSkin(field));
            Node leftWrapper = left.getParent();
            Node rightBox = right.getParent();

            new RXMaterialTextFieldSkin(field);
            assertSame(leftWrapper, left.getParent());
            assertSame(rightBox, right.getParent());
        });
    }

    @Test
    public void swappingToAPlainSkinClearsTheSkinPseudoClasses() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("abc");
            field.setLeading(new Label("L"));
            field.setSkin(new RXMaterialTextFieldSkin(field));
            assertTrue(field.getPseudoClassStates().contains(HAS_LEADING), "precondition");
            assertTrue(field.getPseudoClassStates().contains(FLOATED), "precondition");

            field.setSkin(new TextFieldSkin(field));
            assertFalse(field.getPseudoClassStates().contains(HAS_LEADING),
                    "a plain skin must not inherit :has-leading");
            assertFalse(field.getPseudoClassStates().contains(FLOATED),
                    "a plain skin must not inherit :floated");
        });
    }

    @Test
    public void swappingToAnotherFieldSkinKeepsItsPseudoClasses() {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField("abc");
            field.setLeading(new Label("L"));
            field.setSkin(new RXMaterialTextFieldSkin(field));

            // The replacement is built before the old skin is disposed.
            field.setSkin(new RXMaterialTextFieldSkin(field) { });
            assertTrue(field.getPseudoClassStates().contains(HAS_LEADING),
                    "the old skin's dispose must not clear the replacement's :has-leading");
            assertTrue(field.getPseudoClassStates().contains(FLOATED),
                    "the old skin's dispose must not clear the replacement's :floated");
        });
    }

    /**
     * Pins the skin-level mask guard: before the dynamic display binding is
     * installed (the skin here is constructed but never attached), maskText
     * must never reveal plain text, even while revealPassword is true.
     */
    @Test
    public void maskTextNeverRevealsBeforeInstall() {
        runOnFx(() -> {
            RXMaterialPasswordField field = new RXMaterialPasswordField("secret");
            field.setRevealPassword(true);
            RXMaterialPasswordFieldSkin skin = new RXMaterialPasswordFieldSkin(field);
            assertEquals(String.valueOf(RXMaterialPasswordField.DEFAULT_ECHO_CHAR).repeat(6),
                    skin.maskText("secret"),
                    "an uninstalled skin must never reveal plain text");
        });
    }

    /**
     * Drives a real Material password skin into mask degradation (an injected
     * decoy makes the text-node discovery ambiguous) and pins the degradation
     * wiring: the reveal button is withdrawn and a click on it no longer flips
     * revealPassword.
     */
    @Test
    public void materialPasswordDegradationHidesRevealButtonAndGatesClicks() {
        runOnFx(() -> {
            RXMaterialPasswordField field = new RXMaterialPasswordField("secret");
            // Ghost SkinBase adds a decoy TextFieldSkin-lookalike (clipped pane
            // + bound-layoutX text) into the control's children, so the real
            // skin's discovery sees two candidates and fails closed.
            Pane decoy = new Pane();
            decoy.setClip(new Rectangle());
            Text decoyText = new Text();
            decoyText.layoutXProperty().bind(new SimpleDoubleProperty(0));
            decoy.getChildren().add(decoyText);
            new SkinBase<RXMaterialPasswordField>(field) {
                {
                    getChildren().add(decoy);
                }
            };

            RXMaterialPasswordFieldSkin skin = new RXMaterialPasswordFieldSkin(field);
            // An uninstalled skin composes nothing into the control, so take the
            // button from the skin itself.
            List<Node> affordances = skin.builtinTrailingAffordances();
            assertEquals(1, affordances.size(), "reveal button exists before the degraded attach");
            Node revealButton = affordances.get(0);

            field.setSkin(skin);

            assertNull(field.lookup(".builtin-reveal-button"),
                    "degradation must withdraw the reveal button");
            // The handler is still on the detached button node; firing it must
            // be a no-op because the dynamic binding never installed.
            Event.fireEvent(revealButton, click());
            assertFalse(field.isRevealPassword(),
                    "a click must not flip revealPassword while the mask cannot be lifted");
        });
    }

    private static MouseEvent click() {
        return new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
                MouseButton.PRIMARY, 1, false, false, false, false,
                true, false, false, false, false, true, null);
    }

    /**
     * Verifies the password skin's reveal toggle and disposal run cleanly. The
     * dynamic display binding and toggle listeners are now owned by the shared
     * disposer, so neither toggling nor disposing should throw.
     */
    @Test
    public void passwordFieldRevealLifecycleIsClean() {
        runOnFx(() -> {
            RXPasswordField field = new RXPasswordField("secret");
            field.setTrailing(new Label("eye"));

            RXPasswordFieldSkin skin = new RXPasswordFieldSkin(field);
            field.setSkin(skin);

            field.setRevealPassword(true);
            field.setRevealPassword(false);

            skin.dispose();
            // Toggling after dispose must not reach a dangling listener.
            field.setRevealPassword(true);
        });
    }

    /**
     * Verifies the Material password skin tears down its extra disposer-owned
     * resources cleanly: the shared {@code PasswordMaskSupport}, the reveal-button
     * handler, and the {@code revealButtonVisible} listener. Toggling reveal /
     * revealButtonVisible after dispose must not reach a dangling listener.
     */
    @Test
    public void materialPasswordRevealLifecycleIsClean() {
        runOnFx(() -> {
            RXMaterialPasswordField field = new RXMaterialPasswordField("secret");
            field.setLabelText("Password");

            RXMaterialPasswordFieldSkin skin = new RXMaterialPasswordFieldSkin(field);
            field.setSkin(skin);

            field.setRevealPassword(true);
            field.setRevealPassword(false);
            field.setRevealButtonVisible(false);
            field.setRevealButtonVisible(true);

            skin.dispose();
            // Toggling after dispose must not reach a dangling listener.
            field.setRevealPassword(true);
            field.setRevealButtonVisible(false);
        });
    }

    /**
     * Verifies a typed number field's real default skin is the plain
     * {@link RXTextFieldSkin} (there is no dedicated number skin — the commit
     * backstop lives on the control) and that it disposes cleanly.
     */
    @Test
    public void numberFieldUsesTextFieldSkinAndDisposeIsClean() {
        runOnFx(() -> {
            RXDecimalField field = new RXDecimalField();
            StackPane root = new StackPane(field);
            new Scene(root, 200, 100);
            root.applyCss();
            RXTextFieldSkin skin = assertInstanceOf(RXTextFieldSkin.class, field.getSkin(),
                    "typed number fields ride the plain RXTextFieldSkin as their default skin");
            skin.dispose();
        });
    }

    private void runOnFx(Runnable body) {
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
