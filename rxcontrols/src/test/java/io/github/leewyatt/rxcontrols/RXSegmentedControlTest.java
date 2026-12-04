package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXSegmentedControlSkin;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXSegmentedControl}: the selection model (value / index /
 * item synchronization, null and foreign-value contracts, disabled handling,
 * removal recovery) and the static indicator geometry produced by
 * {@link RXSegmentedControlSkin}.
 */
public class RXSegmentedControlTest {

    private static final double EPSILON = 0.0001;
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    // Key under which Tooltip.install/uninstall stores the installed tooltip on a
    // node's properties (Tooltip.TOOLTIP_PROP_KEY), used to observe install state.
    private static final Object TOOLTIP_KEY = "javafx.scene.control.Tooltip";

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

    // ==================== Defaults & metadata ====================

    @Test
    public void defaultStateAndCssMetadata() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();

        assertTrue(control.getStyleClass().contains("rx-segmented-control"));
        assertFalse(control.isAllowEmptySelection());
        assertTrue(control.isAnimated());
        assertFalse(control.isBlock());
        assertFalse(control.isEqualSegmentWidth());
        assertEquals(0.0, control.getSegmentGap(), EPSILON);
        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getSelectedItem());
        assertNull(control.getValue());

        Set<String> properties = RXSegmentedControl.getClassCssMetaData().stream()
                .map(metadata -> metadata.getProperty())
                .collect(Collectors.toSet());
        assertTrue(properties.contains("-rx-animation-duration"));
    }

    // ==================== Initial selection ====================

    @Test
    public void initialSelectionSelectsFirstEnabled() {
        RXSegmentedControl<String> control = daily();

        assertEquals(0, control.getSelectedIndex());
        assertSame(control.getItems().get(0), control.getSelectedItem());
        assertEquals("daily", control.getValue());
    }

    @Test
    public void initialSelectionSkipsDisabledFirstSegment() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        RXSegmentedItem<String> first = RXSegmentedItem.of("a", "A");
        first.setDisable(true);
        control.getItems().addAll(first, RXSegmentedItem.of("b", "B"), RXSegmentedItem.of("c", "C"));

        assertEquals(1, control.getSelectedIndex());
        assertEquals("b", control.getValue());
    }

    @Test
    public void allowEmptySelectionStaysEmptyOnInit() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.setAllowEmptySelection(true);
        control.getItems().addAll(RXSegmentedItem.of("a", "A"), RXSegmentedItem.of("b", "B"));

        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getSelectedItem());
        assertNull(control.getValue());
    }

    // ==================== API selection & sync ====================

    @Test
    public void selectByValueIndexAndSetValueStayConsistent() {
        RXSegmentedControl<String> control = daily();

        control.selectIndex(2);
        assertEquals(2, control.getSelectedIndex());
        assertSame(control.getItems().get(2), control.getSelectedItem());
        assertEquals("monthly", control.getValue());

        control.select("weekly");
        assertEquals(1, control.getSelectedIndex());
        assertEquals("weekly", control.getValue());

        control.setValue("daily");
        assertEquals(0, control.getSelectedIndex());
        assertSame(control.getItems().get(0), control.getSelectedItem());
    }

    @Test
    public void clickingAlreadySelectedDoesNotClear() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 400.0, 32.0);
            control.selectIndex(1);

            pressCell(control, 1);

            assertEquals(1, control.getSelectedIndex());
            assertEquals("weekly", control.getValue());
        });
    }

    @Test
    public void clickingAlreadySelectedClearsWhenEmptyAllowed() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            control.setAllowEmptySelection(true);
            layout(control, 400.0, 32.0);
            control.selectIndex(1);

            pressCell(control, 1);

            assertEquals(-1, control.getSelectedIndex());
            assertNull(control.getValue());
        });
    }

    @Test
    public void clickSelectsSegment() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 400.0, 32.0);

            pressCell(control, 3);

            assertEquals(3, control.getSelectedIndex());
            assertEquals("quarterly", control.getValue());
        });
    }

    // ==================== Null / foreign value contract ====================

    @Test
    public void setNullClearsAndDoesNotMatchNullValuedItem() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.getItems().addAll(RXSegmentedItem.of("a", "A"),
                RXSegmentedItem.of(null, "Null"));
        control.selectIndex(0);

        control.setValue(null);

        assertEquals(-1, control.getSelectedIndex(), "null clears, never matches the null-valued item");
        assertNull(control.getSelectedItem());
        assertNull(control.getValue());
    }

    @Test
    public void nullValuedItemSelectableOnlyByIndex() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        RXSegmentedItem<String> nullItem = RXSegmentedItem.of(null, "Null");
        control.getItems().addAll(RXSegmentedItem.of("a", "A"), nullItem);

        control.selectIndex(1);

        assertEquals(1, control.getSelectedIndex());
        assertSame(nullItem, control.getSelectedItem());
        assertNull(control.getValue(), "null-valued item keeps value null even while selected");
    }

    @Test
    public void foreignValueIsPreservedWithNoSelection() {
        RXSegmentedControl<String> control = daily();

        control.setValue("not-an-item");

        assertEquals("not-an-item", control.getValue(), "foreign value preserved");
        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getSelectedItem());
    }

    @Test
    public void clearSelectionHonoredEvenWhenEmptyNotAllowed() {
        RXSegmentedControl<String> control = daily();

        control.clearSelection();

        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getValue());
    }

    @Test
    public void duplicateValueResolvesToFirstButIndexAuthoritative() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.setAllowEmptySelection(true);
        control.getItems().addAll(RXSegmentedItem.of("x", "X0"),
                RXSegmentedItem.of("y", "Y"), RXSegmentedItem.of("x", "X2"));

        control.setValue("x");
        assertEquals(0, control.getSelectedIndex(), "value path resolves to the first match");

        control.selectIndex(2);
        assertEquals(2, control.getSelectedIndex(), "index path stays authoritative for duplicate values");
        assertEquals("x", control.getValue());
    }

    @Test
    public void resettingCurrentValueIsIdempotentForDuplicates() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.setAllowEmptySelection(true);
        control.getItems().addAll(RXSegmentedItem.of("x", "X0"),
                RXSegmentedItem.of("y", "Y"), RXSegmentedItem.of("x", "X2"));
        control.selectIndex(2);

        control.setValue("x");

        assertEquals(2, control.getSelectedIndex(),
                "re-setting the already-selected value keeps the current segment (no re-resolution on unchanged value)");
    }

    @Test
    public void reentrantSelectionStaysConsistent() {
        RXSegmentedControl<String> control = daily();
        boolean[] reentered = {false};
        control.selectedIndexProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue.intValue() == 2 && !reentered[0]) {
                reentered[0] = true;
                control.selectIndex(1);
            }
        });

        control.selectIndex(2);

        // The re-entrant inner selection wins, and all three properties agree.
        assertEquals(1, control.getSelectedIndex());
        assertSame(control.getItems().get(1), control.getSelectedItem());
        assertEquals("weekly", control.getValue());
    }

    // ==================== Disabled handling ====================

    @Test
    public void programmaticSelectionMayLandOnDisabled() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        RXSegmentedItem<String> b = RXSegmentedItem.of("b", "B");
        b.setDisable(true);
        control.getItems().addAll(RXSegmentedItem.of("a", "A"), b, RXSegmentedItem.of("c", "C"));

        control.selectIndex(1);
        assertEquals(1, control.getSelectedIndex());
        assertSame(b, control.getSelectedItem());
        assertEquals("b", control.getValue());

        control.setValue("a");
        assertEquals(0, control.getSelectedIndex());
        control.setValue("b");
        assertEquals(1, control.getSelectedIndex(), "setValue also lands on a disabled segment");
    }

    @Test
    public void clickOnDisabledSegmentDoesNothing() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = new RXSegmentedControl<>();
            RXSegmentedItem<String> b = RXSegmentedItem.of("b", "B");
            b.setDisable(true);
            control.getItems().addAll(RXSegmentedItem.of("a", "A"), b, RXSegmentedItem.of("c", "C"));
            withSkin(control);
            layout(control, 300.0, 32.0);

            pressCell(control, 1);

            assertEquals(0, control.getSelectedIndex(), "user cannot select a disabled segment");
            assertEquals("a", control.getValue());
        });
    }

    // ==================== Dynamic items & recovery ====================

    @Test
    public void removingSelectedRecoversToNearestEnabled() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(2);

        control.getItems().remove(2);

        assertEquals(2, control.getSelectedIndex(), "recover to the item that shifted into the slot");
        assertEquals("quarterly", control.getValue());
    }

    @Test
    public void removingSelectedRecoverySkipsDisabled() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        RXSegmentedItem<String> c = RXSegmentedItem.of("c", "C");
        c.setDisable(true);
        control.getItems().addAll(RXSegmentedItem.of("a", "A"), RXSegmentedItem.of("b", "B"),
                c, RXSegmentedItem.of("d", "D"));
        control.selectIndex(1);

        control.getItems().remove(1);

        assertEquals("d", control.getValue(), "skip the disabled neighbour");
    }

    @Test
    public void removingSelectedClearsWhenEmptyAllowed() {
        RXSegmentedControl<String> control = daily();
        control.setAllowEmptySelection(true);
        control.selectIndex(2);

        control.getItems().remove(2);

        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getValue());
    }

    @Test
    public void insertingBeforeSelectedReanchorsIndex() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(2);
        RXSegmentedItem<String> selected = control.getSelectedItem();

        control.getItems().add(0, RXSegmentedItem.of("new", "New"));

        assertSame(selected, control.getSelectedItem(), "identity preserved across drift");
        assertEquals(3, control.getSelectedIndex(), "index re-anchored after insertion");
    }

    @Test
    public void clearingAllItemsEmptiesSelection() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(1);

        control.getItems().clear();

        assertEquals(-1, control.getSelectedIndex());
        assertNull(control.getSelectedItem());
        assertNull(control.getValue());
    }

    @Test
    public void clearedSelectionNotResurrectedByItemsChange() {
        RXSegmentedControl<String> control = daily();
        control.clearSelection();

        control.getItems().add(RXSegmentedItem.of("extra", "Extra"));

        assertEquals(-1, control.getSelectedIndex(), "explicit clear is not undone by adding items");
        assertNull(control.getValue());
    }

    // ==================== Value follows items, bindings and listeners ====================

    @Test
    public void replacingItemsWithNewInstancesKeepsTheValue() {
        RXSegmentedControl<String> control = daily();
        control.setAllowEmptySelection(true);
        control.select("weekly");

        control.getItems().setAll(dailyItems());

        assertEquals("weekly", control.getValue(), "found again by value, not cleared");
        assertEquals(1, control.getSelectedIndex());
        assertSame(control.getItems().get(1), control.getSelectedItem());
    }

    @Test
    public void reorderedReplacementKeepsTheValue() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>(
                RXSegmentedItem.of("a", "A"), RXSegmentedItem.of("b", "B"), RXSegmentedItem.of("c", "C"));
        control.select("b");

        control.getItems().setAll(
                RXSegmentedItem.of("c", "C"), RXSegmentedItem.of("a", "A"), RXSegmentedItem.of("b", "B"));

        assertEquals("b", control.getValue());
        assertEquals(2, control.getSelectedIndex());
    }

    @Test
    public void replacementWithoutTheValueRecoversToNearest() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>(
                RXSegmentedItem.of("a", "A"), RXSegmentedItem.of("b", "B"), RXSegmentedItem.of("c", "C"));
        control.select("b");

        control.getItems().setAll(
                RXSegmentedItem.of("x", "X"), RXSegmentedItem.of("y", "Y"), RXSegmentedItem.of("z", "Z"));

        assertEquals(1, control.getSelectedIndex(), "no item has the value: nearest-enabled recovery");
        assertEquals("y", control.getValue());
    }

    @Test
    public void editingTheSelectedItemValueUpdatesTheControlValue() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(1);
        RXSegmentedItem<String> selected = control.getSelectedItem();

        selected.setValue("biweekly");

        assertEquals(1, control.getSelectedIndex(), "the selection stays on the edited item");
        assertSame(selected, control.getSelectedItem());
        assertEquals("biweekly", control.getValue());
    }

    @Test
    public void editingAnUnselectedItemValueLeavesTheSelection() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(1);
        RXSegmentedItem<String> previous = control.getSelectedItem();
        control.selectIndex(2);

        previous.setValue("biweekly");

        assertEquals(2, control.getSelectedIndex());
        assertEquals("monthly", control.getValue(), "a previously selected item no longer drives the value");
    }

    @Test
    public void aLongLivedSelectedItemDoesNotKeepTheControl() throws InterruptedException {
        RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
        WeakReference<RXSegmentedControl<String>> dropped = selectAndDrop(item);
        for (int i = 0; i < 50 && dropped.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(), "the selected item does not keep the control");
        assertEquals("a", item.getValue());
    }

    @Test
    public void editingAnItemValueRefreshesItsFallbackText() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = new RXSegmentedItem<>("a", null);
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));

            assertEquals("a", cellLabel(control, 0).getText());
            item.setValue("b");
            assertEquals("b", cellLabel(control, 0).getText());
        });
    }

    @Test
    public void boundValueIsNotWrittenByAClick() throws Exception {
        runOnFx(() -> {
            StringProperty model = new SimpleStringProperty("weekly");
            RXSegmentedControl<String> control = withSkin(daily());
            control.valueProperty().bind(model);
            layout(control, 400.0, 32.0);

            pressCell(control, 3);
            fireKey(control, KeyCode.RIGHT);

            assertEquals("weekly", control.getValue());
            assertEquals(1, control.getSelectedIndex(), "the selection follows the bound value");

            model.set("monthly");
            assertEquals(2, control.getSelectedIndex());
        });
    }

    @Test
    public void boundValueSurvivesProgrammaticWrites() {
        StringProperty model = new SimpleStringProperty("weekly");
        RXSegmentedControl<String> control = daily();
        control.valueProperty().bind(model);

        control.setValue("daily");
        control.select("monthly");
        control.selectIndex(3);
        control.clearSelection();

        assertEquals("weekly", control.getValue());
        assertEquals(1, control.getSelectedIndex());
    }

    @Test
    public void boundValueResolvesAgainAfterAnItemsChange() {
        StringProperty model = new SimpleStringProperty("weekly");
        RXSegmentedControl<String> control = daily();
        control.valueProperty().bind(model);

        control.getItems().setAll(
                RXSegmentedItem.of("yearly", "Yearly"), RXSegmentedItem.of("weekly", "Weekly"),
                RXSegmentedItem.of("daily", "Daily"));
        assertEquals(1, control.getSelectedIndex());
        assertEquals("weekly", control.getSelectedItem().getValue());

        control.getItems().remove(1);
        assertEquals(-1, control.getSelectedIndex(), "the bound value is no longer offered");
        assertEquals("weekly", control.getValue());
    }

    @Test
    public void boundValueResolvesAgainWhenTheSelectedItemValueChanges() {
        StringProperty model = new SimpleStringProperty("weekly");
        RXSegmentedControl<String> control = daily();
        control.valueProperty().bind(model);

        control.getItems().get(1).setValue("biweekly");

        assertEquals("weekly", control.getValue(), "the control does not write back to the model");
        assertEquals(-1, control.getSelectedIndex());
    }

    @Test
    public void valueListenerCanVetoASelection() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 400.0, 32.0);
            control.valueProperty().addListener((obs, oldValue, newValue) -> {
                if ("monthly".equals(newValue)) {
                    control.setValue(oldValue);
                }
            });

            pressCell(control, 2);

            assertEquals("daily", control.getValue());
            assertEquals(0, control.getSelectedIndex());
            assertSame(control.getItems().get(0), control.getSelectedItem());
        });
    }

    @Test
    public void valueListenerCanVetoAClear() {
        RXSegmentedControl<String> control = daily();
        control.selectIndex(1);
        control.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue == null) {
                control.setValue(oldValue);
            }
        });

        control.clearSelection();

        assertEquals("weekly", control.getValue());
        assertEquals(1, control.getSelectedIndex());
    }

    // ==================== Static indicator geometry ====================

    @Test
    public void indicatorMatchesSelectedCellGeometry() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);

            assertIndicatorMatchesCell(control, control.getSelectedIndex());

            control.selectIndex(3);
            relayout(control, 500.0, 60.0);

            assertIndicatorMatchesCell(control, 3);
        });
    }

    @Test
    public void indicatorHiddenWhenNoSelection() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            control.setAllowEmptySelection(true);
            control.clearSelection();
            layout(control, 500.0, 36.0);

            assertFalse(indicator(control).isVisible());
        });
    }

    @Test
    public void selectedPseudoClassTracksSelection() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 500.0, 36.0);
            control.selectIndex(2);

            for (int i = 0; i < control.getItems().size(); i++) {
                boolean expected = i == 2;
                assertEquals(expected,
                        cell(control, i).getPseudoClassStates().contains(SELECTED),
                        "segment " + i + " selected pseudo-class");
            }
        });
    }

    // ==================== Indicator animation (Phase 2) ====================

    @Test
    public void animatedFalseSnapsImmediately() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);

            control.selectIndex(4);
            relayout(control, 500.0, 60.0);

            assertIndicatorMatchesCell(control, 4);
        });
    }

    @Test
    public void zeroDurationSnapsEvenWhenAnimated() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimationDuration(Duration.ZERO);

            control.selectIndex(2);
            relayout(control, 500.0, 60.0);

            assertIndicatorMatchesCell(control, 2);
        });
    }

    @Test
    public void nonFiniteDurationSnaps() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);

            control.setAnimationDuration(null);
            control.selectIndex(2);
            relayout(control, 500.0, 60.0);
            assertIndicatorMatchesCell(control, 2);

            control.setAnimationDuration(Duration.INDEFINITE);
            control.selectIndex(4);
            relayout(control, 500.0, 60.0);
            assertIndicatorMatchesCell(control, 4);
        });
    }

    @Test
    public void animatedSelectionStartsSlideFromCurrentPositionNotSnap() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimationDuration(Duration.millis(200.0));
            double startX = cell(control, 0).getLayoutX();
            double targetX = cell(control, 4).getLayoutX();
            assertTrue(targetX - startX > 1.0, "segments must occupy distinct positions");

            control.selectIndex(4);
            relayout(control, 500.0, 60.0);

            // The slide has been created but no animation pulse has advanced it
            // within this synchronous pass, so the indicator is still anchored at
            // the previous segment rather than snapped to the target. The indicator
            // is positioned by transform (layoutX pinned at 0), so its effective x
            // is layoutX + translateX.
            Region ind = indicator(control);
            assertEquals(startX, ind.getLayoutX() + ind.getTranslateX(), EPSILON);
        });
    }

    @Test
    public void latestWinsRestingTarget() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);

            control.selectIndex(1);
            relayout(control, 500.0, 60.0);
            control.selectIndex(4);
            relayout(control, 500.0, 60.0);

            assertIndicatorMatchesCell(control, 4);
        });
    }

    @Test
    public void relayoutKeepsIndicatorOnSelectedCell() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);
            control.selectIndex(2);
            relayout(control, 500.0, 60.0);
            assertIndicatorMatchesCell(control, 2);

            // A relayout with no selection change keeps the indicator calibrated
            // on the selected cell (strong width-driven recalibration is covered
            // by the block-mode tests in the next phase).
            relayout(control, 500.0, 72.0);

            assertIndicatorMatchesCell(control, 2);
        });
    }

    // ==================== Sizing modes (Phase 3) ====================

    @Test
    public void blockModeFillsWidthWithEqualSegments() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(600.0, 60.0);
            control.setBlock(true);
            relayout(control, 600.0, 60.0);

            assertEquals(Double.MAX_VALUE, control.maxWidth(-1), EPSILON, "block lifts maxWidth");
            assertEquals(600.0, control.getWidth(), 1.0, "block fills the parent width");

            double first = cell(control, 0).getWidth();
            for (int i = 1; i < control.getItems().size(); i++) {
                assertEquals(first, cell(control, i).getWidth(), 1.5, "segments are equalized");
            }
            int last = control.getItems().size() - 1;
            double rightEdge = cell(control, last).getLayoutX() + cell(control, last).getWidth();
            assertEquals(598.0, rightEdge, 1.5, "segments span the content width");
        });
    }

    @Test
    public void equalSegmentWidthHugsAndEqualizes() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(600.0, 60.0);
            control.setEqualSegmentWidth(true);
            relayout(control, 600.0, 60.0);

            assertTrue(control.maxWidth(-1) < 600.0, "equal-width still hugs (max == pref)");
            assertTrue(control.getWidth() < 600.0, "control hugs its content");
            double first = cell(control, 0).getWidth();
            for (int i = 1; i < control.getItems().size(); i++) {
                assertEquals(first, cell(control, i).getWidth(), 1.5);
            }
        });
    }

    @Test
    public void contentWidthGivesEachSegmentItsOwnWidth() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(600.0, 60.0);

            double daily = cell(control, 0).getWidth();
            double quarterly = cell(control, 3).getWidth();
            assertTrue(quarterly > daily, "longer label yields a wider segment in content mode");
        });
    }

    @Test
    public void segmentGapAddsGaps() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(600.0, 60.0);
            control.setEqualSegmentWidth(true);
            control.setSegmentGap(20.0);
            relayout(control, 600.0, 60.0);

            double gap = cell(control, 1).getLayoutX()
                    - (cell(control, 0).getLayoutX() + cell(control, 0).getWidth());
            assertEquals(20.0, gap, 1.0);
        });
    }

    @Test
    public void equalSegmentsFillWithoutSubPixelGaps() throws Exception {
        runOnFx(() -> {
            // Odd width forces a per-segment remainder; segments must still meet.
            RXSegmentedControl<String> control = styledDaily(607.0, 60.0);
            control.setBlock(true);
            relayout(control, 607.0, 60.0);

            for (int i = 1; i < control.getItems().size(); i++) {
                double gap = cell(control, i).getLayoutX()
                        - (cell(control, i - 1).getLayoutX() + cell(control, i - 1).getWidth());
                assertEquals(0.0, gap, 0.01, "no gap or overlap between segments");
            }
        });
    }

    @Test
    public void contentWidthCompressesToFitNarrowControl() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            double pref = control.prefWidth(-1);
            double min = control.minWidth(-1);
            // A width between min and pref: the parent allocated less than the
            // natural content width.
            double narrow = (min + pref) / 2.0;
            layout(control, narrow, 60.0);

            double leftInset = control.getInsets().getLeft();
            double rightInset = control.getInsets().getRight();
            int last = control.getItems().size() - 1;
            double leftEdge = cell(control, 0).getLayoutX();
            double rightEdge = cell(control, last).getLayoutX() + cell(control, last).getWidth();

            assertEquals(leftInset, leftEdge, 0.5, "first segment starts at the left inset");
            assertTrue(rightEdge <= narrow - rightInset + 0.5,
                    "segments stay within the control background when width is short");
        });
    }

    @Test
    public void prefHeightFollowsFontSize() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 200.0);
            double base = control.prefHeight(-1);

            control.setStyle("-fx-font-size: 28px;");
            relayout(control, 500.0, 200.0);
            double bigger = control.prefHeight(-1);

            assertTrue(bigger > base, "height grows with font size (no fixed size enum)");
        });
    }

    // ==================== Keyboard & state (Phase 3) ====================

    @Test
    public void keyboardArrowsHomeEndMoveSelection() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());

            fireKey(control, KeyCode.RIGHT);
            assertEquals(1, control.getSelectedIndex());
            fireKey(control, KeyCode.RIGHT);
            assertEquals(2, control.getSelectedIndex());
            fireKey(control, KeyCode.END);
            assertEquals(4, control.getSelectedIndex());
            fireKey(control, KeyCode.RIGHT);
            assertEquals(4, control.getSelectedIndex(), "stops at the right edge (no wrap)");
            fireKey(control, KeyCode.LEFT);
            assertEquals(3, control.getSelectedIndex());
            fireKey(control, KeyCode.HOME);
            assertEquals(0, control.getSelectedIndex());
            fireKey(control, KeyCode.LEFT);
            assertEquals(0, control.getSelectedIndex(), "stops at the left edge");
        });
    }

    @Test
    public void keyboardSkipsDisabledSegments() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = new RXSegmentedControl<>();
            RXSegmentedItem<String> b = RXSegmentedItem.of("b", "B");
            b.setDisable(true);
            control.getItems().addAll(RXSegmentedItem.of("a", "A"), b, RXSegmentedItem.of("c", "C"));
            withSkin(control);

            fireKey(control, KeyCode.RIGHT);
            assertEquals(2, control.getSelectedIndex(), "RIGHT skips the disabled middle segment");
            fireKey(control, KeyCode.LEFT);
            assertEquals(0, control.getSelectedIndex(), "LEFT skips it too");
        });
    }

    @Test
    public void blockPseudoClassReflectsProperty() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            PseudoClass block = PseudoClass.getPseudoClass("block");
            assertFalse(control.getPseudoClassStates().contains(block));

            control.setBlock(true);
            assertTrue(control.getPseudoClassStates().contains(block));

            control.setBlock(false);
            assertFalse(control.getPseudoClassStates().contains(block));
        });
    }

    @Test
    public void focusShowsTheButtonRingInPlaceOfTheOutline() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            Paint restingFill = control.getBackground().getFills().get(0).getFill();
            double restingWidth = control.getWidth();
            Insets restingInsets = control.getInsets();

            control.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
            control.applyCss();
            control.getParent().layout();

            List<BackgroundFill> fills = control.getBackground().getFills();
            assertEquals(4, fills.size());
            assertEquals(-0.2, fills.get(0).getInsets().getTop(), 1e-9);
            assertEquals(restingFill, fills.get(1).getFill());
            assertEquals(-1.4, fills.get(2).getInsets().getTop(), 1e-9);
            assertEquals(Color.TRANSPARENT, control.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(restingInsets, control.getInsets());
            assertEquals(restingWidth, control.getWidth(), 0.01);
        });
    }

    @Test
    public void secondaryPressDoesNotSelect() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 400.0, 32.0);

            pressCell(control, 3, MouseButton.SECONDARY, false);
            assertEquals(0, control.getSelectedIndex(), "a secondary press does not select");

            pressCell(control, 3, MouseButton.PRIMARY, true);
            assertEquals(0, control.getSelectedIndex(), "a modified press does not select");

            pressCell(control, 3);
            assertEquals(3, control.getSelectedIndex());
        });
    }

    @Test
    public void modifiedArrowKeysAreLeftToTheApplication() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            boolean[] reachedParent = {false};
            StackPane parent = new StackPane(control);
            parent.addEventHandler(KeyEvent.KEY_PRESSED, event -> reachedParent[0] = true);

            control.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT,
                    false, true, false, false));

            assertEquals(0, control.getSelectedIndex());
            assertTrue(reachedParent[0], "a modified arrow is not consumed");
        });
    }

    @Test
    public void arrowKeysFollowTheVisualDirectionRightToLeft() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            control.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            control.selectIndex(2);

            fireKey(control, KeyCode.LEFT);
            assertEquals(3, control.getSelectedIndex(), "LEFT moves toward the visual left, the next segment");
            fireKey(control, KeyCode.RIGHT);
            fireKey(control, KeyCode.RIGHT);
            assertEquals(1, control.getSelectedIndex());
        });
    }

    @Test
    public void accessibilityAnswersTheSelectedSegment() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            control.selectIndex(1);

            assertEquals("Weekly", control.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(Boolean.TRUE, control.queryAccessibleAttribute(AccessibleAttribute.SELECTED));
            assertEquals("Monthly", cell(control, 2).queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(Boolean.FALSE, cell(control, 2).queryAccessibleAttribute(AccessibleAttribute.SELECTED));
            assertEquals(Boolean.TRUE, cell(control, 1).queryAccessibleAttribute(AccessibleAttribute.SELECTED));

            control.clearSelection();
            assertEquals(Boolean.FALSE, control.queryAccessibleAttribute(AccessibleAttribute.SELECTED));

            control.setAccessibleText("Report period");
            assertEquals("Report period", control.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    @Test
    public void controlIsFocusTraversable() {
        assertTrue(new RXSegmentedControl<>().isFocusTraversable());
    }

    @Test
    public void positionalPseudoClassesTrackFirstLastOnly() throws Exception {
        runOnFx(() -> {
            PseudoClass first = PseudoClass.getPseudoClass("first");
            PseudoClass last = PseudoClass.getPseudoClass("last");
            PseudoClass only = PseudoClass.getPseudoClass("only");

            RXSegmentedControl<String> control = withSkin(daily());
            int count = control.getItems().size();
            for (int i = 0; i < count; i++) {
                Set<PseudoClass> states = cell(control, i).getPseudoClassStates();
                assertEquals(i == 0, states.contains(first), "first @ " + i);
                assertEquals(i == count - 1, states.contains(last), "last @ " + i);
                assertFalse(states.contains(only), "only must be unset with many segments @ " + i);
            }

            // A lone segment is :only, never :first / :last.
            RXSegmentedControl<String> single = withSkin(
                    new RXSegmentedControl<>(RXSegmentedItem.of("a", "A")));
            Set<PseudoClass> lone = cell(single, 0).getPseudoClassStates();
            assertTrue(lone.contains(only));
            assertFalse(lone.contains(first));
            assertFalse(lone.contains(last));
        });
    }

    // ==================== Dynamic items & per-item (Phase 4) ====================

    @Test
    public void dynamicTextUpdatesCell() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));

            assertEquals("A", cellLabel(control, 0).getText());
            item.setText("Renamed");
            assertEquals("Renamed", cellLabel(control, 0).getText());
        });
    }

    @Test
    public void contentOverridesTextAndGraphicDynamically() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            assertTrue(cellContent(control, 0) instanceof Label);

            Region custom = new Region();
            item.setContent(custom);
            assertSame(custom, cellContent(control, 0), "content replaces the label");

            item.setContent(null);
            assertTrue(cellContent(control, 0) instanceof Label,
                    "clearing content restores the text label");
        });
    }

    @Test
    public void dynamicDisabledBlocksUserSelection() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> b = RXSegmentedItem.of("b", "B");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(
                    RXSegmentedItem.of("a", "A"), b, RXSegmentedItem.of("c", "C")));
            layout(control, 300.0, 32.0);

            b.setDisable(true);
            assertTrue(cell(control, 1).isDisabled(), "cell tracks item disabled state");
            pressCell(control, 1);
            assertEquals(0, control.getSelectedIndex(), "disabled segment cannot be clicked");

            b.setDisable(false);
            pressCell(control, 1);
            assertEquals(1, control.getSelectedIndex(), "re-enabled segment is selectable");
        });
    }

    @Test
    public void segmentsAreRippleEnabledRipplePanes() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            for (int i = 0; i < control.getItems().size(); i++) {
                Region cell = cell(control, i);
                assertTrue(cell instanceof RXRipplePane, "segment " + i + " is an RXRipplePane");
                assertTrue(((RXRipplePane) cell).isRippleEnabled());
                assertTrue(cell.getStyleClass().contains("segment"));
                assertTrue(cell.getStyleClass().contains("rx-ripple-pane"));
            }
        });
    }

    @Test
    public void selectedSegmentSuppressesHoverOverlay() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(420.0, 44.0);
            control.selectIndex(2);
            relayout(control, 420.0, 44.0);

            for (int i = 0; i < control.getItems().size(); i++) {
                RXRipplePane cell = (RXRipplePane) cell(control, i);
                // CSS suppresses the selected segment's overlay because the
                // sliding pill is its indicator; other segments keep it.
                assertEquals(i != 2, cell.isStateOverlayEnabled(), "hover overlay @ " + i);
                // The press ripple stays enabled on every segment.
                assertTrue(cell.isRippleEnabled(), "ripple still enabled @ " + i);
            }

            control.selectIndex(0);
            relayout(control, 420.0, 44.0);
            assertFalse(((RXRipplePane) cell(control, 0)).isStateOverlayEnabled());
            assertTrue(((RXRipplePane) cell(control, 2)).isStateOverlayEnabled(),
                    "previously-selected segment regains its hover overlay");
        });
    }

    @Test
    public void dynamicStyleClassUpdatesCell() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            Region cell = cell(control, 0);

            item.getStyleClass().add("highlight");
            assertTrue(cell.getStyleClass().contains("segment"));
            assertTrue(cell.getStyleClass().contains("highlight"));

            item.getStyleClass().remove("highlight");
            assertTrue(cell.getStyleClass().contains("segment"));
            assertFalse(cell.getStyleClass().contains("highlight"));
        });
    }

    @Test
    public void structuralStyleClassesSurviveCollidingItemClass() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            Region cell = cell(control, 0);

            // A user item class that collides with an internal structural class
            // must not be able to strip it via the next removeAll.
            item.getStyleClass().addAll("segment", "rx-ripple-pane", "custom");
            item.getStyleClass().remove("custom");

            assertTrue(cell.getStyleClass().contains("segment"), "segment survives");
            assertTrue(cell.getStyleClass().contains("rx-ripple-pane"), "rx-ripple-pane survives");
        });
    }

    @Test
    public void tooltipInstallsReplacesUninstallsOnCell() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            Region cell = cell(control, 0);

            Tooltip first = new Tooltip("Install");
            item.setTooltip(first);
            assertSame(first, cell.getProperties().get(TOOLTIP_KEY), "tooltip installed on the cell");

            Tooltip second = new Tooltip("Replace");
            item.setTooltip(second);
            assertSame(second, cell.getProperties().get(TOOLTIP_KEY),
                    "old tooltip uninstalled, new instance installed");

            item.setTooltip(null);
            assertNull(cell.getProperties().get(TOOLTIP_KEY), "tooltip uninstalled when cleared");
        });
    }

    @Test
    public void tooltipUninstalledOnDispose() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            Tooltip hint = new Tooltip("Hint");
            item.setTooltip(hint);
            RXSegmentedControl<String> control = new RXSegmentedControl<>(item);
            RXSegmentedControlSkin<String> skin = new RXSegmentedControlSkin<>(control);
            control.setSkin(skin);
            Region cell = cell(control, 0);
            assertSame(hint, cell.getProperties().get(TOOLTIP_KEY), "tooltip installed");

            skin.dispose();
            assertNull(cell.getProperties().get(TOOLTIP_KEY), "tooltip uninstalled on dispose");
        });
    }

    @Test
    public void emptyItemsCollapseAndHideIndicator() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = withSkin(daily());
            layout(control, 400.0, 32.0);

            control.getItems().clear();
            layout(control, 400.0, 32.0);

            assertFalse(indicator(control).isVisible());
            assertEquals(-1, control.getSelectedIndex());
            assertTrue(control.prefWidth(-1) < 10.0, "collapses to its insets with no items");
        });
    }

    @Test
    public void removalRecoveryMovesIndicator() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);
            control.selectIndex(2);
            relayout(control, 500.0, 60.0);
            assertIndicatorMatchesCell(control, 2);

            control.getItems().remove(2);
            relayout(control, 500.0, 60.0);

            assertEquals(2, control.getSelectedIndex(), "recovers to the segment shifted into the slot");
            assertIndicatorMatchesCell(control, 2);
        });
    }

    @Test
    public void permutationReanchorsAndIndicatorFollows() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);
            control.selectIndex(1);
            relayout(control, 500.0, 60.0);
            RXSegmentedItem<String> selected = control.getSelectedItem();

            List<RXSegmentedItem<String>> reordered = new ArrayList<>(control.getItems());
            Collections.reverse(reordered);
            control.getItems().setAll(reordered);
            relayout(control, 500.0, 60.0);

            assertSame(selected, control.getSelectedItem(), "identity preserved across permutation");
            assertEquals(3, control.getSelectedIndex(), "index re-anchored to the moved segment");
            assertIndicatorMatchesCell(control, 3);
        });
    }

    @Test
    public void structuralChangeSnapsIndicatorEvenWhenAnimated() throws Exception {
        runOnFx(() -> {
            RXSegmentedControl<String> control = styledDaily(500.0, 60.0);
            control.setAnimated(false);
            control.selectIndex(2);
            relayout(control, 500.0, 60.0);
            assertIndicatorMatchesCell(control, 2);

            control.setAnimated(true);
            // Removing a non-selected segment before the selection shifts its
            // index (2 -> 1). A structural reflow snaps (does not slide), so the
            // indicator lands exactly on the new cell within this layout pass.
            control.getItems().remove(0);
            relayout(control, 500.0, 60.0);

            assertEquals(1, control.getSelectedIndex());
            assertIndicatorMatchesCell(control, 1);
        });
    }

    @Test
    public void perItemListenersDetachOnDispose() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = new RXSegmentedControl<>(item);
            RXSegmentedControlSkin<String> skin = new RXSegmentedControlSkin<>(control);
            control.setSkin(skin);
            Label label = cellLabel(control, 0);

            item.setText("Live");
            assertEquals("Live", label.getText(), "listener updates the cell while attached");

            skin.dispose();
            item.setText("AfterDispose");
            assertEquals("Live", label.getText(), "listener detached on dispose; no further updates");
        });
    }

    @Test
    public void perItemListenersDetachOnRebuild() throws Exception {
        runOnFx(() -> {
            RXSegmentedItem<String> oldItem = RXSegmentedItem.of("a", "A");
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(oldItem));
            Label oldLabel = cellLabel(control, 0);

            oldItem.setText("Live");
            assertEquals("Live", oldLabel.getText());

            control.getItems().setAll(RXSegmentedItem.of("b", "B"));
            oldItem.setText("Stale");

            assertEquals("Live", oldLabel.getText(), "old cell detached when items rebuilt");
        });
    }

    // ==================== Item-owned node lifecycle (Step 1) ====================

    @Test
    public void customContentReleasedWhenItemRemoved() throws Exception {
        runOnFx(() -> {
            Region custom = new Region();
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            item.setContent(custom);
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            assertSame(custom, cellContent(control, 0), "content mounted on the cell");

            // Remove the item entirely: no new cell re-mounts the node, so without
            // detach() releasing it the discarded cell would stay reachable via
            // custom.getParent().
            control.getItems().setAll(RXSegmentedItem.of("b", "B"));
            assertNull(custom.getParent(),
                    "removed item's content node is released, not retained by the discarded cell");
        });
    }

    @Test
    public void customContentReleasedOnDispose() throws Exception {
        runOnFx(() -> {
            Region custom = new Region();
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A");
            item.setContent(custom);
            RXSegmentedControl<String> control = new RXSegmentedControl<>(item);
            RXSegmentedControlSkin<String> skin = new RXSegmentedControlSkin<>(control);
            control.setSkin(skin);
            assertSame(custom, cellContent(control, 0));

            skin.dispose();
            assertNull(custom.getParent(), "content node released on skin dispose");
        });
    }

    @Test
    public void itemGraphicReleasedWhenContentTakesOver() throws Exception {
        runOnFx(() -> {
            Region graphic = new Region();
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A", graphic);
            RXSegmentedControl<String> control = withSkin(new RXSegmentedControl<>(item));
            Label label = cellLabel(control, 0);
            assertSame(graphic, label.getGraphic(), "graphic shown on the label");

            // Custom content takes over: the internal label drops the graphic so the
            // item-owned graphic node is not retained on the now off-screen label.
            item.setContent(new Region());
            assertNull(label.getGraphic(), "label drops the item graphic when content takes over");
        });
    }

    @Test
    public void itemGraphicReleasedOnDispose() throws Exception {
        runOnFx(() -> {
            Region graphic = new Region();
            RXSegmentedItem<String> item = RXSegmentedItem.of("a", "A", graphic);
            RXSegmentedControl<String> control = new RXSegmentedControl<>(item);
            RXSegmentedControlSkin<String> skin = new RXSegmentedControlSkin<>(control);
            control.setSkin(skin);
            Label label = cellLabel(control, 0);
            assertSame(graphic, label.getGraphic());

            skin.dispose();
            assertNull(label.getGraphic(), "graphic released from the label on dispose");
        });
    }

    // ==================== Helpers ====================

    private static RXSegmentedControl<String> daily() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.getItems().setAll(dailyItems());
        return control;
    }

    private static WeakReference<RXSegmentedControl<String>> selectAndDrop(RXSegmentedItem<String> item) {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.getItems().add(item);
        control.select(item.getValue());
        return new WeakReference<>(control);
    }

    private static List<RXSegmentedItem<String>> dailyItems() {
        return List.of(
                RXSegmentedItem.of("daily", "Daily"),
                RXSegmentedItem.of("weekly", "Weekly"),
                RXSegmentedItem.of("monthly", "Monthly"),
                RXSegmentedItem.of("quarterly", "Quarterly"),
                RXSegmentedItem.of("yearly", "Yearly"));
    }

    private static RXSegmentedControl<String> withSkin(RXSegmentedControl<String> control) {
        control.setSkin(new RXSegmentedControlSkin<>(control));
        return control;
    }

    /**
     * Builds a daily control inside a CSS-applied scene so the inner labels get
     * skins and real text widths, giving segments distinct positions.
     */
    private static RXSegmentedControl<String> styledDaily(double width, double height) {
        RXSegmentedControl<String> control = withSkin(daily());
        StackPane root = new StackPane(control);
        new Scene(root, width, height);
        root.resize(width, height);
        root.applyCss();
        root.layout();
        return control;
    }

    private static void relayout(RXSegmentedControl<?> control, double width, double height) {
        Region root = (Region) control.getScene().getRoot();
        root.resize(width, height);
        root.applyCss();
        root.layout();
    }

    private static Region indicator(RXSegmentedControl<?> control) {
        return (Region) control.getChildrenUnmodifiable().get(0);
    }

    private static Region cell(RXSegmentedControl<?> control, int index) {
        return (Region) control.getChildrenUnmodifiable().get(index + 1);
    }

    private static Node cellContent(RXSegmentedControl<?> control, int index) {
        // Each segment is an RXRipplePane whose content slot holds the label or
        // the item's custom content directly (RXRipplePane centers it).
        return ((RXRipplePane) cell(control, index)).getContent();
    }

    private static Label cellLabel(RXSegmentedControl<?> control, int index) {
        return (Label) cellContent(control, index);
    }

    private static void assertIndicatorMatchesCell(RXSegmentedControl<?> control, int index) {
        Region indicator = indicator(control);
        Region cell = cell(control, index);
        assertTrue(indicator.isVisible());
        // The indicator is positioned by transform with layoutX/Y pinned at 0, so
        // its effective position is layoutX + translateX / layoutY + translateY.
        assertEquals(cell.getLayoutX(), indicator.getLayoutX() + indicator.getTranslateX(), EPSILON);
        assertEquals(cell.getLayoutY(), indicator.getLayoutY() + indicator.getTranslateY(), EPSILON);
        assertEquals(cell.getWidth(), indicator.getWidth(), EPSILON);
        assertEquals(cell.getHeight(), indicator.getHeight(), EPSILON);
    }

    private static void fireKey(RXSegmentedControl<?> control, KeyCode code) {
        control.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                false, false, false, false));
    }

    private static void pressCell(RXSegmentedControl<?> control, int index) {
        pressCell(control, index, MouseButton.PRIMARY, false);
    }

    private static void pressCell(RXSegmentedControl<?> control, int index, MouseButton button, boolean shift) {
        Node target = cell(control, index);
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 1.0, 1.0, 1.0, 1.0,
                button, 1,
                shift, false, false, false,
                button == MouseButton.PRIMARY, false, button == MouseButton.SECONDARY,
                false, false, true,
                new PickResult(target, 1.0, 1.0)));
    }

    private static void layout(Region region, double width, double height) {
        region.resize(width, height);
        region.requestLayout();
        region.layout();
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
            } catch (Throwable ex) {
                failure.set(ex);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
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

    @FunctionalInterface
    private interface FxAction {
        void run() throws Exception;
    }
}
