package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.skins.RXNavigationMenuSkin;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pointer and state tests for {@link RXNavigationMenuSkin} in a shown window
 * whose root is an {@link RXOverlayPane}: opening on hover after the delay and
 * at once shortly after a close, switching items, clicks and the hover that
 * a click close suppresses, links and disabled items leaving the hover zone,
 * the closing rules (outside press and scroll, actions in the panel, disabled
 * and removed items, a content set to null, leaving the scene), the open
 * trigger, touch, the open item as listeners see it, the missing pane, skin
 * disposal and replacement, following the item, a panel cut off at the edge
 * of a local pane, and the panel's CSS in Modena and AtlantaFX.
 *
 * <p>Pointer events are fired the way the scene posts them, one per node,
 * aimed at the node itself. Most tests turn animation and the delays off.</p>
 */
public class RXNavigationMenuSkinTest {

    private Stage stage;
    private RXOverlayPane pane;
    private VBox page;
    private TextField field;
    private RXNavigationMenu menu;
    private RXNavigationMenuItem products;
    private RXNavigationMenuItem solutions;
    private RXNavigationMenuItem pricing;
    private RXNavigationMenuItem developers;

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

    // ==================== Sizing ====================

    @Test
    public void preferredSizeIncludesPaddingAndKeepsItemTextIntact() throws Exception {
        onFx(() -> {
            products = RXNavigationMenuItem.of("Products");
            pricing = RXNavigationMenuItem.of("Pricing");
            menu = new RXNavigationMenu(products, pricing);
            pane = new RXOverlayPane(new Group(menu));
            new Scene(pane, 600.0, 200.0);
            pane.applyCss();
            double width = menu.prefWidth(-1);
            double height = menu.prefHeight(-1);

            final Insets padding = new Insets(8.0, 16.0, 12.0, 24.0);
            menu.setPadding(padding);
            pane.layout();

            Text productsText = (Text) nodeOf(products).lookup(".text");
            Text pricingText = (Text) nodeOf(pricing).lookup(".text");
            assertAll(
                    () -> assertEquals(width + padding.getLeft() + padding.getRight(), menu.prefWidth(-1)),
                    () -> assertEquals(height + padding.getTop() + padding.getBottom(), menu.prefHeight(-1)),
                    () -> assertEquals(products.getText(), productsText.getText()),
                    () -> assertEquals(pricing.getText(), pricingText.getText()));
        });
    }

    // ==================== Hover ====================

