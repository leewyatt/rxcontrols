package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.MasonryViewAccess;
import io.github.leewyatt.rxcontrols.skins.RXMasonryViewSkin;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skin / virtualization tests for {@link RXMasonryView}: precise-height placement,
 * realizing only the cells intersecting the viewport, scroll-bar overflow and
 * scrolling, scroll-to, column resolution from width, and the resize anchor. Each
 * test drives a real (headless) layout pass.
 */
public class RXMasonryViewSkinTest {

    private static final double EPSILON = 0.5;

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
        // Pin modena so the inner ScrollBar gets a real measured breadth.
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    @Test
    public void emptyViewReportsEmptyMetrics() throws Exception {
        onFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            pump(host(view, 400, 300));
            assertTrue(view.getActualColumnCount() >= 1);
            assertEquals(-1, view.getFirstVisibleIndex());
            assertEquals(-1, view.getLastVisibleIndex());
            assertEquals(0, liveCellCount(view));
        });
    }

    @Test
    public void realizesOnlyTheVisibleCells() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(200);
            view.setColumnCount(3);
            pump(host(view, 340, 300));

            int realized = liveCellCount(view);
            assertTrue(realized > 0, "some cells are realized");
            assertTrue(realized < 40, "far fewer than 200 cells are realized, got " + realized);
            assertEquals(0, view.getFirstVisibleIndex(), "the top-left item is visible first");
            assertTrue(view.getLastVisibleIndex() < 60, "only the top of the list is realized");
        });
    }

    @Test
    public void placesFirstItemAtTopLeftWithProviderHeight() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(50);
            view.setColumnCount(3);
            view.setHgap(8);
            pump(host(view, 340, 300));

            RXMasonryCell<?> first = cellByIndex(view, 0);
            assertNotNull(first);
            assertEquals(0.0, first.getLayoutX(), EPSILON, "top-left x");
            assertEquals(0.0, first.getLayoutY(), EPSILON, "top y at scrollY 0");
            // item 0 height = 100 (index % 4 == 0).
            assertEquals(100.0, first.getHeight(), EPSILON);
            assertEquals(0, first.getColumnIndex());
            assertEquals(1, first.getColumnSpan());
        });
    }

    @Test
    public void scrollBarAppearsOnOverflowAndScrolls() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(200);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);

            ScrollBar bar = verticalBar(view);
            assertNotNull(bar, "a vertical scroll bar exists");
            assertTrue(bar.isVisible(), "the bar shows when content overflows");
            assertTrue(bar.getMax() > 0.0);

            int firstBefore = view.getFirstVisibleIndex();
            bar.setValue(bar.getMax() * 0.5);
            pump(root);
            assertTrue(view.getFirstVisibleIndex() > firstBefore, "scrolling reveals later items");
        });
    }

    @Test
    public void scrollToRevealsADeepItem() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(300);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);
            assertNull(cellByIndex(view, 180), "a deep item is not realized initially");

            view.scrollTo(180);
            pump(root);
            assertNotNull(cellByIndex(view, 180), "scrollTo realizes the target item");
            assertFalse(MasonryViewAccess.hasPendingScroll(view), "the pending scroll was consumed");
        });
    }

    @Test
    public void columnCountResolvesFromWidth() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(60);
            view.setColumnWidth(100);
            view.setHgap(10);
            StackPane root = host(view, 1000, 300);
            pump(root);
            int wide = view.getActualColumnCount();
            assertTrue(wide >= 6, "a wide viewport resolves many columns, got " + wide);

            root.resize(360, 300);
            pump(root);
            int narrow = view.getActualColumnCount();
            assertTrue(narrow < wide, "narrowing drops the column count: " + narrow + " < " + wide);
            assertTrue(narrow >= 1);
        });
    }

    @Test
    public void resizeAnchorKeepsScrolledContentInView() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(300);
            view.setColumnCount(4);
            StackPane root = host(view, 480, 300);
            pump(root);

            view.scrollTo(120);
            pump(root);
            int anchored = view.getFirstVisibleIndex();
            assertTrue(anchored > 0, "scrolled away from the top");

            // A column-count change (forced) reflows everything; the anchor should keep
            // us near the same content rather than snapping back to the top.
            view.setColumnCount(3);
            pump(root);
            assertTrue(view.getFirstVisibleIndex() > 0,
                    "the anchor keeps scrolled content in view after a reflow");
        });
    }

    @Test
    public void breakpointOverrideRefillsViewportNotJustTheMetric() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(60);
            view.setColumnWidth(80);
            view.setHgap(0);
            StackPane root = host(view, 800, 300);
            pump(root);
            assertTrue(view.getActualColumnCount() > 2, "auto-resolves many columns at 800px");

            // 800px resolves to the md band; force 2 columns there.
            view.setMd(2);
            pump(root);
            assertEquals(2, view.getActualColumnCount(), "the metric reflects the override");
            // The realized cells must re-fill to 2 columns, not keep the stale wide layout.
            assertTrue(maxColumnIndex(view) <= 1,
                    "cells re-filled to 2 columns, max column was " + maxColumnIndex(view));
        });
    }

    @Test
    public void negativeVgapIsClampedToZero() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> zero = gallery(120);
            zero.setColumnCount(3);
            zero.setVgap(0);
            pump(host(zero, 340, 300));
            ScrollBar zeroBar = verticalBar(zero);
            double maxZero = zeroBar == null ? 0.0 : zeroBar.getMax();

            RXMasonryView<Integer> negative = gallery(120);
            negative.setColumnCount(3);
            negative.setVgap(-50);
            pump(host(negative, 340, 300));
            ScrollBar negBar = verticalBar(negative);
            double maxNegative = negBar == null ? 0.0 : negBar.getMax();

            assertTrue(maxZero > 0.0, "content overflows");
            // If the negative gap overlapped (not clamped) the content would be shorter.
            assertEquals(maxZero, maxNegative, 1.0,
                    "a negative vgap is clamped to zero, so the content height matches vgap 0");
            assertNotNull(cellByIndex(negative, 0), "the top cells still render");
        });
    }

    @Test
    public void changingProviderRebuildsHeights() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(50);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);
            assertEquals(100.0, cellByIndex(view, 0).getHeight(), EPSILON);

            view.setCellHeightProvider(ctx -> 250.0);
            pump(root);
            assertEquals(250.0, cellByIndex(view, 0).getHeight(), EPSILON,
                    "a new provider re-measures every cell");
        });
    }

    // ==================== Keyboard ====================

    @Test
    public void verticalArrowNavigatesGeometricallyWithinColumn() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // no focus -> first item
            assertEquals(0, sm.getSelectedIndex());
            fireKey(view, KeyCode.DOWN, false, false); // geometric down in column 0 -> item 3
            assertEquals(3, sm.getSelectedIndex());
            fireKey(view, KeyCode.DOWN, false, false); // -> item 6
            assertEquals(6, sm.getSelectedIndex());
            fireKey(view, KeyCode.UP, false, false);   // -> item 3
            assertEquals(3, sm.getSelectedIndex());
        });
    }

    // An application that keeps the current card in the middle.
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void scrollRequestedWhileAKeyMovesTheCursorWins(boolean selecting) throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(300);
            view.setColumnCount(3);
            if (!selecting) {
                view.setSelectionModel(null);
            }
            StackPane root = host(view, 340, 300);
            pump(root);
            view.scrollTo(150, RXScrollAlignment.CENTER);
            pump(root);
            fireCellPress(cellByIndex(view, 150), false, false);
            ReadOnlyIntegerProperty current = selecting
                    ? view.getSelectionModel().selectedIndexProperty() : view.focusedIndexProperty();
            current.addListener((observable, old, index) ->
                    view.scrollTo(index.intValue(), RXScrollAlignment.CENTER));
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertTrue(current.get() > 150);
            RXMasonryCell<?> cell = cellByIndex(view, current.get());
            assertEquals(149.0, cell.getLayoutY() + cell.getHeight() / 2.0, 1.0, "in the middle, as requested");
        });
    }

    @Test
    public void keyReplacesAnEarlierScrollRequest() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(300);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);
            fireCellPress(cellByIndex(view, 0), false, false);
            view.scrollTo(200, RXScrollAlignment.START);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(3, view.getSelectionModel().getSelectedIndex());
            assertEquals(0, view.getFirstVisibleIndex(), "the card was visible already");
        });
    }

    /**
     * Verifies a secondary-button press on an unselected item selects and focuses it, as
     * a primary press does (ListView's behavior, so a context menu acts on that item).
     */
    @Test
    public void secondaryPressOnAnUnselectedItemSelectsIt() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            pump(host(view, 340, 400));
            view.getSelectionModel().select(1);
            fireSecondaryPress(cellByIndex(view, 4));
            assertEquals(List.of(4), view.getSelectionModel().getSelectedIndices());
            assertEquals(4, view.getFocusedIndex());
        });
    }

    /**
     * Verifies a secondary-button press on a selected item keeps the selection and the
     * focus, as ListView does.
     */
    @Test
    public void secondaryPressOnASelectedItemKeepsTheSelection() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(host(view, 340, 400));
            fireCellPress(cellByIndex(view, 2), false, false);
            fireCellPress(cellByIndex(view, 5), false, true);
            fireSecondaryPress(cellByIndex(view, 2));
            assertEquals(List.of(2, 5), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getFocusedIndex());
        });
    }

    /**
     * Verifies the view reports its focused item, item count and realized items to
     * assistive technologies, as ListView does. An item without a realized cell reports
     * none.
     */
    @Test
    public void reportsFocusItemItemCountAndRealizedItems() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 340, 400);
            pump(root);
            assertSame(cellByIndex(view, 0), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "without a focused item the first item stands in, as in ListView");
            fireCellPress(cellByIndex(view, 3), false, false);
            assertSame(cellByIndex(view, 3), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertSame(cellByIndex(view, 4), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            assertEquals(60, view.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
            assertSame(cellByIndex(view, 2), view.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 2));
            assertNull(view.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 55),
                    "an item outside the window has no cell");

            view.getSelectionModel().selectIndices(2, 55);
            List<?> selected = (List<?>) view.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS);
            assertEquals(Set.of(cellByIndex(view, 2), cellByIndex(view, 4)), new HashSet<>(selected),
                    "the selected items with a realized cell");
        });
    }

    @Test
    public void firstItemsUseTheDisplayedPlaceholder() throws Exception {
        onFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            Button retry = new Button("Retry");
            Node placeholder = new StackPane(retry);
            view.placeholderProperty().bind(Bindings.when(Bindings.isEmpty(view.getItems()))
                    .then(placeholder).otherwise((Node) null));
            StackPane root = host(view, 400, 300);
            pump(root);
            retry.requestFocus();
            assertSame(retry, root.getScene().getFocusOwner());

            view.getItems().add("First");
            assertNull(view.getPlaceholder());
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(-1, view.getFocusedIndex());
            assertEquals(-1, view.getSelectionModel().getSelectedIndex());
        });
    }

    @Test
    public void firstItemsTakeFocusFromRetryWithoutSelecting() throws Exception {
        onFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            Button retry = new Button("Retry");
            view.setPlaceholder(retry);
            StackPane root = host(view, 340, 400);
            pump(root);
            retry.requestFocus();
            assertSame(retry, root.getScene().getFocusOwner());

            view.getItems().add("First");
            pump(root);
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(-1, view.getFocusedIndex());
            assertEquals(-1, view.getSelectionModel().getSelectedIndex());

            fireKey(view, KeyCode.DOWN, false, false);
            assertEquals(0, view.getFocusedIndex());
            assertEquals(0, view.getSelectionModel().getSelectedIndex());
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void boundPlaceholderKeepsSelectionRestoredOnFocus(boolean enableSelectionLater) throws Exception {
        onFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            view.setColumnCount(1);
            if (enableSelectionLater) {
                view.setSelectionModel(null);
            }
            Button retry = new Button("Retry");
            view.placeholderProperty().bind(Bindings.when(Bindings.isEmpty(view.getItems()))
                    .then(retry).otherwise((Button) null));
            StackPane root = host(view, 340, 400);
            pump(root);
            if (enableSelectionLater) {
                view.setSelectionModel(new RXIndexedSelectionModel<>(view.itemsProperty()));
            }
            retry.requestFocus();
            root.getScene().focusOwnerProperty().addListener((obs, previous, current) -> {
                if (current == view) {
                    view.getSelectionModel().select("C");
                }
            });

            view.getItems().setAll("A", "B", "C", "D");
            pump(root);
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(2, view.getSelectionModel().getSelectedIndex());
            assertEquals(2, view.getFocusedIndex());
            fireKey(view, KeyCode.DOWN, false, false);
            assertEquals("D", view.getSelectionModel().getSelectedItem());
        });
    }

    @Test
    public void firstItemsLeaveOutsideFocusAlone() throws Exception {
        onFx(() -> {
            RXMasonryView<String> view = new RXMasonryView<>();
            view.setPlaceholder(new Button("Retry"));
            Button outside = new Button("Search");
            StackPane root = host(view, 340, 400);
            root.getChildren().add(outside);
            pump(root);
            outside.requestFocus();

            view.getItems().add("First");
            assertSame(outside, root.getScene().getFocusOwner());
        });
    }

    /**
     * Verifies an empty view reports its placeholder as the focus item, as ListView does.
     */
    @Test
    public void emptyViewReportsThePlaceholderAsTheFocusItem() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = new RXMasonryView<>();
            Region placeholder = new Region();
            view.setPlaceholder(placeholder);
            pump(host(view, 340, 400));
            assertSame(placeholder, view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            assertEquals(0, view.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
        });
    }

    @Test
    public void leftRightStepBySourceIndexAndHomeEndJump() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 400);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // focus 0
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(1, sm.getSelectedIndex());
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(2, sm.getSelectedIndex());
            fireKey(view, KeyCode.LEFT, false, false);
            assertEquals(1, sm.getSelectedIndex());

            fireKey(view, KeyCode.END, false, false);
            assertEquals(59, sm.getSelectedIndex());
            fireKey(view, KeyCode.HOME, false, false);
            assertEquals(0, sm.getSelectedIndex());
        });
    }

    @Test
    public void spaceTogglesShiftExtendsAndCtrlASelectsAll() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            sm.setSelectionMode(SelectionMode.MULTIPLE);

            fireKey(view, KeyCode.DOWN, false, false); // focus + select 0, anchor 0
            fireKey(view, KeyCode.DOWN, true, false);  // shift + geometric down -> range 0..3 by index
            assertEquals(List.of(0, 1, 2, 3), List.copyOf(sm.getSelectedIndices()));

            fireKey(view, KeyCode.SPACE, false, false); // toggle the focused lead (3) off
            assertFalse(sm.isSelected(3));

            fireKey(view, KeyCode.A, false, true);       // Ctrl/Cmd + A
            assertEquals(60, sm.getSelectedIndices().size());
        });
    }

    @Test
    public void shiftArrowExtendsRangeAfterAnchorReset() throws Exception {
        // Regression: the anchor must be captured from the current focus BEFORE the
        // arrow moves it, and the fallback anchor must be persisted, so Shift-extend
        // works (and keeps one origin) after an item mutation resets the anchor.
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            sm.setSelectionMode(SelectionMode.MULTIPLE);

            fireCellPress(cellByIndex(view, 2), false, false); // focus=2, anchor stored
            pump(root);
            view.getItems().add(0, 999); // mutation: focus shifts to 3, the anchor resets
            pump(root);
            fireKey(view, KeyCode.DOWN, true, false); // shift + geometric down -> range 3..6
            assertEquals(List.of(3, 4, 5, 6), List.copyOf(sm.getSelectedIndices()),
                    "Shift extends from the (shifted) focus, not collapsing to the target");
            fireKey(view, KeyCode.DOWN, true, false); // -> range 3..9
            assertEquals(List.of(3, 4, 5, 6, 7, 8, 9), List.copyOf(sm.getSelectedIndices()),
                    "consecutive Shift-extends keep growing from the same origin");
        });
    }

    @Test
    public void shortcutArrowMovesFocusOnlyWithoutChangingSelection() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // focus + select 0
            fireKey(view, KeyCode.DOWN, false, true);  // Shortcut + down: focus only
            assertEquals(0, sm.getSelectedIndex(), "selection unchanged by Shortcut+arrow");
            assertTrue(hasFocusRing(cellByIndex(view, 3)), "focus ring moved to item 3");
        });
    }

    @Test
    public void enterActivatesFocusedItem() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            AtomicInteger fired = new AtomicInteger(-1);
            view.setOnAction(e -> fired.set(e.getIndex()));
            StackPane root = host(view, 340, 400);
            pump(root);

            fireKey(view, KeyCode.DOWN, false, false); // focus 0
            fireKey(view, KeyCode.ENTER, false, false);
            assertEquals(0, fired.get());
        });
    }

    @Test
    public void spaceKeepsSelectionInSingleMode() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false); // focus + select 0 (SINGLE default)
            assertTrue(view.getSelectionModel().isSelected(0));
            fireKey(view, KeyCode.SPACE, false, false);
            assertTrue(view.getSelectionModel().isSelected(0),
                    "Space on the selected item never empties SINGLE mode");
        });
    }

    @Test
    public void horizontalArrowsFollowTheMirroredColumnsInRightToLeft() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            StackPane root = host(view, 340, 400);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            fireCellPress(cellByIndex(view, 1), false, false);
            fireKey(view, KeyCode.LEFT, false, false);
            assertEquals(2, sm.getSelectedIndex(), "LEFT moves to the item drawn on the left");
            fireKey(view, KeyCode.RIGHT, false, false);
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(0, sm.getSelectedIndex(), "RIGHT moves back");
        });
    }

    @Test
    public void programmaticSelectionMovesKeyboardFocus() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 400);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            fireCellPress(cellByIndex(view, 3), false, false);
            assertTrue(hasFocusRing(cellByIndex(view, 3)));

            sm.clearAndSelect(0);
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 0)), "programmatic selection moves the keyboard focus");
            assertFalse(hasFocusRing(cellByIndex(view, 3)));
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(1, sm.getSelectedIndex(), "the next arrow continues from the selected item");
        });
    }

    @Test
    public void nullSelectionModelKeepsNavigationAndActivationAlive() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setSelectionModel(null);
            StackPane root = host(view, 340, 300);
            pump(root);
            AtomicReference<Integer> activated = new AtomicReference<>();
            view.setOnAction(e -> activated.set(e.getIndex()));
            fireKey(view, KeyCode.RIGHT, false, false);
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(1, view.getFocusedIndex(), "arrows move the focus cursor without a model");
            fireKey(view, KeyCode.ENTER, false, false);
            assertEquals(1, activated.get(), "Enter activates the focused item without a model");
            fireCellPress(cellByIndex(view, 4), false, false);
            assertEquals(4, view.getFocusedIndex(), "a click moves the focus cursor without a model");
            fireKey(view, KeyCode.ENTER, false, false);
            assertEquals(4, activated.get(), "Enter then activates the clicked item");
        });
    }

    @Test
    public void scrollByMovesTheViewportAndClears() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(200);
            view.setColumnCount(3);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 340, 300);
            pump(root);
            assertEquals(0, view.getFirstVisibleIndex());
            view.scrollBy(600.0);
            pump(root);
            assertFalse(MasonryViewAccess.hasPendingScroll(view), "the delta is consumed on the layout pass");
            assertTrue(view.getFirstVisibleIndex() > 0, "the viewport scrolled down");
            view.scrollBy(-10_000.0); // clamps at the top
            pump(root);
            assertFalse(MasonryViewAccess.hasPendingScroll(view), "an edge-clamped delta is still consumed");
            assertEquals(0, view.getFirstVisibleIndex());
        });
    }

    @Test
    public void visibleBoundsRecordIsConsistentWithTheIntProperties() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(200);
            view.setColumnCount(3);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 340, 300);
            pump(root);
            List<String> torn = new ArrayList<>();
            // The record is published before the int properties, so a listener on
            // either int already sees the new consistent pair through the record.
            view.firstVisibleIndexProperty().addListener((obs, old, value) -> {
                RXMasonryView.VisibleBounds bounds = view.getVisibleBounds();
                if (bounds.firstIndex() != value.intValue()) {
                    torn.add("record lags first=" + value + " bounds=" + bounds);
                }
            });
            view.scrollBy(600.0);
            pump(root);
            assertTrue(torn.isEmpty(), torn.toString());
            RXMasonryView.VisibleBounds bounds = view.getVisibleBounds();
            assertFalse(bounds.isEmpty());
            assertEquals(view.getFirstVisibleIndex(), bounds.firstIndex());
            assertEquals(view.getLastVisibleIndex(), bounds.lastIndex());
        });
    }

    // ==================== Mouse ====================

    @Test
    public void plainClickSelectsAndFocuses() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 400);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireCellPress(cellByIndex(view, 4), false, false);
            assertEquals(4, sm.getSelectedIndex());
            assertTrue(isSelected(cellByIndex(view, 4)));
            assertTrue(hasFocusRing(cellByIndex(view, 4)));
        });
    }

    @Test
    public void shortcutClickTogglesAndShiftClickExtendsRange() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            sm.setSelectionMode(SelectionMode.MULTIPLE);

            fireCellPress(cellByIndex(view, 1), false, false);
            fireCellPress(cellByIndex(view, 4), false, true);  // shortcut adds 4
            fireCellPress(cellByIndex(view, 7), false, true);  // shortcut adds 7
            assertTrue(sm.isSelected(1) && sm.isSelected(4) && sm.isSelected(7));
            fireCellPress(cellByIndex(view, 4), false, true);  // shortcut toggles 4 off
            assertFalse(sm.isSelected(4));

            fireCellPress(cellByIndex(view, 2), false, false); // anchor 2
            fireCellPress(cellByIndex(view, 6), true, false);  // shift -> range 2..6
            assertEquals(List.of(2, 3, 4, 5, 6), List.copyOf(sm.getSelectedIndices()));
        });
    }

    @Test
    public void shiftClickSelectsRangeAfterAnchorReset() throws Exception {
        // Mouse-path variant of shiftArrowExtendsRangeAfterAnchorReset.
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();
            sm.setSelectionMode(SelectionMode.MULTIPLE);

            fireCellPress(cellByIndex(view, 2), false, false); // focus=2, anchor stored
            pump(root);
            view.getItems().add(0, 999); // mutation: focus shifts to 3, the anchor resets
            pump(root);
            fireCellPress(cellByIndex(view, 6), true, false); // shift-click, no stored anchor
            pump(root);
            assertEquals(List.of(3, 4, 5, 6), List.copyOf(sm.getSelectedIndices()),
                    "Shift-click extends from the (shifted) focus, not collapsing to the clicked cell");
            fireCellPress(cellByIndex(view, 8), true, false); // the fallback anchor was persisted
            pump(root);
            assertEquals(List.of(3, 4, 5, 6, 7, 8), List.copyOf(sm.getSelectedIndices()),
                    "consecutive Shift-clicks keep growing from the same origin");
        });
    }

    @Test
    public void doubleClickFiresActionEvent() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            AtomicInteger fired = new AtomicInteger(-1);
            view.setOnAction(e -> fired.set(e.getIndex()));
            StackPane root = host(view, 340, 400);
            pump(root);

            fireDoubleClick(cellByIndex(view, 4));
            assertEquals(4, fired.get());
        });
    }

    @Test
    public void marqueeFromBlankSpaceSelectsIntersectingCells() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(6);
            view.setColumnCount(3);
            view.setHgap(10);
            view.setVgap(10);
            StackPane root = host(view, 340, 400);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            // Content is two ~100px tiers (< 400), so below ~210px is blank space.
            Node viewport = view.lookup(".viewport");
            assertFalse(selectionRectangle(view).isVisible(), "overlay hidden before drag");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 50, 380, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 300, 5, true);
            assertTrue(selectionRectangle(view).isVisible(), "overlay visible during drag");
            fireMouse(viewport, MouseEvent.MOUSE_RELEASED, 300, 5, false);
            pump(root);

            // The rect [50,300] x [5,380] in content space covers all six cells (two
            // ~106px-wide tiers within x and y).
            assertEquals(List.of(0, 1, 2, 3, 4, 5), List.copyOf(sm.getSelectedIndices()));
            assertFalse(selectionRectangle(view).isVisible(), "overlay hidden after release");
        });
    }

    @Test
    public void marqueeCanStartFromControlPadding() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(6);
            view.setPadding(new Insets(30.0));
            view.setColumnCount(3);
            view.setHgap(10);
            view.setVgap(10);
            StackPane root = host(view, 400, 460);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(view, MouseEvent.MOUSE_PRESSED,
                    viewport.getLayoutX() - 10.0, viewport.getLayoutY() + 380.0, true);
            fireMouse(view, MouseEvent.MOUSE_DRAGGED,
                    viewport.getLayoutX() + 300.0, viewport.getLayoutY() + 5.0, true);
            Rectangle overlay = (Rectangle) selectionRectangle(view);
            assertTrue(overlay.isVisible(), "overlay visible during drag");
            assertTrue(overlay.getX() < viewport.getLayoutX(), "overlay extends into the padding start area");
            fireMouse(view, MouseEvent.MOUSE_RELEASED,
                    viewport.getLayoutX() + 300.0, viewport.getLayoutY() + 5.0, false);
            pump(root);

            assertEquals(List.of(0, 1, 2, 3, 4, 5), List.copyOf(view.getSelectionModel().getSelectedIndices()),
                    "left padding is usable marquee-start whitespace");
            assertFalse(selectionRectangle(view).isVisible(), "overlay hidden after release");
        });
    }

    @Test
    public void marqueeOverlayDoesNotCoverVerticalScrollBar() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(120);
            view.setPadding(new Insets(0.0, 50.0, 0.0, 0.0));
            view.setColumnCount(3);
            view.setHgap(10);
            view.setVgap(10);
            view.setPrefSize(390, 240);
            view.setMaxSize(390, 240);
            StackPane root = host(view, 390, 240);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(root);

            Node viewport = view.lookup(".viewport");
            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            double barLeft = vbar.getLayoutX();
            assertTrue(vbar.isVisible(), "setup has a vertical scroll bar");

            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 50, 105, true);
            fireMouse(view, MouseEvent.MOUSE_DRAGGED,
                    view.getWidth(),
                    viewport.getLayoutY() + 5.0, true);

            Rectangle overlay = (Rectangle) selectionRectangle(view);
            assertTrue(overlay.isVisible(), "overlay visible during drag");
            double overlayRight = overlay.getX() + overlay.getWidth();
            assertTrue(overlayRight > barLeft + vbar.getWidth() - 0.1,
                    "overlay reaches past the scroll bar into the right padding");
            List<Node> children = ((Parent) viewport).getChildrenUnmodifiable();
            assertTrue(children.indexOf(overlay) < children.indexOf(vbar),
                    "the scroll bar is rendered above the marquee overlay");
        });
    }

    @Test
    public void marqueeAutoScrollRepacksTheCellsItMeasures() throws Exception {
        AtomicReference<RXMasonryView<Integer>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXMasonryView<Integer> view = estimatedGallery(120);
            view.setPadding(new Insets(0.0, 0.0, 0.0, 30.0));
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 370, 400);
            assertTrue(pumpUntilStable(root, 60));
            viewRef.set(view);
            rootRef.set(root);
            // From the left padding (blank space) down to the bottom edge, which auto-scrolls.
            Node viewport = view.lookup(".viewport");
            double x = viewport.getLayoutX() - 10.0;
            fireMouse(view, MouseEvent.MOUSE_PRESSED, x, viewport.getLayoutY() + 20.0, true);
            fireMouse(view, MouseEvent.MOUSE_DRAGGED, x + 200.0,
                    viewport.getLayoutY() + viewport.getLayoutBounds().getHeight() - 2.0, true);
        });
        waitForFx(400);
        onFx(() -> {
            RXMasonryView<Integer> view = viewRef.get();
            Node viewport = view.lookup(".viewport");
            fireMouse(view, MouseEvent.MOUSE_RELEASED, viewport.getLayoutX() + 190.0,
                    viewport.getLayoutY() + viewport.getLayoutBounds().getHeight() - 2.0, false);
            assertTrue(pumpUntilStable(rootRef.get(), 60));
            assertTrue(verticalBar(view).getValue() > 0.0, "setup: the marquee scrolled the view");
            int checked = 0;
            for (Node node : view.lookupAll(".rx-masonry-cell")) {
                if (node instanceof RXMasonryCell<?> cell && node.isVisible() && !cell.isEmpty()
                        && cell.getIndex() >= 0) {
                    assertEquals(measuredHeightOf(cell.getIndex()), cell.getHeight(), 0.5,
                            "item " + cell.getIndex() + " takes its measured height");
                    checked++;
                }
            }
            assertTrue(checked > 0, "setup: cells in view");
        });
    }

    @Test
    public void pageAppendedFromVisibleBoundsListenerIsLaidOut() throws Exception {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < 30; i++) {
            items.add(i);
        }
        AtomicReference<RXMasonryView<Integer>> viewRef = new AtomicReference<>();
        onFx(() -> {
            RXMasonryView<Integer> view = new RXMasonryView<>(items);
            view.setCellHeightProvider(context -> 100.0);
            view.setColumnCount(3);
            // Infinite scrolling: the next page loads once the last item is in view.
            view.visibleBoundsProperty().addListener((obs, oldBounds, bounds) -> {
                if (bounds.lastIndex() == items.size() - 1 && items.size() < 60) {
                    List<Integer> page = new ArrayList<>();
                    for (int i = items.size(); i < 60; i++) {
                        page.add(i);
                    }
                    items.addAll(page);
                }
            });
            // Left showing: hiding the last window would end the toolkit for the tests after it.
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(view), 340, 300));
            stage.show();
            viewRef.set(view);
        });
        waitForFx(100);
        onFx(() -> viewRef.get().scrollTo(29));
        waitForFx(400);
        onFx(() -> {
            RXMasonryView<Integer> view = viewRef.get();
            assertEquals(60, items.size(), "setup: the listener loaded the next page");
            ScrollBar bar = verticalBar(view);
            // Twenty rows of 100 px plus the gaps, less the 300 px viewport.
            assertTrue(bar.getMax() > 1500.0, "the scroll range covers the new page: " + bar.getMax());
        });
    }

    @Test
    public void escapeCancelsAnArmedMarquee() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(6);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 400);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 50, 380, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 300, 5, true);
            assertTrue(selectionRectangle(view).isVisible());

            fireKey(view, KeyCode.ESCAPE, false, false);
            assertFalse(selectionRectangle(view).isVisible(), "Escape cancels the marquee");
        });
    }

    @Test
    public void pageDownAndUpWalkAndStopAtEdges() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(120);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 300);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // focus 0
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            int first = sm.getSelectedIndex();
            assertTrue(first > 3 && first % 3 == 0, "PageDown walks several rows in column 0, got " + first);
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            int second = sm.getSelectedIndex();
            assertTrue(second > first, "a second PageDown advances further");
            fireKey(view, KeyCode.PAGE_UP, false, false);
            assertTrue(sm.getSelectedIndex() < second, "PageUp walks back");

            fireKey(view, KeyCode.END, false, false);
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            assertEquals(119, sm.getSelectedIndex(), "PageDown at the bottom does not move");
        });
    }

    @Test
    public void horizontalNavResetsTheHeldVerticalColumn() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(60);
            view.setColumnCount(3);
            StackPane root = host(view, 340, 600);
            pump(root);
            MultipleSelectionModel<Integer> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // focus 0 (column 0)
            fireKey(view, KeyCode.DOWN, false, false); // hold column 0 -> item 3
            assertEquals(3, sm.getSelectedIndex());
            fireKey(view, KeyCode.RIGHT, false, false); // -> item 4 (column 1), resets the held x
            assertEquals(4, sm.getSelectedIndex());
            fireKey(view, KeyCode.DOWN, false, false); // re-seeds from item 4's column -> item 7
            assertEquals(7, sm.getSelectedIndex(),
                    "after RIGHT the held column is re-seeded, so DOWN stays in column 1");
        });
    }

    // ==================== Reorder animation ====================

    @Test
    public void reorderGlideOnColumnChangePreservesIdentityAndAnimates() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setAnimated(true);
            StackPane root = host(view, 340, 400);
            pump(root);
            RXMasonryCell<?> before = cellByIndex(view, 2);
            assertNotNull(before);

            // 3 -> 2 columns moves item 2 from column 2 to column 0 row 1: a real reflow.
            view.setColumnCount(2);
            layoutOnce(root);
            RXMasonryCell<?> after = cellByIndex(view, 2);
            assertSame(before, after, "the carry-over cell keeps its identity and glides");
            assertTrue(Math.abs(after.getTranslateX()) + Math.abs(after.getTranslateY()) > 0.5,
                    "the cell is mid-glide (the FLIP delta is set synchronously)");
        });
    }

    @Test
    public void animationDisabledSnapsInsteadOfGliding() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setAnimated(false);
            StackPane root = host(view, 340, 400);
            pump(root);

            view.setColumnCount(2);
            layoutOnce(root);
            RXMasonryCell<?> cell = cellByIndex(view, 2);
            assertEquals(0.0, cell.getTranslateX(), 0.001);
            assertEquals(0.0, cell.getTranslateY(), 0.001);
        });
    }

    @Test
    public void disablingAnimationMidGlideSnapsToFinal() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setAnimated(true);
            StackPane root = host(view, 340, 400);
            pump(root);

            view.setColumnCount(2);
            layoutOnce(root);
            RXMasonryCell<?> gliding = cellByIndex(view, 2);
            assertTrue(Math.abs(gliding.getTranslateX()) + Math.abs(gliding.getTranslateY()) > 0.5,
                    "mid-glide");

            view.setAnimated(false); // onAnimationSettingsChanged snaps every in-flight glide
            layoutOnce(root);
            RXMasonryCell<?> snapped = cellByIndex(view, 2);
            assertEquals(0.0, snapped.getTranslateX(), 0.001);
            assertEquals(0.0, snapped.getTranslateY(), 0.001);
        });
    }

    @Test
    public void disposeStopsInFlightGlide() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setAnimated(true);
            StackPane root = host(view, 340, 400);
            pump(root);

            view.setColumnCount(2);
            layoutOnce(root);
            RXMasonryCell<?> gliding = cellByIndex(view, 2);
            assertTrue(Math.abs(gliding.getTranslateX()) + Math.abs(gliding.getTranslateY()) > 0.5,
                    "mid-glide");

            view.getSkin().dispose(); // disposeSkin -> viewport.dispose -> snapAllGlides
            assertEquals(0.0, gliding.getTranslateX(), 0.001, "the glide is snapped on dispose");
            assertEquals(0.0, gliding.getTranslateY(), 0.001);
        });
    }

    /**
     * Verifies scrolling while a reorder glide is in flight neither rebinds a
     * gliding cell with its leftover translate nor leaves a gliding cell visible
     * on a stale item.
     */
    @Test
    public void scrollMidGlideDoesNotRebindGlidingCells() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(200);
            view.setColumnCount(3);
            view.setAnimationDuration(Duration.seconds(30.0)); // freeze the mid-glide state
            StackPane root = host(view, 340, 400);
            pump(root);

            view.setColumnCount(2); // column change -> reorder glide in flight
            layoutOnce(root);
            RXMasonryCell<?> gliding = cellByIndex(view, 2);
            assertTrue(Math.abs(gliding.getTranslateX()) + Math.abs(gliding.getTranslateY()) > 0.5,
                    "setup: a reorder glide is in flight");

            view.scrollTo(120);
            layoutOnce(root);
            for (Node node : view.lookupAll(".rx-masonry-cell")) {
                if (!(node instanceof RXMasonryCell<?> cell) || !cell.isVisible() || cell.getIndex() < 0) {
                    continue;
                }
                assertEquals(0.0, Math.abs(cell.getTranslateX()) + Math.abs(cell.getTranslateY()), 0.5,
                        "no rebound cell carries glide residue: index " + cell.getIndex());
                // A ghost from the pre-jump window would still show one of the
                // first items; everything visible must belong to the jump target.
                assertTrue(cell.getIndex() >= 50,
                        "no visible cell lingers on the pre-jump window: " + cell.getIndex());
            }
        });
    }

    /**
     * Verifies an items mutation while a reorder glide is in flight snaps every
     * glide: no cell lingers on a removed item and no translate residue survives.
     */
    @Test
    public void itemsMutationMidGlideSnapsAndLeavesNoGhosts() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(30);
            view.setColumnCount(3);
            view.setAnimationDuration(Duration.seconds(30.0)); // freeze the mid-glide state
            StackPane root = host(view, 340, 400);
            pump(root);

            view.setColumnCount(2);
            layoutOnce(root);
            RXMasonryCell<?> gliding = cellByIndex(view, 2);
            assertTrue(Math.abs(gliding.getTranslateX()) + Math.abs(gliding.getTranslateY()) > 0.5,
                    "setup: a reorder glide is in flight");

            view.getItems().remove(2, 30); // shrink mid-glide
            layoutOnce(root);
            for (Node node : view.lookupAll(".rx-masonry-cell")) {
                if (!(node instanceof RXMasonryCell<?> cell) || !cell.isVisible()) {
                    continue;
                }
                assertTrue(cell.getIndex() >= 0 && cell.getIndex() < view.getItems().size(),
                        "no ghost cell shows a removed item: " + cell.getIndex());
                assertEquals(0.0, Math.abs(cell.getTranslateX()) + Math.abs(cell.getTranslateY()), 0.001,
                        "the items change snapped every glide: index " + cell.getIndex());
            }
        });
    }

    @Test
    public void estimatedColumnChangeSnapsGlideInsteadOfFightingTheRepack() throws Exception {
        onFx(() -> {
            // On the estimated path a column-count change re-measures and re-packs every
            // cell in the pass, so a reorder glide started by that change has an unstable
            // target and is snapped — not left mid-glide for the converge re-fill to fight.
            RXMasonryView<Integer> view = estimatedGallery(30);
            view.setColumnCount(3);
            view.setAnimated(true);
            StackPane root = host(view, 340, 420);
            pump(root);

            view.setColumnCount(2);
            layoutOnce(root);

            RXMasonryCell<?> cell = cellByIndex(view, 2);
            assertNotNull(cell);
            assertEquals(0.0, cell.getTranslateX(), 0.001, "estimated-path column change snaps the glide");
            assertEquals(0.0, cell.getTranslateY(), 0.001);
        });
    }

    // ==================== Placement cache ====================

    @Test
    public void filledColumnsStayInsideTheClip() throws Exception {
        onFx(() -> assertFilledRowsInsideClip(uniformGallery(40), "single-column items", true));
    }

    @Test
    public void filledSpanningItemsStayInsideTheClip() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(40);
            // Spans 2 from a middle column, the full row, and singles mixed.
            view.setColumnSpanFactory(item -> item % 7 == 3 ? 99 : item % 3 == 1 ? 2 : 1);
            // A span may not fit the columns left in a row, so rows need not fill here.
            assertFilledRowsInsideClip(view, "mixed spans", false);
        });
    }

    @Test
    public void filledColumnsFollowARenderScaleOrSnapChange() throws Exception {
        onFx(() -> {
            // Few enough items for no scroll bar: the size inputs stay put across the grid
            // change, so only the snap scale tells the cached placement it is stale.
            RXMasonryView<Integer> view = uniformGallery(12);
            view.setColumnWidth(60);
            view.setHgap(10);
            StackPane root = host(view, 300, 400);
            Stage stage = new Stage();
            stage.setScene(root.getScene());
            for (double width = 300.0; width <= 420.0; width += 0.25) {
                stage.setRenderScaleX(1.0);
                root.resize(width, 400);
                view.requestLayout();
                pump(root);
                stage.setRenderScaleX(2.0);
                view.requestLayout();
                pump(root);
                assertFirstRowFills(view, 2.0, "2x after 1x at width " + width);
            }
            // A render scale change requests no layout (JavaFX Region behaves the same), so
            // the sweep above asks for one; a snapToPixel change needs no help.
            view.setSnapToPixel(false);
            pump(root);
            assertFirstRowFills(view, 0.0, "unsnapped");
            view.setSnapToPixel(true);
            pump(root);
            assertFirstRowFills(view, 2.0, "snapped again");
        });
    }

    // The first row of equal-height single-column items: every track is the viewport
    // width share floored to the device grid (scale 0: unsnapped), every x lies on that
    // grid, and the row ends within one device pixel of the viewport's right edge.
    private static void assertFirstRowFills(RXMasonryView<?> view, double scale, String at) {
        double layoutWidth = ((Region) view.lookup(".viewport")).getWidth();
        ScrollBar bar = verticalBar(view);
        assertTrue(bar == null || !bar.isVisible(), at + ": fixture stays without a scroll bar");
        int columns = view.getActualColumnCount();
        double share = (layoutWidth - (columns - 1) * view.getHgap()) / columns;
        double expectedTrack = scale > 0.0 ? Math.floor(share * scale + 1e-14) / scale : share;
        double top = Double.MAX_VALUE;
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                top = Math.min(top, cell.getLayoutY());
            }
        }
        double edge = 0.0;
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()
                    && cell.getLayoutY() == top) {
                assertEquals(expectedTrack, cell.getWidth(), 1e-9, at + ": track width");
                if (scale > 0.0) {
                    double scaled = cell.getLayoutX() * scale;
                    assertEquals(Math.rint(scaled), scaled, 1e-6, at + ": x " + cell.getLayoutX() + " on the grid");
                }
                edge = Math.max(edge, cell.getLayoutX() + cell.getWidth());
            }
        }
        double tolerance = scale > 0.0 ? 1.0 / scale : 1e-9;
        assertTrue(edge <= layoutWidth + 1e-9, at + ": edge " + edge + " > layout width " + layoutWidth);
        assertTrue(edge >= layoutWidth - tolerance, at + ": edge " + edge + " stops short of " + layoutWidth);
    }

    @Test
    public void cellHeightContextWidthMatchesTheLaidOutWidth() throws Exception {
        onFx(() -> {
            ObservableList<Integer> items = FXCollections.observableArrayList();
            for (int i = 0; i < 30; i++) {
                items.add(i);
            }
            RXMasonryView<Integer> view = new RXMasonryView<>(items);
            view.setColumnWidth(60);
            view.setHgap(10);
            view.setColumnSpanFactory(item -> item % 3 == 1 ? 2 : 1);
            Map<Integer, Double> asked = new HashMap<>();
            view.setCellHeightProvider(context -> {
                asked.put(context.index(), context.cellWidth());
                return 40.0;
            });
            StackPane root = host(view, 300, 400);
            Stage stage = new Stage();
            stage.setScene(root.getScene());
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                stage.setRenderScaleX(scale);
                for (double width = 300.0; width <= 500.0; width += 0.5) {
                    root.resize(width, 400);
                    view.requestLayout();
                    pump(root);
                    for (Node node : view.lookupAll(".rx-masonry-cell")) {
                        if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                            assertEquals(asked.get(cell.getIndex()), cell.getWidth(), 1e-9,
                                    "item " + cell.getIndex() + " at scale " + scale + ", width " + width);
                        }
                    }
                }
            }
        });
    }

    /**
     * Verifies a view at its own preferred width shows its preferred column count at
     * every render scale while the vertical scroll bar shows; at 1.25 the 10 px gap
     * snaps to 10.4 and the column division used to come out just below four.
     */
    @Test
    public void preferredWidthShowsThePreferredColumnsAtEveryScale() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(200);
            view.setColumnWidth(60);
            view.setHgap(10);
            view.setPrefColumns(4);
            StackPane root = host(view, 600, 200);
            Stage stage = new Stage();
            stage.setScene(root.getScene());
            pump(root);
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                stage.setRenderScaleX(scale);
                double width = view.prefWidth(-1);
                root.resize(width, 200);
                view.requestLayout();
                pump(root);
                assertEquals(4, view.getActualColumnCount(), "scale " + scale + ", width " + width);
            }
        });
    }

    /**
     * Verifies a parent laying the view out at its preferred width gets a fresh one after
     * snapToPixel or the render scale changes: Region re-lays out only the parent on the
     * first and nothing on the second, while the preferred width adds up snapped sizes.
     * A 9 px gap snaps to 8.8 at 1.25, so a stale preferred width loses a column.
     */
    @Test
    public void preferredWidthFollowsSnappingAndRenderScale() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> snapped = scaledGallery(4);
            HBox snappedRoot = new HBox(snapped);
            Stage snappedStage = new Stage();
            snappedStage.setScene(new Scene(snappedRoot, 900, 300));
            snappedStage.setRenderScaleX(1.25);
            settle(snappedRoot, 300);
            snapped.setSnapToPixel(false);
            settle(snappedRoot, 280);
            assertEquals(4, snapped.getActualColumnCount(), "snapToPixel off at 1.25");

            RXMasonryView<Integer> rescaled = scaledGallery(8);
            HBox rescaledRoot = new HBox(rescaled);
            Stage rescaledStage = new Stage();
            rescaledStage.setScene(new Scene(rescaledRoot, 900, 300));
            rescaledStage.setRenderScaleX(1.25);
            settle(rescaledRoot, 300);
            rescaledStage.setRenderScaleX(1.0);
            settle(rescaledRoot, 280);
            assertEquals(8, rescaled.getActualColumnCount(), "from 1.25 to 1.0");
        });
    }

    /**
     * Verifies a disposed skin no longer watches the render scale or snapToPixel: the
     * view, still reachable, does not keep it. The view is taken out of its scene first,
     * as JavaFX keeps a parent's removed children until its next render sync, which a
     * scene that is not shown never runs.
     */
    @Test
    public void disposedSkinStopsWatchingTheRenderScale() throws Exception {
        List<WeakReference<Object>> disposed = new ArrayList<>();
        List<Object> kept = new ArrayList<>();
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(20);
            StackPane root = new StackPane(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 300, 200));
            stage.setRenderScaleX(1.25);
            pump(root);
            disposed.add(new WeakReference<>(view.getSkin()));
            view.setSkin(null);
            pump(root);
            root.getChildren().remove(view);
            kept.add(view);
        });
        for (int i = 0; i < 50 && disposed.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(disposed.get(0).get(), "the disposed skin is not kept by the view");
        assertEquals(1, kept.size(), "the view itself is still reachable");
    }

    /**
     * Verifies a long-lived items list, still reachable, does not keep a view that was
     * laid out in a scene and then dropped.
     */
    @Test
    public void longLivedItemsListDoesNotKeepTheView() throws Exception {
        ObservableList<Integer> shared = FXCollections.observableArrayList();
        for (int i = 0; i < 50; i++) {
            shared.add(i);
        }
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXMasonryView<Integer> view = new RXMasonryView<>(shared);
            pump(host(view, 400, 300));
            dropped.add(new WeakReference<>(view));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "the items list does not keep the view");
        assertEquals(50, shared.size(), "the items list itself is still reachable");
    }

    /**
     * Verifies the skin's items listener moves with an items-list swap: the swapped-in
     * list drives the view and the swapped-out one no longer does.
     */
    @Test
    public void itemsListenerMovesToTheSwappedInList() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(5);
            ObservableList<Integer> previous = view.getItems();
            StackPane root = host(view, 400, 600);
            pump(root);
            ObservableList<Integer> replacement = FXCollections.observableArrayList(0, 1, 2);
            view.setItems(replacement);
            pump(root);
            assertFalse(root.isNeedsLayout(), "setup: the layout has settled");
            previous.add(99);
            assertFalse(root.isNeedsLayout(), "the swapped-out list no longer drives the view");
            replacement.add(3);
            assertTrue(root.isNeedsLayout(), "the swapped-in list drives the view");
            pump(root);
            assertNotNull(cellByIndex(view, 3), "the added item is shown");
        });
    }

    /**
     * Verifies a view switched to a new render scale lays out like one built at that scale
     * within the same fixed width. The scroll bar measured at 1.25 reports 14.4 px, which
     * snaps to 15 at 1.0 and takes the pixel the eighth column needs, unless the switch
     * has the bar measure itself again.
     */
    @Test
    public void scaleSwitchMeasuresTheScrollBarAgain() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> fresh = scaledGallery(8);
            StackPane freshRoot = new StackPane(fresh);
            Stage freshStage = new Stage();
            freshStage.setScene(new Scene(freshRoot, 900, 180));
            freshStage.setRenderScaleX(1.0);
            pump(freshRoot);
            double width = fresh.prefWidth(-1);
            freshRoot.resize(width, 180);
            pump(freshRoot);

            RXMasonryView<Integer> switched = scaledGallery(8);
            StackPane root = new StackPane(switched);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 900, 180));
            stage.setRenderScaleX(1.25);
            stage.setRenderScaleY(1.25);
            root.resize(width, 180);
            pump(root);
            stage.setRenderScaleX(1.0);
            stage.setRenderScaleY(1.0);
            pump(root);
            assertEquals(8, fresh.getActualColumnCount(), "setup: a view built at 1.0 fits eight columns");
            assertEquals(scrollBarWidth(fresh), scrollBarWidth(switched), 1e-9, "the scroll bar breadth");
            assertEquals(8, switched.getActualColumnCount(), "the switched view fits eight columns too");
        });
    }

    private static double scrollBarWidth(Region view) {
        return ((Region) view.lookup(".scroll-bar")).getWidth();
    }

    private static RXMasonryView<Integer> scaledGallery(int columns) {
        RXMasonryView<Integer> view = uniformGallery(200);
        view.setColumnWidth(60);
        view.setHgap(9);
        view.setPrefColumns(columns);
        return view;
    }

    // A new height makes the parent lay the view out again without touching the view's
    // cached preferred width.
    private static void settle(Region root, double height) {
        root.resize(900, height);
        pump(root);
    }

    // Sweeps the view width (half pixels included) with fillWidth on, checking every
    // row of equal-height items against the content clip and the configured hgap.
    private static void assertFilledRowsInsideClip(RXMasonryView<Integer> view, String fixture,
                                                   boolean firstRowFills) {
        view.setColumnWidth(60);
        view.setHgap(10);
        StackPane root = host(view, 300, 400);
        for (double width = 300.0; width <= 700.0; width += 0.5) {
            root.resize(width, 400);
            pump(root);
            Rectangle clip = (Rectangle) view.lookup(".viewport > .content").getClip();
            double clipRight = clip.getX() + clip.getWidth();
            Map<Double, List<Region>> rows = new TreeMap<>();
            for (Node node : view.lookupAll(".rx-masonry-cell")) {
                if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                    rows.computeIfAbsent(cell.getLayoutY(), y -> new ArrayList<>()).add(cell);
                }
            }
            String at = fixture + " at width " + width;
            assertFalse(rows.isEmpty(), at + ": cells are laid out");
            for (List<Region> row : rows.values()) {
                row.sort(Comparator.comparingDouble(Region::getLayoutX));
                for (int i = 0; i < row.size(); i++) {
                    Region cell = row.get(i);
                    assertTrue(cell.getLayoutX() + cell.getWidth() <= clipRight + 1e-9,
                            at + ": cell edge " + (cell.getLayoutX() + cell.getWidth()) + " > clip " + clipRight);
                    if (i > 0) {
                        Region previous = row.get(i - 1);
                        double gap = cell.getLayoutX() - (previous.getLayoutX() + previous.getWidth());
                        assertTrue(gap >= 10.0 - 1e-9, at + ": gap " + gap + " < hgap");
                    }
                }
            }
            if (!firstRowFills) {
                continue;
            }
            // The first row of single-column, equal-height items spans the clip edge to edge.
            List<Region> first = rows.values().iterator().next();
            Region last = first.get(first.size() - 1);
            assertEquals(0.0, first.get(0).getLayoutX(), 1e-9, at + ": first column at the leading edge");
            assertTrue(last.getLayoutX() + last.getWidth() >= clipRight - 1.0,
                    at + ": columns fill the clip, ending at " + (last.getLayoutX() + last.getWidth()));
        }
    }

    private static RXMasonryView<Integer> countingProviderView(AtomicInteger calls) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < 300; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setColumnCount(3);
        view.setCellHeightProvider(ctx -> {
            calls.incrementAndGet();
            return 100.0 + (ctx.index() % 4) * 30.0;
        });
        return view;
    }

    @Test
    public void pureScrollReusesThePlacementWithoutRebuilding() throws Exception {
        onFx(() -> {
            AtomicInteger calls = new AtomicInteger();
            RXMasonryView<Integer> view = countingProviderView(calls);
            StackPane root = host(view, 340, 400);
            pumpUntilStable(root, 20);
            assertTrue(calls.get() > 0, "the initial layout builds the placement");

            calls.set(0);
            view.scrollTo(150); // pure scroll: geometry inputs unchanged
            pumpUntilStable(root, 20);
            assertEquals(0, calls.get(), "a pure scroll reuses the cached placement, never recomputing it");
        });
    }

    @Test
    public void geometryChangeRebuildsThePlacement() throws Exception {
        onFx(() -> {
            AtomicInteger calls = new AtomicInteger();
            RXMasonryView<Integer> view = countingProviderView(calls);
            StackPane root = host(view, 340, 400);
            pumpUntilStable(root, 20);

            calls.set(0);
            view.setColumnCount(2); // a geometry input change must invalidate the cache
            pumpUntilStable(root, 20);
            assertTrue(calls.get() > 0, "a column-count change rebuilds the placement");
        });
    }

    @Test
    public void scrollBarWidthChangeRebuildsThePlacement() throws Exception {
        onFx(() -> {
            AtomicInteger calls = new AtomicInteger();
            RXMasonryView<Integer> view = countingProviderView(calls);
            StackPane root = host(view, 340, 400);
            pumpUntilStable(root, 20);

            // The overflow track width depends on the scroll-bar breadth, which a runtime
            // stylesheet swap can change with no control-geometry property event. Re-width the
            // vertical bar inline and assert the cache invalidates (rebuilds), not reuses.
            ScrollBar vbar = verticalScrollBar(view);
            assertNotNull(vbar, "an overflowing list shows a vertical scroll bar");
            calls.set(0);
            vbar.setStyle("-fx-pref-width: 40px;");
            view.requestLayout();
            pumpUntilStable(root, 20);
            assertTrue(calls.get() > 0, "a runtime scroll-bar width change rebuilds the placement");
        });
    }

    private static ScrollBar verticalScrollBar(RXMasonryView<?> view) {
        for (Node node : view.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        return null;
    }

    // ==================== Without snapping ====================

    /**
     * Verifies a view that does not snap to pixels lays its cells out as it placed them,
     * unsnapped: in each column a cell starts where the one above ends, and each column
     * ends before the next begins, whether snapping was off from the start or turned off
     * later. The viewport used to snap the heights on its own: at 1.25, cells of 40.3 px
     * were drawn 40.8 px high at rounded positions and overlapped by up to 0.8 px.
     */
    @Test
    public void unsnappedCellsMeetWithoutOverlapping() throws Exception {
        onFx(() -> {
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                for (boolean turnedOff : new boolean[] {false, true}) {
                    String at = "scale " + scale + (turnedOff ? ", turned off after a layout" : ", off from the start");
                    RXMasonryView<Integer> view = gallery(200);
                    view.setCellHeightProvider(context -> 40.3 + (context.index() % 4) * 6.7);
                    view.setColumnWidth(60.1);
                    view.setHgap(9.4);
                    view.setVgap(0.0);
                    view.setAnimated(false);
                    view.setSnapToPixel(turnedOff);
                    StackPane root = new StackPane(view);
                    Stage stage = new Stage();
                    stage.setScene(new Scene(root, 520, 260));
                    stage.setRenderScaleX(scale);
                    stage.setRenderScaleY(scale);
                    root.resize(520, 260);
                    pump(root);
                    view.setSnapToPixel(false);
                    pump(root);
                    verticalBar(view).setValue(37.7);
                    pump(root);

                    Map<Double, List<RXMasonryCell<?>>> columns = new TreeMap<>();
                    for (Node node : view.lookupAll(".rx-masonry-cell")) {
                        if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                            columns.computeIfAbsent(cell.getLayoutX(), x -> new ArrayList<>()).add(cell);
                        }
                    }
                    assertTrue(columns.size() >= 2, at + ": setup: several columns");
                    List<Double> lefts = new ArrayList<>(columns.keySet());
                    for (int c = 0; c < lefts.size(); c++) {
                        List<RXMasonryCell<?>> column = columns.get(lefts.get(c));
                        column.sort(Comparator.comparingDouble(Node::getLayoutY));
                        assertTrue(column.size() >= 3, at + ": setup: cells in column " + c);
                        for (int i = 1; i < column.size(); i++) {
                            RXMasonryCell<?> above = column.get(i - 1);
                            RXMasonryCell<?> below = column.get(i);
                            assertEquals(40.3 + (above.getIndex() % 4) * 6.7, above.getHeight(), 1e-9,
                                    at + ": the height of cell " + above.getIndex());
                            assertEquals(above.getLayoutY() + above.getHeight(), below.getLayoutY(), 1e-9,
                                    at + ": cell " + below.getIndex() + " starts where the one above ends");
                        }
                        if (c > 0) {
                            RXMasonryCell<?> left = columns.get(lefts.get(c - 1)).get(0);
                            assertTrue(left.getLayoutX() + left.getWidth() <= lefts.get(c) + 1e-9,
                                    at + ": column " + c + " starts after the one before it ends");
                        }
                    }
                }
            }
        });
    }

    // ==================== Heights as placed ====================

    /**
     * Verifies cells are as high as the placement has them, each starting where the one
     * above ends, for a height JavaFX 17 moves a device pixel further when it is snapped
     * twice: at 1.75, 128.5 snaps to 225 device pixels and 225 to 226. The viewport snapped
     * the placed heights again, and each cell lay a device pixel over the next. Heights from
     * a provider and measured heights.
     */
    @Test
    public void placedHeightsAreNotSnappedAgain() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> provided = gallery(60);
            provided.setCellHeightProvider(context -> 128.5);
            RXMasonryView<Integer> measured = gallery(60);
            measured.setCellHeightProvider(null);
            measured.setEstimatedCellHeight(60.0);
            measured.setCellFactory(v -> new RXMasonryCell<>() {
                @Override
                protected void updateItem(Integer item, boolean empty) {
                    super.updateItem(item, empty);
                    setPrefHeight(empty || item == null ? Region.USE_COMPUTED_SIZE : 128.5);
                }
            });
            String[] names = {"provided heights", "measured heights"};
            RXMasonryView<?>[] views = {provided, measured};
            for (int v = 0; v < views.length; v++) {
                RXMasonryView<?> view = views[v];
                view.setColumnWidth(120.0);
                view.setVgap(0.0);
                view.setAnimated(false);
                StackPane root = new StackPane(view);
                Stage stage = new Stage();
                stage.setScene(new Scene(root, 520, 700));
                stage.setRenderScaleX(1.75);
                stage.setRenderScaleY(1.75);
                root.resize(520, 700);
                pump(root);
                Map<Double, List<RXMasonryCell<?>>> columns = new TreeMap<>();
                for (Node node : view.lookupAll(".rx-masonry-cell")) {
                    if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                        assertEquals(225.0, cell.getHeight() * 1.75, 1e-6,
                                names[v] + ": the height of cell " + cell.getIndex() + " in device pixels");
                        columns.computeIfAbsent(cell.getLayoutX(), x -> new ArrayList<>()).add(cell);
                    }
                }
                assertTrue(columns.size() >= 2, names[v] + ": setup: several columns");
                for (List<RXMasonryCell<?>> column : columns.values()) {
                    column.sort(Comparator.comparingDouble(Node::getLayoutY));
                    assertTrue(column.size() >= 3, names[v] + ": setup: cells in a column");
                    for (int i = 1; i < column.size(); i++) {
                        RXMasonryCell<?> above = column.get(i - 1);
                        assertEquals(above.getLayoutY() + above.getHeight(), column.get(i).getLayoutY(), 1e-9,
                                names[v] + ": cell " + column.get(i).getIndex() + " starts where the one above ends");
                    }
                }
            }
        });
    }

    // ==================== Measured heights on a new grid ====================

    /**
     * Verifies measured cells take the height their content asks for on the pixel grid
     * after the grid changes: a new render scale, or snapping turned off or on. A height
     * kept as measured on the old grid stayed there, as a correction under half a pixel is
     * skipped: at 1.25, a cell of 20.3 px stayed 20.8 px high after snapping was turned off.
     */
    @Test
    public void measuredCellsTakeTheirHeightOnANewGrid() throws Exception {
        onFx(() -> {
            double[] scales = {1.0, 1.25, 1.5, 1.75, 2.0};
            for (double from : scales) {
                for (double to : scales) {
                    if (from == to) {
                        continue;
                    }
                    RXMasonryView<Integer> view = fractionalHeightGallery(200);
                    Stage stage = scaledStage(view, from);
                    stage.setRenderScaleX(to);
                    stage.setRenderScaleY(to);
                    pump((Region) view.getParent());
                    assertCellsTakeTheirHeight(view, "from " + from + " to " + to);
                }
                for (boolean on : new boolean[] {false, true}) {
                    RXMasonryView<Integer> view = fractionalHeightGallery(200);
                    view.setSnapToPixel(!on);
                    scaledStage(view, from);
                    view.setSnapToPixel(on);
                    pump((Region) view.getParent());
                    assertCellsTakeTheirHeight(view, "scale " + from + ", snapping turned " + (on ? "on" : "off"));
                }
            }
        });
    }

    /**
     * Verifies a measured cell takes the height its content asks for when a narrower
     * column makes it ask for a little more: 20.9 px wide, 21.2 px narrow, which snap a
     * device pixel apart at scales 1, 1.75, 2 and 3. The cache once compared the two
     * unsnapped, found them within half a pixel and kept the cell a device pixel short; at
     * 2 and 3 the viewport skipped the change as well, a device pixel there being half a
     * pixel or less.
     */
    @Test
    public void measuredCellTakesASmallChangeAcrossAPixel() throws Exception {
        onFx(() -> {
            for (double scale : new double[] {1.0, 1.75, 2.0, 3.0}) {
                ObservableList<Integer> items = FXCollections.observableArrayList();
                for (int i = 0; i < 200; i++) {
                    items.add(i);
                }
                RXMasonryView<Integer> view = new RXMasonryView<>(items);
                view.setColumnCount(3);
                view.setVgap(0.0);
                view.setAnimated(false);
                view.setEstimatedCellHeight(60.0);
                view.setCellFactory(v -> new RXMasonryCell<>() {
                    @Override
                    protected double computePrefHeight(double width) {
                        return width >= 0.0 && width < 145.0 ? 21.2 : 20.9;
                    }
                });
                StackPane root = new StackPane(view);
                Stage stage = new Stage();
                stage.setScene(new Scene(root, 520, 300));
                stage.setRenderScaleX(scale);
                stage.setRenderScaleY(scale);
                root.resize(520, 300);
                pump(root);
                assertEquals(view.snapSizeY(20.9), cellByIndex(view, 0).getHeight(), 1e-9,
                        "scale " + scale + ": setup: the wide height");

                root.resize(400, 300);
                pump(root);

                Map<Double, List<RXMasonryCell<?>>> columns = new TreeMap<>();
                for (Node node : view.lookupAll(".rx-masonry-cell")) {
                    if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                        assertEquals(view.snapSizeY(21.2), cell.getHeight(), 1e-9,
                                "scale " + scale + ": the height of cell " + cell.getIndex());
                        columns.computeIfAbsent(cell.getLayoutX(), x -> new ArrayList<>()).add(cell);
                    }
                }
                assertEquals(3, columns.size(), "scale " + scale + ": setup: three columns");
                for (List<RXMasonryCell<?>> column : columns.values()) {
                    column.sort(Comparator.comparingDouble(Node::getLayoutY));
                    for (int i = 1; i < column.size(); i++) {
                        RXMasonryCell<?> above = column.get(i - 1);
                        assertEquals(above.getLayoutY() + above.getHeight(), column.get(i).getLayoutY(), 1e-9,
                                "scale " + scale + ": cell " + column.get(i).getIndex()
                                        + " starts where the one above ends");
                    }
                }
            }
        });
    }

    // Every cell in view is as high as its content on the view's grid; in each column a
    // cell starts where the one above ends (the gallery has no vertical gap).
    private static void assertCellsTakeTheirHeight(RXMasonryView<?> view, String at) {
        Map<Double, List<RXMasonryCell<?>>> columns = new TreeMap<>();
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && cell.isVisible() && !cell.isEmpty()) {
                assertEquals(view.snapSizeY(fractionalHeightOf(cell.getIndex())), cell.getHeight(), 1e-9,
                        at + ": the height of cell " + cell.getIndex());
                columns.computeIfAbsent(cell.getLayoutX(), x -> new ArrayList<>()).add(cell);
            }
        }
        assertTrue(columns.size() >= 2, at + ": setup: several columns");
        for (List<RXMasonryCell<?>> column : columns.values()) {
            column.sort(Comparator.comparingDouble(Node::getLayoutY));
            assertTrue(column.size() >= 3, at + ": setup: cells in a column");
            for (int i = 1; i < column.size(); i++) {
                RXMasonryCell<?> above = column.get(i - 1);
                assertEquals(above.getLayoutY() + above.getHeight(), column.get(i).getLayoutY(), 1e-9,
                        at + ": cell " + column.get(i).getIndex() + " starts where the one above ends");
            }
        }
    }

    private static double fractionalHeightOf(int item) {
        return 20.3 + (item % 3) * 7.1;
    }

    // Measured cells (no height provider) that ask for heights off the pixel grid at every
    // fractional scale, all well away from the estimate.
    private static RXMasonryView<Integer> fractionalHeightGallery(int count) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setColumnWidth(60.0);
        view.setVgap(0.0);
        view.setAnimated(false);
        view.setEstimatedCellHeight(60.0);
        view.setCellFactory(v -> new RXMasonryCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setPrefHeight(empty || item == null ? Region.USE_COMPUTED_SIZE : fractionalHeightOf(item));
            }
        });
        return view;
    }

    // Lays the view out in a stage of the given render scale. The stage is never shown:
    // it only supplies the scale.
    private static Stage scaledStage(RXMasonryView<?> view, double scale) {
        StackPane root = new StackPane(view);
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 520, 260));
        stage.setRenderScaleX(scale);
        stage.setRenderScaleY(scale);
        root.resize(520, 260);
        pump(root);
        return stage;
    }

    // ==================== Estimated path: measure-time re-pack ====================

    @Test
    public void estimatedPathKeepsColumnsBalancedDeepInList() throws Exception {
        onFx(() -> {
            ObservableList<Integer> items = FXCollections.observableArrayList();
            for (int i = 0; i < 5000; i++) {
                items.add(i);
            }
            RXMasonryView<Integer> view = new RXMasonryView<>(items);
            view.setColumnWidth(220);
            view.setHgap(12);
            view.setVgap(12);
            // Heights swing widely (98..314), so a fixed column assignment would random-walk
            // the column bottoms apart over thousands of items and blank out short columns.
            view.setCellFactory(v -> new RXMasonryCell<>() {
                @Override
                protected void updateItem(Integer item, boolean empty) {
                    super.updateItem(item, empty);
                    setPrefHeight(empty || item == null ? USE_COMPUTED_SIZE : 44.0 + (1 + (item % 5)) * 54.0);
                }
            });
            StackPane root = host(view, 1100, 680);
            pumpUntilStable(root, 120);
            int columns = view.getActualColumnCount();
            for (int target : new int[]{1500, 3200, 4990, 4999}) {
                view.scrollTo(target);
                pumpUntilStable(root, 200);
            }

            // Near the very bottom, every column must still reach the visible window — no
            // column drifted hundreds of px above the others.
            Set<Integer> visibleColumns = new HashSet<>();
            for (Node n : view.lookupAll(".rx-masonry-cell")) {
                if (n instanceof RXMasonryCell<?> c && n.isVisible() && c.getIndex() >= 0) {
                    visibleColumns.add(c.getColumnIndex());
                }
            }
            assertEquals(columns, visibleColumns.size(),
                    "all columns reach the bottom window (no blank column from drift)");
        });
    }

    // Each item's real cell height, deterministic and different from the default estimate
    // (200) so a correction is forced.
    private static double measuredHeightOf(int item) {
        return 60.0 + (item % 5) * 20.0;
    }

    // An estimated-path view (no cellHeightProvider): cells carry a fixed pref height the
    // skin must measure and re-pack around.
    private static RXMasonryView<Integer> estimatedGallery(int count) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setColumnCount(3);
        view.setHgap(8);
        view.setVgap(8);
        view.setCellFactory(v -> new RXMasonryCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setPrefHeight(empty || item == null ? USE_COMPUTED_SIZE : measuredHeightOf(item));
            }
        });
        return view;
    }

    @Test
    public void estimatedPathConvergesToMeasuredHeights() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = estimatedGallery(30);
            StackPane root = host(view, 340, 420);
            pump(root);

            // The top items are realized and measured on the first pass, so by now the
            // placement uses their real heights, not the 200 estimate.
            RXMasonryCell<?> cell0 = cellByIndex(view, 0);
            RXMasonryCell<?> cell1 = cellByIndex(view, 1);
            assertNotNull(cell0);
            assertNotNull(cell1);
            assertEquals(measuredHeightOf(0), cell0.getHeight(), 1.0, "item 0 converged to its measured height");
            assertEquals(measuredHeightOf(1), cell1.getHeight(), 1.0, "item 1 converged to its measured height");
        });
    }

    @Test
    public void estimatedPathMeasuresItemsRevealedByUpwardScroll() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = estimatedGallery(120);
            StackPane root = host(view, 340, 300);
            pump(root);

            // Jump down past never-realized items, then scroll back UP a little into items
            // that were never measured. They must be measured now (not stranded at the 200
            // estimate) — the bug the removed up-scroll skip caused.
            view.scrollTo(90);
            pumpUntilStable(root, 60);
            view.scrollTo(86);
            pumpUntilStable(root, 60);

            RXMasonryCell<?> revealed = cellByIndex(view, 87);
            assertNotNull(revealed, "item 87 is realized after scrolling up to it");
            assertEquals(measuredHeightOf(87), revealed.getHeight(), 1.0,
                    "an item first revealed by an upward scroll is measured, not stranded at the estimate");
        });
    }

    /**
     * Verifies sorting keeps every measured height with its item: right after the sort the
     * layout already matches the one reached by measuring every item again.
     */
    @Test
    public void sortKeepsMeasuredHeightsWithTheirItems() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = estimatedGallery(60);
            StackPane root = host(view, 340, 300);
            pumpUntilStable(root, 60);
            ScrollBar bar = verticalBar(view);
            measureEveryItem(root, bar);

            view.getItems().sort(Comparator.reverseOrder());
            pumpUntilStable(root, 60);
            double afterSort = bar.getMax();
            measureEveryItem(root, bar);
            assertEquals(bar.getMax(), afterSort, 1.0, "no height was dropped by the sort");
        });
    }

    private static void measureEveryItem(Region root, ScrollBar bar) {
        for (double value = 0.0; value < bar.getMax(); value += 100.0) {
            bar.setValue(value);
            pumpUntilStable(root, 60);
        }
        bar.setValue(bar.getMax());
        pumpUntilStable(root, 60);
    }

    @Test
    public void estimatedPathSettlesAtScrollBarBoundary() throws Exception {
        onFx(() -> {
            // Content height sits right at the viewport bottom, so the scroll bar toggles
            // as cells converge. Before the column-count-keyed invalidation fix this
            // re-measured at alternating track widths and span layout forever.
            ObservableList<Integer> items = FXCollections.observableArrayList();
            for (int i = 0; i < 16; i++) {
                items.add(i);
            }
            RXMasonryView<Integer> view = new RXMasonryView<>(items);
            view.setColumnCount(3);
            view.setHgap(8);
            view.setVgap(8);
            // Fixed height 50, far below the 200 estimate, so content crosses the viewport
            // bottom as it converges — the boundary case.
            view.setCellFactory(v -> new RXMasonryCell<>() {
                @Override
                protected void updateItem(Integer item, boolean empty) {
                    super.updateItem(item, empty);
                    setPrefHeight(empty || item == null ? USE_COMPUTED_SIZE : 50.0);
                }
            });
            StackPane root = host(view, 340, 420);
            assertTrue(pumpUntilStable(root, 40), "the estimated layout settles at the scroll-bar boundary");
        });
    }

    @Test
    public void estimatedPathConvergenceSettlesAndStopsDirtying() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = estimatedGallery(24);
            StackPane root = host(view, 340, 420);
            pump(root);

            // Once settled, another layout must not move the converged top cell — proves
            // the measure loop reaches a fixpoint rather than oscillating.
            double before = cellByIndex(view, 0).getHeight();
            layoutOnce(root);
            double after = cellByIndex(view, 0).getHeight();
            assertEquals(before, after, 0.001, "a settled estimated layout is stable");
            assertEquals(measuredHeightOf(0), after, 1.0);
        });
    }

    /**
     * Verifies a forced column count drives the preferred width, mirroring the
     * layout-time priority over prefColumns and the RXMasonryPane contract.
     */
    @Test
    public void forcedColumnCountDrivesPrefWidth() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = uniformGallery(4);
            view.setColumnWidth(100.0);
            view.setHgap(10.0);
            StackPane root = host(view, 340, 300);
            pump(root);
            double base = view.prefWidth(-1.0); // prefColumns = 3 -> 3 * 100 + 2 * 10 content
            view.setColumnCount(6);
            assertEquals(base + 3 * 110.0, view.prefWidth(-1.0), 0.5,
                    "a forced columnCount drives the preferred width (mirrors RXMasonryPane)");
            view.setMaxColumns(4);
            assertEquals(base + 110.0, view.prefWidth(-1.0), 0.5,
                    "maxColumns still caps the forced count in the pref math");
        });
    }

    @Test
    public void replacedSkinTakesItsNodesAlong() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(30);
            StackPane root = host(view, 400, 300);
            pump(root);
            // Another skin class: JavaFX ignores setSkin with a skin of the same class.
            view.setSkin(new RXMasonryViewSkin<>(view) {
            });
            pump(root);
            assertEquals(2, view.getChildrenUnmodifiable().size(), "only the new viewport and placeholder");
            assertEquals(1, view.lookupAll(".viewport").size());
        });
    }

    @Test
    public void cellFactoryChangeEmptiesDiscardedCells() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = gallery(40);
            StackPane root = host(view, 400, 300);
            pump(root);
            List<RXMasonryCell<?>> discarded = new ArrayList<>();
            for (Node node : view.lookupAll(".rx-masonry-cell")) {
                if (node instanceof RXMasonryCell<?> cell && !cell.isEmpty()) {
                    discarded.add(cell);
                }
            }
            assertFalse(discarded.isEmpty());

            view.setCellFactory(v -> new RXMasonryCell<>());
            pump(root);

            for (RXMasonryCell<?> cell : discarded) {
                assertEquals(-1, cell.getIndex(), "discarded cell is parked");
                assertTrue(cell.isEmpty(), "discarded cell received the empty update");
            }
        });
    }

    // ==================== Helpers ====================

    // An image-gallery-style view: each item's height comes from its index, so the
    // placement is exact (the precise provider path).
    private static RXMasonryView<Integer> gallery(int count) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setCellHeightProvider(ctx -> 100.0 + (ctx.index() % 4) * 30.0);
        return view;
    }

    // Uniform cell heights so columns line up in predictable tiers for keyboard tests.
    private static RXMasonryView<Integer> uniformGallery(int count) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setCellHeightProvider(context -> 100.0);
        return view;
    }

    private static void fireKey(Node target, KeyCode code, boolean shift, boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut, false, shortcut));
    }

    private static void fireCellPress(Node cell, boolean shift, boolean shortcut) {
        cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                shift, shortcut, false, shortcut, true, false, false, false, false, true,
                new PickResult(cell, 0, 0)));
    }

    private static void fireSecondaryPress(Node cell) {
        cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.SECONDARY, 1,
                false, false, false, false, false, false, true, false, true, true,
                new PickResult(cell, 0, 0)));
    }

    private static void fireDoubleClick(Node cell) {
        cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(cell, 0, 0)));
    }

    private static void fireMouse(Node target, EventType<MouseEvent> type, double x, double y,
                                  boolean primaryDown) {
        target.fireEvent(new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1,
                false, false, false, false, primaryDown, false, false, false, false, false,
                new PickResult(target, x, y)));
    }

    private static boolean isSelected(RXMasonryCell<?> cell) {
        return cell != null && cell.getPseudoClassStates().stream()
                .anyMatch(pc -> pc.getPseudoClassName().equals("selected"));
    }

    private static boolean hasFocusRing(RXMasonryCell<?> cell) {
        return cell != null && cell.getPseudoClassStates().stream()
                .anyMatch(pc -> pc.getPseudoClassName().equals("focused"));
    }

    private static Node selectionRectangle(RXMasonryView<?> view) {
        Node rectangle = view.lookup(".selection-rectangle");
        assertNotNull(rectangle);
        return rectangle;
    }

    private static int liveCellCount(RXMasonryView<?> view) {
        int count = 0;
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && node.isVisible() && cell.getIndex() >= 0) {
                count++;
            }
        }
        return count;
    }

    private static int maxColumnIndex(RXMasonryView<?> view) {
        int max = -1;
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && node.isVisible() && cell.getIndex() >= 0) {
                max = Math.max(max, cell.getColumnIndex());
            }
        }
        return max;
    }

    private static RXMasonryCell<?> cellByIndex(RXMasonryView<?> view, int index) {
        for (Node node : view.lookupAll(".rx-masonry-cell")) {
            if (node instanceof RXMasonryCell<?> cell && node.isVisible() && cell.getIndex() == index
                    && !cell.isEmpty()) {
                return cell;
            }
        }
        return null;
    }

    private static ScrollBar verticalBar(RXMasonryView<?> view) {
        for (Node node : view.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        return null;
    }

    private static StackPane host(RXMasonryView<?> view, double w, double h) {
        StackPane root = new StackPane(view);
        new Scene(root, w, h);
        root.resize(w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    // A single layout pass, so a reorder pass's just-set glide translate is observable
    // before any subsequent non-reorder fill re-acquires cells.
    private static void layoutOnce(Region root) {
        root.applyCss();
        root.layout();
    }

    // Lays out until the tree stops requesting layout (a settled measure loop) or the cap
    // is hit. Returns false when it never settles — the infinite-loop signature.
    private static boolean pumpUntilStable(Region root, int maxPasses) {
        for (int i = 0; i < maxPasses; i++) {
            root.applyCss();
            root.layout();
            if (!root.isNeedsLayout()) {
                return true;
            }
        }
        return false;
    }

    private static void waitForFx(double millis) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(event -> latch.countDown());
            pause.play();
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Timed out waiting for JavaFX pulse");
        }
    }

    private static void onFx(Runnable body) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception exception) {
            throw exception;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
