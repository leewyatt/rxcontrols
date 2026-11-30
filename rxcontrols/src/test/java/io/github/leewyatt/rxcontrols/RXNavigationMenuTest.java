package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * API tests for {@link RXNavigationMenu} and {@link RXNavigationMenuItem}:
 * defaults and lenient values, the checks of {@code show} and what
 * {@code hide} does, the CSS metadata, the item's back-pointer to its menu,
 * and the item's id, style and style classes reaching its node in the bar.
 */
public class RXNavigationMenuTest {

    private static final PseudoClass SHOWING = PseudoClass.getPseudoClass("showing");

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
    public void hideStage() throws Exception {
        onFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Defaults ====================

    @Test
    public void defaultsAndLenientValues() throws Exception {
        onFx(() -> {
            RXNavigationMenu menu = new RXNavigationMenu();
            assertTrue(menu.getStyleClass().contains("rx-navigation-menu"));
            assertTrue(menu.getItems().isEmpty());
            assertNull(menu.getActiveItem());
            assertEquals(RXNavigationMenu.OpenTrigger.HOVER, menu.getOpenTrigger());
            assertEquals(RXNavigationMenu.DEFAULT_OPEN_DELAY, menu.getOpenDelay());
            assertEquals(RXNavigationMenu.DEFAULT_CLOSE_DELAY, menu.getCloseDelay());
            assertTrue(menu.isHideOnAction());
            assertTrue(menu.isAnimated());
            assertTrue(menu.isArrowVisible());

            menu.setOpenTrigger(null);
            menu.setOpenDelay(null);
            menu.setCloseDelay(null);
            assertNull(menu.getOpenTrigger(), "null is kept; the skin falls back where it reads it");
            assertNull(menu.getOpenDelay());
            assertNull(menu.getCloseDelay());

            RXNavigationMenuItem item = new RXNavigationMenuItem();
            assertEquals(List.of("item"), item.getStyleClass());
            assertEquals("RXNavigationMenuItem", item.getTypeSelector());
            assertNull(item.getText());
            assertNull(item.getContent());
            assertFalse(item.isDisable());
            Label graphic = new Label("g");
            Label content = new Label("c");
            RXNavigationMenuItem full = RXNavigationMenuItem.of("Products", graphic, content);
            assertEquals("Products", full.getText());
            assertSame(graphic, full.getGraphic());
            assertSame(content, full.getContent());
            assertNull(RXNavigationMenuItem.of("Pricing").getContent(), "a link");
        });
    }

    // ==================== Show / hide ====================

    @Test
    public void showChecksItsArgumentAndTheMenuBeforeOpening() throws Exception {
        onFx(() -> {
            RXNavigationMenuItem item = RXNavigationMenuItem.of("Products", new Label("panel"));
            RXNavigationMenu menu = new RXNavigationMenu(item);
            assertThrows(NullPointerException.class, () -> menu.show(null));
            assertThrows(IllegalArgumentException.class,
                    () -> menu.show(RXNavigationMenuItem.of("Other", new Label("x"))));

            menu.show(item);
            assertNull(menu.getActiveItem(), "off the scene: nothing");

            StackPane bare = new StackPane(menu);
            new Scene(bare, 400.0, 300.0);
            IllegalStateException missing = assertThrows(IllegalStateException.class, () -> menu.show(item));
            assertTrue(missing.getMessage().startsWith("RXNavigationMenu.show: no RXOverlayPane"),
                    missing.getMessage());

            bare.getChildren().clear();
            RXOverlayPane pane = new RXOverlayPane(new VBox(menu));
            Scene unshown = new Scene(pane, 400.0, 300.0);
            menu.show(item);
            assertNull(menu.getActiveItem(), "a window that is not showing: nothing");

            stage = new Stage();
            stage.setScene(unshown);
            stage.show();
            menu.setDisable(true);
            menu.show(item);
            assertNull(menu.getActiveItem(), "a disabled menu: nothing");
            menu.setDisable(false);
            item.setDisable(true);
            menu.show(item);
            assertNull(menu.getActiveItem(), "a disabled item: nothing");
            item.setDisable(false);
            RXNavigationMenuItem link = RXNavigationMenuItem.of("Pricing");
            menu.getItems().add(link);
            menu.show(link);
            assertNull(menu.getActiveItem(), "a link: nothing");

            menu.show(item);
            assertSame(item, menu.getActiveItem());
            assertTrue(menu.getPseudoClassStates().contains(SHOWING));
            menu.hide();
            assertNull(menu.getActiveItem());
            assertFalse(menu.getPseudoClassStates().contains(SHOWING));
            menu.hide();
            assertNull(menu.getActiveItem(), "hide without a panel does nothing");
        });
    }

    // ==================== CSS ====================

    @Test
    public void animatedAndArrowVisibleAreStyleableUnlessBound() throws Exception {
        onFx(() -> {
            List<CssMetaData<? extends Styleable, ?>> metaData = RXNavigationMenu.getClassCssMetaData();
            CssMetaData<RXNavigationMenu, ?> animated = find(metaData, "-rx-animated");
            CssMetaData<RXNavigationMenu, ?> arrowVisible = find(metaData, "-rx-arrow-visible");
            RXNavigationMenu menu = new RXNavigationMenu();
            assertTrue(animated.isSettable(menu));
            assertTrue(arrowVisible.isSettable(menu));
            menu.animatedProperty().bind(new SimpleBooleanProperty(false));
            menu.arrowVisibleProperty().bind(new SimpleBooleanProperty(false));
            assertFalse(animated.isSettable(menu));
            assertFalse(arrowVisible.isSettable(menu));

            RXNavigationMenu styled = new RXNavigationMenu();
            styled.setStyle("-rx-animated: false; -rx-arrow-visible: false;");
            new Scene(new StackPane(styled), 200.0, 100.0);
            styled.applyCss();
            assertFalse(styled.isAnimated());
            assertFalse(styled.isArrowVisible());
        });
    }

    // ==================== Items ====================

    @Test
    public void anItemPointsAtTheMenuWhoseListHoldsIt() throws Exception {
        onFx(() -> {
            RXNavigationMenuItem item = RXNavigationMenuItem.of("Products", new Label("panel"));
            RXNavigationMenu menu = new RXNavigationMenu(item);
            assertSame(menu, item.getMenu());
            assertSame(menu, item.getStyleableParent());

            menu.getItems().add(item);
            menu.getItems().remove(1);
            assertSame(menu, item.getMenu(), "still in the list once");
            menu.getItems().setAll(item);
            assertSame(menu, item.getMenu(), "replaced by itself");
            menu.getItems().remove(item);
            assertNull(item.getMenu());

            RXNavigationMenu other = new RXNavigationMenu();
            menu.getItems().add(item);
            other.getItems().add(item);
            menu.getItems().remove(item);
            assertSame(other, item.getMenu(), "leaving a menu it no longer belongs to keeps the new one");
        });
    }

    @Test
    public void theItemsIdStyleAndStyleClassesReachItsNode() throws Exception {
        onFx(() -> {
            RXNavigationMenuItem item = RXNavigationMenuItem.of("Products", new Label("panel"));
            Label graphic = new Label("$");
            RXNavigationMenuItem link = RXNavigationMenuItem.of("Pricing", graphic, null);
            RXNavigationMenu menu = new RXNavigationMenu(item, link, null, item);
            StackPane root = new StackPane(menu);
            new Scene(root, 400.0, 100.0);
            root.applyCss();
            root.layout();
            List<Node> nodes = List.copyOf(menu.lookupAll(".container > .item"));
            assertEquals(2, nodes.size(), "a null item shows nothing, a repeated one shows once");
            Node node = nodes.get(0);
            assertTrue(node.lookup(".arrow") != null, "an item with content has an arrow");
            assertNull(nodes.get(1).lookup(".arrow"), "a link has none");

            item.setId("products");
            item.setStyle("-fx-padding: 2;");
            item.getStyleClass().add("featured");
            assertEquals("products", node.getId());
            assertEquals("-fx-padding: 2;", node.getStyle());
            assertTrue(node.getStyleClass().containsAll(List.of("item", "featured")));
            item.getStyleClass().setAll("item");
            assertFalse(node.getStyleClass().contains("featured"));
            assertTrue(node.getStyleClass().contains("item"), "the structural class stays");

            item.setContent(null);
            assertNull(node.lookup(".arrow"), "a link now");
            assertTrue(graphic.getParent() != null, "the graphic shows in the bar");
            menu.getItems().remove(link);
            assertEquals(1, menu.lookupAll(".container > .item").size());
            assertNull(graphic.getParent(), "a removed item's graphic is given back");
        });
    }

    // ==================== Helpers ====================

    @SuppressWarnings("unchecked")
    private static CssMetaData<RXNavigationMenu, ?> find(List<CssMetaData<? extends Styleable, ?>> metaData,
                                                         String property) {
        return (CssMetaData<RXNavigationMenu, ?>) metaData.stream()
                .filter(m -> m.getProperty().equals(property))
                .findFirst()
                .orElseThrow(() -> new AssertionError(property + " missing"));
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
