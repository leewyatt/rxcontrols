package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.NodeOrientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keyboard and focus tests for {@link RXNavigationMenu} in a shown window:
 * the keys on an item with a panel and on a link, what assistive technology
 * reads and fires (nothing on a disabled item), Tab from the page straight to
 * the first item, into the panel, through it and on to the next item or past
 * the bar, Shift+Tab back, Escape wherever the focus is and only when nothing
 * used it first, the focus rule that closes the panel when the focus moves
 * elsewhere, and a focus in a content leaving the panel moving to the item,
 * with the switch ending when the application closes the menu as it moves.
 * Keys are fired at the scene's focus owner, and the focus is checked on the
 * scene, as the test window may not get the focus of the system.
 */
public class RXNavigationMenuKeyboardTest {

    private Stage stage;
    private Scene scene;
    private RXOverlayPane pane;
    private TextField before;
    private TextField after;
    private RXNavigationMenu menu;
    private RXNavigationMenuItem products;
    private RXNavigationMenuItem solutions;
    private RXNavigationMenuItem pricing;
    private RXNavigationMenuItem developers;
    private Button p1;
    private Button p2;
    private Button s1;
    private Button d1;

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
    public void hideStage() throws Exception {
        onFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Keys on an item ====================

    @Test
    public void enterAndSpaceOpenAndCloseAPanelAndActivateALink() throws Exception {
        List<Object> actions = new ArrayList<>();
        onFx(() -> {
            showMenu();
            pricing.setOnAction(actions::add);
            focus(products);
            key(KeyCode.ENTER);
            assertSame(products, menu.getActiveItem());
            assertSame(node(products), scene.getFocusOwner(), "the focus stays on the item");
            key(KeyCode.ENTER);
            assertNull(menu.getActiveItem());

            assertTrue(key(KeyCode.SPACE), "Space is taken on press");
            assertNull(menu.getActiveItem(), "and fires on release");
            release(KeyCode.SPACE);
            assertSame(products, menu.getActiveItem());
            key(KeyCode.ENTER);

            focus(pricing);
            key(KeyCode.ENTER);
            key(KeyCode.SPACE);
            release(KeyCode.SPACE);
            assertEquals(2, actions.size(), "Enter and Space activate a link");
        });
    }

    @Test
    public void assistiveTechnologySeesAButtonThatExpandsAndALinkAndCanFireThem() throws Exception {
        List<Object> actions = new ArrayList<>();
        onFx(() -> {
            showMenu();
            products.setOnAction(actions::add);
            pricing.setOnAction(actions::add);
            pricing.setAccessibleText("Plans and pricing");
            Node item = node(products);
            Node link = node(pricing);
            assertEquals(AccessibleRole.BUTTON, item.queryAccessibleAttribute(AccessibleAttribute.ROLE));
            assertEquals(AccessibleRole.HYPERLINK, link.queryAccessibleAttribute(AccessibleAttribute.ROLE));
            assertEquals("Products", item.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals("Plans and pricing", link.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(false, item.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));

            item.executeAccessibleAction(AccessibleAction.FIRE);
            assertSame(products, menu.getActiveItem());
            assertEquals(true, item.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));
            assertTrue(actions.isEmpty(), "an item with a panel does not call onAction");
            item.executeAccessibleAction(AccessibleAction.FIRE);
            assertNull(menu.getActiveItem());
            link.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(1, actions.size());
        });
    }

    @Test
    public void assistiveTechnologyCannotFireADisabledItem() throws Exception {
        List<Object> actions = new ArrayList<>();
        onFx(() -> {
            showMenu();
            pricing.setOnAction(actions::add);
            pricing.setDisable(true);
            node(pricing).executeAccessibleAction(AccessibleAction.FIRE);
            assertTrue(actions.isEmpty(), "a disabled link");

            pricing.setDisable(false);
            menu.setDisable(true);
            node(pricing).executeAccessibleAction(AccessibleAction.FIRE);
            node(products).executeAccessibleAction(AccessibleAction.FIRE);
            assertTrue(actions.isEmpty(), "a link in a disabled menu");
            assertNull(menu.getActiveItem(), "an item in a disabled menu");

            menu.setDisable(false);
            node(pricing).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(1, actions.size(), "enabled again");
        });
    }

    @Test
    public void downOpensThePanelAndMovesTheFocusIntoIt() throws Exception {
        onFx(() -> {
            showMenu();
            focus(products);
            key(KeyCode.DOWN);
            assertSame(products, menu.getActiveItem());
            assertSame(p1, scene.getFocusOwner());

            focus(products);
            key(KeyCode.DOWN);
            assertSame(products, menu.getActiveItem(), "down on the open item does not close it");
            assertSame(p1, scene.getFocusOwner());

            focus(pricing);
            menu.hide();
            key(KeyCode.DOWN);
            assertNull(menu.getActiveItem(), "a link has no panel to open");
        });
    }

    @Test
    public void arrowsHomeAndEndMoveBetweenEnabledItemsWithoutWrappingOrOpening() throws Exception {
        onFx(() -> {
            showMenu();
            solutions.setDisable(true);
            focus(products);
            key(KeyCode.RIGHT);
            assertSame(node(pricing), scene.getFocusOwner(), "skips the disabled item");
            key(KeyCode.RIGHT);
            key(KeyCode.RIGHT);
            assertSame(node(developers), scene.getFocusOwner(), "does not wrap");
            key(KeyCode.HOME);
            assertSame(node(products), scene.getFocusOwner());
            key(KeyCode.LEFT);
            assertSame(node(products), scene.getFocusOwner());
            key(KeyCode.END);
            assertSame(node(developers), scene.getFocusOwner());
            assertNull(menu.getActiveItem(), "moving does not open");

            menu.show(products);
            focus(products);
            key(KeyCode.RIGHT);
            assertSame(products, menu.getActiveItem(), "nor switch the open panel");

            menu.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            focus(pricing);
            key(KeyCode.RIGHT);
            assertSame(node(products), scene.getFocusOwner(), "mirrored right to left");
        });
    }

    // ==================== Tab ====================

    @Test
    public void tabFromThePageGoesStraightToTheFirstItemAndShiftTabStraightBack() throws Exception {
        onFx(() -> {
            showMenu();
            focus(before);
            key(KeyCode.TAB);
            assertSame(node(products), scene.getFocusOwner(), "the bar itself is no stop");
            shiftTab();
            assertSame(before, scene.getFocusOwner());
            assertEquals(Boolean.FALSE, initialFocusTraversable(), "nor is it by the CSS initial value");
        });
    }

    @Test
    public void tabGoesFromTheItemIntoThePanelThroughItAndOnToTheNextItem() throws Exception {
        onFx(() -> {
            showMenu();
            focus(products);
            key(KeyCode.TAB);
            assertSame(node(solutions), scene.getFocusOwner(), "a closed panel is not entered");

            focus(products);
            key(KeyCode.ENTER);
            key(KeyCode.TAB);
            assertSame(p1, scene.getFocusOwner(), "into the open panel");
            key(KeyCode.TAB);
            assertSame(p2, scene.getFocusOwner(), "the panel's own order");
            key(KeyCode.TAB);
            assertSame(node(solutions), scene.getFocusOwner(), "from its last node to the next item");
            assertSame(products, menu.getActiveItem(), "the panel stays open");

            shiftTab();
            assertSame(p2, scene.getFocusOwner(), "back from the next item to the panel's last node");
            shiftTab();
            shiftTab();
            assertSame(node(products), scene.getFocusOwner(), "back from its first node to the item");
        });
    }

    @Test
    public void tabFromThePanelOfTheLastItemLeavesTheBarAndClosesThePanel() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            focus(developers);
            key(KeyCode.ENTER);
            key(KeyCode.TAB);
            assertSame(d1, scene.getFocusOwner());
            key(KeyCode.TAB);
            assertSame(after, scene.getFocusOwner(), "past the bar");
            assertNull(menu.getActiveItem());
            assertNull(d1.getParent().getParent(), "closed at once, before the traversal");
        });
    }

    // ==================== Escape ====================

    @Test
    public void escapeClosesAnOpenPanelWhereverTheFocusIs() throws Exception {
        onFx(() -> {
            showMenu();
            focus(before);
            hoverOpen(products);
            assertSame(products, menu.getActiveItem());
            assertTrue(key(KeyCode.ESCAPE), "the Escape is used");
            assertNull(menu.getActiveItem(), "an opening on hover with the focus on the page");
            assertFalse(key(KeyCode.ESCAPE), "with the panel closed it is not");

            focus(products);
            key(KeyCode.DOWN);
            assertSame(p1, scene.getFocusOwner());
            key(KeyCode.ESCAPE);
            assertNull(menu.getActiveItem());
            assertSame(node(products), scene.getFocusOwner(), "the focus goes back to the item");
        });
    }

    @Test
    public void anEscapeTheContentUsesFirstKeepsThePanelOpen() throws Exception {
        onFx(() -> {
            showMenu();
            ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("one", "two"));
            products.setContent(new VBox(combo));
            menu.show(products);
            combo.requestFocus();
            combo.show();
            assertTrue(combo.isShowing());
            key(KeyCode.ESCAPE);
            assertFalse(combo.isShowing(), "the list closes");
            assertSame(products, menu.getActiveItem(), "the panel stays");
            key(KeyCode.ESCAPE);
            assertNull(menu.getActiveItem(), "the next Escape closes it");
        });
    }

    // ==================== Focus rule ====================

    @Test
    public void theFocusMovingElsewhereClosesAtOnceButOpeningWithTheFocusOnThePageDoesNot() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            focus(before);
            menu.show(products);
            assertSame(products, menu.getActiveItem(), "the focus was on the page already");
            after.requestFocus();
            assertNull(menu.getActiveItem());
            assertNull(p1.getParent().getParent(), "at once");

            focus(products);
            key(KeyCode.ENTER);
            focus(solutions);
            assertSame(products, menu.getActiveItem(), "moving within the bar");
            p1.requestFocus();
            assertSame(products, menu.getActiveItem(), "and into the panel");
        });
    }

    @Test
    public void theFocusEnteringThePanelTurnsAHoverOpeningIntoAClick() throws Exception {
        onFx(() -> {
            showMenu();
            focus(before);
            hoverOpen(products);
            p1.requestFocus();
            exitPointer(products);
            exitPointer(menu);
            assertSame(products, menu.getActiveItem(), "leaving no longer closes it");
        });
    }

    @Test
    public void aFocusInAContentLeavingThePanelMovesToTheItem() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            focus(products);
            key(KeyCode.ENTER);
            p1.requestFocus();
            hoverOpen(solutions);
            assertSame(solutions, menu.getActiveItem());
            assertSame(node(solutions), scene.getFocusOwner(), "not left on the content fading out");

            s1.requestFocus();
            solutions.setContent(new VBox(new Button("S2")));
            assertSame(node(solutions), scene.getFocusOwner(), "nor on a content the item replaced");

            focus(before);
            hoverOpen(products);
            hoverOpen(solutions);
            assertSame(solutions, menu.getActiveItem());
            assertSame(before, scene.getFocusOwner(), "a focus on the page stays");
        });
    }

    @Test
    public void anApplicationClosingTheMenuAsTheFocusLeavesItsContentEndsTheSwitch() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            TextField field = new TextField("old");
            products.setContent(new VBox(field, p1));
            BooleanProperty saving = new SimpleBooleanProperty();
            menu.disableProperty().bind(saving);
            // Saves the field once the focus leaves it, with the menu off meanwhile.
            scene.focusOwnerProperty().addListener((obs, oldOwner, newOwner) -> {
                if (oldOwner == field) {
                    saving.set(true);
                }
            });
            focus(products);
            key(KeyCode.ENTER);
            field.requestFocus();
            hoverOpen(solutions);
            assertTrue(menu.isDisabled());
            assertNull(menu.getActiveItem());
            assertNull(solutions.getContent().getParent(), "the content it was switching to is not taken");
        });
    }

    @Test
    public void aModalDialogTakingTheFocusClosesThePanel() throws Exception {
        onFx(() -> {
            showMenu();
            focus(products);
            key(KeyCode.ENTER);
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.setContent(new Label("Sure?"));
            dialog.getButtonTypes().setAll(ButtonType.OK);
            dialog.show(after);
            pane.applyCss();
            pane.layout();
            assertFalse(isInside(scene.getFocusOwner(), menu), "the dialog has the focus");
            assertNull(menu.getActiveItem());
            dialog.close();
        });
    }

    // ==================== Helpers ====================

    private void showMenu() {
        p1 = new Button("P1");
        p2 = new Button("P2");
        s1 = new Button("S1");
        d1 = new Button("D1");
        products = RXNavigationMenuItem.of("Products", new VBox(p1, p2));
        solutions = RXNavigationMenuItem.of("Solutions", new VBox(s1));
        pricing = RXNavigationMenuItem.of("Pricing");
        developers = RXNavigationMenuItem.of("Developers", new VBox(d1));
        menu = new RXNavigationMenu(products, solutions, pricing, developers);
        menu.setAnimated(false);
        menu.setOpenDelay(Duration.ZERO);
        menu.setCloseDelay(Duration.ZERO);
        before = new TextField("before");
        after = new TextField("after");
        pane = new RXOverlayPane(new VBox(before, menu, after));
        stage = new Stage();
        scene = new Scene(pane, 900.0, 600.0);
        stage.setScene(scene);
        stage.show();
        pane.applyCss();
        pane.layout();
    }

    private Node node(RXNavigationMenuItem item) {
        for (Node node : menu.lookupAll(".container > .item")) {
            Label label = (Label) node.lookup(".label");
            if (label != null && item.getText().equals(label.getText())) {
                return node;
            }
        }
        throw new AssertionError("no node for " + item.getText());
    }

    private void focus(RXNavigationMenuItem item) {
        node(item).requestFocus();
    }

    private static void focus(Node node) {
        node.requestFocus();
    }

    private boolean key(KeyCode code) {
        return fire(KeyEvent.KEY_PRESSED, code, false);
    }

    private void release(KeyCode code) {
        fire(KeyEvent.KEY_RELEASED, code, false);
    }

    private void shiftTab() {
        fire(KeyEvent.KEY_PRESSED, KeyCode.TAB, true);
    }

    // Fired at the focus owner, as the scene delivers keys. Returns whether
    // something used it: a used key does not reach the window, the end of the
    // dispatch chain.
    private boolean fire(EventType<KeyEvent> type, KeyCode code, boolean shift) {
        AtomicBoolean reached = new AtomicBoolean();
        EventHandler<KeyEvent> probe = event -> reached.set(true);
        stage.addEventHandler(type, probe);
        Event.fireEvent(scene.getFocusOwner(),
                new KeyEvent(type, KeyEvent.CHAR_UNDEFINED, "", code, shift, false, false, false));
        stage.removeEventHandler(type, probe);
        return !reached.get();
    }

    private void hoverOpen(RXNavigationMenuItem item) {
        Event.fireEvent(menu, pointer(MouseEvent.MOUSE_ENTERED_TARGET));
        Event.fireEvent(node(item), pointer(MouseEvent.MOUSE_ENTERED_TARGET));
    }

    private void exitPointer(RXNavigationMenuItem item) {
        exitPointer(node(item));
    }

    private static void exitPointer(Node node) {
        Event.fireEvent(node, pointer(MouseEvent.MOUSE_EXITED_TARGET));
    }

    private static MouseEvent pointer(EventType<MouseEvent> type) {
        return new MouseEvent(type, 0, 0, 0, 0, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, false, false, false, null);
    }

    @SuppressWarnings("unchecked")
    private Object initialFocusTraversable() {
        for (CssMetaData<? extends Styleable, ?> meta : menu.getCssMetaData()) {
            if ("-fx-focus-traversable".equals(meta.getProperty())) {
                return ((CssMetaData<RXNavigationMenu, ?>) meta).getInitialValue(menu);
            }
        }
        throw new AssertionError("no -fx-focus-traversable");
    }

    private static boolean isInside(Node node, Parent root) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == root) {
                return true;
            }
        }
        return false;
    }

    private static void onFx(Runnable body) throws InterruptedException {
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
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX thread did not run the test body");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
