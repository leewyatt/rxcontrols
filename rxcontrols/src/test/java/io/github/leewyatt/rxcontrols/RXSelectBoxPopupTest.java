package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.PopupControl;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Window-dependent popup behavior for {@link RXSelectBox}: the display-click
 * toggle, keyboard cursor navigation and activation, the source-index bridge
 * (including duplicate items), single vs multiple activation semantics, search
 * filtering of the popup list, and a close when the focus of the window moves
 * to another node.
 *
 * <p>These need a real shown {@link Stage}: without a window the skin bounces
 * {@code show()} straight back to hidden, so the popup logic cannot be exercised
 * otherwise. Tagged {@code "ui"} so a headless CI can exclude it
 * ({@code -DexcludedGroups=ui}); it runs by default locally.
 */
@Tag("ui")
public class RXSelectBoxPopupTest {

    private Stage stage;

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
    public void cleanup() throws InterruptedException {
        runOnFx(() -> {
            PopupControl popup = findPopup();
            if (popup != null) {
                popup.hide();
            }
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    @Test
    public void displayClickTogglesPopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            Node display = box.lookup(".display");
            assertNotNull(display, "display should exist");

            fireClick(display);
            assertTrue(box.isShowing(), "first display click opens the popup");

            fireClick(display);
            assertFalse(box.isShowing(), "second display click closes the popup");
        });
    }

