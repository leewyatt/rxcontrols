package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.carousel.DefaultNavigator;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PopupControl;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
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
        cases.put(".builtin-clear-button > .clear-icon", RXMaterialTextField::new);
        cases.put(".builtin-reveal-button > .reveal-icon", RXMaterialPasswordField::new);
        cases.put(".indicator-button > .indicator", RXTitledPane::new);
        cases.put(".thumb > .icon", RXSwitchButton::new);
        cases.put(".item > .empty", RXRating::new);
        cases.put(".copy-face > .indicator", RXCopyButton::new);
        cases.put(".arrow-button > .arrow", RXSelectBox::new);
        cases.put(".arrow", RXMenuButton::new);
        cases.put(".reaction-icon", RXReactionButton::new);
        cases.put(".default-icon", RXAvatar::new);
        cases.put(".item > .arrow", () -> new RXNavigationMenu(RXNavigationMenuItem.of("Products", new Label("x"))));
        cases.put(".previous-button > .arrow", RXPagination::new);
        cases.put(".next-button > .arrow", RXPagination::new);
        cases.put(".increment-button > .icon", RXNumberSpinner::new);
        cases.put(".decrement-button > .icon", RXNumberSpinner::new);
        cases.put(".step > .container > .indicator", () -> new RXStepper(new RXStep("A")));
        cases.put(".indicator > .check", () -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"));
            stepper.next();
            return stepper;
        });
        cases.put(".indicator > .error-icon", () -> {
            RXStep step = new RXStep("A");
            step.setValidation(new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED));
            RXStepper stepper = new RXStepper(step, new RXStep("B"));
            stepper.next();
            return stepper;
        });
        cases.put(".prompt > .icon", RXFileUploadView::new);
        cases.put(".item > .thumbnail", ControlIconSizingTest::fileUpload);
        cases.put(".item > .thumbnail > .icon", ControlIconSizingTest::fileUpload);
        cases.put(".item > .action-button > .icon", ControlIconSizingTest::fileUpload);
        cases.put(".item > .action-button > .indicator", () -> {
            RXFileUploadView upload = fileUpload();
            upload.uploadAll();
            return upload;
        });
        cases.put(".item > .remove-button > .icon", ControlIconSizingTest::fileUpload);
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
       
            DefaultNavigator dotted = new DefaultNavigator();
            RXCarousel withDots = new RXCarousel();
            withDots.setNavigator(dotted);
            withDots.setPages(new Label("A"), new Label("B"));
            layOut(new StackPane(withDots));
            Set<Node> dots = withDots.lookupAll(".dot-indicator > .dot");
            assertEquals(2, dots.size(), "navigator dots");
            dots.forEach(dot -> assertLocked(dot, "DefaultNavigator dot"));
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
    public void paginationNavigationButtonsAreLocked() throws Exception {
        runOnFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            RXPagination pagination = new RXPagination();
            layOut(new StackPane(pagination));
            for (String button : List.of(".previous-button", ".next-button")) {
                String where = "RXPagination " + button;
                Region node = (Region) pagination.lookup(button);
                assertLocked(node, where);
                assertEquals(node.prefWidth(-1), node.prefHeight(-1), EPSILON, where + " is square");
                assertEquals(Insets.EMPTY, node.getBackground().getFills().get(0).getInsets(), where + " fill insets");
            }
        });
    }

    @Test
    public void fileUploadRowButtonsAreLocked() throws Exception {
        runOnFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            RXFileUploadView upload = fileUpload();
            StackPane root = new StackPane(upload);
            root.setStyle("-fx-font-size: 12px;");
            layOut(root);
            for (String button : List.of(".action-button", ".remove-button")) {
                String where = "RXFileUploadView " + button;
                Region node = (Region) upload.lookup(button);
                assertLocked(node, where);
                assertEquals(24.0, node.prefWidth(-1), 1.0, where + " width");
                assertEquals(node.prefWidth(-1), node.prefHeight(-1), EPSILON, where + " is square");
                assertEquals(Insets.EMPTY, node.getBackground().getFills().get(0).getInsets(), where + " fill insets");
            }
        });
    }

    @Test
    public void paginationPageButtonsAreAsTallAsTheArrows() throws Exception {
        runOnFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            RXPagination pagination = new RXPagination();
            pagination.getModel().setTotalItems(1000);
            pagination.getModel().setCurrentPageIndex(97);
            StackPane root = new StackPane(pagination);
            root.setStyle("-fx-font-size: 12px;");
            layOut(root);
            double arrowHeight = ((Region) pagination.lookup(".previous-button")).prefHeight(-1);
            for (Node node : pagination.lookupAll(".page-button")) {
                Region button = (Region) node;
                assertEquals(arrowHeight, button.prefHeight(-1), 1.0, "page button height");
                assertTrue(button.prefWidth(-1) >= button.prefHeight(-1), "page button at least square");
            }
        });
    }

    @Test
    public void paginationInputsAreAsTallAsThePageButtonsInModenaAndAtlantaFX() throws Exception {
        runOnFx(() -> {
            Map<String, String> themes = new LinkedHashMap<>();
            themes.put("Modena", Application.STYLESHEET_MODENA);
            themes.put("Primer Light", new PrimerLight().getUserAgentStylesheet());
            themes.put("Cupertino Light", new CupertinoLight().getUserAgentStylesheet());
            try {
                for (Map.Entry<String, String> theme : themes.entrySet()) {
                    Application.setUserAgentStylesheet(theme.getValue());
                    for (String fontSize : List.of("12px", "14px", "16px")) {
                        RXPagination full = new RXPagination();
                        full.getModel().setTotalItems(1000);
                        full.setPageSizeSelectorVisible(true);
                        full.setPageJumperVisible(true);
                        RXPagination editable = new RXPagination();
                        editable.getModel().setTotalItems(1000);
                        editable.setDisplayMode(RXPagination.DisplayMode.COMPACT_EDITABLE);
                        VBox root = new VBox(full, editable);
                        root.setStyle("-fx-font-size: " + fontSize + ";");
                        Scene scene = new Scene(root, 800, 200);
                        if (!theme.getValue().equals(Application.STYLESHEET_MODENA)) {
                            RXAtlantaFXThemeBridge.install(scene);
                        }
                        root.applyCss();
                        root.layout();
                        String where = " in " + theme.getKey() + " at " + fontSize;
                        double pageButton = prefHeight(full, ".page-button");
                        assertEquals(pageButton, prefHeight(full, ".page-size-selector"), 1.0, "page size selector" + where);
                        assertEquals(pageButton, prefHeight(full, ".page-jumper > .page-field"), 1.0, "page jumper field" + where);
                        assertEquals(pageButton, prefHeight(editable, ".page-editor > .page-field"), 1.0, "page editor field" + where);
                    }
                }
            } finally {
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            }
        });
    }

    @Test
    public void selectBoxPopupChecksAreLocked() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(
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
                checks.forEach(check -> assertLocked(check, "RXSelectBox popup check"));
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

    // ==================== Em Sizing ====================

    // Icons beside text are sized in em, so at a 24px font they are twice their
    // 12px-base size. Width or height NaN: that axis is laid out by the skin.
    @Test
    public void iconsBesideTextFollowTheFontSize() throws Exception {
        final double fontSize = 24.0;
        List<EmCase> cases = List.of(
                new EmCase(".copy-face > .indicator", 14, 14, RXCopyButton::new),
                new EmCase(".item > .empty", 20, 19, RXRating::new),
                new EmCase(".reaction-icon", 20, 20, RXReactionButton::new),
                new EmCase(".empty-icon", 48, 48, () -> {
                    RXStatePane pane = new RXStatePane();
                    pane.setAnimated(false);
                    pane.setState(RXStatePane.State.EMPTY);
                    return pane;
                }),
                new EmCase(".item > .arrow", 8, 5,
                        () -> new RXNavigationMenu(RXNavigationMenuItem.of("Products", new Label("x")))),
                new EmCase(".item > .disclosure > .arrow", 10, 6, () -> {
                    RXSidebar sidebar = new RXSidebar();
                    RXSidebarItem group = RXSidebarItem.of("Group");
                    group.getItems().add(RXSidebarItem.of("Child"));
                    sidebar.getItems().add(group);
                    return sidebar;
                }),
                new EmCase(".separator > .icon", 4, 9, () -> new RXBreadcrumbBar<>("Home", "Docs")),
                new EmCase(".previous-button", 23, 23, RXPagination::new),
                new EmCase(".previous-button > .arrow", 6, 9.6, RXPagination::new),
                new EmCase(".selection-indicator > .check", 14, 14, () -> {
                    RXMenuList list = new RXMenuList();
                    list.getItems().add(RXMenuItem.checkbox("Check", new SimpleBooleanProperty(true)));
                    return list;
                }),
                new EmCase(".track", Double.NaN, 4, RXSlider::new),
                new EmCase(".fill", Double.NaN, 6, RXSlider::new),
                new EmCase(".track", Double.NaN, 3, () -> withStyleClass(new RXSlider(), "small")),
                new EmCase(".fill", Double.NaN, 4, () -> withStyleClass(new RXSlider(), "small")),
                new EmCase(".track", Double.NaN, 6, () -> withStyleClass(new RXSlider(), "large")),
                new EmCase(".fill", Double.NaN, 8, () -> withStyleClass(new RXSlider(), "large")),
                new EmCase(".tick-mark", 2, 2, () -> {
                    RXSlider slider = new RXSlider(0, 10, 5);
                    slider.setMajorTickUnit(5);
                    slider.setShowTickMarks(true);
                    return slider;
                }),
                new EmCase(".track", Double.NaN, 4, RXRangeSlider::new),
                new EmCase(".fill", Double.NaN, 6, RXRangeSlider::new));
        runOnFx(() -> {
            List<String> mismatches = new ArrayList<>();
            double scale = fontSize / 12.0;
            for (EmCase c : cases) {
                Control control = c.factory().get();
                control.setStyle("-fx-font-size: " + fontSize + "px;");
                layOut(new StackPane(control));
                String where = control.getClass().getSimpleName() + " " + control.getStyleClass() + " " + c.selector();
                Region icon = assertInstanceOf(Region.class, control.lookup(c.selector()), where + " not found");
                if (!Double.isNaN(c.width()) && Math.abs(c.width() * scale - icon.prefWidth(-1)) > 1.0) {
                    mismatches.add(where + " width " + icon.prefWidth(-1));
                }
                if (Math.abs(c.height() * scale - icon.prefHeight(-1)) > 1.0) {
                    mismatches.add(where + " height " + icon.prefHeight(-1));
                }
            }
            assertTrue(mismatches.isEmpty(), String.join("\n", mismatches));
        });
    }

    private record EmCase(String selector, double width, double height, Supplier<? extends Control> factory) {
    }

    private static <T extends Control> T withStyleClass(T control, String styleClass) {
        control.getStyleClass().add(styleClass);
        return control;
    }

    // ==================== Helpers ====================

    // One file that can be uploaded; the file is only a name, nothing opens it.
    private static RXFileUploadView fileUpload() {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setUploadHandler(run -> new CompletableFuture<>());
        upload.getItems().add(new RXFileItem(new File("photo-001.jpg"), 1200L));
        return upload;
    }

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

    private static double prefHeight(Parent parent, String selector) {
        return ((Region) parent.lookup(selector)).prefHeight(-1);
    }

    private static void layOut(Parent root) {
        new Scene(root, 400, 300);
        root.applyCss();
        root.layout();
    }

    private static PopupControl findPopup() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl popup
                    && popup.getStyleClass().contains("rx-select-box-popup")) {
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
