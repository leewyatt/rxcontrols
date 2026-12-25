package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXTabPaneSkin;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Side;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless skin tests for {@link RXTabPaneSkin}: selected/first/last pseudo-classes,
 * cell mirroring of {@code id/style/styleClass}, indicator geometry targets, content
 * detach, the no-selection render, keyboard navigation (automatic + manual), and
 * accessibility roles/attributes. Visual concerns (ripple, focus-ring look, slide
 * animation frames) are left to real-machine verification.
 */
public class RXTabPaneSkinTest {

    private static final double EPSILON = 0.5;
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass FIRST = PseudoClass.getPseudoClass("first");
    private static final PseudoClass LAST = PseudoClass.getPseudoClass("last");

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

    // ==================== Skin & pseudo-classes ====================

    @Test
    public void skinTypeAndLayoutDoNotThrow() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            assertInstanceOf(RXTabPaneSkin.class, pane.getSkin());
        });
    }

    @Test
    public void selectedPseudoClassTracksSelection() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(1);
            pane.layout();
            assertFalse(cellAt(pane, 0).getPseudoClassStates().contains(SELECTED));
            assertTrue(cellAt(pane, 1).getPseudoClassStates().contains(SELECTED));
        });
    }

    @Test
    public void firstAndLastPseudoClasses() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            assertTrue(cellAt(pane, 0).getPseudoClassStates().contains(FIRST));
            assertTrue(cellAt(pane, 2).getPseudoClassStates().contains(LAST));
            assertFalse(cellAt(pane, 1).getPseudoClassStates().contains(FIRST));
            assertFalse(cellAt(pane, 1).getPseudoClassStates().contains(LAST));
        });
    }

    // ==================== Header sizing ====================

    @Test
    public void horizontalHeaderKeepsItsMinimumHeightAndFitsTallGraphicsAboveTheBorder() throws Exception {
        runOnFx(() -> {
            RXTabPane plain = laidOut(new RXTabPane(new RXTab("Products")));
            assertEquals(48.0, ((Region) plain.lookup(".header")).getHeight());

            RXTab tab = new RXTab("Products");
            tab.setGraphic(new Rectangle(40, 40));
            RXTabPane pane = laidOut(new RXTabPane(tab));
            Region cell = (Region) cellAt(pane, 0);
            assertEquals(cell.prefHeight(cell.getWidth()), cell.getHeight(), EPSILON);
        });
    }

    @ParameterizedTest
    @EnumSource(Side.class)
    public void tabsFitInsideThePaddedHeaderAtPreferredSize(Side side) throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(new RXTab("Products"), new RXTab("Pricing"));
            pane.setSide(side);
            Pane root = new Pane(pane);
            Scene scene = new Scene(root, 640, 400);
            scene.getStylesheets().add("data:text/css,.rx-tab-pane > .header { -fx-padding: 13 11 19 17; }");
            root.applyCss();
            root.layout();

            Region header = (Region) pane.lookup(".header");
            Region first = (Region) cellAt(pane, 0);
            Region last = (Region) cellAt(pane, 1);
            assertAll(
                    () -> assertEquals(first.prefWidth(-1), first.getWidth(), EPSILON),
                    () -> assertEquals(first.prefHeight(first.getWidth()), first.getHeight(), EPSILON),
                    () -> assertEquals(header.getHeight() - header.snappedBottomInset(),
                            last.getLayoutY() + last.getHeight(), EPSILON));
        });
    }

    @ParameterizedTest
    @EnumSource(value = RXTabPane.Variant.class, names = {"STANDARD", "SCROLLABLE"})
    public void changingHeaderPaddingUpdatesMinimumAndPreferredStripLength(RXTabPane.Variant variant) throws Exception {
        runOnFx(() -> {
            final Insets padding = new Insets(9.0, 11.0, 13.0, 17.0);
            for (Side side : new Side[]{Side.TOP, Side.LEFT}) {
                RXTabPane pane = new RXTabPane(new RXTab("Products"), new RXTab("Pricing"));
                pane.setSide(side);
                pane.setVariant(variant);
                laidOut(pane);
                double min = side.isVertical() ? pane.minHeight(-1) : pane.minWidth(-1);
                double pref = side.isVertical() ? pane.prefHeight(-1) : pane.prefWidth(-1);
                double extra = side.isVertical() ? padding.getTop() + padding.getBottom()
                        : padding.getLeft() + padding.getRight();

                ((Region) pane.lookup(".header")).setPadding(padding);
                assertAll(side.toString(),
                        () -> assertEquals(min + extra, side.isVertical() ? pane.minHeight(-1) : pane.minWidth(-1)),
                        () -> assertEquals(pref + extra, side.isVertical() ? pane.prefHeight(-1) : pane.prefWidth(-1)));
            }
        });
    }

    @Test
    public void renamingATabWidensTheLeftHeaderWithoutChangingSelection() throws Exception {
        runOnFx(() -> {
            RXTab settings = tab("Settings");
            RXTabPane pane = new RXTabPane(settings, tab("Home"));
            pane.setSide(Side.LEFT);
            laidOut(pane);
            double width = pane.prefWidth(-1);

            settings.setText("Account and privacy settings");
            pane.getScene().getRoot().layout();

            Region cell = (Region) cellAt(pane, 0);
            assertAll(
                    () -> assertTrue(pane.prefWidth(-1) > width),
                    () -> assertEquals(cell.prefWidth(-1), cell.getWidth(), EPSILON));
        });
    }

    @Test
    public void changingTheGraphicAndItsPositionResizesTheTopHeader() throws Exception {
        runOnFx(() -> {
            RXTab settings = tab("Settings");
            RXTabPane pane = laidOut(new RXTabPane(settings));
            Region cell = (Region) cellAt(pane, 0);
            double height = pane.prefHeight(-1);

            settings.setGraphic(new Rectangle(32, 64));
            pane.getScene().getRoot().layout();
            double withGraphic = pane.prefHeight(-1);
            assertTrue(withGraphic > height);
            assertEquals(cell.prefHeight(cell.getWidth()), cell.getHeight(), EPSILON);

            settings.setContentDisplay(ContentDisplay.TOP);
            pane.getScene().getRoot().layout();
            assertTrue(pane.prefHeight(-1) > withGraphic);
            assertEquals(cell.prefHeight(cell.getWidth()), cell.getHeight(), EPSILON);
        });
    }

    @Test
    public void preferredWidthTracksCloseButtonVisibility() throws Exception {
        runOnFx(() -> {
            RXTab settings = tab("Settings");
            RXTabPane pane = new RXTabPane(settings);
            pane.setTabClosingPolicy(RXTabPane.TabClosingPolicy.ALL_TABS);
            laidOut(pane);
            double withButton = pane.prefWidth(-1);

            settings.setClosable(false);
            pane.getScene().getRoot().layout();
            double withoutButton = pane.prefWidth(-1);
            assertTrue(withoutButton < withButton);

            settings.setClosable(true);
            assertEquals(withButton, pane.prefWidth(-1));
            pane.setTabClosingPolicy(RXTabPane.TabClosingPolicy.UNAVAILABLE);
            assertEquals(withoutButton, pane.prefWidth(-1));
        });
    }

    // ==================== Cell mirroring ====================

    @Test
    public void cellMirrorsStyleClass() throws Exception {
        runOnFx(() -> {
            RXTab a = tab("A");
            RXTabPane pane = laidOut(new RXTabPane(a, tab("B")));
            a.getStyleClass().add("highlight");
            Node cell = cellAt(pane, 0);
            assertTrue(cell.getStyleClass().contains("highlight"));
            // The structural class is preserved alongside the mirrored user class.
            assertTrue(cell.getStyleClass().contains("tab"));
        });
    }

    @Test
    public void cellMirrorsIdAndStyle() throws Exception {
        runOnFx(() -> {
            RXTab a = tab("A");
            RXTabPane pane = laidOut(new RXTabPane(a, tab("B")));
            a.setId("first-tab");
            a.setStyle("-fx-opacity: 0.5;");
            Node cell = cellAt(pane, 0);
            assertEquals("first-tab", cell.getId());
            assertTrue(cell.getStyle().contains("-fx-opacity"));
        });
    }

    // ==================== Indicator geometry ====================

    @Test
    public void indicatorVisibleAtSelectedCellSnapped() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setAnimated(false);
            laidOut(pane);
            pane.getSelectionModel().select(1);
            pane.layout();

            Region indicator = (Region) pane.lookup(".indicator");
            assertNotNull(indicator);
            assertTrue(indicator.isVisible());
            Node selectedCell = cellAt(pane, 1);
            // Non-animated: the indicator snaps onto the selected cell's geometry.
            assertEquals(selectedCell.getLayoutX(), indicator.getTranslateX(), EPSILON);
            assertEquals(selectedCell.getLayoutBounds().getWidth(), indicator.getWidth(), EPSILON);
        });
    }

    @Test
    public void indicatorHiddenWhenNoSelection() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B")));
            pane.getSelectionModel().clearSelection();
            pane.layout();
            Region indicator = (Region) pane.lookup(".indicator");
            assertFalse(indicator.isVisible());
        });
    }

    // ==================== Content detach ====================

    @Test
    public void onlySelectedContentIsAttached() throws Exception {
        runOnFx(() -> {
            Label contentA = new Label("page A");
            Label contentB = new Label("page B");
            RXTabPane pane = laidOut(new RXTabPane(RXTab.of("A", contentA), RXTab.of("B", contentB)));
            assertTrue(contentAttached(pane, contentA));
            assertFalse(contentAttached(pane, contentB));

            pane.getSelectionModel().select(1);
            pane.layout();
            assertFalse(contentAttached(pane, contentA));
            assertTrue(contentAttached(pane, contentB));
        });
    }

    @Test
    public void contentDetachedWhenNoSelection() throws Exception {
        runOnFx(() -> {
            Label contentA = new Label("page A");
            RXTabPane pane = laidOut(new RXTabPane(RXTab.of("A", contentA)));
            assertTrue(contentAttached(pane, contentA));

            pane.getSelectionModel().clearSelection();
            pane.layout();
            assertFalse(contentAttached(pane, contentA));
        });
    }

    // ==================== Keyboard (automatic) ====================

    @Test
    public void arrowRightSelectsNext() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.RIGHT);
            assertEquals(1, pane.getSelectedIndex());
        });
    }

    @Test
    public void arrowRightWrapsToFirst() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(2);
            press(pane, KeyCode.RIGHT);
            assertEquals(0, pane.getSelectedIndex());
        });
    }

    @Test
    public void arrowLeftWrapsToLast() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.LEFT);
            assertEquals(2, pane.getSelectedIndex());
        });
    }

    @Test
    public void arrowSkipsDisabled() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), disabledTab("B"), tab("C")));
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.RIGHT);
            assertEquals(2, pane.getSelectedIndex());
        });
    }

    @Test
    public void homeAndEnd() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(1);
            press(pane, KeyCode.END);
            assertEquals(2, pane.getSelectedIndex());
            press(pane, KeyCode.HOME);
            assertEquals(0, pane.getSelectedIndex());
        });
    }

    @Test
    public void verticalArrowsIgnoredWhenHorizontal() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B")));
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.DOWN);
            assertEquals(0, pane.getSelectedIndex());
        });
    }

    // ==================== Keyboard (manual) ====================

    @Test
    public void manualArrowMovesFocusNotSelection() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setSelectionFollowsFocus(false);
            laidOut(pane);
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.RIGHT);
            // Selection unchanged; the roving focus moved to B (reported via FOCUS_ITEM).
            assertEquals(0, pane.getSelectedIndex());
            Node focusItem = (Node) pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM);
            assertSame(cellAt(pane, 1), focusItem);
        });
    }

    @Test
    public void manualSpaceSelectsFocusedTab() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setSelectionFollowsFocus(false);
            laidOut(pane);
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.RIGHT);
            press(pane, KeyCode.SPACE);
            assertEquals(1, pane.getSelectedIndex());
        });
    }

    @Test
    public void manualEnterSelectsFocusedTab() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setSelectionFollowsFocus(false);
            laidOut(pane);
            pane.getSelectionModel().select(0);
            press(pane, KeyCode.RIGHT);
            // ENTER activates the focused tab, mirroring SPACE.
            press(pane, KeyCode.ENTER);
            assertEquals(1, pane.getSelectedIndex());
        });
    }

    @Test
    public void homeAndEndSkipDisabledBoundaryTabs() throws Exception {
        runOnFx(() -> {
            RXTab first = tab("A");
            RXTab last = tab("D");
            first.setDisable(true);
            last.setDisable(true);
            RXTabPane pane = new RXTabPane(first, tab("B"), tab("C"), last);
            pane.setSelectionFollowsFocus(false);
            laidOut(pane);
            pane.getSelectionModel().select(1);

            press(pane, KeyCode.HOME);
            // HOME lands on the first ENABLED tab (index 1), not the disabled index 0.
            assertSame(cellAt(pane, 1), pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            press(pane, KeyCode.END);
            // END lands on the last ENABLED tab (index 2), not the disabled index 3.
            assertSame(cellAt(pane, 2), pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void activationKeysAreNoOpWithNoSelection() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setSelectionFollowsFocus(false);
            laidOut(pane);
            pane.getSelectionModel().clearSelection();   // no roving focus (index -1)
            press(pane, KeyCode.SPACE);
            press(pane, KeyCode.ENTER);
            // With nothing focused, the activation keys must not manufacture a selection.
            assertEquals(-1, pane.getSelectedIndex());
        });
    }

    // ==================== Accessibility ====================

    @Test
    public void accessibilityRolesAndAttributes() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(1);
            pane.layout();

            assertEquals(AccessibleRole.TAB_PANE, pane.getAccessibleRole());
            assertEquals(3, pane.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
            assertSame(cellAt(pane, 1), pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            Node cell = cellAt(pane, 1);
            assertEquals(AccessibleRole.TAB_ITEM, cell.getAccessibleRole());
            assertEquals("B", cell.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(Boolean.TRUE, cell.queryAccessibleAttribute(AccessibleAttribute.SELECTED));
        });
    }

    @Test
    public void accessibleSelectActionSelectsTheTab() throws Exception {
        runOnFx(() -> {
            RXTab disabled = tab("C");
            disabled.setDisable(true);
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), disabled));
            pane.setSelectionFollowsFocus(false);
            pane.getSelectionModel().select(0);

            cellAt(pane, 1).executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertEquals(1, pane.getSelectedIndex(), "the tab is selected");
            assertSame(cellAt(pane, 1), pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "the roving focus moves with it");

            cellAt(pane, 2).executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertEquals(1, pane.getSelectedIndex(), "a disabled tab is not selected");
        });
    }

    @Test
    public void accessibleFireActionSelectsTheTab() throws Exception {
        runOnFx(() -> {
            RXTab disabled = tab("C");
            disabled.setDisable(true);
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), disabled));
            pane.setSelectionFollowsFocus(false);
            pane.getSelectionModel().select(0);

            // macOS maps the press action on a tab item to FIRE.
            cellAt(pane, 1).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(1, pane.getSelectedIndex(), "the tab is selected");
            assertSame(cellAt(pane, 1), pane.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "the roving focus moves with it");

            cellAt(pane, 2).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(1, pane.getSelectedIndex(), "a disabled tab is not selected");
        });
    }

    @Test
    public void iconOnlyTabReportsAccessibleText() throws Exception {
        runOnFx(() -> {
            RXTab icon = RXTab.of(null, new StackPane(), new Label("page"));
            icon.setAccessibleText("Phone");
            RXTabPane pane = laidOut(new RXTabPane(icon, tab("B")));
            Node cell = cellAt(pane, 0);
            assertEquals("Phone", cell.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    // ==================== Keyboard scope / orientation ====================

    @Test
    public void arrowFromFocusedContentIsIgnored() throws Exception {
        runOnFx(() -> {
            StackPane contentB = new StackPane();
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), RXTab.of("B", contentB), tab("C")));
            pane.getSelectionModel().select(1);
            // An arrow key targeted at a node inside the tab content bubbles to the
            // pane with target == content; the tablist must not hijack it.
            contentB.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT,
                    false, false, false, false));
            assertEquals(1, pane.getSelectedIndex());
        });
    }

    @Test
    public void rightToLeftMirrorsHorizontalArrows() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = new RXTabPane(tab("A"), tab("B"), tab("C"));
            pane.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            laidOut(pane);
            pane.getSelectionModel().select(1);
            // In RTL, Right advances toward the start of the model.
            press(pane, KeyCode.RIGHT);
            assertEquals(0, pane.getSelectedIndex());
        });
    }

    // ==================== Dispose ====================

    @Test
    public void disposedSkinRemovesKeyHandler() throws Exception {
        runOnFx(() -> {
            RXTabPane pane = laidOut(new RXTabPane(tab("A"), tab("B"), tab("C")));
            pane.getSelectionModel().select(0);
            pane.getSkin().dispose();
            // The key handler was registered through the disposer; after dispose an
            // arrow key must no longer move the selection. Fire without laying out
            // (the disposed skin must not be re-invoked).
            pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT,
                    false, false, false, false));
            assertEquals(0, pane.getSelectedIndex());
        });
    }

    // ==================== Helpers ====================

    private static RXTabPane laidOut(RXTabPane pane) {
        StackPane root = new StackPane(pane);
        new Scene(root, 640, 400);
        root.applyCss();
        root.layout();
        return pane;
    }

    private static Node cellAt(RXTabPane pane, int index) {
        return (Node) pane.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, index);
    }

    /**
     * Whether {@code node} is attached as a page. Content is hosted inside a skin-owned
     * page wrapper under {@code .content} (so animations transform the wrapper, not the
     * user content), so this looks one level into each wrapper.
     */
    private static boolean contentAttached(RXTabPane pane, Node node) {
        Parent content = (Parent) pane.lookup(".content");
        for (Node wrapper : content.getChildrenUnmodifiable()) {
            if (wrapper instanceof Parent
                    && ((Parent) wrapper).getChildrenUnmodifiable().contains(node)) {
                return true;
            }
        }
        return false;
    }

    private static void press(RXTabPane pane, KeyCode code) {
        pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                false, false, false, false));
        pane.layout();
    }

    private static RXTab tab(String text) {
        return new RXTab(text);
    }

    private static RXTab disabledTab(String text) {
        RXTab tab = new RXTab(text);
        tab.setDisable(true);
        return tab;
    }

    private static void runOnFx(FxAction action) throws Exception {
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
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception) {
            throw (Exception) error;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }

    @FunctionalInterface
    private interface FxAction {
        void run() throws Exception;
    }
}
