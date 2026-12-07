package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests {@link RXPagination} in a shown, focused window: where the keyboard focus goes when a
 * navigation button becomes disabled, when the page buttons are renumbered and when the display
 * mode changes, and that a page input commits its draft when it loses the focus.
 */
@Tag("ui")
public class RXPaginationUITest {

    private Stage stage;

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
        Platform.setImplicitExit(false);
    }

    @AfterEach
    public void closeStage() throws Exception {
        onFx(() -> {
            if (stage != null) {
                stage.close();
            }
            return null;
        });
    }

    // ==================== Navigation buttons ====================

    @Test
    public void theFocusMovesToTheOtherArrowBeforeOneIsDisabled() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.FULL);
        onFx(() -> {
            bar.getModel().setCurrentPageIndex(18);
            Button next = button(bar, ".next-button");
            next.requestFocus();
            next.fire();
            assertEquals(19, bar.getModel().getCurrentPageIndex());
            assertSame(button(bar, ".previous-button"), focusOwner(bar), "at the last page");

            bar.setDisplayMode(DisplayMode.COMPACT);
            bar.getModel().setCurrentPageIndex(1);
            Button previous = button(bar, ".previous-button");
            previous.requestFocus();
            previous.fire();
            assertSame(button(bar, ".next-button"), focusOwner(bar), "at the first page");
            return null;
        });
    }

    // ==================== Page buttons ====================

    @Test
    public void theFocusFollowsThePageNumberWhenTheButtonsAreRenumbered() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.FULL);
        onFx(() -> {
            bar.getModel().setCurrentPageIndex(9);
            Button eleven = pageButton(bar, "11");
            eleven.requestFocus();
            eleven.fire();
            Node owner = focusOwner(bar);
            assertEquals("11", ((Button) owner).getText());
            assertEquals(10, bar.getModel().getCurrentPageIndex());
            return null;
        });
    }

    @Test
    public void aPageChangeFromCodeLeavesTheFocusAlone() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.FULL);
        onFx(() -> {
            TextField outside = (TextField) bar.getScene().lookup("#outside");
            outside.requestFocus();
            bar.getModel().setCurrentPageIndex(19);
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            assertSame(outside, focusOwner(bar));
            return null;
        });
    }

    // ==================== Page inputs ====================

    @Test
    public void switchingTheModeWhileEditingDropsTheDraft() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.COMPACT_EDITABLE);
        onFx(() -> {
            bar.getModel().setCurrentPageIndex(1);
            TextField input = field(bar, ".page-editor");
            input.requestFocus();
            input.selectAll();
            input.replaceSelection("4");
            bar.setDisplayMode(DisplayMode.FULL);
            assertEquals(1, bar.getModel().getCurrentPageIndex(), "the released input does not commit");
            assertEquals("2", ((Button) focusOwner(bar)).getText(), "the focus goes to the current page");
            return null;
        });
    }

    // A view model that moves the focus when it switches data sets, listening before the bar is
    // bound to it: its listener runs before the skin hears of the new model.
    @Test
    public void aDraftIsNotCommittedToTheModelThatReplacesItsOwn() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.COMPACT_EDITABLE);
        onFx(() -> {
            RXPaginationModel old = bar.getModel();
            old.setCurrentPageIndex(2);
            RXPaginationModel other = new RXPaginationModel();
            other.setTotalItems(200);
            other.setCurrentPageIndex(2);
            ObjectProperty<RXPaginationModel> pages = new SimpleObjectProperty<>(old);
            Node outside = bar.getScene().lookup("#outside");
            pages.addListener(observable -> outside.requestFocus());
            bar.modelProperty().bind(pages);
            TextField input = field(bar, ".page-editor");
            input.requestFocus();
            input.selectAll();
            input.replaceSelection("7");

            pages.set(other);
            assertSame(outside, focusOwner(bar));
            assertEquals("old=2 new=2", "old=" + old.getCurrentPageIndex() + " new=" + other.getCurrentPageIndex());
            assertEquals("3", input.getText());
            return null;
        });
    }

    // An application that hands the focus back to its table after each action of the bar. A new
    // page size makes the selector fire one while the bar is brought up to date.
    @Test
    public void aDraftIsNotCommittedWhenTheSelectorUpdateMovesTheFocus() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.COMPACT_EDITABLE);
        onFx(() -> {
            bar.setPageSizeSelectorVisible(true);
            bar.setPageJumperVisible(true);
            bar.getScene().getRoot().applyCss();
            bar.getScene().getRoot().layout();
            Node outside = bar.getScene().lookup("#outside");
            bar.addEventHandler(ActionEvent.ACTION, event -> outside.requestFocus());
            RXPaginationModel first = bar.getModel();
            first.setCurrentPageIndex(2);
            RXPaginationModel second = new RXPaginationModel();
            second.setTotalItems(200);
            second.setPageSize(20);
            second.setCurrentPageIndex(2);

            TextField editor = field(bar, ".page-editor");
            editor.requestFocus();
            editor.selectAll();
            editor.replaceSelection("7");
            bar.setModel(second);
            assertSame(outside, focusOwner(bar));
            assertEquals(2, second.getCurrentPageIndex(), "the editor's draft is not committed to the new model");
            assertEquals("3", editor.getText());

            TextField jumper = field(bar, ".page-jumper");
            jumper.requestFocus();
            jumper.replaceSelection("7");
            bar.setModel(first);
            assertSame(outside, focusOwner(bar));
            assertEquals(2, first.getCurrentPageIndex(), "the jumper's draft is not committed to the new model");
            assertEquals("", jumper.getText());

            // On the same model: a page size from code moves the page, which replaces the draft.
            jumper.requestFocus();
            jumper.replaceSelection("7");
            first.setPageSize(20);
            assertEquals(1, first.getCurrentPageIndex(), "the jumper's draft is replaced, not committed");
            assertEquals("", jumper.getText());
            return null;
        });
    }

    // Two bars on one model; the application hands the focus back to its table after each action
    // of the top bar. A new page size makes the top bar's selector fire one before the bottom bar
    // has caught up with the page the model moved to.
    @Test
    public void anInputDoesNotCommitAPageTheOtherBarHasMovedOn() throws Exception {
        RXPagination top = showFocused(200, DisplayMode.FULL);
        onFx(() -> {
            RXPagination bottom = new RXPagination(top.getModel());
            bottom.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            bottom.setPageJumperVisible(true);
            top.setPageSizeSelectorVisible(true);
            ((VBox) top.getParent()).getChildren().add(bottom);
            top.getScene().getRoot().applyCss();
            top.getScene().getRoot().layout();
            RXPaginationModel model = top.getModel();
            Node outside = top.getScene().lookup("#outside");
            top.addEventHandler(ActionEvent.ACTION, event -> outside.requestFocus());
            TextField editor = field(bottom, ".page-editor");
            TextField jumper = field(bottom, ".page-jumper");

            // Page 3 of 10 a page starts at item 21, which is on page 2 of 20 a page.
            model.setCurrentPageIndex(2);
            editor.requestFocus();
            model.setPageSize(20);
            assertSame(outside, focusOwner(top));
            assertEquals(1, model.getCurrentPageIndex(), "an untouched input does not write its old page back");

            model.setPageSize(10);
            model.setCurrentPageIndex(2);
            editor.requestFocus();
            editor.selectAll();
            editor.replaceSelection("7");
            model.setPageSize(20);
            assertEquals(1, model.getCurrentPageIndex(), "the editor's draft is replaced, not committed");
            assertEquals("2", editor.getText());

            model.setPageSize(10);
            model.setCurrentPageIndex(2);
            jumper.requestFocus();
            jumper.replaceSelection("7");
            model.setPageSize(20);
            assertEquals(1, model.getCurrentPageIndex(), "the jumper's draft is replaced, not committed");
            assertEquals("", jumper.getText());
            return null;
        });
    }

    // An application that hands the focus back to its table whenever the page changes, listening
    // to the model before the bar does; a shortcut pages while the focus is in the page input.
    @Test
    public void anInputDoesNotUndoAPageChangeThatMovesTheFocus() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.COMPACT_EDITABLE);
        onFx(() -> {
            RXPaginationModel model = new RXPaginationModel();
            model.setTotalItems(200);
            model.setCurrentPageIndex(2);
            Node outside = bar.getScene().lookup("#outside");
            model.snapshotProperty().addListener(observable -> outside.requestFocus());
            bar.setModel(model);
            TextField editor = field(bar, ".page-editor");
            editor.requestFocus();

            model.previous();
            assertSame(outside, focusOwner(bar));
            assertEquals(1, model.getCurrentPageIndex(), "the input does not write its old page back");
            assertEquals("2", editor.getText());
            return null;
        });
    }

    // The press moves the focus, which commits 4; the release then goes on from there.
    @Test
    public void pressingNextWithADraftCommitsItFirst() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.COMPACT_EDITABLE);
        onFx(() -> {
            bar.getModel().setCurrentPageIndex(1);
            List<Number> changes = new ArrayList<>();
            bar.getModel().currentPageIndexProperty().addListener((observable, was, is) -> changes.add(is));
            TextField input = field(bar, ".page-editor");
            input.requestFocus();
            input.selectAll();
            input.replaceSelection("4");
            Button next = button(bar, ".next-button");
            press(next);
            release(next);
            assertEquals(List.of(3, 4), changes);
            return null;
        });
    }

    @Test
    public void pressingAPageButtonWithADraftEndsOnThePressedPage() throws Exception {
        RXPagination bar = showFocused(200, DisplayMode.FULL);
        onFx(() -> {
            bar.setPageJumperVisible(true);
            bar.getScene().getRoot().applyCss();
            bar.getScene().getRoot().layout();
            List<Number> changes = new ArrayList<>();
            bar.getModel().currentPageIndexProperty().addListener((observable, was, is) -> changes.add(is));
            TextField input = field(bar, ".page-jumper");
            input.requestFocus();
            input.replaceSelection("7");
            Button three = pageButton(bar, "3");
            press(three);
            release(three);
            assertEquals(List.of(6, 2), changes);
            return null;
        });
    }

    // ==================== Helpers ====================

    /** Shows a bar above a text field in a focused window; skips the test if the window gets no focus. */
    private RXPagination showFocused(int totalItems, DisplayMode mode) throws Exception {
        RXPagination bar = onFx(() -> {
            RXPagination created = new RXPagination();
            created.getModel().setTotalItems(totalItems);
            created.setDisplayMode(mode);
            TextField outside = new TextField();
            outside.setId("outside");
            VBox root = new VBox(8, created, outside);
            root.setStyle("-fx-font-size: 12px;");
            stage = new Stage();
            stage.setScene(new Scene(root, 900, 160));
            stage.show();
            stage.requestFocus();
            return created;
        });
        long deadline = System.currentTimeMillis() + 3000;
        while (!onFx(() -> stage.isFocused()) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        // Node.focused needs a focused window, which a test run cannot always get.
        assumeTrue(onFx(() -> stage.isFocused()), "the test window did not receive focus");
        return bar;
    }

    private static Node focusOwner(RXPagination bar) {
        return bar.getScene().getFocusOwner();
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

    private static TextField field(RXPagination bar, String part) {
        return (TextField) bar.lookup(part + " > .page-field");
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

    private static <T> T onFx(Callable<T> task) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                result.set(task.call());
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
        return result.get();
    }
}