    @Test
    public void readOnlyBlocksDisplayClick() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            box.setReadOnly(true);
            fireClick(box.lookup(".display"));
            assertFalse(box.isShowing(), "read-only display click must not open the popup");
        });
    }

    @Test
    public void turningReadOnlyWhileOpenClosesThePopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            box.show();
            assertTrue(box.isShowing(), "precondition: popup is open");
            box.setReadOnly(true);
            assertFalse(box.isShowing(), "turning read-only closes an open popup");
        });
    }

    @Test
    public void escapeClosesThePopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            box.show();
            assertTrue(box.isShowing());
            fireKey(box, KeyCode.ESCAPE);
            assertFalse(box.isShowing(), "Escape closes the popup");
        });
    }

    @Test
    public void escapeInANonSearchablePopupDoesNotReachTheCancelButton() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            box.setSearchable(false);
            AtomicBoolean cancelled = new AtomicBoolean();
            Button cancel = new Button("Cancel");
            cancel.setCancelButton(true);
            cancel.setOnAction(event -> cancelled.set(true));
            ((StackPane) box.getParent()).getChildren().add(cancel);
            // The button registers its Escape accelerator when its skin is created.
            cancel.applyCss();
            assertTrue(box.getScene().getAccelerators().size() > 0, "precondition: Escape accelerator registered");
            box.requestFocus();
            box.show();

            fireKey(box, KeyCode.ESCAPE);

            assertFalse(box.isShowing(), "Escape closes the popup");
            assertFalse(cancelled.get(), "the Escape that closed the popup must not also cancel the dialog");
        });
    }

    @Test
    public void keyboardActivationSelectsAndClosesInSingleMode() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            box.show();
            fireKey(box, KeyCode.DOWN); // cursor -> row 0
            fireKey(box, KeyCode.DOWN); // cursor -> row 1
            fireKey(box, KeyCode.ENTER); // activate cursor
            assertEquals("b", box.getSelectedItem(), "Enter selects the cursor row");
            assertFalse(box.isShowing(), "single-mode activation auto-hides");
        });
    }

    @Test
    public void keyboardActivationMapsToSourceIndexForDuplicates() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "a");
            box.show();
            fireKey(box, KeyCode.DOWN); // row 0
            fireKey(box, KeyCode.DOWN); // row 1
            fireKey(box, KeyCode.DOWN); // row 2 (the second "a")
            fireKey(box, KeyCode.ENTER);
            assertEquals(List.of(2), new java.util.ArrayList<>(box.getSelectionModel().getSelectedIndices()),
                    "activation selects the exact source index, not the first duplicate");
        });
    }

    @Test
    public void multipleActivationTogglesAndKeepsPopupOpen() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            box.setSelectionMode(SelectionMode.MULTIPLE);
            box.show();
            fireKey(box, KeyCode.DOWN); // cursor -> row 0
            fireKey(box, KeyCode.ENTER);
            assertEquals(List.of("a"), new java.util.ArrayList<>(box.getSelectedItems()));
            assertTrue(box.isShowing(), "multiple-mode activation keeps the popup open");

            fireKey(box, KeyCode.ENTER); // toggle the same row off
            assertTrue(box.getSelectedItems().isEmpty(), "second activation deselects");
            assertTrue(box.isShowing());
        });
    }

    @Test
    public void searchFieldIsEditableAndFocusableWhenSearchable() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "avocado");
            box.show();
            TextInputControl field = popupSearchField();
            assertNotNull(field, "a searchable popup exposes a real search field");
            // The core of the design: a genuine editable, focusable input (shows a caret
            // and takes typed characters natively), not a display-only label.
            assertTrue(field.isEditable(), "the search field is editable");
            assertTrue(field.isFocusTraversable(), "the search field can take key focus");
        });
    }

    @Test
    public void popupContentReceivesCardChromeFromStylesheet() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "avocado");
            box.show();
            PopupControl popup = findPopup();
            assertNotNull(popup, "popup should exist");
            Node content = popup.getScene().getRoot().lookup(".popup-card > .container");
            assertTrue(content instanceof Region, "popup content should be a Region");
            Region card = (Region) popup.getScene().getRoot().lookup(".popup-card");
            card.applyCss();
            assertNotNull(card.getBackground(), "the popup shell draws the card background and edge");
            assertNotNull(card.getEffect(), "the popup shell draws the elevation shadow");
            assertTrue(card.getPadding().getTop() > 0.0,
                    "the popup shell keeps the content inside the card edge");
            assertNull(((Region) content).getBackground(), "the popup content draws no card of its own");
        });
    }

    @Test
    public void editingTheSearchFieldFiltersTheListAndSyncsSearchText() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "avocado");
            box.show();
            TextInputControl field = popupSearchField();
            assertNotNull(field);

            field.setText("ap"); // user typing into the field
            assertEquals("ap", box.getSearchText(), "field edits flow into searchText");
            RXListView<?> list = popupList();
            assertNotNull(list, "popup list should exist");
            assertEquals(1, list.getItems().size(), "only apple matches 'ap'");
            assertEquals("apple", list.getItems().get(0));

            box.setSearchText("ban"); // programmatic set flows back into the field
            assertEquals("ban", field.getText(), "searchText and the field are bidirectionally bound");
        });
    }

    @Test
    public void activationMapsAFilteredViewRowToTheCorrectSourceIndex() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("xa", "xb", "ya", "yb");
            box.show();
            // Filter so view rows no longer line up with source indices: the filtered
            // view is [ya (src 2), yb (src 3)]. This is the core scheme-B invariant —
            // activation must go through getSourceIndex, not select the view index.
            box.setSearchText("y");
            RXListView<?> list = popupList();
            assertNotNull(list);
            assertEquals(2, list.getItems().size(), "only 'ya' and 'yb' match 'y'");

            fireKey(popupSearchField(), KeyCode.ENTER); // activate view row 0 = ya
            assertEquals("ya", box.getSelectedItem());
            assertEquals(List.of(2),
                    new java.util.ArrayList<>(box.getSelectionModel().getSelectedIndices()),
                    "activation selects source index 2, not the view index 0");
        });
    }

    @Test
    public void navigationKeysOnTheSearchFieldDriveTheCursor() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "avocado");
            box.show();
            Node field = popupSearchField();
            assertNotNull(field);
            fireKey(field, KeyCode.DOWN);  // cursor -> row 0
            fireKey(field, KeyCode.DOWN);  // cursor -> row 1
            fireKey(field, KeyCode.ENTER); // activate
            assertEquals("banana", box.getSelectedItem(), "Down/Enter on the field select the row");
            assertFalse(box.isShowing(), "single-mode activation auto-hides");
        });
    }

    @Test
    public void clickingARowInSearchableMultiDoesNotStealFocusToTheControl() throws InterruptedException {
        runOnFx(() -> {
            // A sibling focusable node in the MAIN scene makes the control's own
            // requestFocus() observable via the (deterministic) main-scene focus owner.
            RXSelectBox<String> box = new RXSelectBox<>(
                    FXCollections.observableArrayList("apple", "apricot", "banana"));
            box.setSelectionMode(SelectionMode.MULTIPLE);
            Button sibling = new Button("sibling");
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(box, sibling), 320, 240));
            stage.show();
            box.applyCss();
            box.layout();
            sibling.requestFocus();
            assertSame(sibling, box.getScene().getFocusOwner(), "precondition: sibling holds focus");

            box.show();
            RXListView<?> list = popupList();
            Node firstCell = list.lookup(".rx-list-cell");
            assertNotNull(firstCell, "a realized list cell should exist");
            fireClick(firstCell);

            assertTrue(box.getSelectedItems().contains("apple"), "the row click toggled the item");
            assertTrue(box.isShowing(), "multi-select click keeps the popup open");
            // Regression: onListClicked must NOT requestFocus() the control (that would
            // pull window focus out of the popup search field and break type-to-filter).
            assertSame(sibling, box.getScene().getFocusOwner(),
                    "row click does not steal focus to the control");
        });
    }

    @Test
    public void turningSearchableOffWhileOpenReclaimsFocusToTheControl() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(
                    FXCollections.observableArrayList("apple", "banana"));
            Button sibling = new Button("sibling");
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(box, sibling), 320, 240));
            stage.show();
            box.applyCss();
            box.layout();
            sibling.requestFocus();
            assertSame(sibling, box.getScene().getFocusOwner(), "precondition: sibling holds focus");

            box.show();
            box.setSearchable(false);
            // The search field (which may hold focus) is now hidden; the control must
            // reclaim focus so its keyboard navigation stays reachable — otherwise focus
            // is orphaned. Observable via the main-scene focus owner.
            assertSame(box, box.getScene().getFocusOwner(),
                    "control reclaims focus when search is turned off mid-open");
        });
    }

    @Test
    public void movingTheFocusOfTheWindowElsewhereClosesThePopupAndLeavesTheFocusThere()
            throws InterruptedException {
        AtomicReference<RXSelectBox<String>> boxRef = new AtomicReference<>();
        AtomicReference<Button> siblingRef = new AtomicReference<>();
        runOnFx(() -> {
            RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("apple", "banana"));
            Button sibling = new Button("sibling");
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(box, sibling), 320, 240));
            stage.show();
            box.applyCss();
            box.layout();
            box.requestFocus();
            box.show();
            boxRef.set(box);
            siblingRef.set(sibling);
        });
        // The search field takes the focus on the next turn of the event loop.
        runOnFx(() -> {
            RXSelectBox<String> box = boxRef.get();
            assertSame(popupSearchField(), popupSearchField().getScene().getFocusOwner(), "precondition");
            siblingRef.get().requestFocus();
            assertFalse(box.isShowing());
            assertNull(findPopup());
            assertSame(siblingRef.get(), box.getScene().getFocusOwner());
        });
    }

    @Test
    public void escapeOnTheSearchFieldClosesThePopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "avocado");
            box.show();
            Node field = popupSearchField();
            assertNotNull(field);
            fireKey(field, KeyCode.ESCAPE);
            assertFalse(box.isShowing(), "Escape on the search field closes the popup");
        });
    }

    @Test
    public void searchIsClearedWhenPopupHides() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "avocado");
            box.show();
            box.setSearchText("a");
            assertEquals("a", box.getSearchText());
            box.hide();
            assertEquals("", box.getSearchText(), "clearSearchOnHide wipes the query");
        });
    }

    @Test
    public void f4TogglesThePopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            box.setSearchable(false);
            fireKey(box, KeyCode.F4);
            assertTrue(box.isShowing(), "F4 opens the popup");
            fireKey(box, KeyCode.F4);
            assertFalse(box.isShowing(), "F4 closes an open popup");
        });
    }

    @Test
    public void filterFactoryReceivesTheTrimmedQuery() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "cherry");
            List<String> queries = new ArrayList<>();
            box.setFilterFactory(query -> {
                queries.add(query);
                return item -> item.startsWith(query);
            });
            box.show();
            box.setSearchText("  b ");
            RXListView<?> list = popupList();
            assertNotNull(list);
            assertEquals(List.of("banana"), List.copyOf(list.getItems()));
            assertEquals("b", queries.get(queries.size() - 1));
        });
    }

    @Test
    public void filterFactoryReturningNullFallsBackToTheDefaultMatch() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana");
            box.setFilterFactory(query -> null);
            box.show();
            box.setSearchText("NAN");
            RXListView<?> list = popupList();
            assertNotNull(list);
            assertEquals(List.of("banana"), List.copyOf(list.getItems()));
        });
    }

    @Test
    public void clearAndSelectItemsUsesTheSourceWhileThePopupIsFiltered() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "cherry");
            box.setSelectionMode(SelectionMode.MULTIPLE);
            box.show();
            box.setSearchText("ban");
            box.clearAndSelectItems(List.of("cherry", "apple"));

            assertEquals(List.of("apple", "cherry"), box.getSelectedItems());
            assertEquals("apple", box.getSelectedItem());
            assertEquals(List.of("banana"), popupList().getItems());
            assertTrue(box.isShowing());
        });
    }

    @Test
    public void selectAllAddsOnlyTheRowsTheSearchShows() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "apricot", "banana", "cherry");
            box.setSelectionMode(SelectionMode.MULTIPLE);
            box.setSelectAllButtonVisible(true);
            box.getSelectionModel().select(3);
            box.show();
            box.setSearchText("ap");

            PopupControl popup = findPopup();
            assertNotNull(popup);
            popup.getScene().getRoot().applyCss();
            Button selectAll = (Button) popup.getScene().getRoot().lookup(".select-all-button");
            assertNotNull(selectAll);
            selectAll.fire();

            assertEquals(List.of(0, 1, 3), box.getSelectionModel().getSelectedIndices().stream().sorted().toList(),
                    "the visible matches are added and the earlier pick is kept; hidden banana is not picked");
        });
    }

    @Test
    public void itemEditsKeepThePopupListInSync() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("d", "b", "a");
            box.show();
            RXListView<?> list = popupList();
            assertNotNull(list);
            ObservableList<String> items = box.getItems();

            items.add("c");
            items.remove("b");
            items.set(0, "e");
            FXCollections.sort(items);
            assertEquals(List.of("a", "c", "e"), List.copyOf(list.getItems()));

            items.addAll(1, List.of("x", "y"));
            items.remove(0, 2);
            assertEquals(List.copyOf(items), List.copyOf(list.getItems()));

            items.setAll("z");
            assertEquals(List.of("z"), List.copyOf(list.getItems()));
        });
    }

    @Test
    public void addingOneItemReachesThePopupListAsOneAddition() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            box.show();
            RXListView<?> list = popupList();
            assertNotNull(list);
            List<String> changes = new ArrayList<>();
            list.getItems().addListener((ListChangeListener<Object>) change -> {
                while (change.next()) {
                    changes.add("removed=" + change.getRemovedSize() + " added=" + change.getAddedSize());
                }
            });

            box.getItems().add("d");

            assertEquals(List.of("removed=0 added=1"), changes,
                    "a single add must not be mirrored as a whole-list replacement");
        });
    }

    @Test
    public void changingTheConverterRefiltersTheList() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana");
            box.show();
            box.setSearchText("fruit-b");
            RXListView<?> list = popupList();
            assertNotNull(list);
            assertEquals(0, list.getItems().size(), "precondition: nothing matches the raw text");

            box.setConverter(new StringConverter<>() {
                @Override
                public String toString(String item) {
                    return item == null ? "" : "fruit-" + item;
                }

                @Override
                public String fromString(String text) {
                    return text;
                }
            });

            assertEquals(List.of("banana"), List.copyOf(list.getItems()),
                    "the default filter matches the text the converter produces");
        });
    }

    @Test
    public void defaultFilterIgnoresTheDefaultLocale() throws InterruptedException {
        Locale original = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            runOnFx(() -> {
                RXSelectBox<String> box = newShownBox("ITEM", "OTHER");
                box.show();
                box.setSearchText("item");
                RXListView<?> list = popupList();
                assertNotNull(list);
                assertEquals(List.of("ITEM"), List.copyOf(list.getItems()),
                        "case folding must not depend on the default locale (Turkish dotless i)");
            });
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void settingASectionKeyFactoryResizesTheOpenPopup() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a1", "a2", "b1");
            box.show();
            RXListView<?> list = popupList();
            assertNotNull(list);
            double before = list.getHeight();

            box.setSectionKeyFactory(item -> item.substring(0, 1));

            assertTrue(popupList().getHeight() > before,
                    "section headers add height, so the open popup must grow to fit them");
        });
    }

    /**
     * A color set in code on a control inside the popup is kept.
     *
     * @throws InterruptedException if the FX wait is interrupted
     */
    @Test
    public void codeSetColorInsideThePopupIsKept() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            box.setClearButtonVisible(true);
            box.show();

            PopupControl popup = findPopup();
            assertNotNull(popup, "popup should be showing");
            Parent root = popup.getScene().getRoot();
            root.applyCss();
            root.layout();

            RXButton clear = (RXButton) root.lookup(".clear-button");
            assertNotNull(clear, "clear button should exist in the popup");
            clear.setRippleFill(Color.RED);
            root.applyCss();

            assertEquals(Color.RED, clear.getRippleFill(),
                    "a ripple fill set in code must survive the popup's own stylesheet");
        });
    }

    // ==================== Helpers ====================

    @Test
    public void firstOpenSizesTheListForItsPadding() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            box.show();
            RXListView<?> list = popupList();
            assertNotNull(list, "popup list should exist");
            double padding = list.snappedTopInset() + list.snappedBottomInset();
            assertTrue(padding > 0.0, "precondition: the stylesheet pads the popup list");
            assertEquals(3 * list.getFixedCellSize() + padding, list.getHeight(), 1e-6,
                    "the first open counts the list's CSS padding, so three rows need no scroll bar");
        });
    }

    @Test
    public void popupListFollowsARowHeightSetInCss() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b", "c");
            addStylesheet(box, ".rx-select-box-popup .rx-list-view { -fx-fixed-cell-size: 40; }");
            for (int open = 0; open < 2; open++) {
                box.show();
                RXListView<?> list = popupList();
                assertEquals(40.0, list.getFixedCellSize(), "precondition: the stylesheet row height applies");
                assertEquals(3 * 40.0 + list.snappedTopInset() + list.snappedBottomInset(), list.getHeight(), 1e-6,
                        "open " + open + " sizes the list for three 40px rows");
                box.hide();
            }
        });
    }

    @Test
    public void popupListKeepsAHeightSetInCssWhileFiltering() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("apple", "banana", "cherry");
            addStylesheet(box, ".rx-select-box-popup .rx-list-view { -fx-pref-height: 150; }");
            box.show();
            assertEquals(150.0, popupList().getHeight(), 1e-6, "the stylesheet height applies on open");
            box.setSearchText("an");
            assertEquals(150.0, popupList().getHeight(), 1e-6, "filtering does not override the stylesheet height");
        });
    }

    @Test
    public void sectionHeadersCountAsVisibleRows() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a1", "a2", "a3", "b1", "b2");
            box.setVisibleRowCount(3);
            box.setSectionKeyFactory(item -> item.substring(0, 1));
            box.show();
            RXListView<?> list = popupList();
            assertEquals(list.getSectionHeaderHeight() + 2 * list.getFixedCellSize()
                            + list.snappedTopInset() + list.snappedBottomInset(), list.getHeight(), 1e-6,
                    "three rows are the 'a' header and two items, not three items plus their header");
        });
    }

    @Test
    public void displayKeepsTheDefaultCursorAsTheNativeComboBoxDoes() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("a", "b");
            Node display = box.lookup(".display");
            assertNull(display.getCursor(), "an editable box sets no cursor");
            box.setReadOnly(true);
            box.applyCss();
            assertNull(display.getCursor(), "a read-only box sets no cursor");
        });
    }

    // The popup takes max(trigger width, content's preferred width). The list and the search
    // field must not ask for more than the trigger; a header, footer or the action buttons
    // still may, so a wide footer widens the popup past a narrow trigger.
    @Test
    public void onlyTheFixedPartsOfThePopupWidenItPastTheTrigger() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("Java", "Kotlin");
            box.show();
            Region content = popupContent();
            assertTrue(content.prefWidth(-1) <= box.getWidth(),
                    "the list and the search field do not widen the popup: " + content.prefWidth(-1));

            Region footer = new Region();
            footer.setPrefSize(260.0, 30.0);
            box.setPopupFooter(footer);
            content = popupContent();
            assertEquals(260.0, content.prefWidth(-1), 0.5, "a footer wider than the trigger widens the popup");
        });
    }

    // A width that an author stylesheet gives the popup is kept, even beside a narrower trigger:
    // the list's own preferred width gives way only while CSS sets none.
    @Test
    public void aPopupWidthFromCssIsKept() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("Java", "Kotlin");
            box.setPrefWidth(100.0);
            addStylesheet(box, ".rx-select-box-popup .rx-list-view { -fx-pref-width: 500px; }");
            box.show();
            assertEquals(500.0, popupContent().prefWidth(-1), 0.5);
        });
    }

    // An empty list leaves a row, or the placeholder's own height when it needs more; a
    // placeholder whose text wraps is measured at the width the list gives it.
    @Test
    public void anEmptyListLeavesTheRoomItsPlaceholderNeeds() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("Java", "Kotlin");
            box.setSearchText("zzz");
            box.show();
            RXListView<?> list = popupList();
            double insets = list.snappedTopInset() + list.snappedBottomInset();
            assertEquals(list.getFixedCellSize(), list.prefHeight(-1) - insets, 0.5,
                    "without a placeholder the empty list keeps one row");

            Region tall = new Region();
            tall.setPrefSize(80.0, 120.0);
            box.setPlaceholder(tall);
            list = popupList();
            assertEquals(120.0, list.prefHeight(-1) - insets, 0.5, "a tall placeholder gets its height");

            RXPlaceholder wrapping = new RXPlaceholder("Nothing found");
            wrapping.setDescription("A description long enough to wrap onto several lines in a narrow popup.");
            box.setPlaceholder(wrapping);
            list = popupList();
            double contentWidth = list.getWidth() - list.snappedLeftInset() - list.snappedRightInset();
            assertTrue(wrapping.prefHeight(contentWidth) > wrapping.prefHeight(-1), "precondition: the text wraps");
            assertEquals(Orientation.HORIZONTAL, list.getContentBias(), "the list's height follows its width");
            assertEquals(wrapping.prefHeight(contentWidth), list.prefHeight(list.getWidth()) - insets, 0.5,
                    "a wrapping placeholder is measured at the list's width");
            // The popup window is sized at its content's preferred width, narrower than the
            // trigger; the list must not report a taller height there.
            double narrow = popupContent().prefWidth(-1);
            assertTrue(narrow < box.getWidth(), "precondition: the content asks for less than the trigger");
            assertEquals(list.prefHeight(list.getWidth()), list.prefHeight(narrow), 0.5,
                    "measured no narrower than the trigger");
        });
    }

    private RXSelectBox<String> newShownBox(String... items) {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList(items));
        stage = new Stage();
        stage.setScene(new Scene(new StackPane(box), 320, 220));
        stage.show();
        box.applyCss();
        box.layout();
        box.requestFocus();
        return box;
    }

    @Test
    public void aListStylesheetGivesThePopupListNoMarksOfItsOwn() throws InterruptedException {
        runOnFx(() -> {
            RXSelectBox<String> box = newShownBox("alpha", "beta", "gamma");
            box.setSelectionMode(SelectionMode.MULTIPLE);
            addStylesheet(box, ".rx-list-view { -rx-selection-visual-mode: checkbox; }");
            box.show();
            RXListView<?> list = popupList();
            assertNotNull(list);
            assertEquals(RXListView.SelectionVisualMode.ROW, list.getSelectionVisualMode());
            assertNull(list.lookup(".rx-list-cell > .selection-indicator > .check-box"),
                    "only the select box's own marks show");
        });
    }

    private static void addStylesheet(RXSelectBox<?> box, String css) {
        box.getScene().getStylesheets().add("data:text/css;base64,"
                + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8)));
        box.getScene().getRoot().applyCss();
    }

    private static TextInputControl popupSearchField() {
        PopupControl popup = findPopup();
        if (popup == null || popup.getScene() == null || popup.getScene().getRoot() == null) {
            return null;
        }
        popup.getScene().getRoot().applyCss();
        popup.getScene().getRoot().layout();
        return (TextInputControl) popup.getScene().getRoot().lookup(".popup-card > .container > .rx-text-field");
    }

    private static RXListView<?> popupList() {
        PopupControl popup = findPopup();
        if (popup == null || popup.getScene() == null || popup.getScene().getRoot() == null) {
            return null;
        }
        popup.getScene().getRoot().applyCss();
        popup.getScene().getRoot().layout();
        return (RXListView<?>) popup.getScene().getRoot().lookup(".rx-list-view");
    }

    private static Region popupContent() {
        PopupControl popup = findPopup();
        assertNotNull(popup, "the popup is not showing");
        popup.getScene().getRoot().applyCss();
        popup.getScene().getRoot().layout();
        return (Region) popup.getScene().getRoot().lookup(".popup-card > .container");
    }

    private static PopupControl findPopup() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl) {
                PopupControl popup = (PopupControl) window;
                if (popup.getStyleClass().contains("rx-select-box-popup")) {
                    return popup;
                }
            }
        }
        return null;
    }

    private static void fireClick(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
                MouseButton.PRIMARY, 1,
                false, false, false, false,
                true, false, false,
                false, false, true, null));
    }

    private static void fireKey(Node node, KeyCode code) {
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", code,
                false, false, false, false));
    }

    private static void runOnFx(Runnable action) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task did not complete");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError) {
            throw (AssertionError) t;
        }
        if (t != null) {
            throw new AssertionError("FX task failed", t);
        }
    }
}
