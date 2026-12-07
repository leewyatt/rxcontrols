package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.skins.RXPaginationSkin;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXPaginationSkin} without a shown window: the parts each display mode builds and
 * releases, navigation, skin replacement, texts, and the page inputs (filtering, commit, Escape).
 * Tests that need the keyboard focus are in {@code RXPaginationUITest}.
 */
public class RXPaginationSkinTest {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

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

    // ==================== Parts ====================

    @Test
    public void fullModeShowsPagesBetweenTheArrows() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            assertEquals(List.of("previous-button", "pages", "next-button"), parts(bar));
            assertEquals("[1] 2 3 4 5 … 10", pages(bar));
            assertTrue(button(bar, ".previous-button").isDisabled());
            assertFalse(button(bar, ".next-button").isDisabled());

            bar.getModel().setCurrentPageIndex(4);
            assertEquals("1 … 4 [5] 6 … 10", pages(bar));
            assertFalse(button(bar, ".previous-button").isDisabled());
            bar.getModel().setCurrentPageIndex(9);
            assertEquals("1 … 6 7 8 9 [10]", pages(bar));
            assertTrue(button(bar, ".next-button").isDisabled());

            bar.setSiblingCount(2);
            bar.setBoundaryCount(2);
            bar.getModel().setTotalItems(200);
            assertEquals("1 2 … 8 9 [10] 11 12 … 19 20", pages(bar));
        });
    }

    @Test
    public void everyPartTakesItsPlace() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setTotalVisible(true);
            bar.setPageSizeSelectorVisible(true);
            bar.setPageJumperVisible(true);
            relayout(bar);
            assertEquals(List.of("total", "previous-button", "pages", "next-button", "page-size-selector",
                    "page-jumper"), parts(bar));
            Label total = (Label) bar.lookup(".total");
            assertEquals("Total 100 items", total.getText());
            bar.setTotalTextFactory(range -> range.from() + "-" + range.to() + " of " + range.total());
            bar.getModel().setCurrentPageIndex(9);
            assertEquals("91-100 of 100", total.getText());
            bar.getModel().setTotalItems(0);
            assertEquals("0-0 of 0", total.getText());
            bar.setTotalTextFactory(null);
            assertEquals("Total 0 items", total.getText());
        });
    }

    @Test
    public void compactModesShowThePageAndTheCount() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.getModel().setCurrentPageIndex(1);
            bar.setDisplayMode(DisplayMode.COMPACT);
            relayout(bar);
            assertEquals(List.of("previous-button", "page-info", "next-button"), parts(bar));
            Label info = (Label) bar.lookup(".page-info");
            assertEquals("2 / 10", info.getText());
            assertEquals("Page 2 of 10", info.getAccessibleText());
            bar.setPageTextFactory(page -> "Seite " + page);
            assertEquals("Seite 2 / 10", info.getAccessibleText(),
                    "the application's page text is not wrapped in a translated sentence");
            bar.setPageTextFactory(null);
            assertEquals("Page 2 of 10", info.getAccessibleText(), "null is the default factory");

            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            relayout(bar);
            assertEquals(List.of("previous-button", "page-editor", "next-button"), parts(bar));
            assertEquals("2", field(bar, ".page-editor").getText());
            assertEquals("/ 10", ((Label) bar.lookup(".page-editor > .page-count")).getText());
            bar.getModel().setTotalItems(35);
            assertEquals("/ 4", ((Label) bar.lookup(".page-editor > .page-count")).getText());
        });
    }

    @Test
    public void partsThatAreNotShownAreReleased() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setTotalVisible(true);
            relayout(bar);
            Node pagesView = bar.lookup(".pages");
            Label total = (Label) bar.lookup(".total");
            String pagesBefore = pages(bar);

            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            bar.setTotalVisible(false);
            relayout(bar);
            assertNull(pagesView.getScene());
            assertNull(total.getScene());
            bar.setSiblingCount(3);
            bar.setTotalTextFactory(range -> "changed");
            assertEquals(pagesBefore, describe((HBox) pagesView), "a released page view no longer listens");
            assertEquals("Total 100 items", total.getText(), "a released total no longer listens");

            TextField editorField = field(bar, ".page-editor");
            bar.setDisplayMode(DisplayMode.FULL);
            relayout(bar);
            assertNull(editorField.getScene());
            bar.getModel().setCurrentPageIndex(5);
            assertEquals("1", editorField.getText(), "a released input no longer follows the page");
            assertNotSame(pagesView, bar.lookup(".pages"), "a part shown again is built anew");
            assertEquals("1 2 3 4 5 [6] 7 8 9 10", pages(bar), "with the sibling count set meanwhile");
        });
    }

    // ==================== Size ====================

    // An HBox gives a bar its preferred width; without the padding in it, the parts got less
    // than they need.
    @Test
    public void thePreferredSizeIncludesThePadding() throws Exception {
        runOnFx(() -> {
            RXPagination bar = new RXPagination();
            bar.getModel().setTotalItems(100);
            bar.setTotalVisible(true);
            bar.setPadding(new Insets(5.0, 20.0, 7.0, 10.0));
            HBox root = new HBox(bar);
            root.setStyle("-fx-font-size: 12px;");
            new Scene(root, 900, 200);
            root.applyCss();
            root.layout();
            Region container = (Region) bar.lookup(".container");
            assertEquals(container.prefWidth(-1) + 30.0, bar.prefWidth(-1), 0.01);
            assertEquals(container.prefHeight(-1) + 12.0, bar.prefHeight(-1), 0.01);
            assertEquals(container.prefWidth(-1), container.getWidth(), 0.01, "the parts get their width");
            assertEquals(10.0, container.getLayoutX(), 0.01);
        });
    }

    // ==================== Navigation ====================

    @Test
    public void buttonsNavigate() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            pageButton(bar, "4").fire();
            assertEquals(3, bar.getModel().getCurrentPageIndex());
            button(bar, ".next-button").fire();
            assertEquals(4, bar.getModel().getCurrentPageIndex());
            button(bar, ".previous-button").fire();
            button(bar, ".previous-button").fire();
            assertEquals(2, bar.getModel().getCurrentPageIndex());
            assertEquals("1 2 [3] 4 5 … 10", pages(bar));
        });
    }

    @Test
    public void accessibleNamesComeFromTheTexts() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            Button current = pageButton(bar, "1");
            Button other = pageButton(bar, "2");
            assertEquals("Page 1", current.getAccessibleText());
            assertEquals("current page", current.getAccessibleRoleDescription());
            assertNull(other.getAccessibleRoleDescription());
            bar.setPageTextFactory(page -> "第 " + page + " 页");
            assertEquals("第 2 页", other.getAccessibleText());
            bar.setPageTextFactory(null);
            assertEquals("Page 2", other.getAccessibleText());

            Button previous = button(bar, ".previous-button");
            assertEquals("Previous page", previous.getAccessibleText());
            bar.setPreviousButtonText("上一页");
            assertEquals("上一页", previous.getAccessibleText());
            bar.setPreviousButtonText("");
            assertEquals("Previous page", previous.getAccessibleText(), "an empty name uses the default");
            bar.setNextButtonText(null);
            assertEquals("Next page", button(bar, ".next-button").getAccessibleText());

            bar.setPageJumperVisible(true);
            relayout(bar);
            TextField jumperField = field(bar, ".page-jumper");
            assertEquals("Page", jumperField.getAccessibleText());
            bar.setPageFieldAccessibleText("页码");
            assertEquals("页码", jumperField.getAccessibleText());
            bar.setPageFieldAccessibleText("");
            assertEquals("Page", jumperField.getAccessibleText());
        });
    }

    @Test
    public void thePlaceholderPlacesTheJumperInput() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setPageJumperVisible(true);
            relayout(bar);
            HBox jumper = (HBox) bar.lookup(".page-jumper");
            assertEquals("[Go to] field", jumperParts(jumper));
            bar.setPageJumperText("跳至 {0} 页");
            assertEquals("[跳至] field [页]", jumperParts(jumper));
            bar.setPageJumperText("{0} ページへ移動");
            assertEquals("field [ページへ移動]", jumperParts(jumper));
            bar.setPageJumperText("Page");
            assertEquals("[Page] field", jumperParts(jumper));
            bar.setPageJumperText("");
            assertEquals("field", jumperParts(jumper));
            bar.setPageJumperText(null);
            assertEquals("[Go to] field", jumperParts(jumper));
        });
    }

    // A press can commit a draft and renumber the buttons before the pressed one fires.
    @Test
    public void aPressedPageButtonGoesToThePageItShowedWhenPressed() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            Button three = pageButton(bar, "3");
            press(three);
            bar.getModel().setCurrentPageIndex(9);
            assertNotEquals("3", three.getText());
            release(three);
            assertEquals(2, bar.getModel().getCurrentPageIndex());

            Button four = pageButton(bar, "4");
            press(four);
            releaseOutside(four);
            bar.getModel().setCurrentPageIndex(9);
            String shown = four.getText();
            assertNotEquals("4", shown);
            four.fire();
            assertEquals(Integer.parseInt(shown) - 1, bar.getModel().getCurrentPageIndex(), "an abandoned press is forgotten");
        });
    }

    @Test
    public void theFocusStaysOnItsPageWhenTheButtonsAreRenumbered() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.getModel().setCurrentPageIndex(2);
            pageButton(bar, "5").requestFocus();
            assertEquals("5", focusedText(bar));

            bar.getModel().setTotalItems(300);
            assertEquals("5", focusedText(bar), "a new count keeps the focus on its page");

            pageButton(bar, "5").fire();
            assertEquals("5", focusedText(bar), "the focus follows the page it chose");

            bar.getModel().setTotalItems(30);
            assertEquals("3", focusedText(bar), "a page that is gone passes the focus to the current page");
        });
    }

    // ==================== Skin replacement ====================

    @Test
    public void aReplacedSkinLeavesNothingBehind() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            Button oldNext = button(bar, ".next-button");
            bar.setSkin(new SkinBase<>(bar) {
            });
            assertTrue(bar.getChildrenUnmodifiable().isEmpty());
            bar.setSkin(new RXPaginationSkin(bar));
            relayout(bar);
            assertEquals(1, bar.getChildrenUnmodifiable().size());

            List<Number> changes = new ArrayList<>();
            bar.getModel().currentPageIndexProperty().addListener((observable, was, is) -> changes.add(is));
            button(bar, ".next-button").fire();
            assertEquals(List.of(1), changes, "one press navigates once");
            oldNext.fire();
            assertEquals(List.of(1), changes, "the old skin's buttons are disconnected");
            assertEquals("1 [2] 3 4 5 … 10", pages(bar));

            new RXPaginationSkin(bar);
            bar.getModel().setCurrentPageIndex(3);
            relayout(bar);
            assertEquals(1, bar.getChildrenUnmodifiable().size(), "a skin that is not installed adds nothing");
        });
    }

    // A model can be shared and kept longer than a bar, for example to remember the page.
    @Test
    public void aLongLivedModelDoesNotKeepTheBar() throws Exception {
        RXPaginationModel model = new RXPaginationModel();
        List<WeakReference<Object>> dropped = new ArrayList<>();
        runOnFx(() -> {
            RXPagination bar = new RXPagination(model);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            bar.setPageJumperVisible(true);
            model.setTotalItems(100);
            StackPane root = new StackPane(bar);
            new Scene(root);
            root.applyCss();
            root.layout();
            dropped.add(new WeakReference<>(bar));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "the model does not keep the bar");
        runOnFx(() -> model.setCurrentPageIndex(3));
        assertEquals(3, model.getCurrentPageIndex());
    }

    // ==================== Model ====================

    @Test
    public void anotherModelIsShownAndTheOldOneIsLeft() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setTotalVisible(true);
            relayout(bar);
            RXPaginationModel old = bar.getModel();
            old.setCurrentPageIndex(4);

            RXPaginationModel other = new RXPaginationModel();
            other.setTotalItems(300);
            other.setCurrentPageIndex(9);
            bar.setModel(other);
            relayout(bar);
            assertEquals("1 … 9 [10] 11 … 30", pages(bar));
            assertEquals("Total 300 items", ((Label) bar.lookup(".total")).getText());

            int[] refreshes = {0};
            bar.setTotalTextFactory(range -> {
                refreshes[0]++;
                return "Total " + range.total();
            });
            refreshes[0] = 0;
            old.setCurrentPageIndex(1);
            old.setTotalItems(20);
            relayout(bar);
            assertEquals(0, refreshes[0], "the bar no longer listens to the old model");
            assertEquals("1 … 9 [10] 11 … 30", pages(bar));
            assertEquals("Total 300", ((Label) bar.lookup(".total")).getText());

            button(bar, ".next-button").fire();
            assertEquals(10, other.getCurrentPageIndex());
            assertEquals(1, old.getCurrentPageIndex());
        });
    }

    @Test
    public void anotherModelDiscardsADraftEvenOnTheSamePage() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            bar.setPageJumperVisible(true);
            relayout(bar);
            RXPaginationModel old = bar.getModel();
            old.setCurrentPageIndex(2);
            TextField editor = field(bar, ".page-editor");
            TextField jumper = field(bar, ".page-jumper");
            type(editor, "7");
            type(jumper, "5");

            RXPaginationModel other = new RXPaginationModel();
            other.setTotalItems(200);
            other.setCurrentPageIndex(2);
            bar.setModel(other);
            assertEquals("3", editor.getText());
            assertEquals("", jumper.getText());

            other.setCurrentPageIndex(5);
            assertEquals("6", editor.getText(), "the input follows the new model");
            old.setCurrentPageIndex(8);
            assertEquals("6", editor.getText(), "and not the old one");
            type(editor, "12");
            key(editor, KeyCode.ENTER);
            assertEquals(11, other.getCurrentPageIndex());
            assertEquals(8, old.getCurrentPageIndex());
        });
    }

    // A model bound to page state that recomputes when any of the state changes.
    @Test
    public void aBindingThatGivesTheSameModelAgainKeepsTheDraft() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            relayout(bar);
            RXPaginationModel model = bar.getModel();
            model.setCurrentPageIndex(2);
            SimpleBooleanProperty loading = new SimpleBooleanProperty();
            bar.modelProperty().bind(Bindings.createObjectBinding(() -> model, loading));
            TextField editor = field(bar, ".page-editor");
            type(editor, "7");

            loading.set(true);
            assertSame(model, bar.getModel());
            assertEquals("7", editor.getText());
            key(editor, KeyCode.ENTER);
            assertEquals(6, model.getCurrentPageIndex());
        });
    }

    @Test
    public void aBarWithoutAModelShowsOneEmptyPageAndChangesNothing() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setTotalVisible(true);
            bar.setPageSizeSelectorVisible(true);
            bar.setPageJumperVisible(true);
            bar.getModel().setCurrentPageIndex(3);
            bar.setModel(null);
            relayout(bar);
            assertEquals("[1]", pages(bar));
            assertEquals("Total 0 items", ((Label) bar.lookup(".total")).getText());
            assertTrue(button(bar, ".previous-button").isDisabled());
            assertTrue(button(bar, ".next-button").isDisabled());

            pageButton(bar, "1").fire();
            button(bar, ".next-button").fireEvent(new ActionEvent());
            TextField jumper = field(bar, ".page-jumper");
            type(jumper, "5");
            key(jumper, KeyCode.ENTER);
            assertEquals("", jumper.getText());
            @SuppressWarnings("unchecked")
            ComboBox<Integer> selector = (ComboBox<Integer>) bar.lookup(".page-size-selector");
            selector.setValue(50);
            assertEquals(10, selector.getValue(), "the selector goes back to an empty model's size");

            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            relayout(bar);
            TextField editor = field(bar, ".page-editor");
            assertEquals("1", editor.getText());
            assertEquals("/ 1", ((Label) bar.lookup(".page-count")).getText());
            type(editor, "4");
            key(editor, KeyCode.ENTER);
            assertEquals("1", editor.getText());

            RXPaginationModel model = new RXPaginationModel();
            model.setTotalItems(100);
            bar.setModel(model);
            assertEquals("/ 10", ((Label) bar.lookup(".page-count")).getText());
            button(bar, ".next-button").fire();
            assertEquals(1, model.getCurrentPageIndex(), "a model set later works as usual");
        });
    }

    @Test
    public void aBarBuiltWithoutAModelGetsItsSkin() throws Exception {
        runOnFx(() -> {
            RXPagination bar = new RXPagination(null);
            bar.setDisplayMode(DisplayMode.COMPACT);
            new Scene(new StackPane(bar));
            relayout(bar);
            assertEquals("1 / 1", ((Label) bar.lookup(".page-info")).getText());
        });
    }

    // ==================== Page inputs ====================

    @Test
    public void pageInputsAcceptDecimalDigitsOnly() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(100);
            bar.setPageJumperVisible(true);
            relayout(bar);
            TextField input = field(bar, ".page-jumper");
            input.replaceSelection("４２");
            assertEquals("42", input.getText(), "full-width digits become ASCII");
            input.replaceSelection("1a");
            assertEquals("42", input.getText(), "a paste with a letter is rejected whole");
            input.clear();
            input.replaceSelection(" 7 ");
            assertEquals("7", input.getText());
            input.replaceSelection("٣");
            assertEquals("73", input.getText(), "other Unicode decimal digits too");
            input.clear();
            input.replaceSelection("123456789");
            input.replaceSelection("0");
            assertEquals("123456789", input.getText(), "at most nine digits");
            input.replaceText(0, 9, "1234567890123");
            assertEquals("123456789", input.getText());
        });
    }

    @Test
    public void enterCommitsTheDraftAndIsConsumed() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            relayout(bar);
            List<KeyCode> bubbled = new ArrayList<>();
            bar.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> bubbled.add(event.getCode()));
            List<Number> changes = new ArrayList<>();
            bar.getModel().currentPageIndexProperty().addListener((observable, was, is) -> changes.add(is));
            TextField input = field(bar, ".page-editor");

            type(input, "4");
            assertEquals(List.of(), changes, "typing does not navigate");
            key(input, KeyCode.ENTER);
            assertEquals(List.of(3), changes);
            assertEquals("4", input.getText());
            assertEquals(List.of(), bubbled, "Enter is consumed");

            type(input, "999");
            key(input, KeyCode.ENTER);
            assertEquals(19, bar.getModel().getCurrentPageIndex(), "a number past the end goes to the last page");
            type(input, "0");
            key(input, KeyCode.ENTER);
            assertEquals(0, bar.getModel().getCurrentPageIndex(), "0 goes to the first page");

            changes.clear();
            type(input, "");
            key(input, KeyCode.ENTER);
            assertEquals("1", input.getText(), "an empty draft is dropped");
            type(input, "1");
            key(input, KeyCode.ENTER);
            assertEquals(List.of(), changes, "neither navigates");
        });
    }

    @Test
    public void escapeIsTakenOnlyToDropADraft() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            relayout(bar);
            List<KeyCode> bubbled = new ArrayList<>();
            bar.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> bubbled.add(event.getCode()));
            TextField input = field(bar, ".page-editor");

            type(input, "7");
            key(input, KeyCode.ESCAPE);
            assertEquals("1", input.getText());
            assertEquals(List.of(), bubbled, "Escape that drops a draft is consumed");
            key(input, KeyCode.ESCAPE);
            assertEquals(List.of(KeyCode.ESCAPE), bubbled, "otherwise it reaches an enclosing dialog");
            assertEquals(0, bar.getModel().getCurrentPageIndex());
        });
    }

    @Test
    public void aDraftFollowsPageChangesButNotCountChanges() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            bar.setPageJumperVisible(true);
            relayout(bar);
            TextField editor = field(bar, ".page-editor");
            TextField jumper = field(bar, ".page-jumper");

            type(editor, "4");
            type(jumper, "8");
            bar.getModel().setCurrentPageIndex(2);
            assertEquals("3", editor.getText(), "a page change from elsewhere replaces the draft");
            assertEquals("", jumper.getText());

            type(editor, "15");
            bar.getModel().setTotalItems(100);
            assertEquals("15", editor.getText(), "a smaller page count keeps the draft");
            key(editor, KeyCode.ENTER);
            assertEquals(9, bar.getModel().getCurrentPageIndex());

            type(jumper, "2");
            key(jumper, KeyCode.ENTER);
            assertEquals(1, bar.getModel().getCurrentPageIndex());
            assertEquals("", jumper.getText(), "the jumper is emptied after it commits");
            assertEquals("2", editor.getText());
        });
    }

    // ==================== Page size ====================

    @Test
    public void theSelectorShowsAndWritesThePageSize() throws Exception {
        runOnFx(() -> {
            RXPagination bar = bar(200);
            bar.setPageSizeSelectorVisible(true);
            relayout(bar);
            @SuppressWarnings("unchecked")
            ComboBox<Integer> selector = (ComboBox<Integer>) bar.lookup(".page-size-selector");
            assertEquals(10, selector.getValue());
            assertEquals(List.of(10, 20, 50, 100), selector.getItems());

            selector.setValue(50);
            assertEquals(50, bar.getModel().getPageSize());
            bar.getModel().setPageSize(30);
            assertEquals(30, selector.getValue(), "a size that is not an option is still shown");
            assertEquals(List.of(10, 20, 50, 100), bar.getPageSizeOptions(), "and not added to the options");

            SimpleIntegerProperty size = new SimpleIntegerProperty(20);
            bar.getModel().pageSizeProperty().bind(size);
            assertEquals(20, selector.getValue());
            selector.setValue(100);
            assertEquals(20, bar.getModel().getPageSize(), "a bound page size is not written");
            assertEquals(20, selector.getValue(), "and the selector goes back to it");
            bar.getModel().pageSizeProperty().unbind();

            bar.setPageSizeTextFactory(value -> value + " 条/页");
            relayout(bar);
            assertEquals("20 条/页", selector.getButtonCell().getText());
            assertEquals("50 条/页", selector.getConverter().toString(50));
        });
    }

    // ==================== Helpers ====================

    private static RXPagination bar(int totalItems) {
        RXPagination bar = new RXPagination();
        bar.getModel().setTotalItems(totalItems);
        StackPane root = new StackPane(bar);
        root.setStyle("-fx-font-size: 12px;");
        new Scene(root, 900, 120);
        relayout(bar);
        return bar;
    }

    private static void relayout(RXPagination bar) {
        bar.getScene().getRoot().applyCss();
        bar.getScene().getRoot().layout();
    }

    /** The role class of each part of the bar, in order. */
    private static List<String> parts(RXPagination bar) {
        HBox container = (HBox) bar.lookup(".container");
        List<String> parts = new ArrayList<>();
        for (Node part : container.getChildren()) {
            List<String> classes = part.getStyleClass();
            parts.add(classes.get(classes.size() - 1));
        }
        return parts;
    }

    private static String pages(RXPagination bar) {
        return describe((HBox) bar.lookup(".pages"));
    }

    /** Renders the page view like {@code "1 … 4 [5] 6 … 10"}, with the current page in brackets. */
    private static String describe(HBox pages) {
        List<String> items = new ArrayList<>();
        for (Node item : pages.getChildren()) {
            if (item.getStyleClass().contains("gap")) {
                items.add("…");
            } else {
                Button button = (Button) item;
                boolean selected = button.getPseudoClassStates().contains(SELECTED);
                items.add(selected ? "[" + button.getText() + "]" : button.getText());
            }
        }
        return String.join(" ", items);
    }

    private static String jumperParts(HBox jumper) {
        List<String> parts = new ArrayList<>();
        for (Node part : jumper.getChildren()) {
            parts.add(part instanceof TextField ? "field" : "[" + ((Label) part).getText() + "]");
        }
        return String.join(" ", parts);
    }

    private static Button button(RXPagination bar, String selector) {
        return (Button) bar.lookup(selector);
    }

    private static Button pageButton(RXPagination bar, String text) {
        for (Node item : bar.lookup(".pages").lookupAll(".page-button")) {
            if (text.equals(((Button) item).getText())) {
                return (Button) item;
            }
        }
        throw new AssertionError("no page button " + text);
    }

    private static String focusedText(RXPagination bar) {
        Node owner = bar.getScene().getFocusOwner();
        return owner instanceof Button button ? button.getText() : String.valueOf(owner);
    }

    private static TextField field(RXPagination bar, String part) {
        TextField field = (TextField) bar.lookup(part + " > .page-field");
        assertNotNull(field, part + " field");
        return field;
    }

    /** Replaces the whole input as typing would, through the input's filter. */
    private static void type(TextField input, String text) {
        input.selectAll();
        input.replaceSelection(text);
    }

    private static void key(Node target, KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void press(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void release(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    /** Drags off the button and releases there, as a user who changes their mind. */
    private static void releaseOutside(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_EXITED, -5, -5, -5, -5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, false,
                new PickResult(target, -5, -5)));
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, -5, -5, -5, -5, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, false, false, false,
                new PickResult(target, -5, -5)));
    }

    private static void assertNotEquals(String unexpected, String actual) {
        assertFalse(unexpected.equals(actual), "expected anything but " + unexpected);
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
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
