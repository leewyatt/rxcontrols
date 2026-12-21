package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXSnackbarEvent;
import io.github.leewyatt.rxcontrols.RXSnackbarHost.DismissReason;
import javafx.application.Platform;
import javafx.event.EventType;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless tests for the snackbar bar's content structure and interactive
 * dismissals: the action button (handler-then-dismiss contract, including a
 * throwing handler), the focusable close button (mouse and keyboard), the
 * persistent-bar close guard rendering an unrequested icon, per-request
 * show / hide of graphic / action / close, and custom content keeping
 * host-managed action / close alongside. Ripple, hover and pressed visuals are
 * real-device checks.
 */
public class RXSnackbarBarContentTest {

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

    // ==================== Action ====================

    @Test
    public void actionRunsHandlerThenDismissesWithActionReason() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            List<String> order = new ArrayList<>();
            host.addEventHandler(RXSnackbarEvent.DISMISSED, event -> order.add("dismissed:" + event.getReason()));
            host.show(RXSnackbarRequest.builder("saved")
                    .action("Undo", () -> order.add("handler"))
                    .build());
            RXButton action = (RXButton) host.lookup(".action-button");
            assertNotNull(action, "the action renders as an RXButton");
            assertEquals("Undo", action.getText());
            action.fire();
            assertEquals(List.of("handler", "dismissed:ACTION"), order,
                    "the handler runs before the bar dismisses");
            assertFalse(host.isShowing());
        });
    }

    @Test
    public void throwingActionHandlerStillDismissesAndPropagates() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            List<DismissReason> reasons = new ArrayList<>();
            host.show(RXSnackbarRequest.builder("boom")
                    .action("Explode", () -> {
                        throw new IllegalStateException("handler failure");
                    })
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            RXButton action = (RXButton) host.lookup(".action-button");
            assertThrows(IllegalStateException.class, action::fire,
                    "the handler exception propagates, not swallowed");
            assertEquals(List.of(DismissReason.ACTION), reasons, "the bar still dismisses exactly once");
            assertFalse(host.isShowing());
        });
    }

    @Test
    public void barWithoutActionRendersNoButton() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("plain").build());
            assertNull(host.lookup(".action-button"), "no action, no button node");
        });
    }

    @Test
    public void hasTrailingPseudoClassTracksActionAndCloseButton() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("plain").build());
            Node bar = host.lookup(".snackbar");
            assertFalse(hasPseudoClass(bar, "has-trailing"), "a text-only bar keeps symmetric insets");

            host.clear();
            host.show(RXSnackbarRequest.builder("undoable").action("Undo", () -> {
            }).build());
            assertTrue(hasPseudoClass(bar, "has-trailing"), "an action is a trailing control");

            host.clear();
            host.show(RXSnackbarRequest.builder("closable").closeButtonVisible(true).build());
            assertTrue(hasPseudoClass(bar, "has-trailing"), "a close button is a trailing control");

            host.clear();
            host.show(RXSnackbarRequest.builder("plain again").build());
            assertFalse(hasPseudoClass(bar, "has-trailing"), "the state clears on a text-only bar");
        });
    }

    private static boolean hasPseudoClass(Node node, String name) {
        return node.getPseudoClassStates().stream()
                .anyMatch(pseudoClass -> name.equals(pseudoClass.getPseudoClassName()));
    }

    // ==================== Close button ====================

    @Test
    public void closeButtonClickDismissesWithCloseButtonReason() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            List<DismissReason> reasons = new ArrayList<>();
            host.show(RXSnackbarRequest.builder("closable").closeButtonVisible(true)
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            // The button handles keys and the mouse once it has its skin.
            host.applyCss();
            Node close = host.lookup(".close-button");
            assertNotNull(close, "closeButtonVisible renders the close node");
            close.fireEvent(mouse(MouseEvent.MOUSE_PRESSED));
            assertTrue(reasons.isEmpty(), "a press only arms the button");
            close.fireEvent(mouse(MouseEvent.MOUSE_RELEASED));
            assertEquals(List.of(DismissReason.CLOSE_BUTTON), reasons);
            assertFalse(host.isShowing());
        });
    }

    // Space presses it as any JavaFX button: armed on press, fired on release (Enter
    // too, except on macOS). Assistive technology presses it with its FIRE action.
    @Test
    public void closeButtonIsKeyboardAndAssistiveTechnologyActivatable() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            List<DismissReason> reasons = new ArrayList<>();
            host.show(RXSnackbarRequest.builder("closable").closeButtonVisible(true)
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            // The button handles keys and the mouse once it has its skin.
            host.applyCss();
            Node close = host.lookup(".close-button");
            assertTrue(close.isFocusTraversable(), "the close button is a Tab stop");
            assertEquals(AccessibleRole.BUTTON, close.getAccessibleRole());
            close.fireEvent(key(KeyEvent.KEY_PRESSED, KeyCode.SPACE));
            assertTrue(reasons.isEmpty(), "a press only arms the button");
            close.fireEvent(key(KeyEvent.KEY_RELEASED, KeyCode.SPACE));
            assertEquals(List.of(DismissReason.CLOSE_BUTTON), reasons);

            reasons.clear();
            host.show(RXSnackbarRequest.builder("again").closeButtonVisible(true)
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            host.lookup(".close-button").executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(DismissReason.CLOSE_BUTTON), reasons);
        });
    }

    // Lying in a row of the bar, a button with no text would be as tall as a line of
    // text; the stylesheet keeps it round, at a size that follows the font.
    @Test
    public void closeButtonIsAsTallAsItIsWide() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("closable").closeButtonVisible(true).build());
            host.applyCss();
            host.layout();
            Button close = (Button) host.lookup(".close-button");
            // 2.166667em: 26 px at a 12 px font, up to the pixel snapping of the layout.
            double size = 2.166667 * close.getFont().getSize();
            assertEquals(close.getWidth(), close.getHeight(), 0.01);
            assertEquals(size, close.getWidth(), 1.0);
        });
    }

    @Test
    public void persistentBarWithoutAffordanceRendersForcedCloseButton() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            RXSnackbarRequest persistent = RXSnackbarRequest.builder("stuck")
                    .duration(Duration.INDEFINITE).build();
            host.show(persistent);
            assertNotNull(host.lookup(".close-button"),
                    "a persistent bar with no action gets a forced close button");
            assertFalse(persistent.isCloseButtonVisible(), "the request value is never rewritten");
        });
    }

    @Test
    public void ordinaryBarRendersNoCloseButton() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("plain").build());
            assertNull(host.lookup(".close-button"),
                    "a bar inheriting the 4s default is not persistent; no forced icon");
        });
    }

    // ==================== Graphic & custom content ====================

    @Test
    public void graphicRendersBeforeMessage() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            Label graphic = new Label("!");
            host.show(RXSnackbarRequest.builder("with graphic").graphic(graphic).build());
            assertSame(host, ancestorHost(graphic), "the graphic is mounted in the bar");
            Label message = (Label) host.lookup(".message");
            assertNotNull(message);
            assertEquals("with graphic", message.getText());
        });
    }

    @Test
    public void customContentReplacesMessageAreaButKeepsHostManagedDismissals() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            Label custom = new Label("custom body");
            List<DismissReason> reasons = new ArrayList<>();
            host.show(RXSnackbarRequest.builder("ignored")
                    .content(custom)
                    .action("OK", () -> {
                    })
                    .closeButtonVisible(true)
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            assertSame(host, ancestorHost(custom), "custom content is mounted");
            assertNull(host.lookup(".message"), "the default message area is replaced");
            assertNotNull(host.lookup(".close-button"), "close stays host-managed around custom content");
            RXButton action = (RXButton) host.lookup(".action-button");
            assertNotNull(action, "the action stays host-managed around custom content");
            action.fire();
            assertEquals(List.of(DismissReason.ACTION), reasons);
        });
    }

    @Test
    public void hostEmptySpaceIsClickThrough() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("bottom-left bar").build());
            assertFalse(host.isPickOnBounds(),
                    "a scene-filling host must not pick on bounds (Region defaults it to true)");
            // Node.contains honors pickOnBounds=false and falls back to geometry;
            // the host paints no background, so its empty space never picks and a
            // click there reaches the scene content beneath.
            assertFalse(host.contains(host.getWidth() - 5.0, 5.0),
                    "empty overlay space clicks through");
        });
    }

    @Test
    public void barShadowRingDoesNotSwallowClicks() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            host.show(RXSnackbarRequest.builder("shadowed").build());
            StackPane root = (StackPane) host.getScene().getRoot();
            root.resize(400.0, 300.0);
            root.applyCss();
            root.layout();

            Node bar = host.lookup(".snackbar");
            assertTrue(bar.getLayoutBounds().getWidth() > 0, "the bar is laid out");
            assertFalse(bar.isPickOnBounds(),
                    "the bar picks by geometry, not by its shadow-inflated bounds");
            assertTrue(bar.contains(bar.getLayoutBounds().getWidth() / 2,
                    bar.getLayoutBounds().getHeight() / 2), "the bar body still catches clicks");
            assertFalse(bar.contains(-4.0, -4.0),
                    "the shadow ring clicks through to the content beneath");
        });
    }

    @Test
    public void escapeInsideBarDismisses() throws Exception {
        runOnFx(() -> {
            RXSnackbarHost host = skinnedHost();
            List<DismissReason> reasons = new ArrayList<>();
            host.show(RXSnackbarRequest.builder("esc").closeButtonVisible(true)
                    .dismissHandler((request, reason) -> reasons.add(reason))
                    .build());
            // ESC bubbling from a focused descendant (the close button) reaches the bar.
            host.lookup(".close-button").fireEvent(key(KeyEvent.KEY_PRESSED, KeyCode.ESCAPE));
            assertEquals(List.of(DismissReason.PROGRAMMATIC), reasons);
        });
    }

    // ==================== Helpers ====================

    private static RXSnackbarHost skinnedHost() {
        RXSnackbarHost host = new RXSnackbarHost();
        host.setAnimated(false);
        StackPane root = new StackPane(host);
        new Scene(root, 400.0, 300.0);
        host.applyCss();
        if (host.getSkin() == null) {
            throw new AssertionError("skin was not created");
        }
        return host;
    }

    private static RXSnackbarHost ancestorHost(Node node) {
        Node current = node;
        while (current != null && !(current instanceof RXSnackbarHost)) {
            current = current.getParent();
        }
        return (RXSnackbarHost) current;
    }

    private static MouseEvent mouse(EventType<MouseEvent> type) {
        return new MouseEvent(type, 0, 0, 0, 0,
                MouseButton.PRIMARY, 1, false, false, false, false, true, false, false,
                false, false, false, null);
    }

    private static KeyEvent key(EventType<KeyEvent> type, KeyCode code) {
        return new KeyEvent(type, "", "", code, false, false, false, false);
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
        if (error instanceof Exception exception) {
            throw exception;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
