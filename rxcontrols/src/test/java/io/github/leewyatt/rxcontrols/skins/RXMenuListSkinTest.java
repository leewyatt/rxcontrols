package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXMenuHeader;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXMenuList;
import io.github.leewyatt.rxcontrols.RXMenuSeparator;
import io.github.leewyatt.rxcontrols.ReplacementSkin;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PR2 gate tests for {@link RXMenuListSkin}: roving keyboard focus (Down/Up
 * wrap, skip separators / headers / disabled items, Home/End), type-ahead
 * (jump, same-letter cycling), initial focus, Enter/Space activation, mouse
 * hover focus, and command-menu accessibility roles. Focus is asserted through
 * {@code Scene.getFocusOwner()} (headless-reliable; {@code Node.isFocused()} is
 * always false headless).
 */
public class RXMenuListSkinTest {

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

    /**
     * Switching to a skin of another class leaves only the new skin's node.
     */
    @Test
    public void switchingToAnotherSkinClassRemovesTheOldScrollPane() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"));
            hostFor(list);

            ReplacementSkin.install(list).assertOldSkinCleanedUp();
        });
    }

    /**
     * Down/Up rove between items and wrap at the ends.
     */
    @Test
    public void arrowNavigationWraps() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"), RXMenuItem.of("C"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus();
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(1), scene.getFocusOwner());
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(2), scene.getFocusOwner());
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(0), scene.getFocusOwner(), "Down wraps to first");
            press(scene, KeyCode.UP);
            assertSame(cells.get(2), scene.getFocusOwner(), "Up wraps to last");
        });
    }

    /**
     * Navigation skips separators, headers, and disabled items.
     */
    @Test
    public void arrowSkipsNonFocusable() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem a = RXMenuItem.of("A");
            RXMenuItem disabled = RXMenuItem.of("B");
            disabled.setDisable(true);
            RXMenuItem c = RXMenuItem.of("C");
            list.getItems().addAll(a, RXMenuSeparator.create(), RXMenuHeader.of("H"), disabled, c);
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus();
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(4), scene.getFocusOwner(), "skips separator, header, disabled");
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(0), scene.getFocusOwner(), "wraps back to first focusable");
        });
    }

    /**
     * Home/End jump to the first/last focusable item.
     */
    @Test
    public void homeAndEnd() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"), RXMenuItem.of("C"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(1).requestFocus();
            press(scene, KeyCode.HOME);
            assertSame(cells.get(0), scene.getFocusOwner());
            press(scene, KeyCode.END);
            assertSame(cells.get(2), scene.getFocusOwner());
        });
    }

    /**
     * A printable key jumps to the next item whose text starts with it, skipping
     * past intervening items. Each list has its own type-ahead buffer, so 'b' and
     * 'c' are exercised as independent single-letter jumps.
     */
    @Test
    public void typeAheadJumps() throws Exception {
        runOnFx(() -> {
            RXMenuList first = new RXMenuList();
            first.getItems().addAll(RXMenuItem.of("Apple"), RXMenuItem.of("Banana"), RXMenuItem.of("Cherry"));
            Scene firstScene = hostFor(first).getScene();
            List<Node> firstCells = cellsOf(first);
            firstCells.get(0).requestFocus();
            type(firstScene, "b");
            assertSame(firstCells.get(1), firstScene.getFocusOwner(), "'b' jumps to Banana");

            RXMenuList second = new RXMenuList();
            second.getItems().addAll(RXMenuItem.of("Apple"), RXMenuItem.of("Banana"), RXMenuItem.of("Cherry"));
            Scene secondScene = hostFor(second).getScene();
            List<Node> secondCells = cellsOf(second);
            secondCells.get(0).requestFocus();
            type(secondScene, "c");
            assertSame(secondCells.get(2), secondScene.getFocusOwner(), "'c' jumps past Banana to Cherry");
        });
    }

    /**
     * Repeating the same letter cycles among its matches.
     */
    @Test
    public void typeAheadSameLetterCycles() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("Cat"), RXMenuItem.of("Car"), RXMenuItem.of("Dog"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus(); // Cat
            type(scene, "c");
            assertSame(cells.get(1), scene.getFocusOwner(), "first 'c' moves to next match Car");
            type(scene, "c");
            assertSame(cells.get(0), scene.getFocusOwner(), "second 'c' cycles back to Cat");
        });
    }

    /**
     * Two different letters typed in quick succession build a multi-character
     * prefix that refines the match in place (rather than cycling like a repeated
     * letter): "s" lands on Settings, then "sa" narrows to Save.
     */
    @Test
    public void typeAheadMultiCharPrefixRefines() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("Save"), RXMenuItem.of("Settings"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus(); // Save
            type(scene, "s");
            assertSame(cells.get(1), scene.getFocusOwner(), "'s' moves to the next match Settings");
            type(scene, "a");
            assertSame(cells.get(0), scene.getFocusOwner(), "'sa' refines the prefix back to Save");
        });
    }

    /**
     * focusInitial focuses the first focusable item, skipping a leading
     * separator.
     */
    @Test
    public void focusInitialFocusesFirstFocusable() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem a = RXMenuItem.of("A");
            list.getItems().addAll(RXMenuSeparator.create(), a, RXMenuItem.of("B"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            ((RXMenuListSkin) list.getSkin()).focusInitial();
            assertSame(cells.get(1), scene.getFocusOwner());
        });
    }

    /**
     * Enter activates the focused item (fires it and the unified onAction hook).
     */
    @Test
    public void enterActivatesFocused() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Run");
            list.getItems().add(item);
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            AtomicInteger itemFired = new AtomicInteger();
            AtomicReference<Object> listSource = new AtomicReference<>();
            item.setOnAction(e -> itemFired.incrementAndGet());
            list.setOnAction(e -> listSource.set(e.getSource()));

            cells.get(0).requestFocus();
            press(scene, KeyCode.ENTER);
            assertEquals(1, itemFired.get());
            assertSame(item, listSource.get());
        });
    }

    /**
     * Space activates the focused item too.
     */
    @Test
    public void spaceActivatesFocused() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Run");
            list.getItems().add(item);
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            AtomicInteger fired = new AtomicInteger();
            item.setOnAction(e -> fired.incrementAndGet());

            cells.get(0).requestFocus();
            press(scene, KeyCode.SPACE);
            assertEquals(1, fired.get());
        });
    }

    /**
     * Hovering an item moves roving focus to it (hover and keyboard unify).
     */
    @Test
    public void hoverFocusesItem() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus();
            hover(cells.get(1));
            assertSame(cells.get(1), scene.getFocusOwner());
        });
    }

    /**
     * With wrapAround=false, Down at the last item and Up at the first keep
     * focus put instead of wrapping.
     */
    @Test
    public void wrapAroundFalseStopsAtEnds() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.setWrapAround(false);
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"), RXMenuItem.of("C"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(2).requestFocus();
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(2), scene.getFocusOwner(), "Down at last does not wrap");

            cells.get(0).requestFocus();
            press(scene, KeyCode.UP);
            assertSame(cells.get(0), scene.getFocusOwner(), "Up at first does not wrap");
        });
    }

    /**
     * The converter drives both the rendered cell text and type-ahead matching;
     * clearing it live re-renders from the item's own text.
     */
    @Test
    public void converterDrivesLabelAndTypeAhead() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem first = RXMenuItem.of("one");
            RXMenuItem second = RXMenuItem.of("two");
            list.getItems().addAll(first, second);
            list.setConverter(new StringConverter<>() {
                @Override
                public String toString(RXMenuItem item) {
                    return item == first ? "Zulu" : "Yankee";
                }

                @Override
                public RXMenuItem fromString(String string) {
                    return null;
                }
            });
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            assertEquals("Zulu", labelText(cells.get(0)));
            assertEquals("Yankee", labelText(cells.get(1)));

            cells.get(0).requestFocus();
            type(scene, "y");
            assertSame(cells.get(1), scene.getFocusOwner(), "type-ahead matches converter text");

            list.setConverter(null);
            assertEquals("one", labelText(cells.get(0)), "clearing converter re-renders from item text");
        });
    }

    /**
     * The cell renders the item text and follows a live text edit.
     */
    @Test
    public void cellLabelRendersAndUpdates() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Alpha");
            list.getItems().add(item);
            hostFor(list);
            List<Node> cells = cellsOf(list);

            assertEquals("Alpha", labelText(cells.get(0)));
            item.setText("Beta");
            assertEquals("Beta", labelText(cells.get(0)), "live text edit re-renders the label");
        });
    }

    /**
     * The trailing slot shows the accelerator display text and collapses (hidden
     * and unmanaged) when the accelerator is cleared.
     */
    @Test
    public void acceleratorTrailingShowsAndCollapses() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Save");
            KeyCombination combo = KeyCombination.valueOf("Shortcut+S");
            item.setAccelerator(combo);
            list.getItems().add(item);
            hostFor(list);
            Label trailing = (Label) cellsOf(list).get(0).lookup(".trailing");

            assertEquals(combo.getDisplayText(), trailing.getText());
            assertTrue(trailing.isVisible());
            assertTrue(trailing.isManaged());

            item.setAccelerator(null);
            assertFalse(trailing.isVisible(), "trailing hidden when accelerator cleared");
            assertFalse(trailing.isManaged(), "trailing unmanaged so it consumes no width");
        });
    }

    /**
     * An item graphic is inserted after the ripple layer, swapped in place, and
     * removed when cleared.
     */
    @Test
    public void graphicInsertedSwappedRemoved() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Item");
            Region first = new Region();
            item.setGraphic(first);
            list.getItems().add(item);
            hostFor(list);
            Pane cell = (Pane) cellsOf(list).get(0);

            assertSame(first, cell.getChildrenUnmodifiable().get(1), "graphic inserted after ripple layer");

            Region second = new Region();
            item.setGraphic(second);
            assertSame(second, cell.getChildrenUnmodifiable().get(1), "graphic swapped in place");
            assertFalse(cell.getChildrenUnmodifiable().contains(first), "old graphic removed on swap");

            item.setGraphic(null);
            assertFalse(cell.getChildrenUnmodifiable().contains(second), "graphic removed when cleared");
        });
    }

    /**
     * A primary mouse click activates the item (fires it and the unified hook).
     */
    @Test
    public void mouseClickActivates() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Run");
            list.getItems().add(item);
            hostFor(list);
            List<Node> cells = cellsOf(list);

            AtomicInteger itemFired = new AtomicInteger();
            AtomicInteger listFired = new AtomicInteger();
            item.setOnAction(e -> itemFired.incrementAndGet());
            list.setOnAction(e -> listFired.incrementAndGet());

            click(cells.get(0));
            assertEquals(1, itemFired.get());
            assertEquals(1, listFired.get());
        });
    }

    /** The popup's minimum menu width does not apply to an inline list. */
    @Test
    public void inlineListKeepsItsContentWidth() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().add(RXMenuItem.of("A"));
            hostFor(list);

            assertTrue(list.getWidth() < 112.0, "width " + list.getWidth());
        });
    }

    /**
     * The cell's layout pass sizes the unmanaged ripple layer to the cell, so
     * the press ripple and hover state overlay actually render.
     */
    @Test
    public void rippleLayerSizedToCell() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().add(RXMenuItem.of("Item"));
            hostFor(list);
            Pane cell = (Pane) cellsOf(list).get(0);
            Region rippleLayer = (Region) cell.getChildrenUnmodifiable().get(0);

            cell.resize(200, 40);
            cell.layout();
            assertEquals(200.0, rippleLayer.getWidth(), 0.5, "ripple layer follows cell width");
            assertEquals(40.0, rippleLayer.getHeight(), 0.5, "ripple layer follows cell height");
        });
    }

    /**
     * In APG mode (disabledItemsFocusable) a disabled cell stays JavaFX-enabled
     * for roving focus, so RippleDecoration's own {@code !host.isDisabled()} gate
     * would let its hover overlay tint the item. The per-cell overlay gate
     * ({@code stateOverlayEnabled && !item.isDisable()}) suppresses it: hovering a
     * disabled item keeps the overlay target opacity at 0, while an enabled item
     * still lights up. Removing {@code !item.isDisable()} makes this regress.
     */
    @Test
    public void apgDisabledItemHoverShowsNoStateOverlay() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.setDisabledItemsFocusable(true);
            RXMenuItem enabled = RXMenuItem.of("A");
            RXMenuItem disabled = RXMenuItem.of("B");
            disabled.setDisable(true);
            list.getItems().addAll(enabled, disabled);
            hostFor(list);
            List<Node> cells = cellsOf(list);
            RippleLayer enabledLayer = (RippleLayer) ((Pane) cells.get(0)).getChildrenUnmodifiable().get(0);
            RippleLayer disabledLayer = (RippleLayer) ((Pane) cells.get(1)).getChildrenUnmodifiable().get(0);

            try {
                hover(cells.get(1));
                assertEquals(0.0, disabledLayer.getOverlayTargetOpacity(), 0.0,
                        "a disabled APG item shows no hover state overlay");
                hover(cells.get(0));
                assertTrue(enabledLayer.getOverlayTargetOpacity() > 0.0,
                        "an enabled item still shows the hover state overlay");
            } finally {
                // Hovering the enabled item starts the StateOverlay fade Timeline;
                // dispose the skin (→ RippleDecoration.clear → StateOverlay.reset) so
                // no animation outlives the test.
                list.getSkin().dispose();
            }
        });
    }

    /**
     * The content VBox is wrapped in a ScrollPane so a capped max-height scrolls.
     */
    @Test
    public void scrollWrapperWrapsContainer() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().add(RXMenuItem.of("A"));
            hostFor(list);
            Node scroll = list.lookup(".rx-menu-list > .scroll-pane");
            assertTrue(scroll instanceof ScrollPane, "content is wrapped in a ScrollPane");
            assertSame(list.lookup(".container"), ((ScrollPane) scroll).getContent());
        });
    }

    /**
     * In a capped (scrolling) menu, roving keyboard focus scrolls the focused cell
     * into view — the ScrollPane does not follow programmatic focus on its own.
     */
    @Test
    public void keyboardNavigationScrollsFocusedCellIntoView() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            for (int i = 0; i < 20; i++) {
                list.getItems().add(RXMenuItem.of("Item " + i));
            }
            Scene scene = hostFor(list).getScene();
            // Cap the list well below its content height so the inner ScrollPane scrolls.
            list.resize(280.0, 120.0);
            list.layout();
            ScrollPane scroll = (ScrollPane) list.lookup(".rx-menu-list > .scroll-pane");
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus();
            assertEquals(0.0, scroll.getVvalue(), 1e-9, "precondition: starts at the top");
            press(scene, KeyCode.END);
            assertSame(cells.get(cells.size() - 1), scene.getFocusOwner(), "END focuses the last item");
            assertTrue(scroll.getVvalue() > 0.0, "the focused last cell is scrolled into view");
        });
    }

    /**
     * Command cells carry the MENU_ITEM role; separators and headers do not.
     */
    @Test
    public void accessibleRoles() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("A"), RXMenuSeparator.create(), RXMenuHeader.of("H"));
            hostFor(list);
            List<Node> cells = cellsOf(list);

            assertSame(AccessibleRole.MENU_ITEM, cells.get(0).getAccessibleRole());
            assertNotSame(AccessibleRole.MENU_ITEM, cells.get(1).getAccessibleRole());
            assertNotSame(AccessibleRole.MENU_ITEM, cells.get(2).getAccessibleRole());
        });
    }

    // ==================== PR5: selectable / checked / danger / dense / disabled-focusable ====================

    /**
     * A selectable item renders a leading indicator slot; a plain command item
     * does not.
     */
    @Test
    public void selectableItemRendersLeadingIndicator() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem check = new RXMenuItem("Wrap");
            check.setSelectable(true);
            RXMenuItem plain = RXMenuItem.of("Plain");
            list.getItems().addAll(check, plain);
            hostFor(list);
            List<Node> cells = cellsOf(list);

            assertNotNull(cells.get(0).lookup(".selection-indicator"), "selectable item has a leading slot");
            Region mark = (Region) cells.get(0).lookup(".check");
            assertNotNull(mark, "checkbox item has a checkmark");
            // Clamped to pref so the StackPane cannot stretch the shape into a blob.
            assertEquals(Region.USE_PREF_SIZE, mark.getMaxWidth(), "checkmark is size-clamped");
            assertEquals(Region.USE_PREF_SIZE, mark.getMaxHeight());
            assertNull(cells.get(1).lookup(".selection-indicator"), "plain item has no leading slot");
        });
    }

    /**
     * The checked state drives the {@code :checked} pseudo-class on the cell.
     */
    @Test
    public void selectedDrivesCheckedPseudoClass() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem check = new RXMenuItem("Wrap");
            check.setSelectable(true);
            list.getItems().add(check);
            hostFor(list);
            Node cell = cellsOf(list).get(0);
            PseudoClass checked = PseudoClass.getPseudoClass("checked");

            assertFalse(cell.getPseudoClassStates().contains(checked));
            check.setSelected(true);
            assertTrue(cell.getPseudoClassStates().contains(checked));
            check.setSelected(false);
            assertFalse(cell.getPseudoClassStates().contains(checked));
        });
    }

    /**
     * The danger flag drives the {@code :danger} pseudo-class on the cell.
     */
    @Test
    public void dangerDrivesDangerPseudoClass() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = RXMenuItem.of("Delete");
            list.getItems().add(item);
            hostFor(list);
            Node cell = cellsOf(list).get(0);
            PseudoClass danger = PseudoClass.getPseudoClass("danger");

            assertFalse(cell.getPseudoClassStates().contains(danger));
            item.setDanger(true);
            assertTrue(cell.getPseudoClassStates().contains(danger));
        });
    }

    /**
     * Checkbox and radio items carry the appropriate accessibility roles.
     */
    @Test
    public void checkboxAndRadioAccessibleRoles() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem check = new RXMenuItem("C");
            check.setSelectable(true);
            RXMenuItem radio = RXMenuItem.radio("R", new ToggleGroup());
            list.getItems().addAll(check, radio);
            hostFor(list);
            List<Node> cells = cellsOf(list);

            assertSame(AccessibleRole.CHECK_MENU_ITEM, cells.get(0).getAccessibleRole());
            assertSame(AccessibleRole.RADIO_MENU_ITEM, cells.get(1).getAccessibleRole());
        });
    }

    /**
     * With {@code disabledItemsFocusable}, navigation lands on a disabled item's
     * cell (focusable but not activatable).
     */
    @Test
    public void disabledItemsFocusableAllowsNavigation() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.setDisabledItemsFocusable(true);
            RXMenuItem a = RXMenuItem.of("A");
            RXMenuItem disabled = RXMenuItem.of("B");
            disabled.setDisable(true);
            list.getItems().addAll(a, disabled, RXMenuItem.of("C"));
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            cells.get(0).requestFocus();
            press(scene, KeyCode.DOWN);
            assertSame(cells.get(1), scene.getFocusOwner(), "disabled item is now focusable");
            // The APG cell is not JavaFX-disabled (so it can focus) but still shows
            // the :disabled visual via the manually applied pseudo-class.
            assertFalse(cells.get(1).isDisabled(), "APG cell is not JavaFX-disabled");
            assertTrue(cells.get(1).getPseudoClassStates().contains(PseudoClass.getPseudoClass("disabled")),
                    "APG cell still reflects :disabled visually");
        });
    }

    /**
     * {@code initialFocus=SELECTED} focuses the selected item on open.
     */
    @Test
    public void initialFocusSelectedFocusesSelectedItem() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.setInitialFocus(RXMenuList.InitialFocus.SELECTED);
            RXMenuItem a = RXMenuItem.of("A");
            RXMenuItem selected = new RXMenuItem("B");
            selected.setSelectable(true);
            selected.setSelected(true);
            list.getItems().addAll(a, selected);
            Scene scene = hostFor(list).getScene();
            List<Node> cells = cellsOf(list);

            ((RXMenuListSkin) list.getSkin()).focusInitial();
            assertSame(cells.get(1), scene.getFocusOwner(), "focus lands on the selected item");
        });
    }

    /**
     * Assigning a toggle group to a selectable item after the cell is built updates
     * both the accessibility role and the leading indicator (checkbox -&gt; radio).
     */
    @Test
    public void runtimeToggleGroupUpdatesRoleAndIndicator() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            RXMenuItem item = new RXMenuItem("C");
            item.setSelectable(true);
            list.getItems().add(item);
            hostFor(list);
            Node cell = cellsOf(list).get(0);

            assertSame(AccessibleRole.CHECK_MENU_ITEM, cell.getAccessibleRole());
            assertNotNull(cell.lookup(".check"));

            item.setToggleGroup(new ToggleGroup());
            assertSame(AccessibleRole.RADIO_MENU_ITEM, cell.getAccessibleRole(), "role updates");
            assertNotNull(cell.lookup(".radio"), "indicator swaps to a radio dot");
            assertNull(cell.lookup(".check"));
        });
    }

    /**
     * In APG mode the :disabled visual survives an ancestor being disabled then
     * re-enabled (the manual pseudo-class is re-applied).
     */
    @Test
    public void apgDisabledSurvivesAncestorToggle() throws Exception {
        runOnFx(() -> {
            RXMenuList list = new RXMenuList();
            list.setDisabledItemsFocusable(true);
            RXMenuItem disabled = RXMenuItem.of("B");
            disabled.setDisable(true);
            list.getItems().add(disabled);
            Pane host = hostFor(list);
            Node cell = cellsOf(list).get(0);
            PseudoClass disabledPc = PseudoClass.getPseudoClass("disabled");
            assertTrue(cell.getPseudoClassStates().contains(disabledPc), "precondition: :disabled");

            host.setDisable(true);
            host.setDisable(false);
            assertTrue(cell.getPseudoClassStates().contains(disabledPc),
                    "the disabled item still reflects :disabled after an ancestor toggle");
        });
    }

    // ==================== Label columns ====================

    /** Plain, radio, icon and icon-plus-check rows all start their labels at the same x. */
    @Test
    public void mixedRowsShareOneLabelColumn() throws Exception {
        runOnFx(() -> {
            RXMenuItem iconAndCheck = new RXMenuItem("Line numbers", icon(20.0));
            iconAndCheck.setSelectable(true);
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("Plain"), RXMenuItem.radio("Radio", new ToggleGroup()),
                    RXMenuItem.of("Icon", icon(16.0)), RXMenuItem.separator(), iconAndCheck);
            hostFor(list);

            Region iconAndCheckCell = (Region) cellsOf(list).get(4);
            Region slot = (Region) iconAndCheckCell.lookup(".selection-indicator");
            double spacing = ((HBox) iconAndCheckCell).getSpacing();
            double expected = iconAndCheckCell.snappedLeftInset() + slot.getWidth() + spacing + 20.0 + spacing;
            for (int index : new int[]{0, 1, 2, 4}) {
                assertEquals(expected, labelOf(cellsOf(list).get(index)).getLayoutX(), 0.01,
                        labelText(cellsOf(list).get(index)));
            }
        });
    }

    /** As in the platform menu, marks and graphics keep a column each even when no item has both. */
    @Test
    public void marksAndGraphicsKeepAColumnEach() throws Exception {
        runOnFx(() -> {
            RXMenuItem check = new RXMenuItem("Word wrap");
            check.setSelectable(true);
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(RXMenuItem.of("Copy", icon(16.0)), check, RXMenuItem.of("Plain"));
            hostFor(list);

            Region checkCell = (Region) cellsOf(list).get(1);
            double spacing = ((HBox) checkCell).getSpacing();
            double expected = checkCell.snappedLeftInset() + ((Region) checkCell.lookup(".selection-indicator")).getWidth()
                    + spacing + 16.0 + spacing;
            for (Node cell : cellsOf(list)) {
                assertEquals(expected, labelOf(cell).getLayoutX(), 0.01, labelText(cell));
            }
        });
    }

    /** A menu of one kind reserves no column it does not use. */
    @Test
    public void singleKindMenusReserveNoUnusedColumn() throws Exception {
        runOnFx(() -> {
            RXMenuList plain = new RXMenuList();
            plain.getItems().addAll(RXMenuItem.of("A"), RXMenuItem.of("B"));
            RXMenuList icons = new RXMenuList();
            icons.getItems().addAll(RXMenuItem.of("A", icon(16.0)), RXMenuItem.of("B", icon(16.0)));
            RXMenuList radios = new RXMenuList();
            ToggleGroup group = new ToggleGroup();
            radios.getItems().addAll(RXMenuItem.radio("A", group), RXMenuItem.radio("B", group));
            hostFor(plain);
            hostFor(icons);
            hostFor(radios);

            Region plainCell = (Region) cellsOf(plain).get(0);
            assertEquals(plainCell.snappedLeftInset(), labelOf(plainCell).getLayoutX(), 0.01);
            Region iconCell = (Region) cellsOf(icons).get(0);
            assertEquals(iconCell.snappedLeftInset() + 16.0 + ((HBox) iconCell).getSpacing(),
                    labelOf(iconCell).getLayoutX(), 0.01);
            Region radioCell = (Region) cellsOf(radios).get(0);
            assertEquals(radioCell.snappedLeftInset() + ((Region) radioCell.lookup(".selection-indicator")).getWidth()
                    + ((HBox) radioCell).getSpacing(), labelOf(radioCell).getLayoutX(), 0.01);
        });
    }

    /** A graphic set after the first layout moves the other rows' labels into line too. */
    @Test
    public void graphicSetLaterRealignsTheOtherRows() throws Exception {
        runOnFx(() -> {
            RXMenuItem first = RXMenuItem.of("First");
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(first, RXMenuItem.of("Second"));
            // A fixed width keeps the rows' size unchanged, so only the column moves them.
            list.setPrefWidth(300.0);
            Pane host = hostFor(list);
            // The scroll pane needs a second pass to settle; start from clean rows, as
            // between two pulses of a shown window.
            host.layout();
            assertFalse(((Region) cellsOf(list).get(1)).isNeedsLayout());

            first.setGraphic(icon(16.0));
            host.applyCss();
            host.layout();

            double firstX = labelOf(cellsOf(list).get(0)).getLayoutX();
            assertTrue(firstX > ((Region) cellsOf(list).get(0)).snappedLeftInset());
            assertEquals(firstX, labelOf(cellsOf(list).get(1)).getLayoutX(), 0.01);
        });
    }

    /** At its preferred width every label gets its full width and accelerators end at the right inset. */
    @Test
    public void preferredWidthMakesRoomForTheColumns() throws Exception {
        runOnFx(() -> {
            RXMenuItem copy = RXMenuItem.of("Copy", icon(16.0));
            copy.setAccelerator(KeyCombination.keyCombination("Shortcut+C"));
            RXMenuList list = new RXMenuList();
            list.getItems().addAll(copy, RXMenuItem.of("A much longer label without an icon"));
            hostFor(list);

            for (Node node : cellsOf(list)) {
                Label label = labelOf(node);
                assertTrue(label.getWidth() >= label.prefWidth(-1) - 0.01, label.getText());
            }
            Region copyCell = (Region) cellsOf(list).get(0);
            Region trailing = (Region) copyCell.lookup(".trailing");
            assertEquals(copyCell.getWidth() - copyCell.snappedRightInset(),
                    trailing.getLayoutX() + trailing.getWidth(), 0.01);
        });
    }

    // ==================== Helpers ====================

    private static Label labelOf(Node cell) {
        return (Label) cell.lookup(".label");
    }

    private static Region icon(double size) {
        Region icon = new Region();
        icon.setPrefSize(size, size);
        icon.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return icon;
    }

    private static List<Node> cellsOf(RXMenuList list) {
        return ((VBox) list.lookup(".container")).getChildrenUnmodifiable();
    }

    private static String labelText(Node cell) {
        return ((Label) cell.lookup(".label")).getText();
    }

    private static void press(Scene scene, KeyCode code) {
        scene.getFocusOwner().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                false, false, false, false));
    }

    private static void type(Scene scene, String ch) {
        scene.getFocusOwner().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, ch, ch, KeyCode.UNDEFINED,
                false, false, false, false));
    }

    private static void hover(Node cell) {
        cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_ENTERED, 5, 5, 5, 5,
                MouseButton.NONE, 0, false, false, false, false, false, false, false,
                false, false, false, null));
    }

    private static void click(Node cell) {
        cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5,
                MouseButton.PRIMARY, 1, false, false, false, false, false, false, false,
                false, false, false, null));
    }

    private static Pane hostFor(RXMenuList list) {
        Pane host = new Pane(list);
        new Scene(host, 300, 400);
        host.applyCss();
        host.layout();
        return host;
    }

    private static void runOnFx(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable ex) {
                failure.set(ex);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable ex = failure.get();
        if (ex instanceof Exception) {
            throw (Exception) ex;
        }
        if (ex != null) {
            throw new AssertionError(ex);
        }
    }
}
