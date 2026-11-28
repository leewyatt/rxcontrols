package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.RXPopover.CloseReason;
import io.github.leewyatt.rxcontrols.event.RXPopoverEvent;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.converter.DefaultStringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXPopover}: show preconditions, paired lifecycle events, anchor
 * switching, close reasons, the entrance pose and the card styles. Keys are fired
 * at the anchor scene's focus owner, where JavaFX hands system input to the
 * popup first; assertions read each scene's focus owner, never
 * {@code isFocused}, since a test window may not hold the system focus.
 */
public class RXPopoverTest {

    private Stage stage;
    private Scene ownerScene;
    private Button anchor;
    private Button other;
    private TextField ownerField;
    private final List<String> log = new ArrayList<>();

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
        Platform.setImplicitExit(false);
    }

    @AfterEach
    public void cleanup() throws InterruptedException {
        runOnFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Preconditions ====================

    @Test
    public void initiallyClosed() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = new RXPopover();
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            assertTrue(popover.getStyleClass().contains("rx-popover"));
        });
    }

    @Test
    public void nullUnshownOrDisabledAnchorOpensNothing() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(null);
            popover.show(new Button("detached"));
            showOwner();
            anchor.setDisable(true);
            popover.show(anchor);
            popover.toggle(anchor);
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            assertTrue(log.isEmpty(), "no event: " + log);
        });
    }

    @Test
    public void anchorInAHiddenWindowOpensNothing() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            Button button = new Button("hidden window");
            new Scene(new StackPane(button), 100, 60);
            popover.show(button);
            assertFalse(popover.isShowing());
            assertTrue(log.isEmpty(), "no event: " + log);
        });
    }

    // ==================== Showing state and events ====================

    @Test
    public void showAndHideFireOnePair() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new Label("text"));
            List<String> seen = new ArrayList<>();
            popover.setOnShown(e -> seen.add("shown " + popover.isShowing() + " " + (popover.getAnchor() == anchor)
                    + " " + (e.getAnchor() == anchor) + " " + e.getReason()));
            popover.setOnHidden(e -> seen.add("hidden " + popover.isShowing() + " " + popover.getAnchor()
                    + " " + (e.getAnchor() == anchor) + " " + e.getReason()));

            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertSame(anchor, popover.getAnchor());
            popover.hide();
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            popover.hide();
            assertEquals(List.of("shown true true true null", "hidden false null true PROGRAMMATIC"), seen);
        });
    }

    @Test
    public void toggleOpensThenCloses() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.toggle(anchor);
            assertTrue(popover.isShowing());
            popover.toggle(other);
            assertFalse(popover.isShowing(), "toggle closes whatever the anchor");
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    @Test
    public void showOnTheSameAnchorFiresNothing() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void showOnAnotherAnchorClosesThenOpens() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            popover.show(other);
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other"), log);
            popover.hide();
            assertEquals("HIDDEN other PROGRAMMATIC", log.get(log.size() - 1));
        });
    }

    // ==================== Close reasons ====================

    @Test
    public void escapeClosesAndIsConsumed() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            AtomicInteger leaked = countEscapes(ownerScene);
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
            assertEquals(0, leaked.get(), "the Escape that closed the popover reaches nothing behind it");
        });
    }

    @Test
    public void escapeUsedByTheContentDoesNotClose() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Button keeper = new Button("keeps Escape");
            keeper.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    e.consume();
                }
            });
            RXPopover popover = recorded(new RXPopover(new VBox(keeper)));
            popover.show(anchor);
            keeper.requestFocus();
            key(KeyCode.ESCAPE);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void pressOutsideClosesAndStillReachesTheTarget() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            AtomicInteger presses = new AtomicInteger();
            other.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> presses.incrementAndGet());
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            press(other);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OUTSIDE", log.get(log.size() - 1));
            assertEquals(1, presses.get(), "the closing press is not swallowed");
        });
    }

    @Test
    public void pressOnTheAnchorDoesNotClose() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            press(anchor);
            assertTrue(popover.isShowing());
        });
    }

    @Test
    public void anchorLeavingTheSceneClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            ((VBox) anchor.getParent()).getChildren().remove(anchor);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void hiddenAnchorOrAncestorClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            anchor.setVisible(false);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));

            anchor.setVisible(true);
            popover.show(anchor);
            anchor.getParent().setVisible(false);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void closingTheAnchorWindowClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            stage.hide();
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void disablingTheAnchorClosesAsProgrammatic() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            anchor.getParent().setDisable(true);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open PROGRAMMATIC", log.get(log.size() - 1));
        });
    }

    // ==================== Entrance ====================

    @Test
    public void entranceStartsSmallAndCloseRestoresTheCard() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.show(anchor);
            Region surface = surfaceOf(text);
            Scale scale = (Scale) surface.getTransforms().get(0);
            assertTrue(scale.getX() < 1.0, "the card starts below full size");
            assertTrue(surface.getOpacity() < 1.0, "the card starts faded");
            popover.hide();
            assertEquals(1.0, scale.getX());
            assertEquals(1.0, scale.getY());
            assertEquals(1.0, surface.getOpacity());
        });
    }

    @Test
    public void notAnimatedOpensAtTheFinalPose() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.setAnimated(false);
            popover.show(anchor);
            Region surface = surfaceOf(text);
            Scale scale = (Scale) surface.getTransforms().get(0);
            assertEquals(1.0, scale.getX());
            assertEquals(1.0, surface.getOpacity());
        });
    }

    // ==================== Focus and keys ====================

    @Test
    public void focusGoesToTheFirstFocusableNodeOnEveryOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Button disabled = new Button("disabled");
            disabled.setDisable(true);
            TextField invisible = new TextField();
            invisible.setVisible(false);
            Slider slider = new Slider();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(new Label("title"), disabled, invisible, slider, field));
            popover.show(anchor);
            assertSame(slider, popupFocusOwner(slider));
            field.requestFocus();
            popover.hide();
            popover.show(anchor);
            assertSame(slider, popupFocusOwner(slider), "every open starts at the first node");
        });
    }

    @Test
    public void focusRequestedInOnShownWins() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Slider slider = new Slider();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(slider, field));
            popover.setOnShown(e -> field.requestFocus());
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
        });
    }

    @Test
    public void keysTheContentDoesNotUseStayOutOfTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            anchor.requestFocus();
            Slider slider = new Slider();
            RXPopover popover = new RXPopover(new VBox(slider, new TextField()));
            popover.show(anchor);
            key(KeyCode.ENTER);
            key(KeyCode.SPACE);
            key(KeyCode.UP);
            key(KeyCode.A);
            assertTrue(popover.isShowing());
            assertTrue(log.isEmpty(), "nothing fired in the anchor window: " + log);
            assertSame(anchor, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void lettersDoNotLandInTheAnchorWindowTextField() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            popover.show(anchor);
            key(KeyCode.A);
            key(KeyCode.SPACE);
            assertEquals("", ownerField.getText());
        });
    }

    @Test
    public void tabCyclesInsideTheContent() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            anchor.requestFocus();
            Slider slider = new Slider();
            TextField field = new TextField();
            Button button = new Button("apply");
            RXPopover popover = new RXPopover(new VBox(slider, field, button));
            popover.show(anchor);
            key(KeyCode.TAB);
            assertSame(field, popupFocusOwner(slider));
            key(KeyCode.TAB);
            key(KeyCode.TAB);
            assertSame(slider, popupFocusOwner(slider), "Tab wraps around inside the popover");
            assertSame(anchor, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void registeredShortcutsStillRunAndOthersAreStopped() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.setText("hello");
            ownerField.requestFocus();
            ownerField.deselect();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            popover.show(anchor);
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.F5), () -> log.add("refresh"));
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.Q), () -> log.add("plain key"));
            shortcut(KeyCode.S);
            shortcut(KeyCode.A);
            key(KeyCode.F5);
            key(KeyCode.Q);
            assertEquals(List.of("save", "refresh"), log);
            assertEquals("", ownerField.getSelectedText(), "select-all did not reach the anchor window's field");
        });
    }

    @Test
    public void escapeAndHideReturnTheFocusButAnOutsidePressDoesNot() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            other.requestFocus();
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertSame(anchor, ownerScene.getFocusOwner(), "Escape returns the focus to the anchor");

            other.requestFocus();
            popover.show(anchor);
            popover.hide();
            assertSame(anchor, ownerScene.getFocusOwner(), "hide() returns the focus to the anchor");

            other.requestFocus();
            popover.show(anchor);
            press(ownerField);
            assertFalse(popover.isShowing());
            assertSame(ownerField, ownerScene.getFocusOwner(), "the focus stays where the press put it");
        });
    }

    @Test
    public void showingOnAnotherAnchorDoesNotReturnTheFocusToThePreviousOne() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            other.requestFocus();
            popover.show(anchor);
            popover.show(other);
            assertSame(other, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void textOnlyContentLeavesTheKeysToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            Label text = new Label("text");
            RXPopover popover = recorded(new RXPopover(text));
            popover.show(anchor);
            assertNull(text.getScene().getFocusOwner());
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
            key(KeyCode.ESCAPE);
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
            assertSame(ownerField, ownerScene.getFocusOwner(), "a popover that never held the focus returns none");
        });
    }

    @Test
    public void escapeInAFormattedFieldRevertsFirstThenCloses() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "abc"));
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
            key(KeyCode.X);
            assertFalse("abc".equals(field.getText()), "precondition: an edit to revert");
            key(KeyCode.ESCAPE);
            assertEquals("abc", field.getText());
            assertTrue(popover.isShowing(), "the first Escape only reverts the edit");
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
        });
    }

    // ==================== CSS ====================

    @Test
    public void cardIsDrawnByThePopoverWithoutUnresolvedTokens() throws Exception {
        AtomicReference<String> card = new AtomicReference<>();
        List<String> messages = captureCssMessages(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.show(anchor);
            card.set(describeCard(text));
            popover.hide();
        });
        assertEquals("shell null / surface shadow / container 2 fills", card.get());
        assertTrue(unresolved(messages).isEmpty(), "unresolved: " + unresolved(messages));
    }

    @Test
    public void atlantaFXCardResolvesItsTokens() throws Exception {
        AtomicReference<String> card = new AtomicReference<>();
        AtomicReference<Color> fill = new AtomicReference<>();
        List<String> messages;
        try {
            messages = captureCssMessages(() -> {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                createOwner();
                RXAtlantaFXThemeBridge.install(ownerScene);
                stage.show();
                ownerScene.getRoot().applyCss();
                ownerScene.getRoot().layout();
                Label text = new Label("text");
                RXPopover popover = new RXPopover(text);
                popover.show(anchor);
                card.set(describeCard(text));
                Region container = (Region) text.getParent();
                fill.set((Color) container.getBackground().getFills().get(1).getFill());
                popover.hide();
            });
        } finally {
            runOnFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
        }
        assertEquals("shell null / surface shadow / container 2 fills", card.get());
        assertEquals(Color.web("#ffffff"), fill.get(), "the card surface resolves on a light AtlantaFX host");
        assertTrue(unresolved(messages).isEmpty(), "unresolved: " + unresolved(messages));
    }

    // ==================== Helpers ====================

    private void showOwner() {
        createOwner();
        stage.show();
        ownerScene.getRoot().applyCss();
        ownerScene.getRoot().layout();
    }

    private void createOwner() {
        anchor = new Button("open");
        anchor.setId("open");
        other = new Button("other");
        other.setId("other");
        ownerField = new TextField();
        ownerField.setId("ownerField");
        Button ok = new Button("ok");
        ok.setDefaultButton(true);
        ok.setOnAction(e -> log.add("default"));
        anchor.setOnAction(e -> log.add("trigger"));
        VBox root = new VBox(8, anchor, other, ownerField, ok);
        root.setPadding(new Insets(20));
        stage = new Stage();
        ownerScene = new Scene(root, 320, 240);
        ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                () -> log.add("save"));
        stage.setScene(ownerScene);
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setX(screen.getMinX() + 80);
        stage.setY(screen.getMinY() + 80);
    }

    private RXPopover recorded(RXPopover popover) {
        popover.setOnShown(e -> log.add("SHOWN " + idOf(e.getAnchor())));
        popover.setOnHidden(e -> log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason()));
        return popover;
    }

    private static String idOf(Node node) {
        return node == null ? "null" : node.getId();
    }

    private static Region surfaceOf(Node content) {
        return (Region) content.getParent().getParent();
    }

    private static String describeCard(Node content) {
        Region container = (Region) content.getParent();
        Region surface = (Region) container.getParent();
        Region shell = (Region) surface.getParent();
        return "shell " + (shell.getBackground() == null && shell.getEffect() == null ? "null" : "drawn")
                + " / surface " + (surface.getEffect() != null ? "shadow" : "no shadow")
                + " / container " + (container.getBackground() == null ? 0
                : container.getBackground().getFills().size()) + " fills";
    }

    private static AtomicInteger countEscapes(Scene scene) {
        AtomicInteger count = new AtomicInteger();
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                count.incrementAndGet();
            }
        });
        return count;
    }

    private static Node popupFocusOwner(Node content) {
        return content.getScene().getFocusOwner();
    }

    // Fires a key the way a focused window's scene dispatches system input: at
    // its focus owner, or at the scene when there is none. Press, typed, release.
    private void key(KeyCode code) {
        String text = textOf(code);
        deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, code, false);
        if (!text.isEmpty()) {
            deliver(KeyEvent.KEY_TYPED, text, "", KeyCode.UNDEFINED, false);
        }
        deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, code, false);
    }

    private void shortcut(KeyCode code) {
        String text = textOf(code);
        deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, code, true);
        deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, code, true);
    }

    private static String textOf(KeyCode code) {
        switch (code) {
            case SPACE:
                return " ";
            case ENTER:
                return "\r";
            case TAB:
                return "\t";
            default:
                return code.isLetterKey() ? code.getChar().toLowerCase(Locale.ROOT) : "";
        }
    }

    private void deliver(EventType<KeyEvent> type, String character, String text, KeyCode code, boolean shortcut) {
        boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
        Node focusOwner = ownerScene.getFocusOwner();
        EventTarget target = focusOwner != null && focusOwner.getScene() == ownerScene ? focusOwner : ownerScene;
        Event.fireEvent(target, new KeyEvent(type, character, text, code, false, shortcut && !mac, false,
                shortcut && mac));
    }

    private static void press(Node node) {
        Bounds local = node.getBoundsInLocal();
        Point2D scene = node.localToScene(local.getCenterX(), local.getCenterY());
        Point2D screen = node.localToScreen(local.getCenterX(), local.getCenterY());
        mouse(node, MouseEvent.MOUSE_PRESSED, scene, screen, true);
        mouse(node, MouseEvent.MOUSE_RELEASED, scene, screen, false);
        mouse(node, MouseEvent.MOUSE_CLICKED, scene, screen, false);
    }

    private static void mouse(Node node, EventType<MouseEvent> type, Point2D scene, Point2D screen, boolean down) {
        Event.fireEvent(node, new MouseEvent(type, scene.getX(), scene.getY(), screen.getX(), screen.getY(),
                MouseButton.PRIMARY, 1, false, false, false, false, down, false, false,
                false, false, true, null));
    }

    private static List<String> unresolved(List<String> messages) {
        return messages.stream()
                .filter(m -> m.contains("Could not resolve") || m.contains("while converting value for")
                        || m.contains("while resolving lookups for"))
                .filter(m -> m.contains("rx-") || m.contains("rx-controls.css"))
                .collect(Collectors.toList());
    }

    private static List<String> captureCssMessages(Runnable fxBody) throws InterruptedException {
        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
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
        };
        handler.setLevel(Level.ALL);
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            runOnFx(fxBody);
        } finally {
            root.removeHandler(handler);
        }
        return messages;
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