    @Test
    public void hoverOpensAfterTheOpenDelayAndLeavingTheItemFirstCancelsIt() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setShowDelay(Duration.millis(120.0));
            enter(products);
            assertNull(menu.getActiveItem(), "waiting for the delay");
            exit(products);
            enter(solutions);
        });
        waitUntil(() -> menu.getActiveItem() == solutions);
        onFx(() -> {
            assertTrue(panelShown(), "the panel is in the navigation layer");
            assertSame(solutions.getContent(), contentOf());
            exit(solutions);
            exit(menu);
        });
        waitUntil(() -> menu.getActiveItem() == null && !panelShown());
        onFx(() -> {
            menu.setShowDelay(Duration.INDEFINITE);
            enter(menu);
            enter(products);
            assertNull(menu.getActiveItem(), "an indefinite delay never opens on hover");
            press(products);
            assertSame(products, menu.getActiveItem(), "a click still does");
        });
    }

    @Test
    public void enteringAnItemShortlyAfterACloseOpensAtOnce() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setShowDelay(Duration.seconds(10.0));
            enter(menu);
            press(products);
            assertSame(products, menu.getActiveItem());
            pressOn(field);
            assertNull(menu.getActiveItem(), "a press outside closes");
            exit(products);
            enter(solutions);
            assertSame(solutions, menu.getActiveItem(), "within 300 ms of the close: at once, without the delay");
            exit(solutions);
            exit(menu);
            assertNull(menu.getActiveItem(), "opened on hover: leaving closes");
        });
    }

    @Test
    public void movingToAnotherItemSwitchesAndKeepsHowThePanelWasOpened() throws Exception {
        onFx(() -> {
            showMenu();
            enter(menu);
            enter(products);
            assertSame(products, menu.getActiveItem());
            exit(products);
            assertSame(products, menu.getActiveItem(), "the gap between the items is in the hover zone");
            enter(solutions);
            assertSame(solutions, menu.getActiveItem());
            assertSame(solutions.getContent(), contentOf());
            assertNull(products.getContent().getParent(), "without animation the old content leaves at once");
            exit(solutions);
            exit(menu);
            assertNull(menu.getActiveItem(), "still an opening on hover");

            enter(menu);
            press(products);
            exit(products);
            enter(solutions);
            assertSame(solutions, menu.getActiveItem(), "an opening on a click switches on hover too");
            exit(solutions);
            exit(menu);
            assertSame(solutions, menu.getActiveItem(), "and stays open when the pointer leaves");
        });
    }

    @Test
    public void aClickKeepsAHoverOpeningAndASecondClickClosesWithoutReopening() throws Exception {
        onFx(() -> {
            showMenu();
            enter(menu);
            enter(products);
            press(products);
            assertSame(products, menu.getActiveItem(), "a click on the hovered item keeps it open");
            exit(products);
            exit(menu);
            assertSame(products, menu.getActiveItem(), "now open on a click");

            enter(menu);
            enter(products);
            press(products);
            assertNull(menu.getActiveItem(), "a click on the open item closes it");
            // JavaFX fires no second MOUSE_ENTERED while the pointer stays on the item.
            assertNull(menu.getActiveItem(), "the panel stays closed under the still pointer");
            exit(products);
            enter(products);
            assertSame(products, menu.getActiveItem(), "hover opens it again after the pointer left");
        });
    }

    @Test
    public void aLinkOrADisabledItemCountsAsLeavingButTheGapsDoNot() throws Exception {
        List<ActionEvent> actions = new ArrayList<>();
        onFx(() -> {
            showMenu();
            pricing.setOnAction(actions::add);
            enter(menu);
            enter(products);
            exit(products);
            enter(pricing);
            assertNull(menu.getActiveItem(), "a link is outside the hover zone");
            click(pricing);
            assertEquals(1, actions.size());
            assertSame(pricing, actions.get(0).getSource());
            assertSame(menu, actions.get(0).getTarget());
            exit(pricing);

            enter(products);
            assertSame(products, menu.getActiveItem());
            solutions.setDisable(true);
            exit(products);
            moveOver(nodeOf(solutions));
            assertNull(menu.getActiveItem(), "a disabled item is outside the hover zone");

            enter(products);
            moveOver(nodeOf(products));
            exit(products);
            moveOver(gapAfter(nodeOf(products)));
            assertSame(products, menu.getActiveItem(), "the gap is inside");
            press(pricing);
            assertNull(menu.getActiveItem(), "a press on a link closes the panel");
        });
    }

    @Test
    public void thePanelIsPartOfTheHoverZoneAndAPressInItTurnsTheOpeningIntoAClick() throws Exception {
        onFx(() -> {
            showMenu();
            enter(menu);
            enter(products);
            exit(products);
            exit(menu);
            assertNull(menu.getActiveItem());

            enter(menu);
            enter(products);
            enter(card());
            exit(products);
            exit(menu);
            assertSame(products, menu.getActiveItem(), "the pointer is on the panel");
            pressOn(contentOf());
            exit(card());
            assertSame(products, menu.getActiveItem(), "a press in the panel keeps it open");
        });
    }

    // ==================== Closing ====================

    @Test
    public void aPressOrAScrollOutsideTheBarAndThePanelCloses() throws Exception {
        onFx(() -> {
            showMenu();
            menu.show(products);
            pressOn(field);
            assertNull(menu.getActiveItem());

            menu.show(products);
            scrollOn(contentOf());
            assertSame(products, menu.getActiveItem(), "scrolling in the panel");
            scrollOn(field);
            assertNull(menu.getActiveItem(), "scrolling outside the panel");

            menu.show(products);
            scrollOn(nodeOf(solutions));
            assertNull(menu.getActiveItem(), "scrolling over the bar is outside the panel too");
        });
    }

    @Test
    public void anActionOfAButtonOrHyperlinkInThePanelClosesIt() throws Exception {
        onFx(() -> {
            Button button = new Button("Go");
            Button subclass = new Button("Sub") {
            };
            Hyperlink link = new Hyperlink("Docs");
            CheckBox check = new CheckBox("Remember");
            ToggleButton toggle = new ToggleButton("Pin");
            ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("a", "b"));
            showMenu();
            products.setContent(new VBox(button, subclass, link, check, toggle, combo));

            menu.show(products);
            check.fire();
            toggle.fire();
            combo.setValue("b");
            assertSame(products, menu.getActiveItem(), "toggles and value changes keep it open");
            button.fire();
            assertNull(menu.getActiveItem(), "a button closes it");
            menu.show(products);
            subclass.fire();
            assertNull(menu.getActiveItem(), "a subclass of a button too");
            menu.show(products);
            link.fire();
            assertNull(menu.getActiveItem(), "a hyperlink too");

            menu.setHideOnAction(false);
            menu.show(products);
            button.fire();
            assertSame(products, menu.getActiveItem(), "unless hideOnAction is off");
        });
    }

    @Test
    public void disablingRemovingOrClearingTheOpenItemClosesAtOnce() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            menu.show(products);
            products.setDisable(true);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown(), "at once, without fading out");
            products.setDisable(false);

            menu.show(products);
            menu.setDisable(true);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown());
            menu.setDisable(false);

            menu.show(products);
            Node content = products.getContent();
            products.setContent(null);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown());
            assertNull(content.getParent(), "the content is given back");
            products.setContent(content);

            menu.show(products);
            menu.getItems().remove(products);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown());
        });
    }

    @Test
    public void replacingTheOpenItemsContentMorphsToTheNewOne() throws Exception {
        onFx(() -> {
            showMenu();
            menu.show(products);
            Node old = products.getContent();
            Region next = sized(500.0, 200.0);
            products.setContent(next);
            assertSame(products, menu.getActiveItem());
            assertSame(next, contentOf());
            assertNull(old.getParent());
        });
    }

    @Test
    public void leavingTheSceneOrBeingHiddenClosesAtOnce() throws Exception {
        onFx(() -> {
            showMenu();
            menu.setAnimated(true);
            menu.show(products);
            menu.setVisible(false);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown());
            menu.setVisible(true);

            menu.show(products);
            page.getChildren().remove(menu);
            assertNull(menu.getActiveItem());
            assertFalse(panelShown());
            assertNull(products.getContent().getParent());
        });
    }

    @Test
    public void aHoverOpeningBecomesAClickOneWhenTheTriggerTurnsToClick() throws Exception {
        onFx(() -> {
            showMenu();
            enter(menu);
            enter(products);
            menu.setShowTrigger(RXNavigationMenu.ShowTrigger.CLICK);
            exit(products);
            exit(menu);
            assertSame(products, menu.getActiveItem());
            pressOn(field);

            enter(menu);
            enter(solutions);
            assertNull(menu.getActiveItem(), "with CLICK hover does not open");
            press(solutions);
            assertSame(solutions, menu.getActiveItem());
            exit(solutions);
            enter(products);
            assertSame(products, menu.getActiveItem(), "but switches while open");
        });
    }

    @Test
    public void aTouchIsNotAHoverButATapOpens() throws Exception {
        onFx(() -> {
            showMenu();
            Event.fireEvent(menu, pointer(MouseEvent.MOUSE_ENTERED_TARGET, true));
            Event.fireEvent(nodeOf(products), pointer(MouseEvent.MOUSE_ENTERED_TARGET, true));
            assertNull(menu.getActiveItem());
            Event.fireEvent(nodeOf(products), button(MouseEvent.MOUSE_PRESSED, nodeOf(products), true));
            assertSame(products, menu.getActiveItem());
        });
    }

    // ==================== Active item ====================

    @Test
    public void listenersSeeTheOpenItemChangeOnceAndCanOpenOrCloseAnotherFromThere() throws Exception {
        onFx(() -> {
            showMenu();
            List<String> changes = new ArrayList<>();
            menu.activeItemProperty().addListener((obs, oldItem, newItem) ->
                    changes.add(text(oldItem) + "->" + text(newItem)));
            enter(menu);
            enter(products);
            exit(products);
            enter(solutions);
            assertEquals(List.of("null->Products", "Products->Solutions"), changes);
            menu.setAnimated(true);
            pressOn(field);
            assertNull(menu.getActiveItem(), "null as soon as the fade starts");
            assertTrue(panelShown(), "still fading out");
            menu.setAnimated(false);
            menu.show(developers);
            assertFalse(contentOf() == null, "a show during the fade reopens");
            pressOn(field);

            RXNavigationMenu reentrant = menu;
            AtomicBoolean redirect = new AtomicBoolean(true);
            reentrant.activeItemProperty().addListener((obs, oldItem, newItem) -> {
                if (newItem == products && redirect.getAndSet(false)) {
                    reentrant.show(solutions);
                }
            });
            reentrant.show(products);
            assertSame(solutions, reentrant.getActiveItem(), "the newest request wins");
            assertSame(solutions.getContent(), contentOf());
            pressOn(field);

            reentrant.activeItemProperty().addListener((obs, oldItem, newItem) -> {
                if (newItem == developers) {
                    reentrant.hide();
                }
            });
            reentrant.show(developers);
            assertNull(reentrant.getActiveItem());
            assertFalse(panelShown());
        });
    }

    // ==================== Overlay pane ====================

    @Test
    public void withoutAnOverlayPaneTheMenuWarnsOnceAndShowThrows() throws Exception {
        List<String> warnings = new CopyOnWriteArrayList<>();
        Logger logger = Logger.getLogger(RXNavigationMenu.class.getName());
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        logger.addHandler(handler);
        try {
            onFx(() -> {
                products = RXNavigationMenuItem.of("Products", sized(300.0, 120.0));
                menu = new RXNavigationMenu(products);
                menu.setShowDelay(Duration.ZERO);
                stage = new Stage();
                stage.setScene(new Scene(new StackPane(menu), 600.0, 400.0));
                stage.show();
                menu.applyCss();
                menu.layout();
                assertEquals(1, warnings.size(), "the first check, once the window shows");
                assertTrue(warnings.get(0).startsWith("RXNavigationMenu: no RXOverlayPane"), warnings.get(0));
                enter(menu);
                enter(products);
                press(products);
                assertNull(menu.getActiveItem(), "nothing opens");
                assertEquals(1, warnings.size(), "logged once for the menu");
                assertThrows(IllegalStateException.class, () -> menu.show(products));
            });
        } finally {
            logger.removeHandler(handler);
        }
    }

    // ==================== Lifecycle ====================

    @Test
    public void disposingTheSkinClosesAndGivesTheContentBackAndANewSkinReopens() throws Exception {
        onFx(() -> {
            showMenu();
            menu.show(products);
            Node content = products.getContent();
            menu.setSkin(new ReplacementSkin(menu));
            assertNull(content.getParent(), "the content is given back");
            assertFalse(panelShown());
            assertNull(menu.getActiveItem(), "the open item goes back to null");

            menu.setSkin(new RXNavigationMenuSkin(menu));
            menu.show(products);
            assertSame(content, contentOf(), "the new skin opens it");
        });

        AtomicReference<RXNavigationMenuItem> reopened = new AtomicReference<>();
        onFx(() -> {
            // show() while no skin answers: the next skin opens it.
            menu.setSkin(new ReplacementSkin(menu));
            menu.show(solutions);
            menu.setSkin(new RXNavigationMenuSkin(menu));
        });
        waitUntil(() -> {
            reopened.set(menu.getActiveItem());
            return panelShown();
        });
        assertSame(solutions, reopened.get());
    }

    @Test
    public void aSkinThatIsNotInstalledLeavesTheGraphicsAlone() throws Exception {
        onFx(() -> {
            showMenu();
            Label graphic = new Label("*");
            products.setGraphic(graphic);
            Parent before = graphic.getParent();
            new RXNavigationMenuSkin(menu);
            assertSame(before, graphic.getParent());
            menu.setSkin(new RXNavigationMenuSkin(menu));
            assertSame(before, graphic.getParent(), "a second skin of the same class is ignored");
        });
    }

    // ==================== Following ====================

    @Test
    public void thePanelFollowsTheItemTheMenuAndThePane() throws Exception {
        AtomicReference<Double> x = new AtomicReference<>();
        onFx(() -> {
            showMenu();
            menu.show(solutions);
            x.set(card().getLayoutX());
            products.setText("Products and more products");
        });
        waitUntil(() -> card().getLayoutX() > x.get() + 20.0);
        onFx(() -> {
            assertCentered();
            x.set(card().getLayoutX());
            page.setPadding(new Insets(0.0, 0.0, 0.0, 60.0));
        });
        waitUntil(() -> card().getLayoutX() > x.get() + 50.0);
        onFx(() -> {
            assertCentered();
            stage.setWidth(500.0);
        });
        waitUntil(() -> card().getLayoutX() + card().getWidth() <= pane.getWidth() - 8.0 + 0.5);
    }

    @Test
    public void turningTheArrowOffWhileOpenMovesThePanelUpToTheGap() throws Exception {
        AtomicReference<Double> y = new AtomicReference<>();
        onFx(() -> {
            showMenu();
            menu.show(products);
            assertNotNull(card().lookup(".arrow"));
            y.set(card().getLayoutY());
            menu.setArrowVisible(false);
        });
        waitUntil(() -> card().lookup(".arrow") == null);
        onFx(() -> assertEquals(y.get() - 7.0, card().getLayoutY(), 1e-9, "the gap no longer includes the arrow"));
    }

    @Test
    public void showBeforeTheFirstLayoutIsPlacedOnTheNextPulse() throws Exception {
        onFx(() -> {
            showMenu();
            RXNavigationMenuItem late = RXNavigationMenuItem.of("Late", sized(200.0, 80.0));
            RXNavigationMenu second = new RXNavigationMenu(late);
            second.setAnimated(false);
            page.getChildren().add(second);
            menu = second;
            menu.applyCss();
            menu.show(late);
            assertSame(late, menu.getActiveItem());
        });
        waitUntil(() -> {
            Bounds item = nodeOf(menu.getItems().get(0)).localToScene(
                    nodeOf(menu.getItems().get(0)).getLayoutBounds());
            return item.getWidth() > 0.0 && Math.abs(card().getLayoutY() - (item.getMaxY() + 4.0 + 7.0)) < 0.5;
        });
    }

    @Test
    public void aPanelWiderThanALocalPaneIsCutOffAtItsEdge() throws Exception {
        onFx(() -> {
            Region wide = sized(480.0, 80.0);
            wide.setStyle("-fx-background-color: red;");
            RXNavigationMenuItem item = RXNavigationMenuItem.of("Wide", wide);
            menu = new RXNavigationMenu(item);
            menu.setAnimated(false);
            pane = new RXOverlayPane(new VBox(menu));
            pane.setMinWidth(220.0);
            pane.setPrefWidth(220.0);
            pane.setMaxWidth(220.0);
            // Without a background, as most panes: one with a background
            // paints over the panel, as it comes later.
            Region neighbour = new Region();
            HBox.setHgrow(neighbour, Priority.ALWAYS);
            HBox root = new HBox(pane, neighbour);
            stage = new Stage();
            stage.setScene(new Scene(root, 760.0, 400.0));
            stage.show();
            root.applyCss();
            root.layout();
            menu.show(item);
            Bounds panel = card().localToScene(card().getLayoutBounds());
            assertTrue(panel.getMaxX() > 400.0, "the panel reaches past the pane");
            WritableImage image = stage.getScene().snapshot(null);
            int y = (int) panel.getCenterY();
            Color inside = image.getPixelReader().getColor(100, y);
            Color outside = image.getPixelReader().getColor(321, y);
            assertTrue(inside.getRed() > 0.9 && inside.getGreen() < 0.1, "inside the pane: " + inside);
            assertTrue(outside.getRed() > 0.9 && outside.getGreen() > 0.9, "beyond it: " + outside);
        });
    }

    @Test
    public void aPanelThatDoesNotFitBelowOpensAbove() throws Exception {
        onFx(() -> {
            showMenu();
            page.getChildren().remove(menu);
            StackPane bottom = new StackPane(menu);
            bottom.setPrefHeight(560.0);
            menu.setMaxHeight(Region.USE_PREF_SIZE);
            StackPane.setAlignment(menu, Pos.BOTTOM_LEFT);
            page.getChildren().add(0, bottom);
            pane.applyCss();
            pane.layout();
            menu.show(products);
            Bounds item = nodeOf(products).localToScene(nodeOf(products).getLayoutBounds());
            assertTrue(card().getLayoutY() + card().getHeight() <= item.getMinY(), "above the item");
            assertTrue(card().getPseudoClassStates().contains(PseudoClass.getPseudoClass("arrow-bottom")));
        });
    }

    // ==================== CSS ====================

    @Test
    public void thePanelIsStyledThroughTheMenu() throws Exception {
        onFx(() -> {
            showMenu();
            menu.getStyleClass().add("my-nav");
            stage.getScene().getStylesheets().add("data:text/css,"
                    + ".my-nav > .morph-card > .viewport > .content-wrapper { -fx-padding: 24; }");
            menu.show(products);
            Region card = card();
            assertTrue(card.getStyleClass().contains("morph-card"));
            Region slot = (Region) contentOf().getParent();
            assertEquals(24.0, slot.getPadding().getTop(), 1e-9, "a rule through the menu's style class");
            assertEquals(300.0 + 48.0 + 2.0, card.getWidth(), 1e-9);
        });
    }

    @Test
    public void theBarAndThePanelResolveTheirTokensInBothThemes() throws Exception {
        List<String> modena = captureCssMessages(() -> {
            showMenu();
            menu.show(products);
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
        });
        assertTrue(unresolved(modena).isEmpty(), "unresolved: " + unresolved(modena));
        List<String> atlantafx;
        try {
            atlantafx = captureCssMessages(() -> {
                stage.hide();
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                showMenu(true);
                menu.show(products);
                stage.getScene().getRoot().applyCss();
                stage.getScene().getRoot().layout();
                assertTrue(card().getBackground() != null && !card().getBackground().getFills().isEmpty());
            });
        } finally {
            onFx(() -> {
                stage.hide();
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            });
        }
        assertTrue(unresolved(atlantafx).isEmpty(), "unresolved: " + unresolved(atlantafx));
    }

    // ==================== Helpers ====================

    private static List<String> unresolved(List<String> messages) {
        return messages.stream()
                .filter(m -> m.contains("Could not resolve") || m.contains("while converting value for")
                        || m.contains("while resolving lookups for"))
                .filter(m -> m.contains("rx-") || m.contains("rx-controls.css"))
                .toList();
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
            onFx(fxBody);
        } finally {
            root.removeHandler(handler);
        }
        return messages;
    }

    private void showMenu() {
        showMenu(false);
    }

    private void showMenu(boolean atlantafx) {
        products = RXNavigationMenuItem.of("Products", sized(300.0, 120.0));
        solutions = RXNavigationMenuItem.of("Solutions", sized(200.0, 160.0));
        pricing = RXNavigationMenuItem.of("Pricing");
        developers = RXNavigationMenuItem.of("Developers", sized(400.0, 100.0));
        menu = new RXNavigationMenu(products, solutions, pricing, developers);
        menu.setAnimated(false);
        menu.setShowDelay(Duration.ZERO);
        menu.setHideDelay(Duration.ZERO);
        field = new TextField("page");
        page = new VBox(menu, field);
        pane = new RXOverlayPane(page);
        stage = new Stage();
        stage.setScene(new Scene(pane, 900.0, 600.0));
        if (atlantafx) {
            RXAtlantaFXThemeBridge.install(stage.getScene());
        }
        stage.show();
        pane.applyCss();
        pane.layout();
    }

    private Node nodeOf(RXNavigationMenuItem item) {
        for (Node node : menu.lookupAll(".container > .item")) {
            Label label = (Label) node.lookup(".label");
            if (label != null && item.getText().equals(label.getText())) {
                return node;
            }
        }
        throw new AssertionError("no node for " + item.getText());
    }

    private Region card() {
        Node layer = pane.getChildrenUnmodifiable().stream()
                .filter(n -> n.getClass().getSimpleName().equals("NavigationPanelLayer"))
                .findFirst().orElse(null);
        if (layer == null) {
            return null;
        }
        return (Region) ((Parent) layer).getChildrenUnmodifiable().stream()
                .filter(n -> n.getStyleClass().contains("morph-card"))
                .findFirst().orElse(null);
    }

    private boolean panelShown() {
        return card() != null;
    }

    private Node contentOf() {
        Region card = card();
        if (card == null) {
            return null;
        }
        for (Node slot : card.lookupAll(".content-wrapper")) {
            if (slot.getOpacity() > 0.0 && !((Parent) slot).getChildrenUnmodifiable().isEmpty()) {
                return ((Parent) slot).getChildrenUnmodifiable().get(0);
            }
        }
        return null;
    }

    private void assertCentered() {
        Node node = nodeOf(menu.getActiveItem());
        Bounds item = node.localToScene(node.getLayoutBounds());
        Region arrow = (Region) card().lookup(".arrow");
        assertNotNull(arrow);
        Bounds tip = arrow.localToScene(arrow.getLayoutBounds());
        assertEquals(item.getCenterX(), tip.getCenterX(), 1.0, "the arrow points at the item's center");
    }

    // A point in the container between the item and the next one.
    private Point2D gapAfter(Node node) {
        Bounds b = node.localToScene(node.getLayoutBounds());
        return new Point2D(b.getMaxX() + 2.0, b.getCenterY());
    }

    private void moveOver(Node node) {
        Bounds b = node.localToScene(node.getLayoutBounds());
        moveOver(new Point2D(b.getCenterX(), b.getCenterY()));
    }

    private void moveOver(Point2D scene) {
        Node container = menu.lookup(".container");
        Event.fireEvent(container, new MouseEvent(MouseEvent.MOUSE_MOVED, scene.getX(), scene.getY(),
                scene.getX(), scene.getY(), MouseButton.NONE, 0, false, false, false, false,
                false, false, false, false, false, false, null));
    }

    private void enter(RXNavigationMenuItem item) {
        enter(nodeOf(item));
    }

    private void exit(RXNavigationMenuItem item) {
        exit(nodeOf(item));
    }

    private void press(RXNavigationMenuItem item) {
        pressOn(nodeOf(item));
    }

    private void click(RXNavigationMenuItem item) {
        Node node = nodeOf(item);
        pressOn(node);
        Event.fireEvent(node, button(MouseEvent.MOUSE_RELEASED, node, false));
        Event.fireEvent(node, button(MouseEvent.MOUSE_CLICKED, node, false));
    }

    // The scene posts one enter or exit per node, aimed at the node itself.
    private static void enter(Node node) {
        Event.fireEvent(node, pointer(MouseEvent.MOUSE_ENTERED_TARGET, false));
    }

    private static void exit(Node node) {
        Event.fireEvent(node, pointer(MouseEvent.MOUSE_EXITED_TARGET, false));
    }

    // A press goes through the scene, where the menu listens for presses outside.
    private static void pressOn(Node node) {
        MouseEvent event = button(MouseEvent.MOUSE_PRESSED, node, false);
        Event.fireEvent(node, event);
    }

    private static void scrollOn(Node node) {
        Bounds b = node.localToScene(node.getLayoutBounds());
        Event.fireEvent(node, new ScrollEvent(ScrollEvent.SCROLL, b.getCenterX(), b.getCenterY(),
                b.getCenterX(), b.getCenterY(), false, false, false, false, false, false, 0.0, -10.0, 0.0, -10.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0, ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0, new PickResult(node, b.getCenterX(), b.getCenterY())));
    }

    private static MouseEvent pointer(EventType<MouseEvent> type, boolean synthesized) {
        return new MouseEvent(type, 0, 0, 0, 0, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, synthesized, false, false, null);
    }

    private static MouseEvent button(EventType<MouseEvent> type, Node node, boolean synthesized) {
        Bounds b = node.localToScene(node.getLayoutBounds());
        return new MouseEvent(type, b.getCenterX(), b.getCenterY(), b.getCenterX(), b.getCenterY(),
                MouseButton.PRIMARY, 1, false, false, false, false, type == MouseEvent.MOUSE_PRESSED,
                false, false, synthesized, false, true, new PickResult(node, b.getCenterX(), b.getCenterY()));
    }

    private static Region sized(double width, double height) {
        Region region = new Region();
        region.setPrefSize(width, height);
        return region;
    }

    private static String text(RXNavigationMenuItem item) {
        return item == null ? "null" : item.getText();
    }

    // A skin of another class, for replacing the default one.
    private static final class ReplacementSkin extends SkinBase<RXNavigationMenu> {
        private ReplacementSkin(RXNavigationMenu control) {
            super(control);
        }
    }

    private static void waitUntil(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            AtomicBoolean met = new AtomicBoolean();
            onFx(() -> met.set(condition.getAsBoolean()));
            if (met.get()) {
                return;
            }
            Thread.sleep(16);
        }
        throw new AssertionError("condition not met in time");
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
