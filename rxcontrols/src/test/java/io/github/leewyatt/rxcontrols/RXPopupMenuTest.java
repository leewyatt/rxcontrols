package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPopupMenu.CloseReason;
import io.github.leewyatt.rxcontrols.event.RXMenuEvent;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Rectangle2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXPopupMenu}: the showing state machine, lifecycle callbacks,
 * the detached-owner / empty-menu guards, close-then-fire activation, the veto,
 * the precise {@link CloseReason} paths, and the menu's minimum width. Pure
 * state-machine cases run without a shown window; cases
 * that need a real popup window are tagged {@code "ui"}.
 */
public class RXPopupMenuTest {

    private Stage stage;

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

    // ==================== State machine (no shown window) ====================

    @Test
    public void initiallyNotShowing() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            assertNotNull(menu.showingProperty());
            assertFalse(menu.isShowing());
        });
    }

    @Test
    public void detachedAnchorIsNoOpAndFiresNothing() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            menu.getItems().add(RXMenuItem.of("A"));
            AtomicInteger showing = new AtomicInteger();
            menu.setOnShowing(e -> showing.incrementAndGet());
            // Guard (a): an anchor with no scene must be a no-op — not showing and no
            // onShowing fired (aligns with "owner has no scene -> no-op").
            menu.show(new Button("detached"));
            assertFalse(menu.isShowing());
            assertEquals(0, showing.get(), "onShowing must not fire for a detached anchor");
        });
    }

    @Test
    public void nullAnchorIsIgnored() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            menu.getItems().add(RXMenuItem.of("A"));
            menu.show(null);
            assertFalse(menu.isShowing());
        });
    }

    @Test
    public void hideWhenNotShowingIsNoOp() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            AtomicInteger hidden = new AtomicInteger();
            menu.setOnHidden(e -> hidden.incrementAndGet());
            menu.hide();
            assertFalse(menu.isShowing());
            assertEquals(0, hidden.get(), "hide while hidden fires nothing");
        });
    }

    @Test
    public void disposeIsIdempotentAndBlocksShow() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            menu.getItems().add(RXMenuItem.of("A"));
            menu.dispose();
            menu.dispose();
            menu.show(new Button("anchor"));
            assertFalse(menu.isShowing(), "a disposed menu ignores show");
        });
    }

    @Test
    public void disposeClearsItemsToReleaseCells() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            menu.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"));
            menu.dispose();
            assertTrue(menu.getItems().isEmpty(),
                    "dispose clears the internal list so per-item cell listeners are torn down");
        });
    }

    @Test
    public void getItemsAndMenuListDelegate() throws InterruptedException {
        runOnFx(() -> {
            RXPopupMenu menu = new RXPopupMenu();
            RXMenuItem item = RXMenuItem.of("A");
            menu.getItems().add(item);
            assertSame(menu.getItems(), menu.getMenuList().getItems());
            assertTrue(menu.getMenuList().getItems().contains(item));
        });
    }

    // ==================== Window-level state machine ====================

    @Test
    @Tag("ui")
    public void showThenHideDrivesShowingAndLifecycle() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("Run", "Save");
            AtomicInteger showing = new AtomicInteger();
            AtomicInteger shown = new AtomicInteger();
            AtomicReference<CloseReason> hiddenReason = new AtomicReference<>();
            menu.setOnShowing(e -> showing.incrementAndGet());
            menu.setOnShown(e -> shown.incrementAndGet());
            menu.setOnHidden(e -> hiddenReason.set(e.getReason()));

            menu.show(anchor);
            assertTrue(menu.isShowing(), "menu shows against a realized anchor");
            assertEquals(1, showing.get());
            assertEquals(1, shown.get());

            menu.hide();
            assertFalse(menu.isShowing());
            assertSame(CloseReason.PROGRAMMATIC, hiddenReason.get(), "no-arg hide is PROGRAMMATIC");
        });
    }

    @Test
    @Tag("ui")
    public void showAtAPointTheOwnerCannotMapLeavesAnOpenMenuAsItIs() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setY(screen.getMinY() + 300);
            RXPopupMenu menu = menuOf("First", "Second");
            AtomicInteger events = new AtomicInteger();
            menu.setOnShowing(e -> events.incrementAndGet());
            menu.setOnShown(e -> events.incrementAndGet());
            menu.show(anchor, RXPlacement.TOP_START);
            Window window = menu.getMenuList().getScene().getWindow();
            anchor.setScaleX(0.0);
            double y = window.getY();
            menu.showAt(anchor, screen.getMinX() + 100, screen.getMinY() + 100);
            assertTrue(menu.isShowing());
            assertTrue(window.isShowing());
            assertEquals(2, events.get(), "no second SHOWING / SHOWN");
            assertEquals(y, window.getY(), "the menu stays above the anchor");
            menu.hide();
        });
    }

    @Test
    @Tag("ui")
    public void aClosedStandaloneMenuIsNotKeptByItsAnchor() throws InterruptedException {
        AtomicReference<WeakReference<RXPopupMenu>> ref = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("Cut", "Copy");
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            menu.showAt(anchor, screen.getMinX() + 100, screen.getMinY() + 100);
            assertTrue(menu.isShowing());
            menu.hide();
            ref.set(new WeakReference<>(menu));
        });
        assertTrue(collected(ref.get()), "a closed menu that was never disposed is collectable");
    }

    @Test
    @Tag("ui")
    public void showingAnOpenMenuAgainOnItsAnchorOnlyMovesIt() throws InterruptedException {
        AtomicReference<RXPopupMenu> menuRef = new AtomicReference<>();
        AtomicReference<Region> anchorRef = new AtomicReference<>();
        List<String> events = new ArrayList<>();
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("First", "Second");
            menu.setOnShowing(e -> events.add("SHOWING"));
            menu.setOnShown(e -> events.add("SHOWN"));
            menu.setOnHiding(e -> events.add("HIDING"));
            menu.setOnHidden(e -> events.add("HIDDEN"));
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            menu.showAt(anchor, screen.getMinX() + 100, screen.getMinY() + 100);
            menuRef.set(menu);
            anchorRef.set(anchor);
        });
        // The first item takes focus once the popup window has realized.
        Node second = onFx(() -> {
            Scene popupScene = menuRef.get().getMenuList().getScene();
            Node first = popupScene.getFocusOwner();
            assertNotNull(first, "the first item has focus");
            deliver(first, KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.DOWN);
            assertTrue(popupScene.getFocusOwner() != first, "precondition: Down moved the focus");
            return popupScene.getFocusOwner();
        });
        runOnFx(() -> {
            RXPopupMenu menu = menuRef.get();
            Window window = menu.getMenuList().getScene().getWindow();
            double x = window.getX();
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            menu.showAt(anchorRef.get(), screen.getMinX() + 160, screen.getMinY() + 100);
            assertEquals(x + 60, window.getX(), 1.0, "the menu moved to the new point");
            menu.show(anchorRef.get());
            assertTrue(menu.isShowing());
        });
        runOnFx(() -> {
            RXPopupMenu menu = menuRef.get();
            assertEquals(List.of("SHOWING", "SHOWN"), events, "no second opening is announced");
            assertSame(second, menu.getMenuList().getScene().getFocusOwner(), "the focused item stays");
            menu.hide();
        });
    }

    @Test
    @Tag("ui")
    public void toggleShowsThenHides() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            menu.toggle(anchor);
            assertTrue(menu.isShowing(), "toggle from hidden shows");
            menu.toggle(anchor);
            assertFalse(menu.isShowing(), "toggle from showing hides");
        });
    }

    @Test
    @Tag("ui")
    public void emptyMenuDoesNotShow() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = new RXPopupMenu();
                menu.getItems().addAll(RXMenuSeparator.create(), RXMenuHeader.of("Group"));
            AtomicInteger showing = new AtomicInteger();
            menu.setOnShowing(e -> showing.incrementAndGet());
            menu.show(anchor);
            assertFalse(menu.isShowing(), "a menu with no focusable item does not show");
            assertEquals(0, showing.get(), "onShowing must not fire for an unfocusable menu");
        });
    }

    @Test
    @Tag("ui")
    public void allDisabledMenuOpensInApgMode() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = new RXPopupMenu();
                menu.getMenuList().setDisabledItemsFocusable(true);
            RXMenuItem a = RXMenuItem.of("A");
            RXMenuItem b = RXMenuItem.of("B");
            a.setDisable(true);
            b.setDisable(true);
            menu.getItems().addAll(a, b);
            menu.show(anchor);
            assertTrue(menu.isShowing(),
                    "an all-disabled menu still opens in APG (disabledItemsFocusable) mode");
        });
    }

    @Test
    @Tag("ui")
    public void allDisabledMenuDoesNotShowWithoutApg() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = new RXPopupMenu();
                RXMenuItem a = RXMenuItem.of("A");
            a.setDisable(true);
            menu.getItems().add(a);
            menu.show(anchor);
            assertFalse(menu.isShowing(),
                    "an all-disabled menu does not open when disabled items are not focusable");
        });
    }

    @Test
    @Tag("ui")
    public void disabledAnchorIsNoOpAndFiresNothing() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            anchor.setDisable(true);
            RXPopupMenu menu = menuOf("A", "B");
            AtomicInteger showing = new AtomicInteger();
            menu.setOnShowing(e -> showing.incrementAndGet());
            // A realized but disabled anchor must not open the menu ("disabled owner").
            menu.show(anchor);
            assertFalse(menu.isShowing(), "a disabled anchor does not open the menu");
            assertEquals(0, showing.get(), "onShowing must not fire for a disabled anchor");
        });
    }

    @Test
    @Tag("ui")
    public void disablingOwnerWhileOpenClosesTheMenu() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            assertTrue(menu.isShowing(), "precondition: showing");
            // A standalone popup closes when its owner becomes (effectively) disabled,
            // not only when it is disabled before opening ("disabled owner -> no menu").
            anchor.setDisable(true);
            assertFalse(menu.isShowing(), "disabling the owner while open closes the menu");
            assertSame(CloseReason.PROGRAMMATIC, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void vetoDoesNotKeepMenuOnDisabledOwner() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            // A disabled owner is an owner-invalidation lifecycle close, not a user
            // hide(): an onHiding veto must not trap the menu on a dead owner (mirrors
            // vetoDoesNotBlockOwnerDetach).
            menu.setOnHiding(RXMenuEvent::consume);
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            anchor.setDisable(true);
            assertFalse(menu.isShowing(), "a veto cannot keep the menu on a disabled owner");
            assertSame(CloseReason.PROGRAMMATIC, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void reshowOntoNewOwnerMovesDisabledWatch() throws InterruptedException {
        runOnFx(() -> {
            Region ownerA = shownAnchor();
            Region ownerB = new Region();
            ownerB.setPrefSize(120, 30);
            ownerB.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            StackPane root = (StackPane) ownerA.getParent();
            root.getChildren().add(ownerB);
            root.applyCss();
            root.layout();

            RXPopupMenu menu = menuOf("A", "B");
            menu.show(ownerA);
            // PopupSupport rebinds to a new anchor while showing; the disabled-owner
            // watch must move to the new owner and leave none on the old one.
            menu.show(ownerB);
            assertTrue(menu.isShowing(), "the menu survives an owner rebind");

            ownerA.setDisable(true);
            assertTrue(menu.isShowing(), "the previous owner no longer governs the open menu");
            ownerB.setDisable(true);
            assertFalse(menu.isShowing(), "the current owner closes the menu when disabled");
        });
    }

    @Test
    @Tag("ui")
    public void surfaceReportsVisibleAndParentMenuToAccessibility() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            RXMenuList surface = menu.getMenuList();
            // Before showing: no owner yet.
            assertNull(surface.queryAccessibleAttribute(AccessibleAttribute.PARENT_MENU),
                    "no parent menu before showing");

            menu.show(anchor);
            assertEquals(Boolean.TRUE, surface.queryAccessibleAttribute(AccessibleAttribute.VISIBLE),
                    "VISIBLE reflects the shown popup");
            assertSame(anchor, surface.queryAccessibleAttribute(AccessibleAttribute.PARENT_MENU),
                    "PARENT_MENU returns the invoking anchor");

            menu.hide();
            assertEquals(Boolean.FALSE, surface.queryAccessibleAttribute(AccessibleAttribute.VISIBLE),
                    "VISIBLE reflects the hidden popup");
        });
    }

    @Test
    @Tag("ui")
    public void escapeClosesWithEscapeReason() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            fireKey(menu.getMenuList(), KeyCode.ESCAPE);
            assertFalse(menu.isShowing());
            assertSame(CloseReason.ESCAPE, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void tabClosesWithTabReason() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            fireKey(menu.getMenuList(), KeyCode.TAB);
            assertFalse(menu.isShowing());
            assertSame(CloseReason.TAB, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void actionActivationClosesThenFires() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf();
            RXMenuItem item = RXMenuItem.of("Run");
            AtomicBoolean showingAtFire = new AtomicBoolean(true);
            AtomicInteger fired = new AtomicInteger();
            item.setOnAction(e -> {
                showingAtFire.set(menu.isShowing());
                fired.incrementAndGet();
            });
            menu.getItems().add(item);
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));

            menu.show(anchor);
            menu.getMenuList().activate(item);
            assertFalse(menu.isShowing(), "activation closes the menu");
            assertEquals(1, fired.get(), "the item fires");
            assertFalse(showingAtFire.get(), "close-then-fire: menu is already closed when the item fires");
            assertSame(CloseReason.ACTION, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void keepOpenItemFiresWithoutClosing() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf();
            RXMenuItem item = RXMenuItem.of("Toggle");
            item.setKeepOpen(true);
            AtomicInteger fired = new AtomicInteger();
            item.setOnAction(e -> fired.incrementAndGet());
            menu.getItems().add(item);

            menu.show(anchor);
            menu.getMenuList().activate(item);
            assertTrue(menu.isShowing(), "a keepOpen item does not close the menu");
            assertEquals(1, fired.get(), "a keepOpen item still fires");
        });
    }

    @Test
    @Tag("ui")
    public void actionHandlerExceptionPropagatesButCloseCompleted() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf();
            RXMenuItem item = RXMenuItem.of("Boom");
            item.setOnAction(e -> {
                throw new IllegalStateException("boom");
            });
            menu.getItems().add(item);

            menu.show(anchor);
            // close-then-fire: the close finishes before the throwing handler runs,
            // so the exception propagates but the menu is already closed.
            assertThrows(IllegalStateException.class, () -> menu.getMenuList().activate(item));
            assertFalse(menu.isShowing(), "the menu closed before the handler threw");
        });
    }

    @Test
    @Tag("ui")
    public void onHidingVetoKeepsMenuOpen() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            menu.setOnHiding(RXMenuEvent::consume);
            AtomicInteger hidden = new AtomicInteger();
            menu.setOnHidden(e -> hidden.incrementAndGet());

            menu.show(anchor);
            menu.hide();
            assertTrue(menu.isShowing(), "consuming onHiding vetoes the close");
            assertEquals(0, hidden.get(), "a vetoed close fires no onHidden");
        });
    }

    @Test
    @Tag("ui")
    public void ownerDetachClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            assertTrue(menu.isShowing(), "precondition: showing");
            // Owner leaves the scene: auto-close with the invoker no longer realized
            // is reported precisely as OWNER_DETACHED (distinct from an outside click).
            ((StackPane) anchor.getParent()).getChildren().remove(anchor);
            assertFalse(menu.isShowing());
            assertSame(CloseReason.OWNER_DETACHED, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void ownerHiddenClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            assertTrue(menu.isShowing(), "precondition: showing");
            anchor.setVisible(false);
            assertFalse(menu.isShowing());
            assertSame(CloseReason.OWNER_DETACHED, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void popupShrinksWhenItemsAreRemovedWhileShowing() throws InterruptedException {
        AtomicReference<RXPopupMenu> menuRef = new AtomicReference<>();
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf();
            for (int i = 0; i < 100; i++) {
                menu.getItems().add(RXMenuItem.of("Item " + i));
            }
            menu.show(anchor);
            assertTrue(menu.isShowing(), "precondition: showing");
            menuRef.set(menu);
        });
        // Let the long list lay out (and cap) before shrinking it.
        Thread.sleep(250);
        runOnFx(() -> menuRef.get().getItems().remove(2, 100));
        long deadline = System.currentTimeMillis() + 5000L;
        AtomicReference<double[]> sizes = new AtomicReference<>();
        while (System.currentTimeMillis() < deadline) {
            runOnFx(() -> {
                RXMenuList list = menuRef.get().getMenuList();
                sizes.set(new double[]{list.getHeight(), list.prefHeight(-1)});
            });
            if (Math.abs(sizes.get()[0] - sizes.get()[1]) <= 1.0) {
                break;
            }
            Thread.sleep(25L);
        }
        try {
            assertEquals(sizes.get()[1], sizes.get()[0], 1.0,
                    "after removing items the menu list must shrink to its preferred height");
        } finally {
            runOnFx(() -> menuRef.get().hide());
        }
    }

    @Test
    @Tag("ui")
    public void restorableCloseReasonsReturnFocusToInvoker() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            // PROGRAMMATIC / ESCAPE / TAB / ACTION all return focus to the invoker;
            // move focus off the anchor before each cycle so the restore is what puts
            // it back (not a leftover).
            anchor.getScene().getRoot().requestFocus();
            menu.show(anchor);
            menu.hide(CloseReason.PROGRAMMATIC);
            assertSame(anchor, anchor.getScene().getFocusOwner(),
                    "PROGRAMMATIC close restores focus to the invoker");

            anchor.getScene().getRoot().requestFocus();
            menu.show(anchor);
            fireKey(menu.getMenuList(), KeyCode.ESCAPE);
            assertSame(anchor, anchor.getScene().getFocusOwner(),
                    "ESCAPE close restores focus to the invoker");

            anchor.getScene().getRoot().requestFocus();
            menu.show(anchor);
            fireKey(menu.getMenuList(), KeyCode.TAB);
            assertSame(anchor, anchor.getScene().getFocusOwner(),
                    "TAB close restores focus to the invoker");

            anchor.getScene().getRoot().requestFocus();
            menu.show(anchor);
            menu.getMenuList().activate(menu.getItems().get(0));
            assertSame(anchor, anchor.getScene().getFocusOwner(),
                    "ACTION close (close-then-fire) restores focus to the invoker");
        });
    }

    @Test
    @Tag("ui")
    public void vetoDoesNotBlockOwnerDetach() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            // A veto guards only the explicit hide() path: auto-close from the owner
            // leaving the scene must still fire so a handler cannot trap the menu open
            // once its invoker is gone.
            menu.setOnHiding(RXMenuEvent::consume);
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));
            menu.show(anchor);
            ((StackPane) anchor.getParent()).getChildren().remove(anchor);
            assertFalse(menu.isShowing(), "a veto cannot block owner-detach auto-close");
            assertSame(CloseReason.OWNER_DETACHED, reason.get());
        });
    }

    @Test
    @Tag("ui")
    public void disposeWhileShowingReleasesAndHides() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A", "B");
            menu.show(anchor);
            assertTrue(menu.isShowing(), "precondition: showing");
            menu.dispose();
            assertFalse(menu.isShowing(), "dispose hides");
            menu.show(anchor);
            assertFalse(menu.isShowing(), "a disposed menu ignores show");
        });
    }

    // ==================== Focus and keys ====================

    /**
     * Moving the focus of the invoker's window to another node closes the menu as
     * OUTSIDE and leaves the focus there; the invoker taking the focus does not.
     */
    @Test
    @Tag("ui")
    public void movingTheFocusOfTheWindowElsewhereClosesTheMenuAsOutside() throws InterruptedException {
        runOnFx(() -> {
            Button invoker = new Button("Menu");
            TextField field = new TextField();
            shownWith(invoker, field);
            RXPopupMenu menu = menuOf("A", "B");
            AtomicReference<CloseReason> reason = new AtomicReference<>();
            menu.setOnHidden(e -> reason.set(e.getReason()));

            field.requestFocus();
            menu.show(invoker);
            invoker.requestFocus();
            assertTrue(menu.isShowing(), "the invoker taking the focus is not leaving");

            field.requestFocus();
            assertFalse(menu.isShowing());
            assertSame(CloseReason.OUTSIDE, reason.get());
            assertSame(field, field.getScene().getFocusOwner());
        });
    }

    /**
     * A letter that moves to an item and a Space that fires a keep-open item stay
     * out of the text area the menu belongs to.
     */
    @Test
    @Tag("ui")
    public void keysTheMenuUsesStayOutOfTheTextAreaItBelongsTo() throws InterruptedException {
        TextArea area = new TextArea();
        RXPopupMenu menu = menuOf("Copy", "Paste");
        RXMenuItem wrap = RXMenuItem.of("Wrap");
        wrap.setKeepOpen(true);
        AtomicInteger wrapped = new AtomicInteger();
        wrap.setOnAction(e -> wrapped.incrementAndGet());
        menu.getItems().add(wrap);
        runOnFx(() -> {
            shownWith(area);
            area.requestFocus();
            menu.show(area);
        });
        // The menu focuses its first item on the next turn of the event loop.
        runOnFx(() -> {
            type(area.getScene(), KeyCode.W, "w");
            type(area.getScene(), KeyCode.SPACE, " ");
            assertEquals(1, wrapped.get(), "w moved to Wrap and Space fired it");
            assertTrue(menu.isShowing());
            assertEquals("", area.getText());
            menu.hide();
        });
    }

    // ==================== Layout ====================

    /** A menu of short labels hugs its text, as a Modena context menu, and lines up with the anchor's trailing edge. */
    @Test
    @Tag("ui")
    public void shortMenuHugsItsTextAndStaysEndAligned() throws InterruptedException {
        runOnFx(() -> {
            Region anchor = shownAnchor();
            RXPopupMenu menu = menuOf("A");
            menu.show(anchor, RXPlacement.BOTTOM_END);
            RXMenuList list = menu.getMenuList();

            assertEquals(list.prefWidth(-1), list.getWidth(), 0.5);
            assertTrue(list.getWidth() < 112.0, "no Material minimum under Modena");
            // The popup card around the list lines up with the anchor.
            Region card = (Region) list.getParent();
            assertEquals(anchor.localToScreen(anchor.getLayoutBounds()).getMaxX(),
                    card.localToScreen(card.getLayoutBounds()).getMaxX(), 0.5);
            menu.hide();
        });
    }

    // ==================== Helpers ====================

    private RXPopupMenu menuOf(String... labels) {
        RXPopupMenu menu = new RXPopupMenu();
        for (String label : labels) {
            menu.getItems().add(RXMenuItem.of(label));
        }
        return menu;
    }

    private Region shownAnchor() {
        Region anchor = new Region();
        anchor.setPrefSize(120, 30);
        anchor.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane root = new StackPane(anchor);
        stage = new Stage();
        stage.setScene(new Scene(root, 220, 120));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setX(screen.getMinX() + 60);
        stage.setY(screen.getMinY() + 60);
        stage.show();
        root.applyCss();
        root.layout();
        return anchor;
    }

    private void shownWith(Node... nodes) {
        stage = new Stage();
        stage.setScene(new Scene(new VBox(nodes), 220, 160));
        stage.show();
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
    }

    // Press, typed and release at the focus owner, as a focused window delivers a
    // key; the popup window is offered each of them first.
    private static void type(Scene scene, KeyCode code, String text) {
        Node target = scene.getFocusOwner();
        deliver(target, KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, code);
        deliver(target, KeyEvent.KEY_TYPED, text, "", KeyCode.UNDEFINED);
        deliver(target, KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, code);
    }

    private static void deliver(Node target, EventType<KeyEvent> type, String character, String text, KeyCode code) {
        Event.fireEvent(target, new KeyEvent(type, character, text, code, false, false, false, false));
    }

    private static void fireKey(Region target, KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                false, false, false, false));
    }

    private static boolean collected(WeakReference<?> ref) throws InterruptedException {
        for (int i = 0; i < 20 && ref.get() != null; i++) {
            System.gc();
            byte[] pressure = new byte[1 << 20];
            pressure[0] = 1;
            Thread.sleep(50);
            runOnFx(() -> {
            });
        }
        return ref.get() == null;
    }

    private static <T> T onFx(Supplier<T> action) throws InterruptedException {
        AtomicReference<T> result = new AtomicReference<>();
        runOnFx(() -> result.set(action.get()));
        return result.get();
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
