package io.github.leewyatt.rxcontrols;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies where the Tab key stops: display-only controls are passed over, and a
 * control whose parts take the focus is no stop itself.
 */
public class TabStopsTest {

    private static final int MAX_STOPS = 40;

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Tab order ====================

    @Test
    void tabPassesOverDisplayOnlyControls() throws Exception {
        runFx(() -> {
            for (Control control : List.of(new RXDotPulse(), new RXBarSpinner(), new RXSkeleton(),
                    new RXDigit(5), new RXNumberFlow(5), new RXSegmentedStepIndicator(3))) {
                Page page = new Page(control);
                assertEquals(List.of(), page.stops(false), name(control));
                assertEquals(List.of(), page.stops(true), name(control));
            }
        });
    }

    @Test
    void tabStopsInsideAContainerAndNotOnIt() throws Exception {
        runFx(() -> {
            RXPagination pagination = new RXPagination();
            pagination.getModel().setTotalItems(50);
            RXDrawerPane drawerPane = new RXDrawerPane();
            drawerPane.setContent(new VBox(new TextField(), new Button("Save")));
            RXSpeedDial dial = new RXSpeedDial(new Region(), new RXSpeedDialAction("Copy", new Region()));

            assertStopsInside(new RXBreadcrumbBar<>("Home", "Docs", "API"), 2);
            assertStopsInside(new RXChipSet(new RXChip("a"), new RXChip("b")), 2);
            assertStopsInside(chipInput("a", "b"), 3);
            assertStopsInside(new RXChipInput<String>(), 1);
            assertStopsInside(new RXNumberSpinner(), 1);
            RXNumberSpinner buttonsOnly = new RXNumberSpinner();
            buttonsOnly.setEditable(false);
            assertStopsInside(buttonsOnly, 1);
            assertStopsInside(drawerPane, 2);
            assertStopsInside(dial, 1);

            // The pages 1 to 5 and next; the page size box and the jump field are off by default.
            assertStopsInside(pagination, 6);
        });
    }

    private static void assertStopsInside(Control control, int count) {
        Page page = new Page(control);
        List<Node> forward = page.stops(false);
        assertEquals(count, forward.size(), name(control) + ": " + forward);
        assertFalse(forward.isEmpty(), name(control));
        assertFalse(forward.contains(control), name(control) + " is no stop itself");
        List<Node> backward = page.stops(true);
        Collections.reverse(backward);
        assertEquals(forward, backward, name(control) + " has the same stops in both directions");
    }

    // ==================== Dialog ====================

    @Test
    void aModalDialogOpensOnAFieldAndNotOnTheIndicatorBeforeIt() throws Exception {
        runFx(() -> {
            TextField field = new TextField();
            Button owner = new Button("Open");
            Scene scene = new Scene(new RXOverlayPane(new VBox(owner)), 480.0, 360.0);
            openDialog(owner, new VBox(new RXBarSpinner(), field), true);
            assertSame(field, scene.getFocusOwner());
        });
    }

    @Test
    void theKeyboardCanCloseANonModalDialogThatShowsOnlyText() throws Exception {
        runFx(() -> {
            for (boolean shift : new boolean[] {false, true}) {
                Button owner = new Button("Open");
                Scene scene = new Scene(new RXOverlayPane(new VBox(owner)), 480.0, 360.0);
                RXDialog<ButtonType> dialog = openDialog(owner, new Label("Saved"), false);
                owner.requestFocus();

                press(scene, KeyCode.TAB, shift);
                assertTrue(scene.getFocusOwner().getStyleClass().contains("panel"),
                        "the card is the only stop of the dialog, not " + scene.getFocusOwner());
                press(scene, KeyCode.TAB, shift);
                assertSame(owner, scene.getFocusOwner(), "one stop is enough");

                press(scene, KeyCode.TAB, shift);
                press(scene, KeyCode.ESCAPE, false);
                assertFalse(dialog.isShowing());
            }
        });
    }

    private static RXDialog<ButtonType> openDialog(Button owner, Node content, boolean modal) {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setAnimated(false);
        dialog.setModal(modal);
        dialog.setContent(content);
        dialog.show(owner);
        layout(owner.getScene());
        return dialog;
    }

    // ==================== Focus requested from code ====================

    @Test
    void focusingAChipInputFocusesItsEditor() throws Exception {
        runFx(() -> {
            FocusableChipInput input = new FocusableChipInput();
            input.getChips().addAll("a", "b");
            Page page = new Page(input);
            input.requestFocus();
            assertSame(input.lookup(".editor"), page.scene.getFocusOwner());
        });
    }

    @Test
    void focusingAChipSetFocusesItsFirstUsableChip() throws Exception {
        runFx(() -> {
            RXChip disabled = new RXChip("a");
            disabled.setDisable(true);
            RXChip usable = new RXChip("b");
            FocusableChipSet set = new FocusableChipSet();
            set.getChips().addAll(disabled, usable, new RXChip("c"));
            Page page = new Page(set);
            set.requestFocus();
            assertSame(usable, page.scene.getFocusOwner());

            FocusableChipSet empty = new FocusableChipSet();
            Page emptyPage = new Page(empty);
            empty.requestFocus();
            assertSame(empty, emptyPage.scene.getFocusOwner(), "no chip to pass the focus to");
        });
    }

