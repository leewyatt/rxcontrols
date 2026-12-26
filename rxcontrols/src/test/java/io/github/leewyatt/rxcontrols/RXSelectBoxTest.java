package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXSelectBoxSkin;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless (window-independent) tests for {@link RXSelectBox}: the control's
 * selection model, popup lifecycle state and gating, property defaults, and the
 * skin's display summary and pseudo-class rendering. Window-dependent popup
 * behavior (keyboard navigation, source-index bridge, click toggle) is covered in
 * {@code RXSelectBoxPopupTest}.
 */
public class RXSelectBoxTest {

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SINGLE = PseudoClass.getPseudoClass("single");
    private static final PseudoClass MULTIPLE = PseudoClass.getPseudoClass("multiple");
    private static final PseudoClass READONLY = PseudoClass.getPseudoClass("readonly");
    private static final PseudoClass SEARCHABLE = PseudoClass.getPseudoClass("searchable");
    private static final PseudoClass FILTERED = PseudoClass.getPseudoClass("filtered");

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

    // ==================== Defaults ====================

    @Test
    public void defaultsAreSingleSelectableSearchableAndClosed() {
        RXSelectBox<String> box = new RXSelectBox<>();
        assertTrue(box.getStyleClass().contains("rx-select-box"));
        assertEquals(SelectionMode.SINGLE, box.getSelectionMode());
        assertFalse(box.isShowing());
        assertTrue(box.isSearchable());
        assertTrue(box.isHideOnSelect());
        assertTrue(box.isClearSearchOnHide());
        assertFalse(box.isReadOnly());
        assertEquals(RXSelectBox.DEFAULT_VISIBLE_ROW_COUNT, box.getVisibleRowCount());
        assertNotNull(box.getSelectionModel());
        assertEquals("", box.getSearchText());
    }

    // ==================== Popup lifecycle state ====================

    @Test
    public void showAndHideUpdateShowingState() {
        RXSelectBox<String> box = new RXSelectBox<>();
        assertFalse(box.isShowing());
        box.show();
        assertTrue(box.isShowing());
        box.hide();
        assertFalse(box.isShowing());
    }

    @Test
    public void showIsIgnoredWhenDisabled() {
        RXSelectBox<String> box = new RXSelectBox<>();
        box.setDisable(true);
        box.show();
        assertFalse(box.isShowing());
    }

    @Test
    public void showIsIgnoredWhenReadOnly() {
        RXSelectBox<String> box = new RXSelectBox<>();
        box.setReadOnly(true);
        box.show();
        assertFalse(box.isShowing());
    }

    // ==================== Selection model ====================

