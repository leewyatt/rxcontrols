package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the accessibility behavior of {@link RXDrawerPane}: the DIALOG
 * role, focus moving into a modal drawer on open and restoring on close, a
 * non-modal drawer not stealing focus, and the modal focus trap. Focus
 * <em>ownership</em> ({@code Scene.getFocusOwner()}) is tracked by
 * {@code requestFocus()} without a shown window, so these run against a plain
 * {@code Scene}.
 */
public class RXDrawerA11yTest {

    private static final double WIDTH = 400.0;
    private static final double HEIGHT = 300.0;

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
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    @Test
    public void accessibleRoleIsDialog() throws Exception {
        runOnFx(() -> assertEquals(AccessibleRole.DIALOG, new RXDrawerPane().getAccessibleRole()));
    }

    @Test
    public void modalOpenMovesFocusToFirstFocusable() throws Exception {
        onScene(pane -> {
            TextField field = new TextField();
            pane.setDrawerContent(field);
            relayout(pane);

            pane.show();
            assertSame(field, pane.getScene().getFocusOwner(),
                    "focus moved to the first focusable in the drawer");
        });
    }

    @Test
    public void modalCloseRestoresFocus() throws Exception {
        onScene(pane -> {
            Button trigger = new Button("open");
            pane.setContent(trigger);
            pane.setDrawerContent(new TextField());
            relayout(pane);
            trigger.requestFocus();
            assertSame(trigger, pane.getScene().getFocusOwner(), "focus starts on the content button");

            pane.show();
            assertSame(pane.getDrawerContent(), pane.getScene().getFocusOwner(), "focus entered the drawer");

            pane.close();
            assertSame(trigger, pane.getScene().getFocusOwner(), "focus restored to the content button");
        });
    }

