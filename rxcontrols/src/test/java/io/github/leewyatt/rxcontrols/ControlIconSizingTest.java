package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.carousel.DefaultNavigator;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PopupControl;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that built-in control icons keep their CSS preferred size: after CSS is
 * applied, their minimum and maximum size are still locked to the preferred size,
 * so a parent can neither squeeze nor stretch them. A {@code -fx-min-*} or
 * {@code -fx-max-*} rule for one of these icons in the user agent style sheet
 * would replace the lock and fail these tests.
 */
@Tag("ui")
public class ControlIconSizingTest {

    private static final double EPSILON = 1.0e-6;

    /**
     * Starts the JavaFX toolkit; the popup test shows a stage.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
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

    // ==================== Control Icons ====================

    @Test
    public void controlIconsAreLockedToTheirPreferredSize() throws Exception {
        Map<String, Supplier<Node>> cases = new LinkedHashMap<>();
        cases.put(".box > .mark", RXCheckBox::new);
        cases.put(".suffix > .icon", RXDatePicker::new);
        cases.put(".clear-button > .clear-icon", RXMaterialTextField::new);
        cases.put(".reveal-button > .reveal-icon", RXMaterialPasswordField::new);
        cases.put(".indicator-button > .indicator", RXTitledPane::new);
        cases.put(".thumb > .icon", RXSwitchButton::new);
        cases.put(".item > .empty", RXRating::new);
        cases.put(".copy-face > .indicator", RXCopyButton::new);
        cases.put(".arrow-button > .arrow", RXSelectionBox::new);
        cases.put(".arrow", RXMenuButton::new);
        cases.put(".reaction-icon", RXReactionButton::new);
        cases.put(".default-icon", RXAvatar::new);
        cases.put(".item > .arrow", () -> new RXNavigationMenu(RXNavigationMenuItem.of("Products", new Label("x"))));
        runOnFx(() -> cases.forEach((selector, factory) -> {
            Node control = factory.get();
            layOut(new StackPane(control));
            String where = control.getClass().getSimpleName() + " " + selector;
            Node icon = control.lookup(selector);
            assertNotNull(icon, where + " not found");
            assertLocked(icon, where);
        }));
    }

    @Test
    public void carouselAndCompactNavigatorArrowsAreLocked() throws Exception {
        runOnFx(() -> {
            RXCarousel carousel = new RXCarousel();
            DefaultNavigator navigator = new DefaultNavigator();
            navigator.setMaxDots(1);
            carousel.setNavigator(navigator);
            carousel.setPages(new Label("A"), new Label("B"), new Label("C"));
            layOut(new StackPane(carousel));
            Set<Node> carouselArrows = new LinkedHashSet<>(carousel.lookupAll(".previous-button > .arrow"));
            carouselArrows.addAll(carousel.lookupAll(".next-button > .arrow"));
            Node compact = carousel.lookup(".carousel-navigator");
            assertNotNull(compact, "navigator not found");
            Set<Node> compactArrows = compact.lookupAll(".arrow");
            assertEquals(2, compactArrows.size(), "compact navigator arrows");
            carouselArrows.removeAll(compactArrows);
            assertEquals(2, carouselArrows.size(), "carousel arrows");
            carouselArrows.forEach(arrow -> assertLocked(arrow, "RXCarousel arrow"));
            compactArrows.forEach(arrow -> assertLocked(arrow, "DefaultNavigator compact arrow"));
        });
    }

    // Icon-only buttons take their size from the style sheet and are locked to it in
    // code, as the icons are: a button with no text would otherwise be as tall as a
    // line of text.
    @Test
    public void tabCloseAndCompactNavigatorButtonsAreLocked() throws Exception {
        runOnFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            RXTabPane tabs = new RXTabPane(new RXTab("A", new Label("a")));
            tabs.setTabClosingPolicy(RXTabPane.TabClosingPolicy.ALL_TABS);
            layOut(new StackPane(tabs));
            assertLocked(tabs.lookup(".close-button"), "RXTabPane close button");

            RXCarousel carousel = new RXCarousel();
            DefaultNavigator navigator = new DefaultNavigator();
            navigator.setMaxDots(1);
            carousel.setNavigator(navigator);
            carousel.setPages(new Label("A"), new Label("B"), new Label("C"));
            layOut(new StackPane(carousel));
            for (String button : List.of(".previous-button", ".next-button")) {
                String where = "DefaultNavigator compact " + button;
                Region node = (Region) carousel.lookup(".carousel-navigator " + button);
                assertLocked(node, where);
                assertEquals(24.0, node.prefWidth(-1), EPSILON, where + " width");
                assertEquals(24.0, node.prefHeight(-1), EPSILON, where + " height");
                // Modena insets a button's first background by -1 at the bottom, which
                // would draw the round fill a pixel taller than wide.
                assertEquals(Insets.EMPTY, node.getBackground().getFills().get(0).getInsets(), where + " fill insets");
            }
        });
    }

    @Test
    public void selectionBoxPopupChecksAreLocked() throws Exception {
        runOnFx(() -> {
            RXSelectionBox<String> box = new RXSelectionBox<>(
                    FXCollections.observableArrayList("apple", "banana"));
            box.setSelectionMode(SelectionMode.MULTIPLE);
            Stage stage = new Stage();
            try {
                stage.setScene(new Scene(new StackPane(box), 320, 240));
                stage.show();
                box.show();
                PopupControl popup = findPopup();
                assertNotNull(popup, "popup not found");
                Parent root = popup.getScene().getRoot();
                root.applyCss();
                root.layout();
                Set<Node> checks = root.lookupAll(".rx-list-cell > .box > .mark");
                assertFalse(checks.isEmpty(), "popup checks not found");
                checks.forEach(check -> assertLocked(check, "RXSelectionBox popup check"));
            } finally {
                box.hide();
                stage.hide();
            }
        });
    }

    @Test
    public void navigationMenuPanelArrowIsLocked() throws Exception {
        runOnFx(() -> {
            RXNavigationMenuItem item = RXNavigationMenuItem.of("Products", new Label("panel"));
            RXNavigationMenu menu = new RXNavigationMenu(item);
            menu.setAnimated(false);
            RXOverlayPane pane = new RXOverlayPane(new StackPane(menu));
            Stage stage = new Stage();
            try {
                stage.setScene(new Scene(pane, 400, 300));
                stage.show();
                pane.applyCss();
                pane.layout();
                menu.show(item);
                pane.applyCss();
                pane.layout();
                Node arrow = pane.lookup(".rx-navigation-menu > .morph-card > .arrow");
                assertNotNull(arrow, "panel arrow not found");
                assertLocked(arrow, "RXNavigationMenu panel arrow");
            } finally {
                menu.hide();
                stage.hide();
            }
        });
    }

    @Test
    public void tourCloseIconDotsAndCardArrowAreLocked() throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXOverlayPane> paneRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                Label target = new Label("target");
                RXOverlayPane pane = new RXOverlayPane(new StackPane(target));
                Stage stage = new Stage();
                stage.setScene(new Scene(pane, 600, 400));
                stage.show();
                RXTour tour = new RXTour(new RXTourStep(target, "Title", "Text"), new RXTourStep());
                tour.setAnimated(false);
                tour.start(target);
                stageRef.set(stage);
                paneRef.set(pane);
            });
            // The card shows on the pulse after the start.
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            AtomicReference<Node> arrow = new AtomicReference<>();
            while (arrow.get() == null && System.nanoTime() < deadline) {
                Thread.sleep(16);
                runOnFx(() -> arrow.set(paneRef.get().lookup(".rx-tour > .morph-card > .arrow")));
            }
            runOnFx(() -> {
                RXOverlayPane pane = paneRef.get();
                assertLocked(arrow.get(), "RXTour card arrow");
                assertLocked(pane.lookup(".close-button > .icon"), "RXTour close icon");
                assertLocked(pane.lookup(".indicators > .indicator"), "RXTour step dot");
            });
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    // ==================== Helpers ====================

    private static void assertLocked(Node node, String where) {
        Region icon = assertInstanceOf(Region.class, node, where);
        assertEquals(Region.USE_PREF_SIZE, icon.getMinWidth(), where + " min width");
        assertEquals(Region.USE_PREF_SIZE, icon.getMinHeight(), where + " min height");
        assertEquals(Region.USE_PREF_SIZE, icon.getMaxWidth(), where + " max width");
        assertEquals(Region.USE_PREF_SIZE, icon.getMaxHeight(), where + " max height");
        double width = icon.prefWidth(-1);
        double height = icon.prefHeight(-1);
        assertTrue(width > 0 && height > 0, where + " has no preferred size");
        assertEquals(width, icon.minWidth(-1), EPSILON, where + " computed min width");
        assertEquals(width, icon.maxWidth(-1), EPSILON, where + " computed max width");
        assertEquals(height, icon.minHeight(-1), EPSILON, where + " computed min height");
        assertEquals(height, icon.maxHeight(-1), EPSILON, where + " computed max height");
    }

    private static void layOut(Parent root) {
        new Scene(root, 400, 300);
        root.applyCss();
        root.layout();
    }

    private static PopupControl findPopup() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl popup
                    && popup.getStyleClass().contains("rx-selection-box-popup")) {
                return popup;
            }
        }
        return null;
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
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable throwable = error.get();
        if (throwable instanceof Exception exception) {
            throw exception;
        }
        if (throwable instanceof Error failure) {
            throw failure;
        }
    }
}