    @Test
    public void singleSelectionReplaces() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
        box.getSelectionModel().select(0);
        assertEquals("a", box.getSelectedItem());
        box.getSelectionModel().select(2);
        assertEquals("c", box.getSelectedItem());
        assertEquals(List.of("c"), new ArrayList<>(box.getSelectedItems()));
    }

    @Test
    public void multipleSelectionAccumulates() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().select(0);
        box.getSelectionModel().select(2);
        assertEquals(List.of(0, 2), new ArrayList<>(box.getSelectionModel().getSelectedIndices()));
        assertEquals(List.of("a", "c"), new ArrayList<>(box.getSelectedItems()));
    }

    @Test
    public void clearAndSelectItemsReplacesOnceAndUsesTheLastMatchingRequestAsLead() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c", "a"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().select("b");
        List<List<String>> changes = new ArrayList<>();
        box.getSelectedItems().addListener((ListChangeListener<String>) c -> changes.add(List.copyOf(c.getList())));

        box.clearAndSelectItems(List.of("a", "c", "a", "missing"));

        assertEquals(List.of(List.of("a", "c")), changes);
        assertEquals(List.of(0, 2), box.getSelectionModel().getSelectedIndices());
        assertEquals(0, box.getSelectionModel().getSelectedIndex());
        box.clearAndSelectItems(box.getSelectedItems());
        assertEquals(1, changes.size());
        assertEquals("c", box.getSelectedItem());
    }

    @Test
    public void aListenerCanRejectARecipientDuringRestore() throws Exception {
        runOnFx(() -> {
            for (SelectionMode mode : SelectionMode.values()) {
                RXSelectBox<String> box = attach(new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben")));
                box.setSelectionMode(mode);
                box.setPromptText("No recipient");
                MultipleSelectionModel<String> model = box.getSelectionModel();
                model.select("Alice");
                model.selectedItemProperty().addListener((obs, old, item) -> {
                    if ("Ben".equals(item)) {
                        model.clearSelection();
                    }
                });

                box.clearAndSelectItems(List.of("Ben"));

                assertNull(box.getSelectedItem());
                assertEquals(-1, model.getSelectedIndex());
                assertTrue(box.getSelectedItems().isEmpty());
                assertEquals("No recipient", summaryText(box));
            }
        });
    }

    @Test
    public void aListenerCanChooseAFallbackWhenRestoredValuesAreMissing() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben", "Cam"));
        MultipleSelectionModel<String> model = box.getSelectionModel();
        model.select("Alice");
        model.selectedIndexProperty().addListener((obs, old, index) -> {
            if (index.intValue() == -1) {
                model.clearAndSelect(2);
            }
        });

        box.clearAndSelectItems(List.of("Retired"));

        assertEquals("Cam", box.getSelectedItem());
        assertEquals(2, model.getSelectedIndex());
        assertEquals(List.of("Cam"), box.getSelectedItems());
    }

    @Test
    public void clearAndSelectItemsUsesOnlyCurrentMatchesInSingleMode() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
        box.clearAndSelectItems(List.of("b", "a", "later"));
        assertEquals(List.of("a"), box.getSelectedItems());

        box.clearAndSelectItems(List.of("later"));
        assertNull(box.getSelectedItem());
        box.getItems().add("later");
        assertTrue(box.getSelectedItems().isEmpty());
    }

    @Test
    public void clearAndSelectItemsDistinguishesNullRowsFromAnEmptyRequest() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", null, "b"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.clearAndSelectItems(Arrays.asList("b", null));
        assertEquals(List.of(1, 2), box.getSelectionModel().getSelectedIndices());
        assertEquals(1, box.getSelectionModel().getSelectedIndex());
        box.clearAndSelectItems(List.of());
        assertTrue(box.getSelectedItems().isEmpty());
        box.selectAll();
        box.clearAndSelectItems(null);
        assertTrue(box.getSelectedItems().isEmpty());
    }

    @Test
    public void clearAndSelectItemsRespectsAnInstalledJavaFxModelOrNoModel() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
        ListView<String> list = new ListView<>(box.getItems());
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.setSelectionModel(list.getSelectionModel());
        box.getSelectionModel().select("b");
        box.clearAndSelectItems(List.of("c", "a"));
        assertEquals(List.of("a", "c"), box.getSelectedItems());
        assertEquals("a", box.getSelectedItem());

        box.setSelectionModel(null);
        box.clearAndSelectItems(List.of("b"));
        assertTrue(box.getSelectedItems().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Alice", "Ben"})
    public void aSelectionListenerCanChooseTheFirstItemAfterReplacingTheOptions(String previous) throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = attach(new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben")));
            MultipleSelectionModel<String> model = box.getSelectionModel();
            model.select(previous);
            model.selectedItemProperty().addListener((obs, old, item) -> {
                if (item == null) {
                    model.selectFirst();
                }
            });

            box.setItems(FXCollections.observableArrayList("Dan", "Eli"));

            assertEquals("Dan", box.getSelectedItem());
            assertEquals(0, model.getSelectedIndex());
            assertEquals(List.of(0), model.getSelectedIndices());
            assertEquals(List.of("Dan"), box.getSelectedItems());
            assertEquals("Dan", summaryText(box));
        });
    }

    @Test
    public void savedValuesCanBeRestoredAfterReplacingTheOptions() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().selectIndices(0, 1);
        List<String> saved = List.copyOf(box.getSelectedItems());

        box.setItems(FXCollections.observableArrayList("b", "a", "d"));
        assertEquals(List.of("b"), box.getSelectedItems());
        box.clearAndSelectItems(saved);
        assertEquals(List.of("b", "a"), box.getSelectedItems());
        box.getItems().setAll("a", "b", "c");
        assertEquals(List.of("b"), box.getSelectedItems());
    }

    @Test
    public void selectionModeIsPushedToTheModel() {
        RXSelectBox<String> box = new RXSelectBox<>();
        box.setSelectionMode(SelectionMode.MULTIPLE);
        assertEquals(SelectionMode.MULTIPLE, box.getSelectionModel().getSelectionMode());
    }

    @Test
    public void selectionModeIsPushedToASwappedModel() {
        RXSelectBox<String> box = new RXSelectBox<>();
        box.setSelectionMode(SelectionMode.MULTIPLE);
        RXIndexedSelectionModel<String> replacement = new RXIndexedSelectionModel<>(box.itemsProperty());
        box.setSelectionModel(replacement);
        assertSame(replacement, box.getSelectionModel());
        assertEquals(SelectionMode.MULTIPLE, replacement.getSelectionMode());
    }

    @Test
    public void nullSelectionModeCoercesToSingleOnModelSwap() {
        RXSelectBox<String> box = new RXSelectBox<>();
        box.setSelectionMode(null);
        assertEquals(SelectionMode.SINGLE, box.getSelectionModel().getSelectionMode(),
                "null mode is coerced to SINGLE on the current model");

        RXIndexedSelectionModel<String> replacement = new RXIndexedSelectionModel<>(box.itemsProperty());
        box.setSelectionModel(replacement);
        assertEquals(SelectionMode.SINGLE, replacement.getSelectionMode(),
                "null mode is coerced to SINGLE when the model is swapped");
    }

    @Test
    public void nullSelectionModeCoercesToSingleOnModelSwapWithSkinAttached() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = attach(new RXSelectBox<>());
            box.setSelectionMode(null);

            RXIndexedSelectionModel<String> replacement = new RXIndexedSelectionModel<>(box.itemsProperty());
            box.setSelectionModel(replacement);
            // With a skin attached, rebindModel also reacts to the swap; it must coerce
            // null -> SINGLE rather than overwrite the control's coercion back to null.
            assertEquals(SelectionMode.SINGLE, replacement.getSelectionMode(),
                    "skin rebindModel coerces null mode to SINGLE on swap");
        });
    }

    @Test
    public void clearSelectionEmptiesTheModel() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
        box.getSelectionModel().select(0);
        box.clearSelection();
        assertTrue(box.getSelectedItems().isEmpty());
        assertNull(box.getSelectedItem());
    }

    @Test
    public void selectAllOnlyAppliesInMultipleMode() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
        box.selectAll();
        assertTrue(box.getSelectedItems().isEmpty(), "selectAll is a no-op in single mode");

        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.selectAll();
        assertEquals(List.of("a", "b", "c"), new ArrayList<>(box.getSelectedItems()));
    }

    @Test
    public void duplicateItemsAreSelectableByIndex() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "a"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().select(0);
        box.getSelectionModel().select(2);
        assertEquals(List.of(0, 2), new ArrayList<>(box.getSelectionModel().getSelectedIndices()));
        assertEquals(List.of("a", "a"), new ArrayList<>(box.getSelectedItems()));
    }

    @Test
    public void removingTheOnlySelectedOptionDoesNotPickANeighbor() {
        for (SelectionMode mode : SelectionMode.values()) {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben", "Cam"));
            box.setSelectionMode(mode);
            box.getSelectionModel().select("Ben");

            box.getItems().remove("Ben");

            assertTrue(box.getSelectedItems().isEmpty(), mode.toString());
            assertEquals(-1, box.getSelectionModel().getSelectedIndex());
            assertNull(box.getSelectedItem());
        }
    }

    @Test
    public void removingAllSelectedOptionsClearsOnlyThoseChoices() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Remote", "Hybrid", "On site"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().selectIndices(0, 1);
        List<List<String>> values = new ArrayList<>();
        box.getSelectedItems().addListener((ListChangeListener<String>) c -> values.add(new ArrayList<>(c.getList())));

        box.getItems().removeAll("Remote", "Hybrid");

        assertEquals(List.of("On site"), box.getItems());
        assertEquals(List.of(List.of()), values);
        assertNull(box.getSelectedItem());
    }

    @Test
    public void removingTheLeadKeepsOtherChoicesAndRespectsAReplacementModel() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben", "Cam", "Dee"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().selectIndices(0, 2);
        box.getItems().remove("Cam");
        assertEquals(List.of("Alice"), box.getSelectedItems());
        assertEquals("Alice", box.getSelectedItem());

        box.setSelectionModel(new RXIndexedSelectionModel<>(box.itemsProperty()));
        box.getSelectionModel().select("Dee");
        box.getItems().remove("Dee");
        assertEquals(List.of("Ben"), box.getSelectedItems());
    }

    // ==================== CSS metadata ====================

    @Test
    public void rippleStyleablesAreExposed() {
        List<String> names = RXSelectBox.getClassCssMetaData().stream()
                .map(CssMetaData::getProperty)
                .collect(Collectors.toList());
        assertTrue(names.contains("-rx-ripple-fill"));
        assertTrue(names.contains("-rx-ripple-opacity"));
        assertTrue(names.contains("-rx-ripple-enabled"));
        assertTrue(names.contains("-rx-state-overlay-enabled"));
    }

    // ==================== Display summary (skinned) ====================

    @Test
    public void summaryShowsPromptWhenEmpty() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            box.setPromptText("Pick one");
            attach(box);
            assertEquals("Pick one", summaryText(box));
            assertTrue(box.getPseudoClassStates().contains(EMPTY));
        });
    }

    @Test
    public void summaryShowsSingleItemText() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("apple", "pear"));
            box.getSelectionModel().select(0);
            attach(box);
            assertEquals("apple", summaryText(box));
            assertFalse(box.getPseudoClassStates().contains(EMPTY));
        });
    }

    @Test
    public void summaryShowsCountForMultipleSelection() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b", "c"));
            box.setSelectionMode(SelectionMode.MULTIPLE);
            box.getSelectionModel().select(0);
            box.getSelectionModel().select(1);
            attach(box);
            assertEquals("2 selected", summaryText(box));
        });
    }

    @Test
    public void multipleSummaryConvertsEveryNonEmptySelection() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList(
                    "Alice", "Ben", "Cam", "Dee", "Eve"));
            box.setSelectionMode(SelectionMode.MULTIPLE);
            box.setPromptText("Choose people");
            List<List<String>> calls = new ArrayList<>();
            box.setSelectedItemsConverter(new StringConverter<>() {
                @Override
                public String toString(List<String> items) {
                    calls.add(new ArrayList<>(items));
                    return "People " + String.join(" + ", items);
                }

                @Override
                public List<String> fromString(String string) {
                    return List.of();
                }
            });
            attach(box);
            assertEquals("Choose people", summaryText(box));
            assertTrue(calls.isEmpty());
            box.getSelectionModel().select("Eve");
            assertEquals("People Eve", summaryText(box));
            assertEquals("People Eve", box.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            box.getSelectionModel().select("Cam");
            assertEquals("People Cam + Eve", summaryText(box));

            calls.clear();
            box.getItems().removeAll("Alice", "Cam");
            assertEquals(List.of(List.of("Eve")), calls);
            assertEquals("People Eve", summaryText(box));

            box.setSelectionMode(SelectionMode.SINGLE);
            assertEquals("Eve", summaryText(box));
            box.setSelectionMode(SelectionMode.MULTIPLE);
            assertEquals("People Eve", summaryText(box));
            box.setSelectedItemsConverter(null);
            assertEquals("Eve", summaryText(box));
        });
    }

    @Test
    public void summaryUsesConverterForSingleItemText() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            box.setConverter(new StringConverter<>() {
                @Override
                public String toString(String item) {
                    return "[" + item + "]";
                }

                @Override
                public String fromString(String string) {
                    return string;
                }
            });
            box.getSelectionModel().select(1);
            attach(box);
            assertEquals("[b]", summaryText(box));
        });
    }

    @Test
    public void summaryUpdatesWhenSelectionChangesAfterAttach() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            attach(box);
            assertEquals("", summaryText(box));
            box.getSelectionModel().select(1);
            assertEquals("b", summaryText(box));
        });
    }

    // ==================== Pseudo-classes (skinned) ====================

    @Test
    public void pseudoClassesReflectModeReadOnlyAndSearchable() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a"));
            attach(box);
            assertTrue(box.getPseudoClassStates().contains(SINGLE));
            assertFalse(box.getPseudoClassStates().contains(MULTIPLE));
            assertTrue(box.getPseudoClassStates().contains(SEARCHABLE));
            assertFalse(box.getPseudoClassStates().contains(READONLY));

            box.setSelectionMode(SelectionMode.MULTIPLE);
            assertTrue(box.getPseudoClassStates().contains(MULTIPLE));
            assertFalse(box.getPseudoClassStates().contains(SINGLE));

            box.setReadOnly(true);
            assertTrue(box.getPseudoClassStates().contains(READONLY));

            box.setSearchable(false);
            assertFalse(box.getPseudoClassStates().contains(SEARCHABLE));
        });
    }

    @Test
    public void filteredPseudoClassTracksSearchText() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            attach(box);
            assertFalse(box.getPseudoClassStates().contains(FILTERED));
            box.setSearchText("a");
            assertTrue(box.getPseudoClassStates().contains(FILTERED));
            box.setSearchText("   ");
            assertFalse(box.getPseudoClassStates().contains(FILTERED), "blank query is not a filter");
        });
    }

    @Test
    public void graphicAppearsInDisplay() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a"));
            Label graphic = new Label("g");
            box.setGraphic(graphic);
            attach(box);
            StackPane holder = (StackPane) box.lookup(".rx-select-box > .display > .graphic-slot");
            assertNotNull(holder, "graphic holder should exist");
            assertTrue(holder.isVisible());
            assertSame(graphic, holder.getChildren().get(0));
        });
    }

    @Test
    public void presetSearchTextSurvivesSkinInstallation() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("ab", "cd"));
            box.setSearchText("ab");
            attach(box);
            assertEquals("ab", box.getSearchText(),
                    "installing the skin is not a popup close and must not clear the query");
        });
    }

    @Test
    public void accessibleExpandedStateFollowsShowing() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a"));
        assertEquals(false, box.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));

        box.executeAccessibleAction(AccessibleAction.EXPAND);
        assertTrue(box.isShowing());
        assertEquals(true, box.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));

        box.executeAccessibleAction(AccessibleAction.COLLAPSE);
        assertFalse(box.isShowing());
    }

    /**
     * Verifies the skin leaves the application's accessible text alone: it stays the name
     * a screen reader reads, across selection changes.
     */
    @Test
    public void applicationAccessibleTextSurvivesSelectionChanges() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            box.setAccessibleText("Country");
            attach(box);
            box.getSelectionModel().select(1);
            assertEquals("Country", box.getAccessibleText());
            assertEquals("Country", box.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    /**
     * Verifies a bound accessible text, as an application binds a translated label, does
     * not stop the skin from installing or following the selection.
     */
    @Test
    public void boundAccessibleTextDoesNotBreakTheSkin() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            StringProperty label = new SimpleStringProperty("Country");
            box.accessibleTextProperty().bind(label);
            attach(box);
            box.getSelectionModel().select(1);
            assertEquals("b", summaryText(box));
            assertEquals("Country", box.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    /**
     * Verifies that without an application accessible text the box reports its summary and
     * follows it, while the accessible text property stays unset.
     */
    @Test
    public void accessibleTextFallsBackToTheSummary() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", "b"));
            box.setPromptText("Pick one");
            attach(box);
            assertEquals("Pick one", box.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            box.getSelectionModel().select(1);
            assertEquals("b", box.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertNull(box.getAccessibleText(), "the application's property stays unset");
        });
    }

    @Test
    public void longSummaryDoesNotSqueezeTheArrow() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList(
                    "A very long item that will never fit in a narrow select box"));
            box.getSelectionModel().select(0);
            box.setPrefWidth(90.0);
            attach(box);

            Region arrow = (Region) box.lookup(".arrow-button > .arrow");
            assertEquals(arrow.snapSizeX(arrow.prefWidth(-1)), arrow.getWidth(), 1e-6,
                    "a long summary shortens the text, not the arrow");
            assertEquals(arrow.snapSizeY(arrow.prefHeight(-1)), arrow.getHeight(), 1e-6);
        });
    }

    // As on the native ComboBox: a height set on the box, in code or CSS, sizes it, while a
    // box left alone keeps to its content height instead of filling its parent.
    @Test
    public void aPreferredHeightSetOnTheBoxSizesIt() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = attach(new RXSelectBox<>(FXCollections.observableArrayList("a")));
            assertEquals(box.prefHeight(-1), box.getHeight(), 0.0, "it does not fill its parent");
            assertTrue(box.getHeight() < 48.0);

            box.setPrefHeight(48.0);
            box.getParent().layout();
            assertEquals(48.0, box.getHeight(), 0.0);
            Region arrow = (Region) box.lookup(".arrow-button > .arrow");
            double arrowCenterY = box.sceneToLocal(arrow.localToScene(arrow.getLayoutBounds())).getCenterY();
            assertEquals(24.0, arrowCenterY, 1.0, "the content stays centered");

            box.setPrefHeight(Region.USE_COMPUTED_SIZE);
            box.setStyle("-fx-pref-height: 40px;");
            box.getParent().applyCss();
            box.getParent().layout();
            assertEquals(40.0, box.getHeight(), 0.0, "a height from CSS");
        });
    }

    // As on the native ComboBox: in a parent that fills its children the box keeps to its
    // preferred width, unless its maximum width is raised.
    @Test
    public void theBoxFillsItsParentOnlyWhenItsMaxWidthIsRaised() throws Exception {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a"));
            VBox column = new VBox(box);
            new Scene(column, 600.0, 200.0);
            column.applyCss();
            column.layout();
            assertEquals(box.prefWidth(-1), box.getWidth(), 0.0, "it does not fill its parent");

            box.setPrefWidth(260.0);
            column.layout();
            assertEquals(260.0, box.getWidth(), 0.0);

            box.setMaxWidth(Double.MAX_VALUE);
            column.layout();
            assertEquals(600.0, box.getWidth(), 0.0, "a raised maximum lets it fill");
        });
    }

    // The width does not follow the summary: a long one is cut short instead. Only fixed parts
    // wider than the default, such as a wide graphic, widen the box.
    @Test
    public void theWidthStaysWhileTheSelectionChanges() throws Exception {
        runOnFx(() -> {
            String longItem = "A very long item that will never fit in a select box of the default width";
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("a", longItem));
            HBox row = new HBox(box);
            new Scene(row, 1200.0, 200.0);
            row.applyCss();
            row.layout();
            double width = box.getWidth();

            box.getSelectionModel().select(longItem);
            row.applyCss();
            row.layout();
            assertEquals(width, box.getWidth(), 0.0, "a long selection keeps the width");
            Label summary = (Label) box.lookup(".rx-select-box > .display > .label");
            Text shown = (Text) summary.lookup(".text");
            assertTrue(shown.getText().endsWith(summary.getEllipsisString()), "the summary is cut short");

            Region wide = new Region();
            wide.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            wide.setPrefSize(200.0, 16.0);
            box.setGraphic(wide);
            row.applyCss();
            row.layout();
            assertTrue(box.getWidth() > width, "a graphic wider than the default widens the box");
            assertEquals(200.0, wide.getWidth(), 0.0, "the graphic keeps its width");
            Node arrowButton = box.lookup(".arrow-button");
            double arrowEnd = box.sceneToLocal(arrowButton.localToScene(arrowButton.getLayoutBounds())).getMaxX();
            assertTrue(arrowEnd <= box.getWidth() + 0.5, "the arrow stays inside the box");
        });
    }

    // Beside a label in a baseline-aligned row the summary shares the label's baseline, also
    // next to a graphic taller than the text and with a height set on the box.
    @Test
    public void theSummarySitsOnTheBaselineOfTextBesideIt() throws Exception {
        runOnFx(() -> {
            assertEquals(0.0, BaselineTestSupport.textOffsetFromLabel(selectedBox()), 0.5);

            Region icon = new Region();
            icon.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            icon.setPrefSize(24.0, 24.0);
            RXSelectBox<String> withGraphic = selectedBox();
            withGraphic.setGraphic(icon);
            assertEquals(0.0, BaselineTestSupport.textOffsetFromLabel(withGraphic), 0.5, "with a tall graphic");

            RXSelectBox<String> tall = selectedBox();
            tall.setPrefHeight(48.0);
            assertEquals(0.0, BaselineTestSupport.textOffsetFromLabel(tall), 0.5, "with a height set");
        });
    }

    private static RXSelectBox<String> selectedBox() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Agy", "b"));
        box.getSelectionModel().select(0);
        return box;
    }

    // ==================== Helpers ====================

    private static RXSelectBox<String> attach(RXSelectBox<String> box) {
        box.setSkin(new RXSelectBoxSkin<>(box));
        StackPane root = new StackPane(box);
        new Scene(root, 260.0, 60.0);
        root.applyCss();
        root.layout();
        return box;
    }

    private static String summaryText(RXSelectBox<String> box) {
        Label summary = (Label) box.lookup(".rx-select-box > .display > .label");
        assertNotNull(summary, "summary label should exist");
        return summary.getText();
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
}