    @Test
    public void replacingTheModalEditorDoesNotChangeTheReturnTarget() throws Exception {
        onScene(pane -> {
            Button opener = new Button("open");
            pane.setContent(opener);
            pane.setDrawerContent(new TextField());
            relayout(pane);
            opener.requestFocus();
            pane.show();
            TextField editor = new TextField();
            pane.setDrawerContent(new VBox(editor));
            assertSame(editor, pane.getScene().getFocusOwner());
            pane.setDrawerContent(null);
            assertSame(pane.lookup(".drawer-wrapper"), pane.getScene().getFocusOwner());
            pane.close();
            assertSame(opener, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void enablingTheBackdropProtectsTheContentAndReleasingItRespectsNewFocus() throws Exception {
        onScene(pane -> {
            Button opener = new Button("open");
            Button other = new Button("other");
            pane.setContent(new VBox(opener, other));
            pane.setDrawerContent(new TextField());
            pane.setBackdropVisible(false);
            relayout(pane);
            opener.requestFocus();
            pane.show();
            pane.setBackdropVisible(true);
            assertSame(pane.getDrawerContent(), pane.getScene().getFocusOwner());
            pane.setBackdropVisible(false);
            other.requestFocus();
            pane.close();
            assertSame(other, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void clearingTheFormBeforeCloseStillReturnsFocusToTheOpener() throws Exception {
        onScene(pane -> {
            Button opener = new Button("Open");
            VBox form = new VBox(new TextField());
            pane.setContent(opener);
            pane.setDrawerContent(form);
            relayout(pane);
            opener.requestFocus();
            pane.show();
            form.getChildren().clear();
            pane.close();
            assertSame(opener, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void clearingTheFormOnHidingKeepsFocusInTheSlidingDrawer() throws Exception {
        onScene(pane -> {
            VBox form = new VBox(new TextField());
            pane.setContent(new Button("Page"));
            pane.setDrawerContent(form);
            relayout(pane);
            pane.show();
            pane.setOnHiding(event -> form.getChildren().clear());
            pane.setAnimated(true);
            pane.close();
            assertTrue(pane.lookup(".rx-backdrop").isVisible());
            assertSame(pane.lookup(".drawer-wrapper"), pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void enablingTheBackdropBeforeInitialTraversalOrAfterARefreshTakesFocus() throws Exception {
        onScene(pane -> {
            Button opener = new Button("Open");
            VBox page = new VBox(opener);
            pane.setContent(page);
            pane.setDrawerContent(new TextField());
            pane.setBackdropVisible(false);
            relayout(pane);
            pane.show();
            Scene scene = pane.getScene();
            assertNull(scene.getFocusOwner());
            pane.setBackdropVisible(true);
            assertSame(pane.getDrawerContent(), scene.getFocusOwner());

            pane.setBackdropVisible(false);
            opener.requestFocus();
            page.getChildren().clear();
            pane.setBackdropVisible(true);
            assertSame(pane.getDrawerContent(), scene.getFocusOwner());
        });
    }

    @Test
    public void aPreviewInTheDrawerReturnsFocusButOneOutsideKeepsIt() throws Exception {
        onScene(pane -> {
            Button opener = new Button("Open");
            TextField page = new TextField();
            TextField editor = new TextField();
            pane.setContent(new VBox(opener, new SubScene(new VBox(page), 200, 100)));
            pane.setDrawerContent(new SubScene(new VBox(editor), 200, 100));
            relayout(pane);
            opener.requestFocus();
            pane.show();
            editor.requestFocus();
            assertSame(editor, pane.getScene().getFocusOwner());
            pane.close();
            assertSame(opener, pane.getScene().getFocusOwner());

            pane.show();
            pane.setBackdropVisible(false);
            page.requestFocus();
            pane.close();
            assertSame(page, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void enablingTheBackdropAndReplacingAPreviewRespectEmbeddedFocus() throws Exception {
        onScene(pane -> {
            TextField page = new TextField();
            TextField preview = new TextField();
            pane.setContent(new SubScene(new VBox(page), 200, 100));
            pane.setDrawerContent(new SubScene(new VBox(preview), 200, 100));
            pane.setBackdropVisible(false);
            relayout(pane);
            pane.show();
            page.requestFocus();
            pane.setBackdropVisible(true);
            assertSame(pane.lookup(".drawer-wrapper"), pane.getScene().getFocusOwner());
            preview.requestFocus();
            TextField editor = new TextField();
            pane.setDrawerContent(editor);
            assertSame(editor, pane.getScene().getFocusOwner());
            pane.close();
            assertSame(page, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void reverseTabWaitsForTheOpeningBackdropToReleaseThePage() throws Exception {
        onScene(pane -> {
            TextField editor = new TextField();
            pane.setContent(new TextField());
            pane.setDrawerContent(editor);
            pane.setAnimated(true);
            relayout(pane);
            pane.show();
            pane.setBackdropVisible(false);
            assertFalse(pane.lookup(".rx-backdrop").isMouseTransparent());
            pressAtFocusOwner(pane.getScene(), KeyCode.TAB, true, false);
            assertSame(editor, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void submittingAndThenClearingTheFormKeepsFocusInTheSlidingDrawer() throws Exception {
        onScene(pane -> {
            TextField editor = new TextField();
            VBox form = new VBox(editor);
            pane.setContent(new Button("Page"));
            pane.setDrawerContent(form);
            relayout(pane);
            pane.show();
            pane.setAnimated(true);
            editor.setOnAction(event -> {
                pane.close();
                form.getChildren().clear();
            });
            editor.fireEvent(new ActionEvent());
            assertFalse(pane.isShowing());
            assertTrue(pane.lookup(".rx-backdrop").isVisible());
            assertSame(pane.lookup(".drawer-wrapper"), pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void reverseTabCannotLeaveTheDrawerWhileItsBackdropIsClosing() throws Exception {
        onScene(pane -> {
            TextField field = new TextField();
            pane.setContent(new Button("background"));
            pane.setDrawerContent(field);
            relayout(pane);
            pane.show();
            pane.setAnimated(true);
            pane.close();
            assertFalse(pane.isShowing());
            assertTrue(pane.lookup(".rx-backdrop").isVisible());
            pressAtFocusOwner(pane.getScene(), KeyCode.TAB, true, false);
            assertSame(field, pane.getScene().getFocusOwner());
        });
    }

    @Test
    public void closedDrawerSubtreeIsHiddenAndCannotTakeFocus() throws Exception {
        onScene(pane -> {
            Button trigger = new Button("open");
            TextField field = new TextField();
            pane.setContent(trigger);
            pane.setDrawerContent(field);
            relayout(pane);
            Region drawer = (Region) pane.lookup(".drawer-wrapper");
            assertNotNull(drawer);
            assertFalse(drawer.isVisible(), "closed drawer subtree is hidden");
            assertTrue(drawer.isMouseTransparent(), "closed drawer subtree does not catch mouse input");

            trigger.requestFocus();
            field.requestFocus();
            assertSame(trigger, pane.getScene().getFocusOwner(),
                    "closed drawer content cannot become focus owner");
        });
    }

    @Test
    public void nonModalOpenDoesNotStealFocus() throws Exception {
        onScene(pane -> {
            pane.setBackdropVisible(false);
            Button trigger = new Button("open");
            pane.setContent(trigger);
            pane.setDrawerContent(new TextField());
            relayout(pane);
            trigger.requestFocus();

            pane.show();
            assertSame(trigger, pane.getScene().getFocusOwner(), "non-modal drawer does not steal focus");
        });
    }

    @Test
    public void tabFromTheContentGoesIntoANonModalDrawerPastItsWrapper() throws Exception {
        onScene(pane -> {
            pane.setBackdropVisible(false);
            Button trigger = new Button("open");
            Button inside = new Button("inside");
            pane.setContent(trigger);
            pane.setDrawerContent(new VBox(inside));
            relayout(pane);
            pane.show();
            relayout(pane);
            trigger.requestFocus();

            Event.fireEvent(trigger, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                    false, false, false, false));
            assertSame(inside, pane.getScene().getFocusOwner(),
                    "Tab goes straight to the first control in the drawer");
        });
    }

    @Test
    public void modalTabTrapKeepsFocusInsideDrawer() throws Exception {
        onScene(pane -> {
            pane.setDrawerContent(new VBox(new TextField(), new TextField()));
            relayout(pane);
            pane.show();
            Region drawer = (Region) pane.lookup(".drawer-wrapper");
            assertNotNull(drawer);

            // Tab repeatedly; focus must cycle and never escape the drawer subtree.
            for (int i = 0; i < 6; i++) {
                pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                        false, false, false, false));
                assertTrue(isDescendant(pane.getScene().getFocusOwner(), drawer),
                        "focus stayed within the drawer after Tab #" + i);
            }
        });
    }

    @Test
    public void modalTabTrapWrapsForwardAndBackwardInOrder() throws Exception {
        onScene(pane -> {
            TextField first = new TextField();
            TextField second = new TextField();
            pane.setDrawerContent(new VBox(first, second));
            relayout(pane);

            pane.show();
            assertSame(first, pane.getScene().getFocusOwner(), "open focuses the first field");

            fireTab(pane, false);
            assertSame(second, pane.getScene().getFocusOwner(), "Tab advances");
            fireTab(pane, false);
            assertSame(first, pane.getScene().getFocusOwner(), "Tab wraps forward");
            fireTab(pane, true);
            assertSame(second, pane.getScene().getFocusOwner(), "Shift+Tab wraps backward");
            fireTab(pane, true);
            assertSame(first, pane.getScene().getFocusOwner(), "Shift+Tab moves backward");
        });
    }

    @Test
    public void modalTabTrapLeavesCtrlTabToATabPane() throws Exception {
        onScene(pane -> {
            TabPane tabs = new TabPane(new Tab("One", new Label("one")), new Tab("Two", new Label("two")));
            pane.setDrawerContent(new VBox(tabs, new TextField()));
            relayout(pane);
            pane.show();
            relayout(pane);
            tabs.requestFocus();

            Event.fireEvent(tabs, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                    false, true, false, false));
            assertEquals(1, tabs.getSelectionModel().getSelectedIndex(), "Ctrl+Tab switches the tab");
            assertSame(tabs, pane.getScene().getFocusOwner(), "Ctrl+Tab does not move focus");
        });
    }

    @Test
    public void modalCtrlShiftTabInATextAreaStaysInTheDrawer() throws Exception {
        onScene(pane -> {
            AtomicInteger pageFires = new AtomicInteger();
            Button page = new Button("page");
            page.setOnAction(e -> pageFires.incrementAndGet());
            TextArea notes = new TextArea();
            pane.setContent(page);
            pane.setDrawerContent(new VBox(notes, new Button("Save")));
            relayout(pane);
            pane.show();
            relayout(pane);
            Region drawer = (Region) pane.lookup(".drawer-wrapper");
            notes.requestFocus();

            pressAtFocusOwner(pane.getScene(), KeyCode.TAB, true, true);
            assertTrue(isDescendant(pane.getScene().getFocusOwner(), drawer),
                    "Ctrl+Shift+Tab in a text area keeps focus in the drawer");

            pressAtFocusOwner(pane.getScene(), KeyCode.SPACE, false, false);
            assertEquals(0, pageFires.get(), "the button behind the backdrop is not fired");
        });
    }

    @Test
    public void modalTabRequestsFocusOnceWhenAFieldTakesItBack() throws Exception {
        // A required field that takes focus back when left empty sees one Tab as one attempt to leave.
        onScene(pane -> {
            TextField name = new TextField();
            TextField city = new TextField();
            Button save = new Button("Save");
            pane.setContent(new Button("page"));
            pane.setDrawerContent(new VBox(name, city, save));
            relayout(pane);
            pane.show();
            relayout(pane);
            Scene scene = pane.getScene();
            AtomicInteger validations = new AtomicInteger();
            AtomicInteger saveFocused = new AtomicInteger();
            scene.focusOwnerProperty().addListener((obs, oldOwner, newOwner) -> {
                if (newOwner == save) {
                    saveFocused.incrementAndGet();
                }
                if (oldOwner == name && newOwner != name && name.getText().isEmpty()) {
                    validations.incrementAndGet();
                    name.requestFocus();
                }
            });
            name.requestFocus();

            pressAtFocusOwner(scene, KeyCode.TAB, false, false);
            assertEquals(1, validations.get(), "one Tab leaves the empty field once");
            assertEquals(0, saveFocused.get(), "the trap does not try the controls further on");
            assertSame(name, scene.getFocusOwner(), "the field keeps the focus it took back");
        });
    }

    @Test
    public void modalTabMovesPastAnEditableSpinner() throws Exception {
        // An editable Spinner's editor is a separate focus traversable node that hands focus back to the Spinner.
        onScene(pane -> {
            Spinner<Integer> spinner = new Spinner<>(0, 10, 5);
            spinner.setEditable(true);
            Button save = new Button("Save");
            pane.setContent(new Button("page"));
            pane.setDrawerContent(new VBox(spinner, save));
            relayout(pane);
            pane.show();
            relayout(pane);
            spinner.requestFocus();

            pressAtFocusOwner(pane.getScene(), KeyCode.TAB, false, false);
            assertSame(save, pane.getScene().getFocusOwner(), "Tab moves from the spinner to Save");

            pressAtFocusOwner(pane.getScene(), KeyCode.TAB, true, false);
            assertSame(spinner, pane.getScene().getFocusOwner(), "Shift+Tab moves from Save back to the spinner");
        });
    }

    @Test
    public void modalOpenFallsBackToDrawerPaneWhenNoFocusableChild() throws Exception {
        onScene(pane -> {
            pane.setDrawerContent(new Region());
            relayout(pane);
            Region drawer = (Region) pane.lookup(".drawer-wrapper");
            assertNotNull(drawer);

            pane.show();
            assertSame(drawer, pane.getScene().getFocusOwner(),
                    "drawer panel is the last-resort focus target");
            fireTab(pane, false);
            assertSame(drawer, pane.getScene().getFocusOwner(),
                    "empty focus cycle keeps focus on the fallback target");
        });
    }

    // ==================== Helpers ====================

    private static void onScene(Consumer<RXDrawerPane> body) throws Exception {
        runOnFx(() -> {
            RXDrawerPane pane = new RXDrawerPane();
            pane.setAnimated(false);
            new Scene(pane, WIDTH, HEIGHT);
            body.accept(pane);
        });
    }

    private static void relayout(RXDrawerPane pane) {
        pane.applyCss();
        pane.layout();
    }

    private static boolean isDescendant(Node node, Parent ancestor) {
        Node current = node;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static void fireTab(RXDrawerPane pane, boolean shiftDown) {
        pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                shiftDown, false, false, false));
    }

    // Fired as system input: the press at the focus owner, the release at whatever owns focus after it.
    private static void pressAtFocusOwner(Scene scene, KeyCode code, boolean shift, boolean control) {
        Event.fireEvent(scene.getFocusOwner(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                shift, control, false, false));
        Event.fireEvent(scene.getFocusOwner(), new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code,
                shift, control, false, false));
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
