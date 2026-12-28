package io.github.leewyatt.rxcontrols;

import javafx.beans.InvalidationListener;
import javafx.beans.property.SimpleObjectProperty;
import javafx.event.ActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.scene.AccessibleAction;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.PopupControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.leewyatt.rxcontrols.PickerTestSupport.hasPseudoClass;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.runOnFx;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.uncaughtDuring;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests the clear button and preset groups of {@link RXColorView}: clearing to
 * {@code null}, picking swatches with the pointer and the keyboard, selection
 * marks compared on the 8-bit grid, groups with and without headers, kept
 * expanded state, wrapping without widening the view, and the immutable {@link RXColorPresetGroup}.
 */
public class RXColorViewPresetTest {

    private Stage stage;
    private RXColorView view;
    private final AtomicInteger actions = new AtomicInteger();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PickerTestSupport.startToolkit();
    }

    @AfterEach
    public void closeStage() throws InterruptedException {
        runOnFx(() -> {
            if (stage != null) {
                stage.hide();
            }
        });
    }

    private void show(RXColorView colorView) {
        view = colorView;
        view.addEventHandler(ActionEvent.ACTION, event -> actions.incrementAndGet());
        stage = new Stage();
        stage.setScene(new Scene(new StackPane(view), 400, 700));
        stage.show();
        layout();
    }

    private void layout() {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
    }

    private List<Node> swatches() {
        return new ArrayList<>(view.lookupAll(".preset"));
    }

    private static void click(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, false, null));
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, true, false, false, null));
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, true, false, false, null));
    }

    private static void key(Node node, KeyCode code) {
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    /** The swatch showing the keyboard cursor, or -1. */
    private static int cursorIndex(List<Node> swatches) {
        for (int i = 0; i < swatches.size(); i++) {
            if (hasPseudoClass(swatches.get(i), "focused")) {
                return i;
            }
        }
        return -1;
    }

    private static double sceneMinX(Node node) {
        return node.localToScene(node.getBoundsInLocal()).getMinX();
    }

    // ==================== Layout ====================

    @Test
    public void presetsWrapWithoutWideningTheView() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            double plainWidth = view.prefWidth(-1);
            double plainGap = bottomGapBelow(view.lookup(".input-row"));
            Region area = (Region) view.lookup(".area");
            double plainAreaHeight = area.getHeight();

            // Twenty swatches wrap to a few rows, well below the section's scrolling height.
            Color[] colors = new Color[20];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Color.gray(i / 20.0);
            }
            view.getPresets().setAll(new RXColorPresetGroup("Grays", colors));
            layout();
            assertEquals(plainWidth, view.prefWidth(-1), 0.0);

            Node last = swatches().get(colors.length - 1);
            double gap = bottomGapBelow(last);
            assertTrue(last.getBoundsInParent().getMinY() > 0.0, "the swatches wrap");
            assertTrue(gap >= plainGap, "the last row is shown");
            assertTrue(gap < plainGap + last.getLayoutBounds().getHeight(), "no blank space below the last row");
            assertEquals(plainAreaHeight, area.getHeight(), 0.0, "the panel is not taller than the rows need");
        });
    }

    // Sizes the view to its preferred size and returns the space below the node.
    private double bottomGapBelow(Node node) {
        view.resize(view.prefWidth(-1), view.prefHeight(-1));
        view.layout();
        return view.getHeight() - view.sceneToLocal(node.localToScene(node.getLayoutBounds())).getMaxY();
    }

    // ==================== Clear ====================

    @Test
    public void theClearButtonIsShownOnlyWhenClearable() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            Node header = view.lookup(".header");
            assertFalse(header.isVisible());
            assertFalse(header.isManaged());
            view.setClearable(true);
            assertTrue(header.isVisible());
        });
    }

    @Test
    public void clearingSetsNoColorOnceAndEditingBringsTheColorBack() throws InterruptedException {
        runOnFx(() -> {
            Color start = Color.rgb(10, 100, 200, 128 / 255.0);
            show(new RXColorView(start));
            view.setClearable(true);
            layout();
            Node clear = view.lookup(".clear-button");
            click(clear);
            assertNull(view.getValue());
            assertEquals(1, actions.get());
            click(clear);
            assertEquals(1, actions.get());

            key(view.lookup(".area"), KeyCode.RIGHT);
            key(view.lookup(".area"), KeyCode.LEFT);
            assertEquals(start, view.getValue());
        });
    }

    @Test
    public void anAssistivePressPicksClearsAndOpensTheFormatMenu() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView(Color.RED));
            view.setClearable(true);
            view.getPresets().add(new RXColorPresetGroup(null, Color.web("#1769AA"), Color.web("#F57C00")));
            layout();

            swatches().get(1).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(Color.web("#F57C00"), view.getValue());
            assertEquals(1, actions.get());
            assertTrue(hasPseudoClass(swatches().get(1), "selected"));

            view.lookup(".clear-button").executeAccessibleAction(AccessibleAction.FIRE);
            assertNull(view.getValue());
            assertEquals(2, actions.get());

            view.lookup(".format-button").executeAccessibleAction(AccessibleAction.FIRE);
            boolean menuShowing = false;
            for (Window window : Window.getWindows()) {
                if (window instanceof PopupControl && window.isShowing()
                        && ((PopupControl) window).getStyleClass().contains("rx-menu-popup")) {
                    menuShowing = true;
                }
            }
            assertTrue(menuShowing);
        });
    }

    @Test
    public void theClearButtonIsAsTallAsItsIcon() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.setClearable(true);
            layout();
            Region clear = (Region) view.lookup(".clear-button");
            Region icon = (Region) clear.lookup(".icon");
            assertEquals(icon.getHeight(), clear.getHeight(), 1.0);
            assertEquals(icon.getWidth(), clear.getWidth(), 1.0);
        });
    }

    // ==================== Presets ====================

    @Test
    public void presetsShowOnlyWhenThereAreGroups() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            Node presets = view.lookup(".preset-section");
            assertFalse(presets.isVisible());
            view.getPresets().add(null);
            assertFalse(presets.isVisible());
            view.getPresets().add(new RXColorPresetGroup(null, Color.RED, Color.BLUE));
            assertTrue(presets.isVisible());
            layout();
            assertEquals(2, swatches().size());
            view.getPresets().clear();
            assertFalse(presets.isVisible());
        });
    }

    @Test
    public void clickingASwatchPicksItsColorAndMarksIt() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.getPresets().add(new RXColorPresetGroup("Brand", Color.web("#1769AA"), Color.web("#F57C00")));
            layout();
            List<Node> swatches = swatches();
            click(swatches.get(1));
            assertEquals(Color.web("#F57C00"), view.getValue());
            assertEquals(1, actions.get());
            assertTrue(hasPseudoClass(swatches.get(1), "selected"));
            assertFalse(hasPseudoClass(swatches.get(0), "selected"));

            click(swatches.get(1));
            assertEquals(1, actions.get());
        });
    }

    @Test
    public void selectionIsComparedOnTheGrid() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView(Color.rgb(128, 128, 128)));
            view.getPresets().add(new RXColorPresetGroup(null, Color.color(0.5, 0.5, 0.501)));
            layout();
            assertTrue(hasPseudoClass(swatches().get(0), "selected"));
        });
    }

    @Test
    public void withAlphaDisabledAPickIsOpaqueAndStillMarked() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.setAlphaEnabled(false);
            view.getPresets().add(new RXColorPresetGroup(null, Color.rgb(200, 10, 10, 0.5)));
            layout();
            Node swatch = swatches().get(0);
            click(swatch);
            assertEquals(Color.rgb(200, 10, 10), view.getValue());
            assertTrue(hasPseudoClass(swatch, "selected"));
        });
    }

    @Test
    public void aLabeledGroupStartsAsConfiguredAndKeepsTheUsersChoice() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            RXColorPresetGroup recent = new RXColorPresetGroup("Recent", List.of(Color.RED), false);
            view.getPresets().add(recent);
            layout();
            RXTitledPane pane = (RXTitledPane) view.lookup(".preset-section .rx-titled-pane");
            assertFalse(pane.isExpanded());
            pane.setExpanded(true);

            view.getPresets().add(0, new RXColorPresetGroup("Brand", Color.BLUE));
            layout();
            List<Node> panes = new ArrayList<>(view.lookupAll(".preset-section .rx-titled-pane"));
            assertEquals(2, panes.size());
            assertSame(pane, panes.get(1));
            assertTrue(pane.isExpanded());
        });
    }

    @Test
    public void clickingASwatchFocusesItsGroupNotTheSection() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.getPresets().add(new RXColorPresetGroup(null, Color.RED, Color.LIME, Color.BLUE));
            layout();
            Node grid = view.lookup(".preset-section .swatches");
            click(swatches().get(1));
            assertSame(grid, stage.getScene().getFocusOwner(), "the press focuses the swatch group");
            view.lookup(".preset-section").requestFocus();
            assertSame(grid, stage.getScene().getFocusOwner(), "the section never takes the focus");
        });
    }

    @Test
    public void theKeyboardMovesACursorAndPicks() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.getPresets().add(new RXColorPresetGroup(null, Color.RED, Color.LIME, Color.BLUE));
            layout();
            Node grid = view.lookup(".preset-section .swatches");
            List<Node> swatches = swatches();
            key(grid, KeyCode.RIGHT);
            assertTrue(hasPseudoClass(swatches.get(0), "focused"));
            key(grid, KeyCode.RIGHT);
            assertTrue(hasPseudoClass(swatches.get(1), "focused"));
            assertFalse(hasPseudoClass(swatches.get(0), "focused"));
            key(grid, KeyCode.END);
            key(grid, KeyCode.ENTER);
            assertEquals(Color.BLUE, view.getValue());
            assertEquals(1, actions.get());
        });
    }

    @Test
    public void keyboardFocusShowsTheCursorOnTheSelectedSwatchButAClickDoesNot() throws InterruptedException {
        AtomicBoolean windowFocused = new AtomicBoolean();
        runOnFx(() -> {
            show(new RXColorView(Color.LIME));
            view.getPresets().add(new RXColorPresetGroup("Brand", Color.RED, Color.LIME, Color.BLUE));
            layout();
            windowFocused.set(PickerTestSupport.focusWindow(stage));
        });
        // Node focus needs a focused window, which a test run cannot always get.
        assumeTrue(windowFocused.get(), "the test window did not receive focus");
        runOnFx(() -> {
            Node grid = view.lookup(".preset-section .swatches");
            List<Node> swatches = swatches();

            grid.requestFocus();
            assertTrue(grid.isFocused());
            assertEquals(1, cursorIndex(swatches), "the cursor starts on the selected swatch");
            key(grid, KeyCode.RIGHT);
            key(grid, KeyCode.SPACE);
            assertEquals(Color.BLUE, view.getValue());
            assertEquals(1, actions.get());

            view.lookup(".area").requestFocus();
            assertEquals(-1, cursorIndex(swatches));
            click(swatches.get(0));
            assertTrue(grid.isFocused());
            assertEquals(Color.RED, view.getValue());
            assertEquals(-1, cursorIndex(swatches), "a click shows no cursor");
            key(grid, KeyCode.RIGHT);
            assertEquals(1, cursorIndex(swatches), "the next key moves on from the clicked swatch");
        });
    }

    @Test
    public void aParentMeasuresTheViewAtTheWidthItGives() throws InterruptedException {
        runOnFx(() -> {
            view = new RXColorView();
            Color[] colors = new Color[35];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Color.gray(i / 35.0);
            }
            view.getPresets().add(new RXColorPresetGroup(null, colors));
            VBox box = new VBox(view, new Button("OK"));
            stage = new Stage();
            stage.setScene(new Scene(box, 600, 900));
            stage.show();
            layout();
            double viewGrowth = view.prefHeight(178) - view.prefHeight(438);
            assertTrue(viewGrowth > 0.0, "narrower, the swatches wrap to more rows");
            assertEquals(viewGrowth, box.prefHeight(178) - box.prefHeight(438), 0.5,
                    "the parent asks for the view's height at the width it gives");
        });
    }

    @Test
    public void theKeyboardCursorScrollsIntoView() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            Color[] colors = new Color[180];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Color.gray(i / 180.0);
            }
            view.getPresets().add(new RXColorPresetGroup(null, colors));
            layout();
            Node grid = view.lookup(".preset-section .swatches");
            Node viewport = view.lookup(".preset-section").lookup(".viewport");
            List<Node> swatches = swatches();
            assertFalse(within(viewport, swatches.get(colors.length - 1)), "the last swatch starts out of view");

            key(grid, KeyCode.RIGHT);
            key(grid, KeyCode.END);
            layout();
            assertTrue(within(viewport, swatches.get(colors.length - 1)), "End brings the last swatch into view");
            key(grid, KeyCode.HOME);
            layout();
            assertTrue(within(viewport, swatches.get(0)), "Home brings the first one back");
        });
    }

    private static boolean within(Node viewport, Node node) {
        Bounds visible = viewport.localToScene(viewport.getLayoutBounds());
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        return bounds.getMinY() >= visible.getMinY() - 0.5 && bounds.getMaxY() <= visible.getMaxY() + 0.5;
    }

    @Test
    public void theArrowKeysFollowTheMirroredFlowRightToLeft() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            view.getPresets().add(new RXColorPresetGroup(null, Color.RED, Color.LIME, Color.BLUE));
            layout();
            Node grid = view.lookup(".preset-section .swatches");
            List<Node> swatches = swatches();
            key(grid, KeyCode.LEFT);
            assertEquals(0, cursorIndex(swatches));
            key(grid, KeyCode.LEFT);
            assertEquals(1, cursorIndex(swatches));
            assertTrue(sceneMinX(swatches.get(1)) < sceneMinX(swatches.get(0)), "Left moves the cursor left");
            key(grid, KeyCode.RIGHT);
            assertEquals(0, cursorIndex(swatches));
        });
    }

    @Test
    public void upAndDownStopAtTheFirstAndLastRows() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            Color[] colors = new Color[20];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Color.gray(i / 20.0);
            }
            view.getPresets().add(new RXColorPresetGroup(null, colors));
            layout();
            Node grid = view.lookup(".preset-section .swatches");
            List<Node> swatches = swatches();
            int columns = 0;
            while (columns < swatches.size()
                    && swatches.get(columns).getLayoutY() == swatches.get(0).getLayoutY()) {
                columns++;
            }
            int last = colors.length - 1;
            assertTrue(columns > 2 && colors.length % columns != 0, "three rows, the last one shorter");

            key(grid, KeyCode.RIGHT);
            key(grid, KeyCode.RIGHT);
            key(grid, KeyCode.RIGHT);
            assertEquals(2, cursorIndex(swatches));
            key(grid, KeyCode.UP);
            assertEquals(2, cursorIndex(swatches), "the first row has nothing above it");
            key(grid, KeyCode.DOWN);
            assertEquals(2 + columns, cursorIndex(swatches));

            key(grid, KeyCode.END);
            key(grid, KeyCode.LEFT);
            key(grid, KeyCode.DOWN);
            assertEquals(last - 1, cursorIndex(swatches), "the last row has nothing below it");

            int aboveTheShortRow = (last / columns) * columns - 1;
            while (cursorIndex(swatches) > aboveTheShortRow) {
                key(grid, KeyCode.LEFT);
            }
            key(grid, KeyCode.DOWN);
            assertEquals(last, cursorIndex(swatches), "past the shorter last row Down reaches its end");
        });
    }

    @Test
    public void aSkinRemovedByAnEarlierPresetListenerSkipsTheRebuild() throws InterruptedException {
        runOnFx(() -> {
            RXColorView colorView = new RXColorView();
            colorView.getPresets().addListener((InvalidationListener) observable -> colorView.setSkin(null));
            show(colorView);
            List<Throwable> errors = uncaughtDuring(
                    () -> view.getPresets().add(new RXColorPresetGroup(null, Color.RED)));
            assertTrue(errors.isEmpty(), errors.toString());
            assertNull(view.getSkin());
        });
    }

    @Test
    public void aBoundValueIgnoresPresetsAndClearing() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorView());
            view.setClearable(true);
            view.getPresets().add(new RXColorPresetGroup(null, Color.RED));
            layout();
            view.valueProperty().bind(new SimpleObjectProperty<>(Color.BLUE));
            click(swatches().get(0));
            click(view.lookup(".clear-button"));
            assertEquals(Color.BLUE, view.getValue());
            assertEquals(0, actions.get());
        });
    }

    // ==================== Group record ====================

    @Test
    public void aGroupCopiesItsColorsAndRejectsNull() {
        List<Color> colors = new ArrayList<>(List.of(Color.RED));
        RXColorPresetGroup group = new RXColorPresetGroup("A", colors, true);
        colors.add(Color.BLUE);
        assertEquals(List.of(Color.RED), group.colors());
        assertThrows(NullPointerException.class, () -> new RXColorPresetGroup("A", Arrays.asList(Color.RED, null), true));
        assertThrows(NullPointerException.class, () -> new RXColorPresetGroup("A", null, true));
        assertTrue(new RXColorPresetGroup("A", Color.RED).defaultExpanded());
    }
}
