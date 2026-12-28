package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.ChipInputAccess;
import io.github.leewyatt.rxcontrols.skins.RXChipInputSkin;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests for {@link RXChipInput}: defaults, chip-node mirroring (add / remove /
 * replace / permute), the headline duplicate-delete safety, the STRICT / FREE /
 * CREATE commit policies, converter failure handling, duplicate rejection, Backspace
 * removal, the vetoable delete event flow, wrap sizing, the tamed editor min width
 * and the maxRows scroll cap.
 */
public class RXChipInputTest {

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    /**
     * Starts the JavaFX toolkit.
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
    }

    // ==================== Defaults ====================

    /**
     * Verifies default state, style class, skin and horizontal content bias.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void defaultStateAndSkin() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = new RXChipInput<>();
            assertTrue(input.getStyleClass().contains("rx-chip-input"));
            assertSame(RXChipInput.CustomInputPolicy.FREE, input.getCustomInputPolicy());
            assertFalse(input.isAllowDuplicates());
            assertTrue(input.isEditable());
            assertEquals(RXChipInput.DEFAULT_MIN_EDITOR_WIDTH, input.getMinEditorWidth());
            assertEquals(RXChipInput.DEFAULT_MAX_ROWS, input.getMaxRows());
            assertEquals(RXChipInput.DEFAULT_HGAP, input.getHgap());
            assertEquals(RXChipInput.DEFAULT_VGAP, input.getVgap());
            assertFalse(input.isAutoSelectFirstSuggestion());
            assertTrue(input.getChips().isEmpty());
            assertSame(Orientation.HORIZONTAL, input.getContentBias());
            assertNotNull(input.getUserAgentStylesheet());
            assertTrue(input.createDefaultSkin() instanceof RXChipInputSkin<?>);
        });
    }

    /**
     * The chip gaps are real styleable properties: they round-trip through the Java
     * setters and expose {@code -fx-hgap} / {@code -fx-vgap} CSS metadata.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void gapsAreStyleableAndRoundTrip() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = new RXChipInput<>();
            input.setHgap(12.0);
            input.setVgap(3.0);
            assertEquals(12.0, input.getHgap());
            assertEquals(3.0, input.getVgap());
            assertSame(input.hgapProperty(), input.hgapProperty());

            List<String> cssNames = RXChipInput.getClassCssMetaData().stream()
                    .map(m -> m.getProperty())
                    .collect(Collectors.toList());
            assertTrue(cssNames.contains("-fx-hgap"), "hgap is settable from CSS");
            assertTrue(cssNames.contains("-fx-vgap"), "vgap is settable from CSS");
        });
    }

    // ==================== Node mirroring ====================

    /**
     * Verifies external chip mutations (add / remove / replace / permute) stay in
     * sync with the rendered chip nodes.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void chipMutationsMirrorIntoNodes() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            assertEquals(List.of("a", "b"), texts(input));

            input.getChips().add("c");
            assertEquals(List.of("a", "b", "c"), texts(input));

            input.getChips().remove("b");
            assertEquals(List.of("a", "c"), texts(input));

            input.getChips().set(0, "z");
            assertEquals(List.of("z", "c"), texts(input));

            input.getChips().setAll("banana", "apple", "cherry");
            FXCollections.sort(input.getChips());
            assertEquals(List.of("apple", "banana", "cherry"), texts(input),
                    "a permutation reorders the chip nodes to match");
        });
    }

    /**
     * Verifies removing one of two equal chips removes the exact node clicked, not
     * the first {@code equals} match, so chips and the value list stay in sync.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void duplicateChipDeleteRemovesTheExactNode() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.setAllowDuplicates(true);
            input.getChips().addAll("dup", "dup");
            List<RXChip> nodes = chipNodesOf(input);
            RXChip first = nodes.get(0);
            RXChip second = nodes.get(1);

            // Close the SECOND duplicate.
            second.remove();

            assertEquals(List.of("dup"), input.getChips());
            assertEquals(List.of(first), chipNodesOf(input),
                    "the first node survives; index-based removal took the clicked node");
        });
    }

    // ==================== Commit policies ====================

    /**
     * Verifies STRICT rejects unmatched text: no chip, error flashed, text kept.
     */
    @Test
    public void strictPolicyRejectsUnmatchedText() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.STRICT);
        input.setEditorText("hello");
        input.commitInput();
        assertTrue(input.getChips().isEmpty());
        assertTrue(hasError(input));
        assertEquals("hello", input.getEditorText());
    }

    /**
     * Verifies FREE turns unmatched text into a chip and clears the editor.
     */
    @Test
    public void freePolicyAddsChip() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.FREE);
        input.setEditorText("tag1");
        input.commitInput();
        assertEquals(List.of("tag1"), input.getChips());
        assertEquals("", input.getEditorText());
        assertFalse(hasError(input));
    }

    /**
     * Verifies CREATE adds a chip and appends it to the suggestion source.
     */
    @Test
    public void createPolicyAddsChipAndSuggestion() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.CREATE);
        input.setEditorText("newtag");
        input.commitInput();
        assertEquals(List.of("newtag"), input.getChips());
        assertTrue(input.getSuggestions().contains("newtag"));
        assertEquals("", input.getEditorText());
    }

    /**
     * Verifies a converter that throws on parse rejects the text with {@code :error}.
     */
    @Test
    public void converterParseFailureFlagsError() {
        RXChipInput<Integer> input = new RXChipInput<>(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                return String.valueOf(value);
            }

            @Override
            public Integer fromString(String text) {
                return Integer.parseInt(text);
            }
        });
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.FREE);
        input.setEditorText("abc");
        input.commitInput();
        assertTrue(input.getChips().isEmpty());
        assertTrue(hasError(input));
        assertEquals("abc", input.getEditorText());
    }

    /**
     * Verifies an itemFactory returning null rejects the text with {@code :error}.
     */
    @Test
    public void itemFactoryNullRejectsWithError() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setItemFactory(text -> null);
        input.setEditorText("x");
        input.commitInput();
        assertTrue(input.getChips().isEmpty());
        assertTrue(hasError(input));
    }

    /**
     * Verifies duplicates are ignored (no second chip, no error) unless allowed.
     */
    @Test
    public void duplicatesIgnoredUnlessAllowed() {
        RXChipInput<String> input = new RXChipInput<>();
        input.getChips().add("a");
        input.setEditorText("a");
        input.commitInput();
        assertEquals(List.of("a"), input.getChips());
        assertFalse(hasError(input));

        input.setAllowDuplicates(true);
        input.setEditorText("a");
        input.commitInput();
        assertEquals(List.of("a", "a"), input.getChips());
    }

    // ==================== Editor keys ====================

    /**
     * Verifies Backspace on an empty editor removes the last chip.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void backspaceOnEmptyEditorRemovesLastChip() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            TextField editor = (TextField) input.lookup(".editor");
            editor.fireEvent(key(KeyCode.BACK_SPACE));
            assertEquals(List.of("a"), input.getChips());
        });
    }

    /**
     * Verifies Backspace on an empty editor leaves a chip that is not removable,
     * matching Delete on that chip.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void backspaceOnEmptyEditorKeepsANonRemovableChip() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.setChipFactory(RXChip::new);
            input.getChips().addAll("a", "locked");
            TextField editor = (TextField) input.lookup(".editor");
            editor.fireEvent(key(KeyCode.BACK_SPACE));
            assertEquals(List.of("a", "locked"), input.getChips());
        });
    }

    /**
     * Verifies changing the converter or the chip factory rebuilds the existing chips,
     * and a focused chip hands its focus to the chip rebuilt at its index.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void changingConverterOrFactoryRebuildsExistingChips() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            input.setConverter(new StringConverter<>() {
                @Override
                public String toString(String value) {
                    return value == null ? "" : value.toUpperCase();
                }

                @Override
                public String fromString(String text) {
                    return text;
                }
            });
            assertEquals(List.of("A", "B"), texts(input));

            chipNodesOf(input).get(1).requestFocus();
            input.setChipFactory(item -> new RXChip("[" + item + "]"));
            assertEquals(List.of("[a]", "[b]"), texts(input));
            assertSame(chipNodesOf(input).get(1), input.getScene().getFocusOwner(),
                    "the focus follows the rebuilt chip");

            input.getChips().add("c");
            assertEquals(List.of("[a]", "[b]", "[c]"), texts(input));
        });
    }

    /**
     * Verifies STRICT commits a suggestion whose shown text equals the typed text
     * exactly, and still rejects text that differs in case.
     */
    @Test
    public void strictPolicyCommitsExactlyMatchingSuggestion() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.STRICT);
        input.getSuggestions().addAll("Java", "Kotlin");

        input.setEditorText("java");
        input.commitInput();
        assertTrue(input.getChips().isEmpty(), "the match is case-sensitive");
        assertTrue(hasError(input));

        input.setEditorText("Java");
        input.commitInput();
        assertEquals(List.of("Java"), input.getChips());
        assertEquals("", input.getEditorText());
        assertFalse(hasError(input));
    }

    /**
     * Verifies STRICT never calls the item factory: typed text only ever commits an
     * existing suggestion, so a factory with side effects must not run.
     */
    @Test
    public void strictPolicyDoesNotCallItemFactory() {
        RXChipInput<String> input = new RXChipInput<>();
        input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.STRICT);
        input.getSuggestions().add("Java");
        List<String> factoryCalls = new ArrayList<>();
        input.setItemFactory(text -> {
            factoryCalls.add(text);
            return text;
        });

        input.setEditorText("Kotlin");
        input.commitInput();
        input.setEditorText("Java");
        input.commitInput();

        assertEquals(List.of("Java"), input.getChips());
        assertTrue(factoryCalls.isEmpty(), "STRICT commits must not create items");
    }

    // ==================== Delete event flow ====================

    /**
     * Verifies a consumed REMOVE_REQUEST vetoes removal, and an un-consumed one removes the
     * chip and fires REMOVED / not the added handler.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void removeIsVetoableAndFiresRemovedWhenNotVetoed() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            AtomicInteger removedCount = new AtomicInteger();
            input.setOnChipRemoved(event -> removedCount.incrementAndGet());
            input.getChips().addAll("a", "b");
            List<RXChip> nodes = chipNodesOf(input);

            // Veto the first chip's removal.
            nodes.get(0).setOnRemoveRequest(Event::consume);
            nodes.get(0).remove();
            assertEquals(List.of("a", "b"), input.getChips(), "consumed REMOVE_REQUEST vetoes removal");
            assertEquals(0, removedCount.get());

            // The second removes normally.
            nodes.get(1).remove();
            assertEquals(List.of("a"), input.getChips());
            assertEquals(1, removedCount.get());
        });
    }

    /**
     * Verifies adding a chip fires the ADDED handler.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void addingChipFiresAddedHandler() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            AtomicInteger addedCount = new AtomicInteger();
            input.setOnChipAdded(event -> addedCount.incrementAndGet());
            input.getChips().add("x");
            assertEquals(1, addedCount.get());
        });
    }

    // ==================== Public methods ====================

    /**
     * Verifies removeChip removes the first equal item and clearInput keeps chips.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void removeChipAndClearInput() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b", "c");
            input.setEditorText("draft");

            assertTrue(input.removeChip("b"));
            assertEquals(List.of("a", "c"), input.getChips());
            assertFalse(input.removeChip("zzz"));

            input.clearInput();
            assertEquals("", input.getEditorText());
            assertEquals(List.of("a", "c"), input.getChips(), "clearInput does not touch chips");
        });
    }

    // ==================== Layout ====================

    /**
     * Verifies the input grows taller when a narrow width wraps the chips.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void narrowWidthWrapsAndGrowsTaller() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            for (int i = 0; i < 8; i++) {
                input.getChips().add("chip-" + i);
            }
            input.applyCss();
            input.layout();
            double wide = input.prefHeight(2000.0);
            double narrow = input.prefHeight(80.0);
            assertTrue(narrow > wide, "wrapping into more rows grows the height");
        });
    }

    /**
     * Verifies every wrapped row is one text line tall, chip rows included, so the
     * input grows by whole lines: an empty input is one line.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void everyWrappedRowIsOneTextLineTall() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> empty = attach(new RXChipInput<>());
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("chip-0", "chip-1", "chip-2");
            input.applyCss();
            input.layout();
            double line = empty.prefHeight(-1);
            // Narrow enough for one chip per row; the editor takes a fourth row.
            assertEquals(4 * line, input.prefHeight(80.0), 0.0);
        });
    }

    /**
     * Verifies the tamed editor honours minEditorWidth instead of a wide column
     * default.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void editorHonoursMinEditorWidth() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.setMinEditorWidth(40.0);
            TextField editor = (TextField) input.lookup(".editor");
            assertEquals(40.0, editor.minWidth(-1), 0.5);
        });
    }

    /**
     * Verifies maxRows caps the height and wraps the content in a scroll pane.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void maxRowsCapsHeightWithScrollPane() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            for (int i = 0; i < 12; i++) {
                input.getChips().add("chip-" + i);
            }
            input.applyCss();
            input.layout();
            double uncapped = input.prefHeight(80.0);
            input.setMaxRows(2);
            double capped = input.prefHeight(80.0);
            assertTrue(capped < uncapped, "maxRows caps the height");
            assertNotNull(input.lookup(".rx-chip-input > .scroll-pane"), "the content is wrapped in a scroll pane");
        });
    }

    /**
     * Verifies that with {@code maxRows} the rows scroll to keep the focused editor in
     * view as committed chips push it below the visible rows, and that a manual scroll
     * away from it is left alone. Needs a shown window and real pulses.
     *
     * @throws Exception if the FX-thread assertion fails or the pulse wait is interrupted
     */
    @Test
    public void maxRowsKeepsTheFocusedEditorInView() throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXChipInput<String>> inputRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                // Hiding the last window must not shut the toolkit down for later tests.
                Platform.setImplicitExit(false);
                RXChipInput<String> input = new RXChipInput<>();
                input.setMaxRows(2);
                Stage stage = new Stage();
                stage.setScene(new Scene(new VBox(input), 220, 200));
                stage.show();
                input.lookup(".editor").requestFocus();
                stageRef.set(stage);
                inputRef.set(input);
            });
            runOnFx(() -> assertSame(inputRef.get().lookup(".editor"), inputRef.get().getScene().getFocusOwner(),
                    "precondition: the editor owns focus"));
            for (int i = 0; i < 12; i++) {
                String text = "chip-" + i;
                runOnFx(() -> {
                    TextField editor = (TextField) inputRef.get().lookup(".editor");
                    editor.setText(text);
                    editor.fireEvent(key(KeyCode.ENTER));
                });
            }
            Thread.sleep(300);
            runOnFx(() -> {
                RXChipInput<String> input = inputRef.get();
                assertEquals(12, input.getChips().size());
                Node editor = input.lookup(".editor");
                Node viewport = input.lookup(".scroll-pane > .viewport");
                Bounds editorBounds = editor.localToScene(editor.getLayoutBounds());
                Bounds viewportBounds = viewport.localToScene(viewport.getLayoutBounds());
                assertTrue(editorBounds.getMinY() >= viewportBounds.getMinY() - 1
                                && editorBounds.getMaxY() <= viewportBounds.getMaxY() + 1,
                        "the editor row is scrolled into view: " + editorBounds + " in " + viewportBounds);
                ((ScrollPane) input.lookup(".scroll-pane")).setVvalue(0);
            });
            Thread.sleep(300);
            runOnFx(() -> assertEquals(0.0, ((ScrollPane) inputRef.get().lookup(".scroll-pane")).getVvalue(),
                    "a manual scroll away from the editor is kept"));
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    // ==================== Suggestion popup ====================

    /**
     * Verifies the suggestion-popup property defaults and that getSuggestions is a
     * live mutable list. The interactive dropdown itself is a real-machine item.
     */
    @Test
    public void suggestionPopupPropertyDefaults() {
        RXChipInput<String> input = new RXChipInput<>();
        assertTrue(input.getSuggestions().isEmpty());
        assertSame(null, input.getFilterFactory());
        assertFalse(input.isFilterSelectedOptions());
        assertSame(null, input.getSuggestionCellFactory());
        assertEquals(RXChipInput.DEFAULT_VISIBLE_ROW_COUNT, input.getVisibleRowCount());
        assertTrue(input.isHideOnSelect());
        assertFalse(input.isPopupShowing());

        input.getSuggestions().add("apple");
        assertEquals(List.of("apple"), input.getSuggestions());
        input.setHideOnSelect(false);
        assertFalse(input.isHideOnSelect());
    }

    /**
     * Verifies the popupShowing state drives the {@code :popup-showing} pseudo-class.
     */
    @Test
    public void popupShowingTogglesPseudoClass() {
        RXChipInput<String> input = new RXChipInput<>();
        PseudoClass popupShowing = PseudoClass.getPseudoClass("popup-showing");
        assertFalse(input.getPseudoClassStates().contains(popupShowing));
        ChipInputAccess.setPopupShowing(input, true);
        assertTrue(input.getPseudoClassStates().contains(popupShowing));
        ChipInputAccess.setPopupShowing(input, false);
        assertFalse(input.getPseudoClassStates().contains(popupShowing));
    }

    /**
     * Verifies showSuggestions / hideSuggestions are null-safe without a skin.
     */
    @Test
    public void showHideSuggestionsAreNullSafeWithoutSkin() {
        RXChipInput<String> input = new RXChipInput<>();
        input.getSuggestions().add("a");
        input.showSuggestions();
        input.hideSuggestions();
        assertFalse(input.isPopupShowing());
    }

    /**
     * Verifies disposing the skin while the suggestion popup is open tears down the
     * popup / listeners cleanly and clears the mirrored popupShowing state, so it
     * cannot stay stuck at true. Needs a shown window that receives focus.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void skinDisposeClosesTheOpenPopupAndResetsPopupShowing() throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXChipInput<String>> inputRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                // Hiding the last window must not shut the toolkit down for later tests.
                Platform.setImplicitExit(false);
                RXChipInput<String> input = new RXChipInput<>();
                input.getSuggestions().addAll("a", "b");
                input.getChips().add("a");
                Stage stage = new Stage();
                stage.setScene(new Scene(new VBox(input), 220, 200));
                stage.show();
                input.lookup(".editor").requestFocus();
                stageRef.set(stage);
                inputRef.set(input);
            });
            runOnFx(() -> {
                RXChipInput<String> input = inputRef.get();
                // Node.focused needs a focused window, which a test run cannot always get.
                assumeTrue(input.lookup(".editor").isFocused(), "the test window did not receive focus");
                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown is open");
                input.setSkin(null);
                assertFalse(input.isPopupShowing(), "disposing the skin clears the popup-showing mirror");
            });
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    /**
     * Verifies committing a suggestion closes the popup, and leaves it open when
     * {@code hideOnSelect} is off. Needs a shown window that receives focus.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void committingASuggestionClosesThePopupUnlessHideOnSelectIsOff() throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXChipInput<String>> inputRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                // Hiding the last window must not shut the toolkit down for later tests.
                Platform.setImplicitExit(false);
                RXChipInput<String> input = new RXChipInput<>();
                input.getSuggestions().addAll("a", "b", "c");
                input.setAutoSelectFirstSuggestion(true);
                Stage stage = new Stage();
                stage.setScene(new Scene(new VBox(input), 220, 200));
                stage.show();
                input.lookup(".editor").requestFocus();
                stageRef.set(stage);
                inputRef.set(input);
            });
            runOnFx(() -> {
                RXChipInput<String> input = inputRef.get();
                Node editor = input.lookup(".editor");
                // Node.focused needs a focused window, which a test run cannot always get.
                assumeTrue(editor.isFocused(), "the test window did not receive focus");
                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown is open");
                editor.fireEvent(key(KeyCode.ENTER));
                assertEquals(1, input.getChips().size(), "the highlighted suggestion becomes a chip");
                assertFalse(input.isPopupShowing(), "committing closes the dropdown");

                input.setHideOnSelect(false);
                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown is open again");
                editor.fireEvent(key(KeyCode.ENTER));
                assertEquals(2, input.getChips().size(), "the next suggestion becomes a chip");
                assertTrue(input.isPopupShowing(), "with hideOnSelect off the dropdown stays open");
            });
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    /**
     * Verifies turning {@code autoSelectFirstSuggestion} on while the dropdown is
     * closed highlights nothing. The filter reuses one predicate, so re-opening does
     * not refilter and a highlight made while closed would still be there: with the
     * option off again, Enter must commit the typed text, not the first suggestion.
     * Turned on while the dropdown is open, the option highlights at once. Needs a
     * shown window that receives focus.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void autoSelectFirstTurnedOnWhileClosedLeavesNoHighlightBehind() throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXChipInput<String>> inputRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                // Hiding the last window must not shut the toolkit down for later tests.
                Platform.setImplicitExit(false);
                RXChipInput<String> input = new RXChipInput<>();
                input.getSuggestions().addAll("alice", "alex", "amy");
                input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.FREE);
                Predicate<String> acceptAll = item -> true;
                input.setFilterFactory(query -> acceptAll);
                Stage stage = new Stage();
                stage.setScene(new Scene(new VBox(input), 220, 200));
                stage.show();
                input.lookup(".editor").requestFocus();
                stageRef.set(stage);
                inputRef.set(input);
            });
            runOnFx(() -> {
                RXChipInput<String> input = inputRef.get();
                Node editor = input.lookup(".editor");
                // Node.focused needs a focused window, which a test run cannot always get.
                assumeTrue(editor.isFocused(), "the test window did not receive focus");
                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown opened once");
                editor.fireEvent(key(KeyCode.ESCAPE));
                assertFalse(input.isPopupShowing(), "precondition: Escape closed it");

                input.setAutoSelectFirstSuggestion(true);
                input.setAutoSelectFirstSuggestion(false);
                input.setEditorText("a");
                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown is open again");
                editor.fireEvent(key(KeyCode.ENTER));
                assertEquals(List.of("a"), input.getChips(), "Enter commits the typed text");

                input.showSuggestions();
                assertTrue(input.isPopupShowing(), "precondition: the dropdown is open");
                input.setAutoSelectFirstSuggestion(true);
                editor.fireEvent(key(KeyCode.ENTER));
                assertEquals(List.of("a", "alice"), input.getChips(),
                        "turned on while open, the option highlights the first suggestion at once");
            });
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    @ParameterizedTest(name = "Down reopens at the first suggestion, reusePredicate={0}")
    @ValueSource(booleans = {true, false})
    void downReopensAtFirstSuggestionAfterManualNavigation(boolean reusePredicate) throws Exception {
        withFocusedSuggestions(reusePredicate, (input, editor) -> {
            input.setAutoSelectFirstSuggestion(true);
            editor.fireEvent(key(KeyCode.DOWN));
            assertEquals(0, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.DOWN));
            assertEquals(1, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.ESCAPE));
            assertFalse(input.isPopupShowing());

            editor.fireEvent(key(KeyCode.DOWN));
            assertEnterCommits(input, editor, 0, List.of("alice"));
        });
    }

    @ParameterizedTest(name = "Auto-select enabled while closed, reusePredicate={0}")
    @ValueSource(booleans = {true, false})
    void showSuggestionsHonoursAutoSelectEnabledWhileClosed(boolean reusePredicate) throws Exception {
        withFocusedSuggestions(reusePredicate, (input, editor) -> {
            input.showSuggestions();
            assertEquals(-1, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.ESCAPE));
            assertFalse(input.isPopupShowing());

            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEnterCommits(input, editor, 0, List.of("alice"));
        });
    }

    @Test
    void reopeningSkipsTheAlreadyChosenFirstSuggestion() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.getChips().add("alice");
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEquals(1, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.DOWN));
            assertEquals(2, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.ESCAPE));
            assertFalse(input.isPopupShowing());

            input.showSuggestions();
            assertEnterCommits(input, editor, 1, List.of("alice", "alex"));
        });
    }

    @Test
    void reopeningClearsTheHighlightWhenAllSuggestionsBecameDisabled() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEquals(0, highlightedIndex(editor));
            editor.fireEvent(key(KeyCode.ESCAPE));
            assertFalse(input.isPopupShowing());

            input.getChips().setAll(input.getSuggestions());
            input.showSuggestions();
            assertEnterCommits(input, editor, -1, List.of("alice", "alex", "amy", "a"));
        });
    }

    @Test
    void showSuggestionsKeepsManualHighlightWhileAlreadyOpen() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            editor.fireEvent(key(KeyCode.DOWN));
            assertEquals(1, highlightedIndex(editor));

            input.showSuggestions();
            assertEnterCommits(input, editor, 1, List.of("alex"));
        });
    }

    @Test
    void downStillHighlightsTheFirstSuggestionWithAutoSelectOff() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            editor.fireEvent(key(KeyCode.DOWN));
            assertEnterCommits(input, editor, 0, List.of("alice"));
        });
    }

    @Test
    void consecutiveEntersAdvanceToTheNextSelectableSuggestion() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setHideOnSelect(false);
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEnterCommits(input, editor, 0, List.of("alice"));
            assertEnterCommits(input, editor, 1, List.of("alice", "alex"));
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aDisabledManualHighlightDoesNotBlockTextCommit(boolean hideOnSelect) throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setHideOnSelect(hideOnSelect);
            editor.fireEvent(key(KeyCode.DOWN));
            assertEnterCommits(input, editor, 0, List.of("alice"));
            assertEquals(!hideOnSelect, input.isPopupShowing());

            input.setEditorText("al");
            input.showSuggestions();
            assertEnterCommits(input, editor, -1, List.of("alice", "al"));
            assertEquals("", input.getEditorText());
        });
    }

    @Test
    void choosingTheLastSelectableSuggestionLeavesEnterFreeForText() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.getSuggestions().setAll("alice");
            input.setHideOnSelect(false);
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEnterCommits(input, editor, 0, List.of("alice"));

            input.setEditorText("al");
            assertEnterCommits(input, editor, -1, List.of("alice", "al"));
        });
    }

    @ParameterizedTest
    @EnumSource(RXChipInput.CustomInputPolicy.class)
    void backspaceRestoresTheOnlySelectableSuggestion(RXChipInput.CustomInputPolicy policy) throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.getSuggestions().setAll("alice");
            input.setCustomInputPolicy(policy);
            input.setHideOnSelect(false);
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEnterCommits(input, editor, 0, List.of("alice"));

            editor.fireEvent(key(KeyCode.BACK_SPACE));
            assertTrue(input.getChips().isEmpty());
            assertTrue(input.isPopupShowing());
            input.setEditorText("al");
            assertEnterCommits(input, editor, 0, List.of("alice"));
            assertEquals(List.of("alice"), input.getSuggestions());
            assertEquals("", input.getEditorText());
            assertFalse(hasError(input));
        });
    }

    @Test
    void allowingDuplicatesRestoresTheHighlightWithoutTyping() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.getSuggestions().setAll("alice");
            input.setHideOnSelect(false);
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            assertEnterCommits(input, editor, 0, List.of("alice"));

            input.setAllowDuplicates(true);
            assertEnterCommits(input, editor, 0, List.of("alice", "alice"));
        });
    }

    @Test
    void changingOtherChipsPreservesASelectableManualHighlight() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            editor.fireEvent(key(KeyCode.DOWN));
            input.getChips().add("amy");
            assertEnterCommits(input, editor, 1, List.of("amy", "alex"));
        });
    }

    @Test
    void disallowingDuplicatesReplacesOnlyANowDisabledHighlight() throws Exception {
        withFocusedSuggestions(true, (input, editor) -> {
            input.setAllowDuplicates(true);
            input.setAutoSelectFirstSuggestion(true);
            input.showSuggestions();
            editor.fireEvent(key(KeyCode.DOWN));
            input.getChips().add("alex");
            assertEquals(1, highlightedIndex(editor));

            input.setAllowDuplicates(false);
            assertEnterCommits(input, editor, 0, List.of("alex", "alice"));
        });
    }

    /**
     * Verifies adding a chip does not detach the pre-existing chip nodes: the flow layout
     * applies the change as an in-place delta, so unchanged chips are never removed from the
     * scene. (Detaching a chip drops the bounded clip its skin installed for the ripple /
     * state overlay, and it is not rebuilt if the chip is re-added at an unchanged size —
     * the real-machine report of a square overlay and an overflowing ripple on the other
     * chips after an add.)
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void addingChipDoesNotDetachExistingChipNodes() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("aaa", "bbb");
            input.applyCss();
            input.layout();
            RXChip first = chipNodesOf(input).get(0);
            int[] detachCount = {0};
            first.sceneProperty().addListener((obs, old, scene) -> {
                if (scene == null) {
                    detachCount[0]++;
                }
            });

            input.getChips().add("ccc");

            assertEquals(0, detachCount[0],
                    "adding a chip must not detach an existing chip node (which would drop its ripple clip)");
            assertEquals(3, chipNodesOf(input).size(), "the new chip is added");
        });
    }

    // ==================== Chip-focus navigation ====================

    /**
     * Verifies chip-focus navigation: Left from the empty editor focuses the last chip,
     * Left / Right / Home move focus between chips, and End returns focus to the editor.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void chipCursorNavigation() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b", "c");
            input.applyCss();
            input.layout();
            Scene scene = input.getScene();
            List<RXChip> nodes = chipNodesOf(input);
            TextField editor = (TextField) input.lookup(".editor");

            editor.requestFocus();
            assertSame(editor, scene.getFocusOwner());

            // Left from the empty editor lands on the last chip.
            editor.fireEvent(key(KeyCode.LEFT));
            assertSame(nodes.get(2), scene.getFocusOwner());

            input.fireEvent(key(KeyCode.LEFT));
            assertSame(nodes.get(1), scene.getFocusOwner());

            input.fireEvent(key(KeyCode.HOME));
            assertSame(nodes.get(0), scene.getFocusOwner());

            input.fireEvent(key(KeyCode.RIGHT));
            assertSame(nodes.get(1), scene.getFocusOwner());

            input.fireEvent(key(KeyCode.END));
            assertSame(editor, scene.getFocusOwner(), "End returns focus to the editor");
        });
    }

    /**
     * Verifies Delete on a focused chip removes it and moves focus to the chip that shifts
     * into its slot (the next one), so repeated Delete removes a run rightwards.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void deleteOnFocusedChipRemovesAndMovesFocus() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b", "c");
            input.applyCss();
            input.layout();
            Scene scene = input.getScene();
            List<RXChip> nodes = chipNodesOf(input);

            nodes.get(1).requestFocus();
            assertSame(nodes.get(1), scene.getFocusOwner());

            nodes.get(1).fireEvent(key(KeyCode.DELETE));
            assertEquals(List.of("a", "c"), input.getChips(), "Delete removes the focused chip");
            // Focus moved to the chip now occupying index 1 (the former "c").
            assertSame(chipNodesOf(input).get(1), scene.getFocusOwner());

            chipNodesOf(input).get(1).fireEvent(key(KeyCode.DELETE));
            assertEquals(List.of("a"), input.getChips(), "repeated Delete removes the run rightwards");
        });
    }

    /**
     * Verifies Backspace on a focused chip removes it and moves focus to the previous chip,
     * so repeated Backspace removes a run leftwards.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void backspaceOnFocusedChipRemovesAndFocusesPrevious() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b", "c");
            input.applyCss();
            input.layout();
            Scene scene = input.getScene();
            List<RXChip> nodes = chipNodesOf(input);

            nodes.get(2).requestFocus();
            nodes.get(2).fireEvent(key(KeyCode.BACK_SPACE));
            assertEquals(List.of("a", "b"), input.getChips(), "Backspace removes the focused chip");
            // Focus moved to the previous chip ("b").
            assertSame(chipNodesOf(input).get(1), scene.getFocusOwner());

            chipNodesOf(input).get(1).fireEvent(key(KeyCode.BACK_SPACE));
            assertEquals(List.of("a"), input.getChips(), "repeated Backspace removes the run leftwards");
            assertSame(chipNodesOf(input).get(0), scene.getFocusOwner());
        });
    }

    /**
     * Verifies a separator key (comma) commits the current text like Enter, and that
     * COMMA maps to the "," character the KEY_TYPED strip relies on.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void separatorKeyCommitsLikeEnter() throws Exception {
        assertEquals(",", KeyCode.COMMA.getChar(), "the separator-character strip depends on this");
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getSeparatorKeys().add(KeyCode.COMMA);
            input.setEditorText("tag");
            TextField editor = (TextField) input.lookup(".editor");

            editor.fireEvent(key(KeyCode.COMMA));
            assertEquals(List.of("tag"), input.getChips());
            assertEquals("", input.getEditorText());
        });
    }

    /**
     * Verifies Escape on a focused chip returns focus to the editor.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void escapeOnFocusedChipReturnsToEditor() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            input.applyCss();
            input.layout();
            Scene scene = input.getScene();
            TextField editor = (TextField) input.lookup(".editor");

            chipNodesOf(input).get(0).requestFocus();
            input.fireEvent(key(KeyCode.ESCAPE));
            assertSame(editor, scene.getFocusOwner());
        });
    }

    /**
     * Verifies a modified separator chord (Shift+Comma) neither commits nor is treated
     * as a separator: only the unmodified separator key splits chips.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void shiftSeparatorDoesNotCommit() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getSeparatorKeys().add(KeyCode.COMMA);
            input.setEditorText("hello");
            TextField editor = (TextField) input.lookup(".editor");

            editor.fireEvent(keyShift(KeyCode.COMMA));
            assertTrue(input.getChips().isEmpty(), "Shift+Comma is '<', not a separator");
            assertEquals("hello", input.getEditorText());
        });
    }

    // ==================== Field interaction ====================

    /**
     * Verifies pressing the mouse on empty field area (not a chip) focuses the editor,
     * so the whole field behaves like a text input.
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void pressingEmptyAreaFocusesEditor() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            input.applyCss();
            input.layout();
            Scene scene = input.getScene();
            TextField editor = (TextField) input.lookup(".editor");

            input.fireEvent(mousePress());
            assertSame(editor, scene.getFocusOwner(), "a press on empty field area focuses the editor");
        });
    }

    /**
     * Verifies the field sizes to its content height rather than the unbounded
     * SkinBase default (which let a parent stretch it into a tall empty box).
     *
     * @throws Exception if the FX-thread assertion fails
     */
    @Test
    public void fieldSizesToContentNotUnbounded() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            input.applyCss();
            input.layout();

            double pref = input.prefHeight(300.0);
            double max = input.maxHeight(300.0);
            assertEquals(pref, max, 0.5, "max height equals pref (content) height");
            assertTrue(max < 1000.0, "max height is not the unbounded Double.MAX_VALUE default");
        });
    }

    // As on the native TextField: a height set on the field, in code or CSS, sizes it.
    @Test
    public void aPreferredHeightSetOnTheFieldSizesIt() throws Exception {
        runOnFx(() -> {
            RXChipInput<String> input = attach(new RXChipInput<>());
            input.getChips().addAll("a", "b");
            input.setPrefHeight(120.0);
            input.getParent().applyCss();
            input.getParent().layout();
            assertEquals(120.0, input.getHeight(), 0.0);

            input.setPrefHeight(Region.USE_COMPUTED_SIZE);
            input.setStyle("-fx-pref-height: 90px;");
            input.getParent().applyCss();
            input.getParent().layout();
            assertEquals(90.0, input.getHeight(), 0.0, "a height from CSS");
        });
    }

    // ==================== Helpers ====================

    private static void withFocusedSuggestions(boolean reusePredicate,
                                               BiConsumer<RXChipInput<String>, Node> action) throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXChipInput<String>> inputRef = new AtomicReference<>();
        try {
            runOnFx(() -> {
                Platform.setImplicitExit(false);
                RXChipInput<String> input = new RXChipInput<>();
                input.getSuggestions().addAll("alice", "alex", "amy");
                input.setCustomInputPolicy(RXChipInput.CustomInputPolicy.FREE);
                if (reusePredicate) {
                    Predicate<String> acceptAll = item -> true;
                    input.setFilterFactory(query -> acceptAll);
                }
                Stage stage = new Stage();
                stageRef.set(stage);
                inputRef.set(input);
                stage.setScene(new Scene(new VBox(input), 220, 200));
                stage.show();
                input.lookup(".editor").requestFocus();
            });
            runOnFx(() -> {
                RXChipInput<String> input = inputRef.get();
                Node editor = input.lookup(".editor");
                assumeTrue(editor.isFocused(), "the test window did not receive focus");
                input.setEditorText("a");
                action.accept(input, editor);
            });
        } finally {
            runOnFx(() -> {
                if (stageRef.get() != null) {
                    stageRef.get().hide();
                }
            });
        }
    }

    private static int highlightedIndex(Node editor) {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupWindow popup && popup.getOwnerNode() == editor
                    && popup.getScene().lookup(".rx-list-view") instanceof RXListView<?> list) {
                return list.getSelectionModel().getSelectedIndex();
            }
        }
        throw new AssertionError("No suggestion popup for the editor");
    }

    private static void assertEnterCommits(RXChipInput<String> input, Node editor,
                                            int expectedIndex, List<String> expectedChips) {
        assertTrue(input.isPopupShowing());
        int index = highlightedIndex(editor);
        editor.fireEvent(key(KeyCode.ENTER));
        assertAll(() -> assertEquals(expectedIndex, index, "highlight before Enter"),
                () -> assertEquals(expectedChips, input.getChips(), "chips after Enter"));
    }

    private static RXChipInput<String> attach(RXChipInput<String> input) {
        input.setSkin(new RXChipInputSkin<>(input));
        StackPane root = new StackPane(input);
        new Scene(root, 400.0, 200.0);
        root.applyCss();
        root.layout();
        return input;
    }

    private static List<RXChip> chipNodesOf(RXChipInput<?> input) {
        Parent content = (Parent) input.lookup(".content");
        List<RXChip> chips = new ArrayList<>();
        for (Node node : content.getChildrenUnmodifiable()) {
            if (node instanceof RXChip chip) {
                chips.add(chip);
            }
        }
        return chips;
    }

    private static List<String> texts(RXChipInput<?> input) {
        return chipNodesOf(input).stream().map(RXChip::getText).collect(Collectors.toList());
    }

    private static boolean hasError(RXChipInput<?> input) {
        return input.getPseudoClassStates().contains(ERROR);
    }

    private static KeyEvent key(KeyCode code) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false);
    }

    private static KeyEvent keyShift(KeyCode code) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, true, false, false, false);
    }

    private static MouseEvent mousePress() {
        return new MouseEvent(MouseEvent.MOUSE_PRESSED, 10.0, 10.0, 10.0, 10.0,
                MouseButton.PRIMARY, 1,
                false, false, false, false,
                true, false, false,
                false, false, false, null);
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
        if (error instanceof Exception exception) {
            throw exception;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