    @Test
    void focusingATransferViewFocusesTheFirstUsableControlOfItsSource() throws Exception {
        runFx(() -> {
            assertTransferFocus(".source .check-box", view -> view.load(List.of("a", "b"), List.of()));
            assertTransferFocus(".source .rx-text-field", view -> {
                // Nothing to mark, so select all is disabled.
            });
            assertTransferFocus(".source .rx-list-view", view -> {
                view.setSelectAllEnabled(false);
                view.setSearchable(false);
            });
        });
    }

    private static void assertTransferFocus(String selector, Consumer<FocusableTransferView> setup) {
        FocusableTransferView view = new FocusableTransferView();
        setup.accept(view);
        Page page = new Page(view);
        view.requestFocus();
        assertSame(view.lookup(selector), page.scene.getFocusOwner(), selector);
        assertSame(page.stops(false).get(0), view.lookup(selector), "the same control as Tab reaches first");
    }

    @Test
    void focusRequestedBeforeTheSkinExistsAlsoGoesInside() throws Exception {
        runFx(() -> {
            assertEarlyFocus(new FocusableChipInput(), ".editor");
            FocusableChipInput scrolling = new FocusableChipInput();
            scrolling.setMaxRows(2);
            assertEarlyFocus(scrolling, ".editor");
            assertEarlyFocus(new FocusableNumberSpinner(), ".editor");
            FocusableChipSet set = new FocusableChipSet();
            set.getChips().addAll(new RXChip("a"), new RXChip("b"));
            assertEarlyFocus(set, ".rx-chip");
            assertEarlyFocus(new FocusableTransferView(), ".source .rx-text-field");
        });
    }

    // What an application does that adds a field to a page and puts the user in it.
    private static void assertEarlyFocus(Control control, String selector) {
        Button before = new Button("before");
        VBox form = new VBox(before);
        Scene scene = new Scene(form, 900.0, 600.0);
        layout(scene);
        form.getChildren().add(control);
        control.requestFocus();
        assertSame(control, scene.getFocusOwner(), name(control) + " has no skin yet");
        layout(scene);
        assertSame(control.lookup(selector), scene.getFocusOwner(), name(control));
    }

    @Test
    void aControlThatWasNotFocusedLeavesTheFocusWhereItIs() throws Exception {
        runFx(() -> {
            for (Control control : List.of(chipInput("a"), new RXChipSet(new RXChip("a")),
                    new FocusableTransferView())) {
                Button before = new Button("before");
                Scene scene = new Scene(new VBox(before, control), 900.0, 600.0);
                before.requestFocus();
                layout(scene);
                assertSame(before, scene.getFocusOwner(), name(control));
            }
        });
    }

    // ==================== Helpers ====================

    // Node.focused needs a focused window, which a test run cannot always get, so these
    // make requestFocus() behave as it does in one.
    private static final class FocusableChipInput extends RXChipInput<String> {
        @Override
        public void requestFocus() {
            super.requestFocus();
            setFocused(true);
        }
    }

    private static final class FocusableNumberSpinner extends RXNumberSpinner {
        @Override
        public void requestFocus() {
            super.requestFocus();
            setFocused(true);
        }
    }

    private static final class FocusableChipSet extends RXChipSet {
        @Override
        public void requestFocus() {
            super.requestFocus();
            setFocused(true);
        }
    }

    private static final class FocusableTransferView extends RXTransferView<String, String> {
        private FocusableTransferView() {
            super(Function.identity());
        }

        @Override
        public void requestFocus() {
            super.requestFocus();
            setFocused(true);
        }
    }

    private static RXChipInput<String> chipInput(String... chips) {
        RXChipInput<String> input = new RXChipInput<>();
        input.getChips().addAll(chips);
        return input;
    }

    /** A control between two buttons. */
    private static final class Page {
        private final Button before = new Button("before");
        private final Button after = new Button("after");
        private final Scene scene;

        private Page(Control control) {
            scene = new Scene(new VBox(before, control, after), 900.0, 600.0);
            layout(scene);
        }

        /** The nodes Tab, or Shift+Tab, stops on between the two buttons. */
        private List<Node> stops(boolean shift) {
            Button from = shift ? after : before;
            Button to = shift ? before : after;
            from.requestFocus();
            List<Node> stops = new ArrayList<>();
            press(scene, KeyCode.TAB, shift);
            while (scene.getFocusOwner() != to) {
                stops.add(scene.getFocusOwner());
                assertTrue(stops.size() < MAX_STOPS, "Tab never leaves the control: " + stops);
                press(scene, KeyCode.TAB, shift);
            }
            return stops;
        }
    }

    private static void layout(Scene scene) {
        Parent root = scene.getRoot();
        root.resize(scene.getWidth(), scene.getHeight());
        root.applyCss();
        root.layout();
    }

    private static void press(Scene scene, KeyCode code, boolean shift) {
        Event.fireEvent(scene.getFocusOwner(), new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "",
                code, shift, false, false, false));
    }

    private static String name(Control control) {
        return control.getClass().getSimpleName();
    }
}
