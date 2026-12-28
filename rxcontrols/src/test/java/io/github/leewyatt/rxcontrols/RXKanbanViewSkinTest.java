package io.github.leewyatt.rxcontrols;

import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import io.github.leewyatt.rxcontrols.event.RXKanbanCardActionEvent;
import io.github.leewyatt.rxcontrols.event.RXKanbanCardMovedEvent;
import io.github.leewyatt.rxcontrols.event.RXKanbanColumnMovedEvent;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import io.github.leewyatt.rxcontrols.skins.RXKanbanViewSkin;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Cursor;
import javafx.scene.AccessibleRole;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SkinBase;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.control.ContentDisplay;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;
import javafx.util.StringConverter;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skin / virtualization tests for {@link RXKanbanView}: the static
 * board renders, each column's cards fixed-height virtualize, default headers show
 * the title and count, the board placeholder shows when empty, illegal size values
 * fall back to the default, and a board wider than its viewport grows a horizontal
 * scroll bar. Each test drives a real (headless) layout pass.
 */
public class RXKanbanViewSkinTest {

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
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    /**
     * A column header shows the grab cursor only while columns can be reordered.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void headerCursorFollowsColumnReorder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1);
            pump(host(board, 900, 500));
            Node header = board.lookup(".column > .header");
            assertNotNull(header);
            assertNotEquals(Cursor.OPEN_HAND, header.getCursor(), "no grab cursor while reorder is off");
            board.setColumnReorderEnabled(true);
            board.applyCss();
            assertEquals(Cursor.OPEN_HAND, header.getCursor(), "grab cursor while reorder is on");
            board.setColumnReorderEnabled(false);
            board.applyCss();
            assertNotEquals(Cursor.OPEN_HAND, header.getCursor(), "grab cursor gone once reorder is off");
        });
    }

    /**
     * The theme bolds the default header's title only: a label the application puts
     * straight into its own header keeps its own weight.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void themeBoldsOnlyTheDefaultHeaderTitle() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1);
            pump(host(board, 400, 300));
            Label title = (Label) board.lookup(".column > .header > .title");
            assertNotNull(title, "the default header title carries .title");
            assertEquals(FontWeight.BOLD, weightOf(title));

            Label own = new Label("Mine");
            board.setColumnHeaderFactory(column -> new HBox(own));
            pump(board);
            assertNotEquals(FontWeight.BOLD, weightOf(own), "an application header label is not bolded");
        });
    }

    private static FontWeight weightOf(Label label) {
        String style = label.getFont().getStyle().toLowerCase(Locale.ROOT);
        return style.contains("bold") ? FontWeight.BOLD : FontWeight.NORMAL;
    }

    @Test
    public void defaultCardRendersConverterText() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2);
            board.setConverter(new StringConverter<>() {
                @Override
                public String toString(String value) {
                    return "<" + value + ">";
                }

                @Override
                public String fromString(String value) {
                    return value;
                }
            });
            pump(host(board, 900, 500));
            RXKanbanCardCell<?> cell = cellByText(board, "card-0");
            assertNotNull(cell);
            assertEquals("<card-0>", cell.getText(), "default card renders the converter text");
        });
    }

    @Test
    public void customUpdateItemCardRendersTextAndGraphic() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2);
            board.setCardCellFactory(view -> new RXKanbanCardCell<>() {
                private final Region marker = new Region();

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                        setGraphic(null);
                    } else {
                        setText(primaryText(item));
                        setGraphic(marker);
                    }
                }
            });
            pump(host(board, 900, 500));
            RXKanbanCardCell<?> cell = cellByText(board, "card-0");
            assertNotNull(cell);
            assertEquals("card-0", cell.getText(), "custom card text rendered via primaryText");
            assertNotNull(cell.getGraphic(), "custom card graphic rendered");
        });
    }

    @Test
    public void graphicOnlyFillCardMeasuresAtLayoutWidthWithLabelPadding() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2);
            board.setCardCellFactory(view -> new RXKanbanCardCell<>() {
                // Deterministic width-dependent content (area-preserving block, like
                // wrapping text): narrower layout width must yield a taller measure.
                private final Region flow = new Region() {
                    @Override
                    protected double computePrefHeight(double width) {
                        return width <= 0 ? 60.0 : 6000.0 / width;
                    }

                    @Override
                    public Orientation getContentBias() {
                        return Orientation.HORIZONTAL;
                    }
                };

                {
                    // GRAPHIC_ONLY + resizable graphic = the skin's full-card fill
                    // branch; padding zeroed so the math below is exact.
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    setStyle("-fx-padding: 0; -fx-label-padding: 5 50 7 50;");
                }

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic(empty || item == null ? null : flow);
                }
            });
            pump(host(board, 900, 500));
            RXKanbanCardCell<?> cell = cellByText(board, "card-0");
            assertNotNull(cell);
            // Layout hands the graphic 300 - 100 (horizontal label padding) = 200px
            // -> honest measure 6000/200 = 30, plus 5+7 vertical label padding = 42.
            // Measuring at the unpadded 300px would claim 20 (+12) and clip.
            assertTrue(cell.prefHeight(300) >= 42.0 - 0.5,
                    "fill card measures at its layout width incl. label padding (pref="
                            + cell.prefHeight(300) + ", expected >= 42)");
        });
    }

    @Test
    public void emptyBoardShowsPlaceholder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = new RXKanbanView<>();
            Region placeholder = new Region();
            board.setPlaceholder(placeholder);
            pump(host(board, 600, 400));
            assertTrue(placeholder.isVisible(), "placeholder shows on an empty board");
            assertEquals(0, realizedCards(board), "no card cells realized on an empty board");
        });
    }

    @Test
    public void columnsRenderDefaultHeaderTitleAndCount() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 3, "DOING", 0, "DONE", 1);
            pump(host(board, 900, 400));
            Set<String> labels = labelTexts(board);
            assertTrue(labels.contains("TODO"), "TODO header title rendered");
            assertTrue(labels.contains("DOING"), "DOING header title rendered");
            assertTrue(labels.contains("DONE"), "DONE header title rendered");
            assertTrue(labels.contains("3"), "TODO count pill shows 3");
            assertTrue(labels.contains("0"), "empty column count pill shows 0");
        });
    }

    @Test
    public void largeColumnVirtualizes() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("Backlog", 10_000);
            pump(host(board, 400, 400));
            int realized = realizedCards(board);
            assertTrue(realized > 0, "some cards realized");
            assertTrue(realized < 50,
                    "only the visible window is realized, not all 10000 cards (was " + realized + ")");
        });
    }

    @Test
    public void firstCardSitsAtTopOfColumnContent() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("Backlog", 50);
            board.setPrefCardHeight(80);
            board.setCardSpacing(10);
            pump(host(board, 400, 500));
            RXKanbanCardCell<?> first = cellByText(board, "card-0");
            RXKanbanCardCell<?> second = cellByText(board, "card-1");
            assertTrue(first != null && second != null, "first two cards realized");
            double gap = second.getLayoutY() - first.getLayoutY();
            assertEquals(90.0, gap, 1.0, "row stride is cardHeight(80) + cardSpacing(10)");
        });
    }

    /**
     * The card area keeps the same gap above (below the header) and below (above the
     * column bottom, or the footer when there is one): an overflowing column scrolled
     * to the end leaves its last card that gap above the bottom edge, not flush.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void cardAreaGapIsSymmetricWithAndWithoutFooter() throws Exception {
        onFx(() -> {
            for (boolean withFooter : new boolean[]{false, true}) {
                for (int cardCount : new int[]{2, 30}) {
                    String scenario = (withFooter ? "footer" : "no footer") + ", " + cardCount + " cards";
                    RXKanbanView<String> board = board("A", cardCount);
                    board.setPrefCardHeight(76);
                    board.setCardSpacing(8);
                    if (withFooter) {
                        board.setColumnFooterFactory(column -> new Label("footer"));
                    }
                    pump(host(board, 400, 400));

                    Region column = (Region) board.lookup(".column");
                    Region header = (Region) column.lookup(".column > .header");
                    Region content = (Region) column.lookup(".column > .viewport");
                    Region footer = withFooter ? (Region) column.lookup(".column > .footer") : null;
                    double contentTop = content.getLayoutY();
                    double contentBottom = contentTop + content.getHeight();
                    double topGap = contentTop - (header.getLayoutY() + header.getHeight());
                    double bottomEdge = footer != null ? footer.getLayoutY() : column.getHeight();
                    double bottomGap = bottomEdge - contentBottom;
                    assertTrue(topGap > 0.0, scenario + ": gap below the header (was " + topGap + ")");
                    assertEquals(topGap, bottomGap, 0.5, scenario + ": gap above the bottom edge matches the top gap");

                    RXKanbanCardCell<?> first = cellByText(board, "card-0");
                    assertEquals(contentTop, contentTop + first.getLayoutY(), 0.5,
                            scenario + ": first card starts at the card-area top");

                    for (Node node : content.lookupAll(".scroll-bar")) {
                        if (node instanceof ScrollBar bar && bar.isVisible()) {
                            bar.setValue(bar.getMax());
                        }
                    }
                    pump(board);
                    RXKanbanCardCell<?> last = cellByText(board, "card-" + (cardCount - 1));
                    assertNotNull(last, scenario + ": last card realized after scrolling to the end");
                    double lastBottom = contentTop + last.getLayoutY() + last.getHeight();
                    double stackHeight = cardCount * 84.0 - 8.0;
                    boolean overflows = stackHeight > content.getHeight();
                    double expectedLastBottom = overflows ? contentBottom : contentTop + stackHeight;
                    assertEquals(expectedLastBottom, lastBottom, 0.5,
                            scenario + ": last card bottom (scrolled to the end)");
                    assertTrue(bottomEdge - lastBottom >= topGap - 0.5,
                            scenario + ": last card keeps at least the gap above the bottom edge");
                }
            }
        });
    }

    /**
     * columnContentPadding places the content area per side, applies on a live change without
     * any resize, is settable from CSS, and resolves null / negative / non-finite
     * values leniently at layout time.
     *
     * @throws Exception if the FX action fails
     */
    @Test
    public void columnContentPaddingPlacesContentPerSide() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2);
            StackPane root = host(board, 400, 400);
            pump(root);
            Region column = (Region) board.lookup(".column");
            Region header = (Region) column.lookup(".column > .header");
            Region content = (Region) column.lookup(".column > .viewport");

            board.setColumnContentPadding(new Insets(3, 11, 7, 5));
            pump(root);
            assertContentArea(column, header, content, 3, 11, 7, 5, "explicit per-side padding");

            board.setColumnContentPadding(null);
            pump(root);
            assertContentArea(column, header, content, 6, 6, 6, 6, "null falls back to the default");

            board.setColumnContentPadding(new Insets(-4, Double.NaN, 10, -1));
            pump(root);
            assertContentArea(column, header, content, 0, 0, 10, 0, "negative / non-finite sides resolve to 0");

            board.setColumnContentPadding(new Insets(6));
            board.setStyle("-rx-column-content-padding: 2 4 8 12;");
            pump(root);
            assertEquals(new Insets(2, 4, 8, 12), board.getColumnContentPadding(), "CSS sets the property");
            assertContentArea(column, header, content, 2, 4, 8, 12, "CSS padding lays out the content area");
        });
    }

    private static void assertContentArea(Region column, Region header, Region content,
                                       double top, double right, double bottom, double left, String message) {
        double headerBottom = header.getLayoutY() + header.getHeight();
        assertEquals(top, content.getLayoutY() - headerBottom, 0.5, message + ": top");
        assertEquals(bottom, column.getHeight() - content.getLayoutY() - content.getHeight(), 0.5,
                message + ": bottom");
        assertEquals(left, content.getLayoutX(), 0.5, message + ": left");
        assertEquals(right, column.getWidth() - content.getLayoutX() - content.getWidth(), 0.5, message + ": right");
    }

    @Test
    public void illegalCardHeightFallsBackToDefault() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("Backlog", 200);
            board.setPrefCardHeight(0);       // non-positive -> fallback (96)
            board.setCardSpacing(-5);         // negative -> clamped to 0
            pump(host(board, 400, 400));
            assertTrue(realizedCards(board) > 0, "board still renders with fallback sizing");
            RXKanbanCardCell<?> first = cellByText(board, "card-0");
            RXKanbanCardCell<?> second = cellByText(board, "card-1");
            assertEquals(96.0, second.getLayoutY() - first.getLayoutY(), 1.0,
                    "row stride is the default height (96) with spacing clamped to 0");
        });
    }

    @Test
    public void cardHeightAndSpacingChangesRelayoutImmediately() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("Backlog", 50);
            board.setPrefCardHeight(80.0);
            board.setCardSpacing(10.0);
            pump(host(board, 400, 600));
            assertEquals(90.0, cardStride(board), 1.0, "initial stride = 80 + 10");

            // Change ONLY the height: the stride must update on the next pulse, without
            // needing some other property (column width, etc.) to nudge the viewport.
            board.setPrefCardHeight(120.0);
            pump(board);
            assertEquals(130.0, cardStride(board), 1.0, "height change relayouts the viewport immediately");

            // Likewise for spacing alone.
            board.setCardSpacing(4.0);
            pump(board);
            assertEquals(124.0, cardStride(board), 1.0, "spacing change relayouts the viewport immediately");
        });
    }

    @Test
    public void wideBoardGrowsHorizontalScrollBar() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(280);
            pump(host(board, 400, 400));
            assertTrue(hasVisibleHorizontalScrollBar(board),
                    "five 280px columns in a 400px board overflow horizontally");
        });
    }

    @Test
    public void horizontalThumbShowsTheVisibleShareOfTheBoard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1);
            board.setPrefColumnWidth(160);
            board.setColumnSpacing(16);
            pump(host(board, 640, 400));
            ScrollBar bar = null;
            for (Node node : board.lookupAll(".scroll-bar")) {
                if (node instanceof ScrollBar candidate && candidate.getOrientation() == Orientation.HORIZONTAL) {
                    bar = candidate;
                }
            }
            assertNotNull(bar);
            double visible = ((Rectangle) boxOf(board, "A").getParent().getClip()).getWidth();
            assertTrue(bar.getMax() > 0.0 && bar.getMax() < visible,
                    "less than a board width overflows (precondition)");
            assertEquals(visible / (visible + bar.getMax()), bar.getVisibleAmount() / bar.getMax(), 1e-9,
                    "the thumb spans the visible share of the board");
        });
    }

    @Test
    public void narrowBoardHasNoHorizontalScrollBar() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1);
            board.setPrefColumnWidth(150);
            pump(host(board, 900, 400));
            assertFalse(hasVisibleHorizontalScrollBar(board),
                    "two 150px columns fit in a 900px board");
        });
    }

    // ==================== Selection / focus / keyboard ====================

    @Test
    public void clickSelectsAndFocusesCard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 5);
            RXKanbanColumn<String> todo = board.getColumns().get(0);
            pump(host(board, 500, 500));
            RXKanbanCardCell<?> cell = cellByText(board, "card-2");
            assertNotNull(cell, "card-2 realized");
            press(cell);
            assertSame(todo, board.getSelectedColumn());
            assertEquals(2, board.getSelectedCardIndex());
            assertEquals("card-2", board.getSelectedCard());
            assertSame(todo, board.getFocusedColumn());
            assertEquals(2, board.getFocusedCardIndex());
            assertTrue(hasPseudo(cell, "selected"), "clicked card gets :selected");
            assertTrue(hasPseudo(cell, "focused"), "clicked card gets :focused");
        });
    }

    @Test
    public void arrowDownMovesFocusNotSelection() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 5);
            pump(host(board, 500, 500));
            press(cellByText(board, "card-0"));
            key(board, KeyCode.DOWN);
            assertEquals(1, board.getFocusedCardIndex(), "focus moved down");
            assertEquals("card-1", board.getFocusedCard());
            assertEquals(0, board.getSelectedCardIndex(), "selection unchanged by arrow");
        });
    }

    @Test
    public void arrowRightMovesFocusToAdjacentColumn() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));
            press(cellByText(board, "card-1"));       // in column A
            key(board, KeyCode.RIGHT);
            assertSame(b, board.getFocusedColumn(), "focus jumped to column B");
            assertEquals(1, board.getFocusedCardIndex(), "nearest index preserved");
        });
    }

    @Test
    public void keyboardFocusSkipsHiddenColumn() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3, "C", 3);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            RXKanbanColumn<String> c = board.getColumns().get(2);
            b.setVisible(false);
            pump(host(board, 1000, 500));
            board.focus(a, 1);
            key(board, KeyCode.RIGHT);
            assertSame(c, board.getFocusedColumn(), "RIGHT skips hidden B and lands on C");
            key(board, KeyCode.LEFT);
            assertSame(a, board.getFocusedColumn(), "LEFT skips hidden B back to A");
        });
    }

    @Test
    public void keyboardActionsIgnoreHiddenFocusedColumn() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            AtomicReference<RXKanbanCardActionEvent<String>> action = new AtomicReference<>();
            board.setOnCardAction(action::set);
            pump(host(board, 900, 500));
            board.focus(a, 1);
            a.setVisible(false);   // the focused column becomes hidden after it was focused
            pump(board);
            key(board, KeyCode.ENTER);
            assertNull(action.get(), "Enter on a hidden focused column fires no card action");
            key(board, KeyCode.SPACE);
            assertNull(board.getSelectedCard(), "Space does not select a hidden column's card");
        });
    }

    @Test
    public void arrowKeysRecoverFromHiddenFocusedColumn() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));
            board.focus(a, 1);
            a.setVisible(false);   // the focused column becomes hidden after it was focused
            pump(board);
            key(board, KeyCode.DOWN);
            assertSame(b, board.getFocusedColumn(), "DOWN recovers focus onto a visible column");
            assertNotSame(a, board.getFocusedColumn(), "focus does not stay inside the hidden column");
        });
    }

    @Test
    public void inPlaceCardReplaceRefreshesSelectionProjection() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();   // A = [A0, A1, A2]
            RXKanbanColumn<String> a = board.getColumns().get(0);
            pump(host(board, 900, 500));
            board.select(a, 1);
            board.focus(a, 1);
            assertEquals("A1", board.getSelectedCard());
            assertEquals("A1", board.getFocusedCard());

            a.getCards().set(1, "A1-edited");   // in-place replace: size unchanged
            pump(board);
            assertEquals("A1-edited", board.getSelectedCard(),
                    "selectedCard projection tracks an in-place replace at the selected index");
            assertEquals("A1-edited", board.getFocusedCard(),
                    "focusedCard projection tracks an in-place replace at the focused index");
        });
    }

    @Test
    public void enterFiresCardActionForFocusedCard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 4);
            RXKanbanColumn<String> todo = board.getColumns().get(0);
            AtomicReference<RXKanbanCardActionEvent<String>> fired = new AtomicReference<>();
            board.setOnCardAction(fired::set);
            pump(host(board, 500, 500));
            press(cellByText(board, "card-1"));
            key(board, KeyCode.ENTER);
            RXKanbanCardActionEvent<String> event = fired.get();
            assertNotNull(event, "card action fired");
            assertEquals("card-1", event.getCard());
            assertEquals(1, event.getIndex());
            assertSame(todo, event.getColumn());
        });
    }

    @Test
    public void doubleClickFiresCardAction() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 4);
            AtomicReference<RXKanbanCardActionEvent<String>> fired = new AtomicReference<>();
            board.setOnCardAction(fired::set);
            pump(host(board, 500, 500));
            doubleClick(cellByText(board, "card-3"));
            assertNotNull(fired.get(), "double-click fired card action");
            assertEquals("card-3", fired.get().getCard());
        });
    }

    @Test
    public void spaceSelectsFocusedCard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 5);
            pump(host(board, 500, 500));
            press(cellByText(board, "card-0"));
            key(board, KeyCode.DOWN);
            key(board, KeyCode.SPACE);
            assertEquals(1, board.getSelectedCardIndex(), "space selects the focused card");
            assertEquals("card-1", board.getSelectedCard());
        });
    }

    @Test
    public void selectionOnLastCardFollowsItWhenACardAboveIsRemoved() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("TODO", 5);
            RXKanbanColumn<String> todo = board.getColumns().get(0);
            pump(host(board, 500, 500));
            press(cellByText(board, "card-4"));       // select last
            assertEquals(4, board.getSelectedCardIndex());
            todo.getCards().remove(0);                // now 4 cards
            assertEquals(3, board.getSelectedCardIndex(), "the selection moves up with its card");
            assertEquals("card-4", board.getSelectedCard(), "and stays on it");
        });
    }

    @Test
    public void selectionClearsWhenColumnRemoved() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2, "B", 2);
            pump(host(board, 900, 500));
            press(cellByText(board, "card-0"));       // selects a card in column A
            board.getColumns().remove(0);             // remove column A
            assertEquals(-1, board.getSelectedCardIndex(), "selection cleared when its column is removed");
            assertTrue(board.getSelectedColumn() == null, "selected column cleared");
        });
    }

    // ==================== Drag and drop ====================

    @Test
    public void crossColumnMoveCommitsByIndex() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 900, 500));

            RXKanbanCardCell<?> source = cellByText(board, "A0");
            RXKanbanCardCell<?> targetTop = cellByText(board, "B0");
            dragTo(board, source, center(targetTop));
            pump(board);

            assertEquals(List.of("A1", "A2"), a.getCards(), "A0 removed from source column by index");
            assertEquals(List.of("A0", "B0", "B1"), b.getCards(), "A0 inserted at top of target column");
            RXKanbanCardMovedEvent<String> event = fired.get();
            assertNotNull(event, "RXKanbanCardMovedEvent fired");
            assertSame(a, event.getFromColumn());
            assertEquals(0, event.getFromIndex());
            assertSame(b, event.getToColumn());
            assertEquals(0, event.getToIndex());
            assertFalse(event.isReorder());
        });
    }

    @Test
    public void crossColumnMoveAtNonZeroIndex() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 900, 500));

            RXKanbanCardCell<?> source = cellByText(board, "A0");
            RXKanbanCardCell<?> b0 = cellByText(board, "B0");
            Bounds bb = b0.localToScene(b0.getBoundsInLocal());
            // Drop one stride below B0's top -> lands A0 after B0 (target index 1).
            double stride = bb.getHeight() + 8.0;
            dragTo(board, source, new double[]{(bb.getMinX() + bb.getMaxX()) / 2.0, bb.getMinY() + stride});
            pump(board);

            assertEquals(List.of("A1", "A2"), a.getCards());
            assertEquals(List.of("B0", "A0", "B1"), b.getCards(), "A0 lands between B0 and B1");
            assertEquals(1, fired.get().getToIndex(), "cross-column toIndex is 1");
        });
    }

    @Test
    public void cardDropAboveBoardDoesNotCommit() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 900, 500));

            RXKanbanCardCell<?> source = cellByText(board, "A0");
            double columnX = center(cellByText(board, "B0"))[0];   // x still over a column
            double aboveBoard = board.localToScene(board.getBoundsInLocal()).getMinY() - 40.0;
            dragTo(board, source, new double[]{columnX, aboveBoard});
            pump(board);

            assertNull(fired.get(), "releasing above the board (off it vertically) fires no move");
            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "source column unchanged");
            assertEquals(List.of("B0", "B1"), b.getCards(), "target column unchanged");
        });
    }

    @Test
    public void cardDropOnHorizontalScrollBarDoesNotCommit() throws Exception {
        // The drag overlay spans the full content height, but the card area stops above the
        // horizontal scroll bar. Hit-testing must use the columns area, so a release on the
        // hbar strip is a no-op — not a commit into the nearest column at a clamped index.
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2, "B", 2, "C", 2, "D", 2, "E", 2);
            board.setPrefColumnWidth(280);   // five 280px columns overflow a 400px board -> hbar visible
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 400, 400));
            assertTrue(hasVisibleHorizontalScrollBar(board), "hbar visible (precondition)");

            RXKanbanCardCell<?> source = cellByText(board, "card-0");   // leftmost realized card
            Region columns = (Region) board.lookup(".columns");
            Bounds area = columns.localToScene(columns.getLayoutBounds());
            double x = (area.getMinX() + area.getMaxX()) / 2.0;   // over a column horizontally
            double onScrollBar = area.getMaxY() + 3.0;            // just below the card area, on the hbar
            dragTo(board, source, new double[]{x, onScrollBar});
            pump(board);

            assertNull(fired.get(), "releasing on the horizontal scroll bar fires no move");
        });
    }

    @Test
    public void sameColumnReorderCommits() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 900, 500));

            RXKanbanCardCell<?> source = cellByText(board, "A0");
            Bounds sb = source.localToScene(source.getBoundsInLocal());
            // Drop one stride below the source top -> lands A0 after A1 (index 1 of the
            // source-removed list [A1, A2]).
            double stride = sb.getHeight() + 8.0;
            dragTo(board, source, new double[]{(sb.getMinX() + sb.getMaxX()) / 2.0, sb.getMinY() + stride});
            pump(board);

            assertEquals(List.of("A1", "A0", "A2"), a.getCards(), "same-column reorder by index");
            assertTrue(fired.get() != null && fired.get().isReorder(), "reorder event fired");
        });
    }

    @Test
    public void vetoedMoveLeavesDataUnchanged() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            board.setOnCardMoved(Event::consume);
            pump(host(board, 900, 500));

            dragTo(board, cellByText(board, "A0"), center(cellByText(board, "B0")));
            pump(board);

            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "consumed move does not mutate source");
            assertEquals(List.of("B0", "B1"), b.getCards(), "consumed move does not mutate target");
        });
    }

    @Test
    public void moveConsumedOnAParentLeavesDataUnchanged() throws Exception {
        // JavaFX hands a parent's handler a copy of the event; consuming the copy vetoes too.
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            StackPane root = host(board, 900, 500);
            root.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, Event::consume);
            pump(root);

            dragTo(board, cellByText(board, "A0"), center(cellByText(board, "B0")));
            pump(board);

            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "a parent's veto leaves the source");
            assertEquals(List.of("B0", "B1"), b.getCards(), "a parent's veto leaves the target");
        });
    }

    @Test
    public void dropValidatorRejectsMove() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            // Reject any drop into column B.
            board.setDropValidator(ctx -> ctx.getTargetColumn() != b);
            AtomicReference<RXKanbanCardMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnCardMoved(fired::set);
            pump(host(board, 900, 500));

            dragTo(board, cellByText(board, "A0"), center(cellByText(board, "B0")));
            pump(board);

            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "rejected drop leaves source unchanged");
            assertEquals(List.of("B0", "B1"), b.getCards(), "rejected drop leaves target unchanged");
            assertTrue(fired.get() == null, "no move event when the drop is rejected");
        });
    }

    @Test
    public void dragDisabledWhenCardDragDisabled() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            board.setCardDragEnabled(false);
            pump(host(board, 900, 500));

            dragTo(board, cellByText(board, "A0"), center(cellByText(board, "B0")));
            pump(board);

            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "no drag when cardDragEnabled=false");
        });
    }

    @Test
    public void cardAutoScrollUsesImmediateVerticalScrollWhileSmoothEnabled() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        AtomicReference<double[]> releaseRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 80);
            board.setSmoothScrolling(true);
            board.setPrefCardHeight(28.0);
            board.setCardSpacing(0.0);
            StackPane root = host(board, 320, 220);
            pump(root);

            RXKanbanCardCell<?> source = cellByText(board, "card-0");
            Bounds sourceBounds = source.localToScene(source.getBoundsInLocal());
            double sx = (sourceBounds.getMinX() + sourceBounds.getMaxX()) / 2.0;
            double sy = (sourceBounds.getMinY() + sourceBounds.getMaxY()) / 2.0;
            Node viewport = board.lookup(".viewport");
            Bounds viewportBounds = viewport.localToScene(viewport.getBoundsInLocal());
            double targetX = (viewportBounds.getMinX() + viewportBounds.getMaxX()) / 2.0;
            double targetY = viewportBounds.getMaxY() - 2.0;

            source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy + 12.0, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, targetX, targetY, board));

            boardRef.set(board);
            rootRef.set(root);
            releaseRef.set(new double[]{targetX, targetY});
        });

        waitForFx(80.0);

        onFx(() -> {
            RXKanbanView<String> board = boardRef.get();
            pump(rootRef.get());
            double value = verticalScrollValue(board);
            double[] release = releaseRef.get();
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, release[0], release[1], board));
            pump(rootRef.get());
            assertTrue(value > 0.0, "drag auto-scroll writes the column offset immediately");
        });
    }

    @Test
    public void boardHorizontalWheelSmoothsWhenEnabled() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(220.0);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(hasVisibleHorizontalScrollBar(board), "horizontal scroll bar visible");
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Region columns = (Region) board.lookup(".columns");
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            horizontalWheel(columns, -180.0);

            assertEquals(0, bubbled.get(), "usable horizontal wheel input is consumed");
            assertEquals(0.0, horizontalScrollValue(board), 0.001,
                    "smooth horizontal scrolling does not jump in the same event turn");
            boardRef.set(board);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(horizontalScrollValue(boardRef.get()) > 0.0,
                    "horizontal smooth animation advances the board on later pulses");
        });
    }

    @Test
    public void smoothScrollingToggleStopsRunningHorizontalBoardAnimation() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(220.0);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Region columns = (Region) board.lookup(".columns");

            horizontalWheel(columns, -180.0);
            assertEquals(0.0, horizontalScrollValue(board), 0.001,
                    "smooth horizontal scrolling does not jump in the same event turn");
            board.setSmoothScrolling(false);

            boardRef.set(board);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(0.0, horizontalScrollValue(boardRef.get()), 0.001,
                    "disabling smooth scrolling stops the running board animation");
        });
    }

    @Test
    public void smoothScrollingToggleStopsRunningVerticalColumnAnimation() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 80);
            board.setPrefCardHeight(28.0);
            board.setCardSpacing(0.0);
            StackPane root = host(board, 320, 220);
            pump(root);
            Node viewport = board.lookup(".viewport");

            verticalWheel(viewport, -180.0);
            assertEquals(0.0, verticalScrollValue(board), 0.001,
                    "smooth vertical scrolling does not jump in the same event turn");
            board.setSmoothScrolling(false);

            boardRef.set(board);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(0.0, verticalScrollValue(boardRef.get()), 0.001,
                    "disabling smooth scrolling stops the running column animation");
        });
    }

    @Test
    public void smoothScrollModeChangeResetsRunningHorizontalBoardAnimation() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(220.0);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Region columns = (Region) board.lookup(".columns");

            horizontalWheel(columns, -180.0);
            assertEquals(0.0, horizontalScrollValue(board), 0.001,
                    "smooth horizontal scrolling does not jump in the same event turn");
            board.setSmoothScrollMode(RXSmoothScrollMode.TARGET);

            boardRef.set(board);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertEquals(0.0, horizontalScrollValue(boardRef.get()), 0.001,
                    "changing smooth mode resets the running board animation");
        });
    }

    @Test
    public void shiftLineWheelUsesHorizontalUnitForBoardScrolling() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(220.0);
            board.setSmoothScrolling(false);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Region columns = (Region) board.lookup(".columns");

            shiftLineWheel(columns, -1.0);
            pump(root);

            assertTrue(horizontalScrollValue(board) > 100.0,
                    "Shift+line wheel uses the board's horizontal unit increment");
        });
    }

    @Test
    public void shiftLineWheelOnColumnViewportScrollsBoardHorizontally() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 80, "B", 80, "C", 80, "D", 80, "E", 80);
            board.setPrefColumnWidth(220.0);
            board.setPrefCardHeight(28.0);
            board.setCardSpacing(0.0);
            board.setSmoothScrolling(false);
            StackPane root = host(board, 360, 220);
            pump(root);
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Node viewport = board.lookup(".viewport");

            shiftLineWheel(viewport, -1.0);
            pump(root);

            assertTrue(horizontalScrollValue(board) > 100.0,
                    "Shift+line wheel over a column scrolls the board horizontally");
            assertEquals(0.0, verticalScrollValue(board), 0.001,
                    "Shift+line wheel over a column is not consumed as vertical column scrolling");
        });
    }

    @Test
    public void boardHorizontalWheelImmediatePathChainsAtBoundary() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1, "E", 1);
            board.setPrefColumnWidth(220.0);
            board.setSmoothScrolling(false);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(hasVisibleHorizontalScrollBar(board), "horizontal scroll bar visible");
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");
            Region columns = (Region) board.lookup(".columns");
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            horizontalWheel(columns, 80.0);
            assertEquals(1, bubbled.get(), "left boundary chains to parent");

            horizontalWheel(columns, -180.0);
            pump(root);

            assertEquals(1, bubbled.get(), "usable immediate horizontal wheel input is consumed");
            assertTrue(horizontalScrollValue(board) > 0.0, "immediate path advances after layout");
        });
    }

    @Test
    public void cardAutoScrollUsesImmediateHorizontalScrollWhileSmoothEnabled() throws Exception {
        AtomicReference<RXKanbanView<String>> boardRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        AtomicReference<double[]> releaseRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2, "B", 2, "C", 2, "D", 2, "E", 2);
            board.setSmoothScrolling(true);
            board.setPrefColumnWidth(220.0);
            StackPane root = host(board, 360, 260);
            pump(root);
            assertTrue(hasVisibleHorizontalScrollBar(board), "horizontal scroll bar visible");
            assertTrue(horizontalScrollMax(board) > 0.0, "horizontal scroll range present");

            RXKanbanCardCell<?> source = cellByText(board, "card-0");
            Bounds sourceBounds = source.localToScene(source.getBoundsInLocal());
            double sx = (sourceBounds.getMinX() + sourceBounds.getMaxX()) / 2.0;
            double sy = (sourceBounds.getMinY() + sourceBounds.getMaxY()) / 2.0;
            Region columns = (Region) board.lookup(".columns");
            Bounds columnsBounds = columns.localToScene(columns.getLayoutBounds());
            double targetX = columnsBounds.getMaxX() - 2.0;
            double targetY = sy;

            source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy + 12.0, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, targetX, targetY, board));

            boardRef.set(board);
            rootRef.set(root);
            releaseRef.set(new double[]{targetX, targetY});
        });

        waitForFx(80.0);

        onFx(() -> {
            RXKanbanView<String> board = boardRef.get();
            pump(rootRef.get());
            double value = horizontalScrollValue(board);
            double[] release = releaseRef.get();
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, release[0], release[1], board));
            pump(rootRef.get());
            assertTrue(value > 0.0, "drag auto-scroll writes the board offset immediately");
        });
    }

    @Test
    public void animatedFalseSnapsWithoutGlide() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            board.setAnimated(false);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            pump(host(board, 900, 500));

            // A card change would settle-glide when animated; with animation off every
            // cell must sit at its final layout position (no residual translate).
            a.getCards().add(0, "A-new");
            pump(board);

            for (Node node : board.lookupAll(".rx-kanban-card-cell")) {
                assertEquals(0.0, node.getTranslateY(), 0.001, "no residual glide translate when animated=false");
            }
            assertNotNull(cellByText(board, "A-new"), "inserted card rendered");
        });
    }

    // ==================== Accessibility ====================

    @Test
    public void accessibilityRolesAndProjection() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            a.getCards().setAll("A0", "A1", "A2");
            pump(host(board, 900, 500));

            assertEquals(AccessibleRole.PARENT, board.getAccessibleRole(), "board root is PARENT");

            press(cellByText(board, "A1"));
            pump(board);

            Region colA = (Region) headerOf(board, "A").getParent();
            Region colB = (Region) headerOf(board, "B").getParent();
            Node vpA = colA.lookup(".column > .viewport");
            Node vpB = colB.lookup(".column > .viewport");
            assertEquals(AccessibleRole.LIST_VIEW, vpA.getAccessibleRole(), "column card area is LIST_VIEW");
            assertEquals(3, vpA.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));

            Node focusA = (Node) vpA.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM);
            assertNotNull(focusA, "focused column reports its focus item");
            assertEquals(AccessibleRole.LIST_ITEM, focusA.getAccessibleRole(), "card is LIST_ITEM");
            assertEquals("A1", ((RXKanbanCardCell<?>) focusA).getItem());
            assertEquals(1, ((List<?>) vpA.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS)).size());

            // The board model projects to the owning column only: column B answers empty.
            assertNull(vpB.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM), "non-focused column: no focus item");
            assertTrue(((List<?>) vpB.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS)).isEmpty());
        });
    }

    /**
     * Verifies the board, the focus owner, reports the card holding the keyboard focus as
     * its focus item and follows it across cards and columns.
     */
    @Test
    public void boardReportsTheFocusedCardAsItsFocusItem() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            board.getColumns().get(0).getCards().setAll("A0", "A1", "A2");
            StackPane root = host(board, 900, 500);
            pump(root);
            assertNull(board.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM), "no card has the focus yet");
            press(cellByText(board, "A1"));
            pump(root);
            assertSame(cellByText(board, "A1"), board.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            Node columnA = ((Region) headerOf(board, "A").getParent()).lookup(".column > .viewport");
            assertInstanceOf(ObservableList.class, columnA.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS),
                    "the platforms read the selected items as an ObservableList");
            key(board, KeyCode.DOWN);
            pump(root);
            assertSame(cellByText(board, "A2"), board.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            key(board, KeyCode.RIGHT);
            pump(root);
            Node focused = (Node) board.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM);
            assertNotNull(focused, "the focus moved to a card in the next column");
            assertSame(board.getFocusedColumn(), board.getColumns().get(1));
            assertEquals(board.getFocusedColumn().getCards().get(board.getFocusedCardIndex()),
                    ((RXKanbanCardCell<?>) focused).getItem());
        });
    }

    /**
     * Verifies a secondary-button press on an unselected card selects and focuses it, as
     * a primary press does (ListView's behavior, so a context menu acts on that card).
     */
    @Test
    public void secondaryPressOnAnUnselectedCardSelectsIt() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            pump(host(board, 900, 500));
            press(cellByText(board, "A0"));
            secondaryClick(cellByText(board, "B1"));
            assertEquals("B1", board.getSelectedCard());
            assertEquals("B1", board.getFocusedCard());
        });
    }

    /**
     * Verifies a secondary-button press on the selected card keeps the selection and the
     * focus, as ListView does.
     */
    @Test
    public void secondaryPressOnTheSelectedCardKeepsTheSelection() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            StackPane root = host(board, 900, 500);
            pump(root);
            press(cellByText(board, "A0"));
            key(board, KeyCode.DOWN);
            pump(root);
            secondaryClick(cellByText(board, "A0"));
            assertEquals("A0", board.getSelectedCard());
            assertEquals("A1", board.getFocusedCard());
        });
    }

    @Test
    public void cardDragSurvivesSecondButtonPressThenPrimaryRelease() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));

            RXKanbanCardCell<?> source = cellByText(board, "A0");
            double[] target = center(cellByText(board, "B0"));
            Bounds sb = source.localToScene(source.getBoundsInLocal());
            double sx = (sb.getMinX() + sb.getMaxX()) / 2.0;
            double sy = (sb.getMinY() + sb.getMaxY()) / 2.0;

            source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy + 12.0, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
            // Press a SECOND button mid-drag, then release the primary button.
            secondaryPress(board, target[0], target[1]);
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));
            pump(board);

            assertEquals(List.of("A1", "A2"), a.getCards(), "drag still commits on primary release");
            assertEquals(List.of("A0", "B0", "B1"), b.getCards());
            Pane overlay = (Pane) board.lookup(".drag-overlay");
            assertNotNull(overlay, "drag overlay present");
            assertTrue(overlay.getChildrenUnmodifiable().isEmpty(), "no ghost stranded on the overlay");
        });
    }

    @Test
    public void cardDragSurvivesSecondaryButtonReleaseMidDrag() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));
            RXKanbanCardCell<?> source = cellByText(board, "A0");
            double[] target = center(cellByText(board, "B0"));
            Bounds sb = source.localToScene(source.getBoundsInLocal());
            double sx = (sb.getMinX() + sb.getMaxX()) / 2.0;
            double sy = (sb.getMinY() + sb.getMaxY()) / 2.0;

            source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy + 12.0, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
            // Releasing a SECONDARY button mid-drag must neither commit nor drop the gesture.
            secondaryRelease(board, target[0], target[1]);
            pump(board);
            assertEquals(List.of("A0", "A1", "A2"), a.getCards(), "secondary release does not commit");
            Pane overlay = (Pane) board.lookup(".drag-overlay");
            assertFalse(overlay.getChildrenUnmodifiable().isEmpty(), "drag is still active (ghost present)");

            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));
            pump(board);
            assertEquals(List.of("A1", "A2"), a.getCards(), "the primary release commits");
            assertEquals(List.of("A0", "B0", "B1"), b.getCards());
        });
    }

    @Test
    public void secondaryPressBeforeThresholdKeepsCardGestureArmed() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));
            RXKanbanCardCell<?> source = cellByText(board, "A0");
            double[] target = center(cellByText(board, "B0"));
            Bounds sb = source.localToScene(source.getBoundsInLocal());
            double sx = (sb.getMinX() + sb.getMaxX()) / 2.0;
            double sy = (sb.getMinY() + sb.getMaxY()) / 2.0;

            source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));   // arm, no motion yet
            secondaryPress(board, sx, sy);   // a foreign press before the threshold must NOT disarm
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy + 12.0, board));   // now cross threshold
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));
            pump(board);
            assertEquals(List.of("A1", "A2"), a.getCards(), "the gesture stayed armed through the foreign press");
            assertEquals(List.of("A0", "B0", "B1"), b.getCards());
        });
    }

    @Test
    public void columnDragSurvivesSecondButtonPressThenPrimaryRelease() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            pump(host(board, 1200, 500));

            Node headerA = headerOf(board, "A");
            Node headerB = headerOf(board, "B");
            Region colA = (Region) headerA.getParent();
            Bounds ha = headerA.localToScene(headerA.getBoundsInLocal());
            Bounds hb = headerB.localToScene(headerB.getBoundsInLocal());
            double sx = (ha.getMinX() + ha.getMaxX()) / 2.0;
            double sy = (ha.getMinY() + ha.getMaxY()) / 2.0;
            double pastB = (hb.getMinX() + hb.getMaxX()) / 2.0 + 6.0;

            headerA.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerA));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, pastB, sy, board));
            secondaryPress(board, pastB, sy);
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, pastB, sy, board));
            pump(board);

            assertEquals(List.of("B", "A", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "column reorder still commits on primary release");
            assertEquals(0.0, colA.getTranslateX(), 0.001, "dragged column not stranded at the pointer");
        });
    }

    // ==================== Column justify / responsive width ====================

    @Test
    public void stretchFillsBoardWidth() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            double content = contentWidth(board);
            double fill = (content - 24.0) / 3.0;   // 3 columns, 2 gaps of 12
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertTrue(a.getWidth() > 260.0, "columns grow past prefColumnWidth to fill: " + a.getWidth());
            assertEquals(fill, a.getWidth(), 2.0, "columns share the width equally");
            assertEquals(content, c.getLayoutX() + c.getWidth(), 3.0, "last column reaches the right edge");
            assertEquals(0.0, a.getLayoutX(), 1.0, "first column hugs the left edge when filled");
        });
    }

    @Test
    public void fittedColumnsNeverOverrunTheBoard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setMinColumnWidth(0.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setAnimated(false);
            // Stretched (wide) and shrunk-to-fit (narrow) boards: most widths leave a
            // fractional column width that must not round up past the columns clip.
            for (int width = 500; width <= 1000; width++) {
                pump(host(board, width, 400));
                Region c = boxOf(board, "C");
                double edge = c.getLayoutX() + c.getWidth();
                assertTrue(edge <= contentWidth(board) + 1e-9,
                        "last column stays inside the board at width " + width + ": "
                                + edge + " > " + contentWidth(board));
                // An uncapped stretch fills the board edge to edge.
                assertEquals(0.0, boxOf(board, "A").getLayoutX(), 1e-9, "first column x at width " + width);
                assertTrue(edge >= contentWidth(board) - 1.0, "columns fill the board at width " + width
                        + ": " + edge + " < " + contentWidth(board));
            }
        });
    }

    @Test
    public void stretchedColumnsLoseLessThanOneDevicePixel() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(100.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setAnimated(false);
            board.setPadding(new Insets(0.0, 0.6, 0.0, 0.6));
            StackPane root = new StackPane(board);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 400));
            double scale = 1.5;
            stage.setRenderScaleX(scale);
            // 623 device pixels: the column fill is on the grid, but computes a rounding error
            // below it after the inset and gap subtractions.
            double width = 623 / scale;
            root.resize(width, 400);
            pump(root);
            double content = board.getWidth() - board.snappedLeftInset() - board.snappedRightInset();
            double fill = (content - 24.0) / 3.0;
            double columnWidth = boxOf(board, "A").getWidth();
            assertTrue(columnWidth > fill - 1.0 / scale + 1e-6, "width " + width
                    + ": column " + columnWidth + " is a whole device pixel under " + fill);
        });
    }

    @Test
    public void fittedColumnsStayInsideTheBoardWhileAColumnHides() throws Exception {
        assertLastColumnInsideDuringHideAndShow(0.0, false);
    }

    @Test
    public void scrolledColumnsStayInsideTheBoardWhileAColumnHides() throws Exception {
        assertLastColumnInsideDuringHideAndShow(150.0, true);
    }

    @Test
    public void reorderPreviewStaysInsideTheBoardWhileAColumnShows() throws Exception {
        final double durationMillis = 1200.0;
        AtomicReference<RXKanbanView<String>> board = new AtomicReference<>();
        AtomicReference<StackPane> root = new AtomicReference<>();
        AtomicReference<double[]> pointer = new AtomicReference<>();
        onFx(() -> {
            board.set(threeColumnBoard());
            board.get().setPrefColumnWidth(200.0);
            board.get().setColumnSpacing(12.0);
            board.get().setMinColumnWidth(0.0);
            board.get().setColumnsJustify(RXItemsJustify.STRETCH);
            board.get().setColumnReorderEnabled(true);
            board.get().setAnimated(false);
            board.get().getColumns().get(1).setVisible(false);
            root.set(host(board.get(), 300, 400));
            pump(root.get());
            board.get().setAnimationDuration(Duration.millis(durationMillis));
            board.get().setAnimationInterpolator(Interpolator.LINEAR);
            board.get().setAnimated(true);
            board.get().getColumns().get(1).setVisible(true);
        });
        waitForFx(durationMillis / 2.0);
        onFx(() -> {
            pump(root.get());
            Region b = boxOf(board.get(), "B");
            Region c = boxOf(board.get(), "C");
            assertTrue(b.getWidth() > 0.0 && b.getWidth() < c.getWidth(),
                    "column B is mid show: " + b.getWidth() + " of " + c.getWidth());
            // Drag A's header past B's center and hold it there.
            Node headerA = headerOf(board.get(), "A");
            Node headerB = headerOf(board.get(), "B");
            Bounds ha = headerA.localToScene(headerA.getBoundsInLocal());
            Bounds hb = headerB.localToScene(headerB.getBoundsInLocal());
            double sx = (ha.getMinX() + ha.getMaxX()) / 2.0;
            double sy = (ha.getMinY() + ha.getMaxY()) / 2.0;
            double pastB = (hb.getMinX() + hb.getMaxX()) / 2.0 + 6.0;
            pointer.set(new double[]{pastB, sy});
            headerA.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerA));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board.get()));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, pastB, sy, board.get()));
            pump(root.get());
            for (String title : List.of("B", "C")) {
                Region column = boxOf(board.get(), title);
                double edge = column.getLayoutX() + column.getWidth();
                assertTrue(edge <= contentWidth(board.get()) + 1e-9, "previewed column " + title
                        + " stays inside the board: " + edge + " > " + contentWidth(board.get()));
            }
            board.get().fireEvent(mouse(MouseEvent.MOUSE_RELEASED, pointer.get()[0], pointer.get()[1], board.get()));
        });
    }

    @Test
    public void reorderPreviewStaysInsideTheBoardWhileTwoColumnsShow() throws Exception {
        final double durationMillis = 1200.0;
        AtomicReference<RXKanbanView<String>> board = new AtomicReference<>();
        AtomicReference<StackPane> root = new AtomicReference<>();
        onFx(() -> {
            board.set(threeColumnBoard());
            board.get().setPrefColumnWidth(200.0);
            board.get().setColumnSpacing(40.0);   // a wide gap magnifies any order-dependent gap total
            board.get().setMinColumnWidth(0.0);
            board.get().setColumnsJustify(RXItemsJustify.STRETCH);
            board.get().setColumnReorderEnabled(true);
            board.get().setAnimated(false);
            board.get().getColumns().get(1).setVisible(false);
            board.get().getColumns().get(2).setVisible(false);
            root.set(host(board.get(), 300, 400));
            pump(root.get());
            board.get().setAnimationDuration(Duration.millis(durationMillis));
            board.get().setAnimationInterpolator(Interpolator.LINEAR);
            board.get().setAnimated(true);
            board.get().getColumns().get(1).setVisible(true);
        });
        // Staggered starts leave B and C at different fractional shown weights.
        waitForFx(durationMillis / 4.0);
        onFx(() -> board.get().getColumns().get(2).setVisible(true));
        waitForFx(durationMillis / 4.0);
        onFx(() -> {
            pump(root.get());
            Region a = boxOf(board.get(), "A");
            Region b = boxOf(board.get(), "B");
            Region c = boxOf(board.get(), "C");
            assertTrue(b.getWidth() > c.getWidth() && c.getWidth() > 0.0 && b.getWidth() < a.getWidth(),
                    "B and C are both mid show at different widths: " + b.getWidth() + ", " + c.getWidth());
            double bNaturalX = b.getLayoutX();
            // Drag A's header past B's center (previewed order B, A, C) and hold it there.
            Node headerA = headerOf(board.get(), "A");
            Node headerB = headerOf(board.get(), "B");
            Bounds ha = headerA.localToScene(headerA.getBoundsInLocal());
            Bounds hb = headerB.localToScene(headerB.getBoundsInLocal());
            double sx = (ha.getMinX() + ha.getMaxX()) / 2.0;
            double sy = (ha.getMinY() + ha.getMaxY()) / 2.0;
            double pastB = (hb.getMinX() + hb.getMaxX()) / 2.0 + 6.0;
            headerA.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerA));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board.get()));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, pastB, sy, board.get()));
            pump(root.get());
            assertTrue(b.getLayoutX() < bNaturalX, "the preview moved B ahead of A: " + b.getLayoutX());
            double edge = c.getLayoutX() + c.getWidth();
            assertTrue(edge <= contentWidth(board.get()) + 1e-9,
                    "previewed last column stays inside the board: " + edge + " > " + contentWidth(board.get()));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_RELEASED, pastB, sy, board.get()));
        });
    }

    // Hides then re-shows the middle column through its real (slowed, linear) animation and
    // checks every frame, so fractional hide weights are sampled across the whole range.
    private static void assertLastColumnInsideDuringHideAndShow(double minColumnWidth, boolean scrollToEnd)
            throws Exception {
        final double durationMillis = 1200.0;
        AtomicReference<RXKanbanView<String>> board = new AtomicReference<>();
        AtomicReference<AnimationTimer> timer = new AtomicReference<>();
        List<String> overruns = new ArrayList<>();
        List<String> underfills = new ArrayList<>();
        Set<Double> partialWidths = new HashSet<>();
        AtomicReference<Double> fullWidth = new AtomicReference<>();
        onFx(() -> {
            board.set(threeColumnBoard());
            board.get().setPrefColumnWidth(200.0);
            board.get().setColumnSpacing(12.0);
            board.get().setMinColumnWidth(minColumnWidth);
            board.get().setColumnsJustify(RXItemsJustify.STRETCH);
            board.get().setAnimationDuration(Duration.millis(durationMillis));
            board.get().setAnimationInterpolator(Interpolator.LINEAR);
            StackPane root = host(board.get(), 300, 400);
            pump(root);
            fullWidth.set(boxOf(board.get(), "B").getWidth());
            timer.set(new AnimationTimer() {
                @Override
                public void handle(long now) {
                    pump(root);
                    if (scrollToEnd) {
                        for (Node node : board.get().lookupAll(".scroll-bar")) {
                            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL) {
                                bar.setValue(bar.getMax());
                            }
                        }
                        pump(root);
                    }
                    double hidingWidth = boxOf(board.get(), "B").getWidth();
                    if (hidingWidth > 0.0 && hidingWidth < fullWidth.get()) {
                        partialWidths.add(hidingWidth);
                    }
                    Region c = boxOf(board.get(), "C");
                    double edge = c.getLayoutX() + c.getWidth();
                    // The columns clip is the skin's pixel-snapped content width.
                    double clipWidth = ((Rectangle) c.getParent().getClip()).getWidth();
                    if (edge > clipWidth + 1e-9 && overruns.size() < 5) {
                        overruns.add(edge + " > " + clipWidth);
                    }
                    // An uncapped stretch (or a board scrolled to its end) reaches the
                    // trailing edge on every frame, not just once the animation settles.
                    if (edge < clipWidth - 1e-6 && underfills.size() < 5) {
                        underfills.add(edge + " < " + clipWidth);
                    }
                }
            });
            timer.get().start();
            board.get().getColumns().get(1).setVisible(false);
        });
        waitForFx(durationMillis + 200.0);
        onFx(() -> board.get().getColumns().get(1).setVisible(true));
        waitForFx(durationMillis + 200.0);
        onFx(() -> timer.get().stop());
        assertTrue(partialWidths.size() > 10,
                "frames mid hide / show were sampled: " + partialWidths.size() + " distinct widths");
        assertTrue(overruns.isEmpty(), "last column stays inside the board on every frame: " + overruns);
        assertTrue(underfills.isEmpty(), "last column reaches the trailing edge on every frame: " + underfills);
    }

    @Test
    public void startLeavesTrailingSlack() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setAnimated(false);
            pump(host(board, 900, 400));   // default justify START
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertEquals(200.0, a.getWidth(), 2.0, "START keeps columns at prefColumnWidth");
            assertEquals(0.0, a.getLayoutX(), 1.0, "block hugs the left edge");
            assertTrue(c.getLayoutX() + c.getWidth() < 700.0, "trailing space stays empty on the right");
        });
    }

    @Test
    public void centerJustifyCentersBlock() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.CENTER);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            // Block width 3*200 + 2*12 = 624; the leftover is split before and after it.
            double content = contentWidth(board);
            double startX = (content - 624.0) / 2.0;
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertEquals(startX, a.getLayoutX(), 3.0, "block is centered");
            assertEquals(200.0, a.getWidth(), 2.0, "CENTER only positions, keeps prefColumnWidth");
            assertEquals(startX + 624.0, c.getLayoutX() + c.getWidth(), 3.0);
        });
    }

    @Test
    public void narrowBoardShrinksColumnsToFit() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setMinColumnWidth(120.0);
            board.setAnimated(false);
            pump(host(board, 534, 400));
            // Columns at pref overflow, so they shrink to fill; fill stays above min 120.
            double content = contentWidth(board);
            double fill = (content - 24.0) / 3.0;
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertTrue(a.getWidth() < 200.0, "columns shrink below pref to fit: " + a.getWidth());
            assertEquals(fill, a.getWidth(), 3.0, "columns shrink to the exact fit width");
            assertEquals(content, c.getLayoutX() + c.getWidth(), 3.0, "shrunk columns fill the board");
            assertFalse(horizontalScrollBarVisible(board), "no scrollbar while columns still fit by shrinking");
        });
    }

    @Test
    public void tooNarrowBoardScrollsAtMinWidth() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setMinColumnWidth(150.0);
            board.setAnimated(false);
            pump(host(board, 300, 400));
            // Even at min 150: 3*150+24 = 474 > 300 → scroll, columns pinned at min.
            Region a = boxOf(board, "A");
            assertEquals(150.0, a.getWidth(), 2.0, "columns bottom out at minColumnWidth");
            assertTrue(horizontalScrollBarVisible(board), "board scrolls once columns hit the min floor");
        });
    }

    @Test
    public void maxColumnWidthCapsStretch() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setMaxColumnWidth(240.0);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            // fill (~286) exceeds the 240 cap → width pinned to 240; the block is centered.
            double content = contentWidth(board);
            double startX = (content - (240.0 * 3.0 + 24.0)) / 2.0;
            Region a = boxOf(board, "A");
            assertEquals(240.0, a.getWidth(), 2.0, "stretch is capped at maxColumnWidth");
            assertEquals(startX, a.getLayoutX(), 3.0, "the capped block is centered");
        });
    }

    @Test
    public void columnReorderCommitsUnderStretch() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setColumnReorderEnabled(true);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            dragColumn(board, "A", "B");
            pump(board);
            assertEquals(List.of("B", "A", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "reorder still commits when columns are stretched to fill");
        });
    }

    @Test
    public void minZeroShrinksToNothingWithoutScrolling() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setMinColumnWidth(0.0);   // 0 is a real floor: shrink freely, never scroll
            board.setAnimated(false);
            pump(host(board, 300, 400));
            Region a = boxOf(board, "A");
            assertTrue(a.getWidth() < 150.0, "columns shrink well below pref toward 0: " + a.getWidth());
            assertFalse(horizontalScrollBarVisible(board), "min 0 never scrolls, it keeps shrinking");
        });
    }

    @Test
    public void defaultMinDoesNotShrinkAndScrolls() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setAnimated(false);
            // Default minColumnWidth is USE_COMPUTED_SIZE (negative) — no shrink.
            pump(host(board, 300, 400));
            Region a = boxOf(board, "A");
            assertEquals(200.0, a.getWidth(), 2.0, "default keeps columns at prefColumnWidth");
            assertTrue(horizontalScrollBarVisible(board), "default scrolls instead of shrinking");
        });
    }

    @Test
    public void endJustifyHugsRightEdge() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.END);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            double content = contentWidth(board);
            double startX = content - (200.0 * 3.0 + 24.0);   // block pushed to the right
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertEquals(startX, a.getLayoutX(), 3.0, "END pushes the block to the right edge");
            assertEquals(content, c.getLayoutX() + c.getWidth(), 3.0, "last column hugs the right edge");
            assertEquals(200.0, a.getWidth(), 2.0, "END only positions, keeps pref width");
        });
    }

    @Test
    public void spaceBetweenSpreadsInnerGaps() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.SPACE_BETWEEN);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            double content = contentWidth(board);
            Region a = boxOf(board, "A");
            Region b = boxOf(board, "B");
            Region c = boxOf(board, "C");
            assertEquals(0.0, a.getLayoutX(), 1.0, "first column hugs the left edge");
            assertEquals(content, c.getLayoutX() + c.getWidth(), 3.0, "last column hugs the right edge");
            double gapAB = b.getLayoutX() - (a.getLayoutX() + a.getWidth());
            double gapBC = c.getLayoutX() - (b.getLayoutX() + b.getWidth());
            assertEquals(gapAB, gapBC, 1.0, "inner gaps are equal");
            assertTrue(gapAB > 12.0, "inner gaps grew beyond the base spacing");
        });
    }

    @Test
    public void spaceEvenlyBalancesEdgeGaps() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.SPACE_EVENLY);
            board.setAnimated(false);
            pump(host(board, 900, 400));
            double content = contentWidth(board);
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            double leading = a.getLayoutX();
            double trailing = content - (c.getLayoutX() + c.getWidth());
            assertEquals(leading, trailing, 1.5, "SPACE_EVENLY balances the two edge gaps");
            assertTrue(leading > 1.0, "edge gaps are non-zero");
            assertEquals(200.0, a.getWidth(), 2.0, "SPACE_EVENLY only positions, keeps pref width");
        });
    }

    @Test
    public void hidingLastColumnUnderStretchLeavesNoTrailingGap() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setAnimated(false);
            RXKanbanColumn<String> c = board.getColumns().get(2);
            pump(host(board, 900, 400));
            c.setVisible(false);
            pump(board);
            double content = contentWidth(board);
            double fill = (content - 12.0) / 2.0;   // 2 shown columns, ONE gap
            Region a = boxOf(board, "A");
            Region b = boxOf(board, "B");
            assertEquals(fill, a.getWidth(), 2.0, "survivors fill the width across a single gap");
            assertEquals(content, b.getLayoutX() + b.getWidth(), 3.0,
                    "the last visible column hugs the right edge — no phantom trailing gap");
        });
    }

    @Test
    public void hidingColumnUnderStretchRefillsSurvivors() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setPrefColumnWidth(200.0);
            board.setColumnSpacing(12.0);
            board.setColumnsJustify(RXItemsJustify.STRETCH);
            board.setAnimated(false);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 400));
            double before = boxOf(board, "A").getWidth();
            b.setVisible(false);
            pump(board);
            double content = contentWidth(board);
            Region a = boxOf(board, "A");
            Region c = boxOf(board, "C");
            assertTrue(a.getWidth() > before + 100.0, "survivors grow to refill the freed space");
            assertEquals((content - 12.0) / 2.0, a.getWidth(), 2.0, "two survivors share the width");
            assertEquals(content, c.getLayoutX() + c.getWidth(), 3.0, "survivors still fill to the right edge");
        });
    }

    // ==================== Column level (hide / reorder) ====================

    @Test
    public void hiddenColumnDisappearsCompletely() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            board.setAnimated(false);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));

            Region colA = (Region) headerOf(board, "A").getParent();
            Region colB = (Region) headerOf(board, "B").getParent();
            double expandedWidth = colA.getWidth();
            assertTrue(expandedWidth > 200.0, "shown column near prefColumnWidth");
            double bShownX = colB.getLayoutX();

            a.setVisible(false);
            pump(board);

            assertTrue(colA.getWidth() < 1.0, "hidden column has zero width: " + colA.getWidth());
            assertFalse(colA.isVisible(), "column is fully hidden");
            // The neighbour closes up into the vacated space (width + gap both gone).
            assertTrue(colB.getLayoutX() < bShownX - 100.0, "sibling column slides left over the hidden one");

            a.setVisible(true);
            pump(board);
            assertTrue(colA.isVisible(), "showing restores the column");
            assertTrue(colA.getWidth() > 200.0, "shown width restored");
        });
    }

    @Test
    public void hiddenColumnSurvivesReorderAndReShows() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            pump(host(board, 1200, 500));
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            RXKanbanColumn<String> c = board.getColumns().get(2);
            Region colC = (Region) headerOf(board, "C").getParent();

            c.setVisible(false);
            pump(board);
            assertFalse(colC.isVisible(), "C hidden");

            // Reorder so C is no longer at index 2 (what a header drag does internally).
            board.getColumns().setAll(c, a, b);
            pump(board);
            assertEquals(0, board.getColumns().indexOf(c), "C moved to the front");
            assertFalse(colC.isVisible(), "C stays hidden by identity across the reorder");

            // Re-showing the SAME column object works regardless of its new index —
            // this is why callers must toggle by identity, not by a stale index.
            c.setVisible(true);
            pump(board);
            assertTrue(colC.isVisible(), "C re-shows by identity after reorder");
            assertTrue(colC.getWidth() > 200.0, "C width restored");
        });
    }

    @Test
    public void columnReorderWithHiddenColumnCommitsCorrectOrder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1);
            board.setColumnReorderEnabled(true);
            board.setAnimated(false);
            board.getColumns().get(1).setVisible(false);   // hide B (index 1)
            pump(host(board, 1200, 400));
            dragColumn(board, "A", "C");   // drag A past visible C's center
            pump(board);
            assertEquals(List.of("C", "B", "A", "D"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "visible [A,C,D] -> [C,A,D]; hidden B stays pinned at its absolute slot (index 1)");
        });
    }

    @Test
    public void columnReorderWithLeadingHiddenColumnPinsHiddenSlot() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("H", 1, "A", 1, "B", 1);
            board.setColumnReorderEnabled(true);
            board.setAnimated(false);
            board.getColumns().get(0).setVisible(false);   // hide the LEADING column H
            pump(host(board, 1000, 400));

            // Drag B leftward, releasing left of A's centre so it lands before A.
            Node headerB = headerOf(board, "B");
            Bounds bb = headerB.localToScene(headerB.getBoundsInLocal());
            Bounds ab = headerOf(board, "A").localToScene(headerOf(board, "A").getBoundsInLocal());
            double sx = (bb.getMinX() + bb.getMaxX()) / 2.0;
            double sy = (bb.getMinY() + bb.getMaxY()) / 2.0;
            double targetX = ab.getMinX() + 5.0;   // inside A but left of its centre
            headerB.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerB));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx - 12.0, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, targetX, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, targetX, sy, board));
            pump(board);

            assertEquals(List.of("H", "B", "A"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "visible [A,B] -> [B,A]; leading hidden H stays pinned at index 0");
        });
    }

    @Test
    public void columnMovedEventToIndexIsFinalAbsoluteSlotWithHiddenColumn() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 1, "B", 1, "C", 1, "D", 1);
            board.setColumnReorderEnabled(true);
            board.setAnimated(false);
            board.getColumns().get(1).setVisible(false);   // hide B (index 1)
            AtomicReference<RXKanbanColumnMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnColumnMoved(fired::set);
            pump(host(board, 1200, 400));
            dragColumn(board, "A", "C");   // commits [C, B, A, D]
            pump(board);

            RXKanbanColumnMovedEvent<String> event = fired.get();
            assertNotNull(event, "RXKanbanColumnMovedEvent fired");
            assertEquals(0, event.getFromIndex());
            // toIndex is the moved column's FINAL absolute slot (A in [C,B,A,D]), NOT a plain
            // remove/add target — the contract a consumer must reproduce.
            assertEquals(2, event.getToIndex(), "toIndex is A's index in the committed order");
            assertEquals(event.getToIndex(), board.getColumns().indexOf(event.getColumn()),
                    "toIndex matches where the moved column actually landed");
        });
    }

    @Test
    public void columnReorderNoOpWithLeadingHiddenColumnDoesNotMutate() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("H", 1, "A", 1, "B", 1);
            board.setColumnReorderEnabled(true);
            board.setAnimated(false);
            board.getColumns().get(0).setVisible(false);   // hide the LEADING column H
            AtomicReference<RXKanbanColumnMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnColumnMoved(fired::set);
            pump(host(board, 1000, 400));

            // Drag A a little (past the threshold) but drop it where it already sits among
            // the visible columns (left of B's centre) -> a visible no-op.
            Node headerA = headerOf(board, "A");
            Bounds hb = headerA.localToScene(headerA.getBoundsInLocal());
            double sx = (hb.getMinX() + hb.getMaxX()) / 2.0;
            double sy = (hb.getMinY() + hb.getMaxY()) / 2.0;
            headerA.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerA));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 20.0, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, sx + 20.0, sy, board));
            pump(board);

            assertNull(fired.get(), "a visible no-op fires no RXKanbanColumnMovedEvent");
            assertEquals(List.of("H", "A", "B"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "the hidden leading column is not shuffled by a no-op drop");
        });
    }

    @Test
    public void wipOverLimitTogglesPseudoAndCountLabel() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("Doing", 3);
            RXKanbanColumn<String> doing = board.getColumns().get(0);
            doing.setWipLimit(2);
            pump(host(board, 400, 400));
            Region box = boxOf(board, "Doing");
            Label wip = (Label) box.lookup(".wip-indicator");
            assertNotNull(wip, "wip indicator present");
            assertTrue(hasPseudo(box, "over-limit"), "3 cards over a limit of 2 sets :over-limit");
            assertEquals("3/2", wip.getText());
            doing.getCards().remove(0);
            pump(board);
            assertFalse(hasPseudo(box, "over-limit"), "2 cards at a limit of 2 is not over the limit");
            assertEquals("2/2", wip.getText());
        });
    }

    @Test
    public void columnDragOpensLiveMakeWayGap() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            pump(host(board, 1200, 500));

            Node headerA = headerOf(board, "A");
            Node headerB = headerOf(board, "B");
            Region colB = (Region) headerB.getParent();
            double bNaturalX = colB.getLayoutX();

            Bounds ha = headerA.localToScene(headerA.getBoundsInLocal());
            Bounds hb = headerB.localToScene(headerB.getBoundsInLocal());
            double sx = (ha.getMinX() + ha.getMaxX()) / 2.0;
            double sy = (ha.getMinY() + ha.getMaxY()) / 2.0;
            double pastB = (hb.getMinX() + hb.getMaxX()) / 2.0 + 6.0;

            // Press A's header and hover past B WITHOUT releasing.
            headerA.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, headerA));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, pastB, sy, board));
            pump(board);

            // Mid-drag (before release) the neighbour parts to open a slot for A.
            assertTrue(colB.getLayoutX() < bNaturalX - 100.0,
                    "column B slides aside to make way mid-drag: " + colB.getLayoutX() + " vs " + bNaturalX);

            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, pastB, sy, board));
        });
    }

    @Test
    public void columnReorderMovesByIndex() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            AtomicReference<RXKanbanColumnMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnColumnMoved(fired::set);
            pump(host(board, 1200, 500));

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("B", "A", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "A reordered to index 1");
            RXKanbanColumnMovedEvent<String> event = fired.get();
            assertNotNull(event, "RXKanbanColumnMovedEvent fired");
            assertEquals(0, event.getFromIndex());
            assertEquals(1, event.getToIndex());
        });
    }

    @Test
    public void columnReorderPreservesSelection() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            pump(host(board, 1200, 500));

            press(cellByText(board, "A1"));
            pump(board);
            assertSame(a, board.getSelectedColumn(), "column A card selected before reorder");
            assertEquals(1, board.getSelectedCardIndex());

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("B", "A", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList());
            // The atomic commit keeps A continuously present, so its selection survives.
            assertSame(a, board.getSelectedColumn(), "selection preserved across reorder");
            assertEquals(1, board.getSelectedCardIndex(), "selected index preserved across reorder");
        });
    }

    @Test
    public void columnReorderWithNullDurationDoesNotThrow() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setColumnReorderEnabled(true);
            // animated stays true (default); a null duration means "no animation" and must
            // NOT be handed to the glide Timeline.
            board.setAnimationDuration(null);
            pump(host(board, 1200, 500));

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("B", "A", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "reorder commits with a null (disabled) animation duration and no exception");
        });
    }

    @Test
    public void columnReorderVetoedLeavesOrder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            board.setOnColumnMoved(Event::consume);
            pump(host(board, 1200, 500));

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("A", "B", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "consumed reorder leaves the column order unchanged");
        });
    }

    @Test
    public void columnReorderConsumedOnAParentLeavesOrder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            board.setColumnReorderEnabled(true);
            StackPane root = host(board, 1200, 500);
            root.addEventHandler(RXKanbanColumnMovedEvent.COLUMN_MOVED, Event::consume);
            pump(root);

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("A", "B", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "a parent's veto leaves the column order unchanged");
        });
    }

    @Test
    public void columnReorderDisabledIgnoresHeaderDrag() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = threeColumnBoard();
            board.setAnimated(false);
            // columnReorderEnabled defaults false.
            AtomicReference<RXKanbanColumnMovedEvent<String>> fired = new AtomicReference<>();
            board.setOnColumnMoved(fired::set);
            pump(host(board, 1200, 500));

            dragColumn(board, "A", "B");
            pump(board);

            assertEquals(List.of("A", "B", "C"),
                    board.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                    "no reorder when columnReorderEnabled=false");
            assertTrue(fired.get() == null, "no event when reorder disabled");
        });
    }

    /**
     * Verifies a dragged column takes a neighbour's place once it covers more than half
     * of it, in both directions, whatever the grab point.
     */
    @Test
    public void columnTakesNeighbourPlaceOnceItCoversMoreThanHalf() throws Exception {
        onFx(() -> {
            for (double beyond : new double[]{-2.0, 2.0}) {
                boolean passes = beyond > 0.0;

                // Grabbed near its left edge and moved right: its right edge meets B's center.
                RXKanbanView<String> right = threeColumnBoard();
                right.setAnimated(false);
                right.setColumnReorderEnabled(true);
                pump(host(right, 1200, 500));
                Region a = boxOf(right, "A");
                Region b = boxOf(right, "B");
                double dx = b.getLayoutX() + b.getWidth() / 2.0 - (a.getLayoutX() + a.getWidth()) + beyond;
                dragHeaderBy(right, "A", 4.0, dx);
                pump(right);
                assertEquals(passes ? List.of("B", "A", "C") : List.of("A", "B", "C"),
                        right.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                        "A's right edge " + beyond + " px past B's center");

                // Grabbed near its right edge and moved left: its left edge meets B's center.
                RXKanbanView<String> left = threeColumnBoard();
                left.setAnimated(false);
                left.setColumnReorderEnabled(true);
                pump(host(left, 1200, 500));
                Region c = boxOf(left, "C");
                Region b2 = boxOf(left, "B");
                double dx2 = b2.getLayoutX() + b2.getWidth() / 2.0 - c.getLayoutX() - beyond;
                dragHeaderBy(left, "C", c.getWidth() - 4.0, dx2);
                pump(left);
                assertEquals(passes ? List.of("A", "C", "B") : List.of("A", "B", "C"),
                        left.getColumns().stream().map(RXKanbanColumn::getTitle).toList(),
                        "C's left edge " + beyond + " px past B's center");
            }
        });
    }

    /**
     * Verifies a column grabbed while it still glides into place stays under the pointer
     * after the glide would have ended.
     */
    @Test
    public void columnGrabbedMidGlideStaysUnderThePointer() throws Exception {
        final double durationMillis = 1200.0;
        AtomicReference<RXKanbanView<String>> board = new AtomicReference<>();
        AtomicReference<StackPane> root = new AtomicReference<>();
        AtomicReference<double[]> expected = new AtomicReference<>();
        onFx(() -> {
            board.set(threeColumnBoard());
            board.get().setColumnReorderEnabled(true);
            board.get().setAnimationDuration(Duration.millis(durationMillis));
            board.get().setAnimationInterpolator(Interpolator.LINEAR);
            board.get().setAnimated(true);
            root.set(host(board.get(), 1200, 500));
            pump(root.get());
            // Drop A just past half of B, so it glides the rest of the way into its new slot.
            Region a = boxOf(board.get(), "A");
            Region b = boxOf(board.get(), "B");
            double dx = b.getLayoutX() + b.getWidth() / 2.0 - (a.getLayoutX() + a.getWidth()) + 2.0;
            dragHeaderBy(board.get(), "A", 4.0, dx);
            pump(root.get());
        });
        waitForFx(durationMillis / 4.0);
        onFx(() -> {
            Region a = boxOf(board.get(), "A");
            assertTrue(Math.abs(a.getTranslateX()) > 1.0, "A is mid-glide: " + a.getTranslateX());
            double shownX = a.getLayoutX() + a.getTranslateX();
            Node header = headerOf(board.get(), "A");
            Bounds hb = header.localToScene(header.getBoundsInLocal());
            double px = hb.getMinX() + 4.0;
            double sy = (hb.getMinY() + hb.getMaxY()) / 2.0;
            header.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, px, sy, header));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, px + 12.0, sy, board.get()));
            board.get().fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, px + 20.0, sy, board.get()));
            expected.set(new double[]{shownX + 20.0, px + 20.0, sy});
        });
        waitForFx(durationMillis);
        onFx(() -> {
            Region a = boxOf(board.get(), "A");
            assertEquals(expected.get()[0], a.getLayoutX() + a.getTranslateX(), 1.0,
                    "the grabbed column stays where the pointer holds it");
            board.get().fireEvent(mouse(MouseEvent.MOUSE_RELEASED, expected.get()[1], expected.get()[2],
                    board.get()));
        });
    }

    // ==================== Render scale ====================

    /**
     * Verifies a board switched to a new render scale lays out like one built at that
     * scale, for every pair of five scales: the scroll bar of each column and the board's
     * own are measured again, and the columns move to the new pixel grid.
     */
    @Test
    public void scaleSwitchMeasuresTheScrollBarsAgain() throws Exception {
        onFx(() -> {
            double[] scales = {1.0, 1.25, 1.5, 1.75, 2.0};
            for (double from : scales) {
                for (double to : scales) {
                    if (from == to) {
                        continue;
                    }
                    RXKanbanView<String> fresh = board("A", 60, "B", 60, "C", 60);
                    scaledHost(fresh, to);
                    RXKanbanView<String> switched = board("A", 60, "B", 60, "C", 60);
                    Stage stage = scaledHost(switched, from);
                    stage.setRenderScaleX(to);
                    stage.setRenderScaleY(to);
                    pump((Region) switched.getParent());
                    List<String> expected = scrollBarsAndColumns(fresh);
                    assertEquals(7, expected.size(), "setup: three column bars, the board's bar and three columns");
                    assertEquals(expected, scrollBarsAndColumns(switched), "from " + from + " to " + to);
                }
            }
        });
    }

    /**
     * Verifies a column that keeps its size across a render scale change has its scroll
     * bar measured again all the same: nothing lays such a column out unless the skin
     * asks. With a padding of whole pixels and a header of a fixed height, on a board
     * that does not scroll sideways, the columns are the same at 1.0 and 2.0.
     */
    @Test
    public void scaleSwitchReachesAColumnThatKeepsItsSize() throws Exception {
        onFx(() -> {
            RXKanbanView<String> fresh = fixedHeaderBoard();
            scaledHost(fresh, 2.0);
            RXKanbanView<String> switched = fixedHeaderBoard();
            Stage stage = scaledHost(switched, 1.0);
            List<String> before = viewports(switched);
            double breadthBefore = verticalBars(switched).get(0).getWidth();
            stage.setRenderScaleX(2.0);
            stage.setRenderScaleY(2.0);
            pump((Region) switched.getParent());
            assertEquals(before, viewports(switched), "setup: the columns keep their size");
            assertNotEquals(breadthBefore, verticalBars(fresh).get(0).getWidth(), 1.0e-9,
                    "setup: the breadth of the bar depends on the render scale");
            assertEquals(scrollBarsAndColumns(fresh), scrollBarsAndColumns(switched));
        });
    }

    /**
     * Verifies a disposed skin no longer watches the render scale: the watch listens on
     * the board, which would keep the skin reachable.
     */
    @Test
    public void disposedSkinStopsWatchingTheRenderScale() throws Exception {
        List<WeakReference<Object>> disposed = new ArrayList<>();
        List<Object> kept = new ArrayList<>();
        onFx(() -> {
            RXKanbanView<String> board = board("A", 6, "B", 6);
            scaledHost(board, 1.25);
            StackPane root = (StackPane) board.getParent();
            disposed.add(new WeakReference<>(board.getSkin()));
            board.setSkin(null);
            pump(root);
            root.getChildren().remove(board);
            kept.add(board);
        });
        for (int i = 0; i < 50 && disposed.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(disposed.get(0).get(), "the disposed skin is not kept by the board");
        assertEquals(1, kept.size(), "the board itself is still reachable");
    }

    // ==================== Long-lived models ====================

    /**
     * Verifies long-lived column models, still reachable, do not keep a board that was
     * laid out in a scene and then dropped: neither the columns' properties nor their
     * cards lists may hold it.
     */
    @Test
    public void longLivedColumnModelsDoNotKeepTheBoard() throws Exception {
        ObservableList<RXKanbanColumn<String>> shared = FXCollections.observableArrayList();
        for (String title : new String[] {"A", "B"}) {
            RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
            for (int c = 0; c < 6; c++) {
                column.getCards().add("card-" + c);
            }
            shared.add(column);
        }
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXKanbanView<String> board = new RXKanbanView<>(shared);
            pump(host(board, 600, 400));
            dropped.add(new WeakReference<>(board));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "the column models do not keep the board");
        assertEquals(2, shared.size(), "the column models themselves are still reachable");
    }

    /**
     * Verifies a long-lived cards list, still reachable, does not keep a board that was
     * laid out in a scene and then dropped.
     */
    @Test
    public void longLivedCardsListDoesNotKeepTheBoard() throws Exception {
        ObservableList<String> cards = FXCollections.observableArrayList("card-0", "card-1", "card-2");
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXKanbanView<String> board = new RXKanbanView<>();
            board.getColumns().add(new RXKanbanColumn<>("A", cards));
            pump(host(board, 600, 400));
            dropped.add(new WeakReference<>(board));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "the cards list does not keep the board");
        assertEquals(3, cards.size(), "the cards list itself is still reachable");
    }

    /**
     * Verifies replacing a column model moves the listening with it: the retired box no
     * longer follows the old model, and the new model drives the board.
     */
    @Test
    public void replacedColumnModelNoLongerDrivesItsRetiredBox() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            StackPane root = host(board, 600, 400);
            pump(root);
            RXKanbanColumn<String> previous = board.getColumns().get(0);
            Region retired = boxOf(board, "A");
            RXKanbanColumn<String> replacement = new RXKanbanColumn<>("C");
            board.getColumns().set(0, replacement);
            pump(root);

            previous.setTitle("A renamed");
            previous.getCards().add("card-3");
            Set<String> retiredTexts = new HashSet<>();
            for (Node node : retired.lookupAll(".label")) {
                if (node instanceof Label label) {
                    retiredTexts.add(label.getText());
                }
            }
            assertTrue(retiredTexts.contains("A") && retiredTexts.contains("3"),
                    "the retired box no longer follows the old model: " + retiredTexts);

            replacement.setTitle("C renamed");
            replacement.getCards().add("new card");
            pump(root);
            assertTrue(labelTexts(board).contains("C renamed"), "the new model's title is shown");
            assertNotNull(cellByText(board, "new card"), "the new model's card is shown");
        });
    }

    // ==================== Skin replacement ====================

    /**
     * Verifies a replaced skin takes its own nodes out of the board: JavaFX leaves them
     * there, under the new skin's, and the old horizontal scroll bar would keep showing.
     */
    @Test
    public void replacedSkinTakesItsNodesAway() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 6, "B", 6, "C", 6);
            scaledHost(board, 1.0);
            StackPane root = (StackPane) board.getParent();
            assertEquals(1, visibleHorizontalBars(board).size(), "setup: three columns scroll sideways");
            List<Node> old = new ArrayList<>(board.getChildrenUnmodifiable());

            board.setSkin(new RXKanbanViewSkin<>(board) { });
            pump(root);

            for (Node node : old) {
                assertNull(node.getParent(), "a node of the old skin is left in the board: " + node);
            }
            assertEquals(old.size(), board.getChildrenUnmodifiable().size(), "the new skin's nodes only");
            List<ScrollBar> bars = visibleHorizontalBars(board);
            assertEquals(1, bars.size(), "one horizontal scroll bar shows");
            assertSame(board, bars.get(0).getParent(), "the new skin's scroll bar");
            assertEquals(3, board.lookupAll(".column").size(), "the new skin's columns only");
        });
    }

    /**
     * Verifies a replaced skin lets go of the board's placeholder: a skin of another class
     * that shows none leaves the node free, and the board holds the new skin's node only.
     */
    @Test
    public void replacedSkinLetsGoOfThePlaceholder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = new RXKanbanView<>();
            Label placeholder = new Label("No columns");
            board.setPlaceholder(placeholder);
            StackPane root = host(board, 400.0, 300.0);
            pump(root);
            assertTrue(placeholder.getParent() != null && placeholder.getParent().isVisible(),
                    "setup: the empty board shows its placeholder");
            Rectangle marker = new Rectangle(4.0, 4.0);

            board.setSkin(new SkinBase<>(board) {
                {
                    getChildren().add(marker);
                }
            });
            pump(root);

            assertEquals(List.of(marker), board.getChildrenUnmodifiable(), "the new skin's node only");
            assertNull(placeholder.getParent(), "the placeholder is let go");
        });
    }

    @Test
    public void cardCellFactoryChangeEmptiesDiscardedCells() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 2);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardCell<?>> discarded = new ArrayList<>();
            for (Node node : board.lookupAll(".rx-kanban-card-cell")) {
                if (node instanceof RXKanbanCardCell<?> cell && !cell.isEmpty()) {
                    discarded.add(cell);
                }
            }
            assertEquals(5, discarded.size());

            board.setCardCellFactory(view -> new RXKanbanCardCell<>());
            pump(root);

            for (RXKanbanCardCell<?> cell : discarded) {
                assertEquals(-1, cell.getIndex(), "discarded card is parked");
                assertTrue(cell.isEmpty(), "discarded card received the empty update");
            }
        });
    }

    // ==================== Helpers ====================

    // Lays the board out in a stage of the given render scale, 700 wide: three default
    // columns scroll sideways in it, two do not. The stage is never shown: it only
    // supplies the scale.
    private static Stage scaledHost(RXKanbanView<?> board, double scale) {
        StackPane root = new StackPane(board);
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 700, 300));
        stage.setRenderScaleX(scale);
        stage.setRenderScaleY(scale);
        pump(root);
        return stage;
    }

    private static List<ScrollBar> visibleHorizontalBars(RXKanbanView<?> board) {
        List<ScrollBar> bars = new ArrayList<>();
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL && bar.isVisible()) {
                bars.add(bar);
            }
        }
        return bars;
    }

    private static RXKanbanView<String> fixedHeaderBoard() {
        RXKanbanView<String> board = board("A", 60, "B", 60);
        board.setPadding(new Insets(8.0));
        board.setColumnHeaderFactory(column -> {
            Region header = new Region();
            header.setPrefHeight(30.0);
            return header;
        });
        return board;
    }

    private static List<ScrollBar> verticalBars(RXKanbanView<?> board) {
        List<ScrollBar> bars = new ArrayList<>();
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL && bar.isVisible()) {
                bars.add(bar);
            }
        }
        return bars;
    }

    private static List<String> viewports(RXKanbanView<?> board) {
        List<String> rows = new ArrayList<>();
        for (Node node : board.lookupAll(".viewport")) {
            rows.add(inScene("viewport", node));
        }
        return rows;
    }

    // Every visible scroll bar and every column with its bounds in the scene, to a
    // thousandth of a pixel: scene bounds carry float precision.
    private static List<String> scrollBarsAndColumns(RXKanbanView<?> board) {
        List<String> rows = new ArrayList<>();
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.isVisible()) {
                rows.add(inScene(bar.getOrientation() + " bar", bar));
            }
        }
        for (Node node : board.lookupAll(".column")) {
            rows.add(inScene("column", node));
        }
        return rows;
    }

    private static String inScene(String name, Node node) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        return String.format("%s x %.3f y %.3f w %.3f h %.3f", name, bounds.getMinX(), bounds.getMinY(),
                bounds.getWidth(), bounds.getHeight());
    }

    private static RXKanbanView<String> threeColumnBoard() {
        RXKanbanView<String> board = new RXKanbanView<>();
        ObservableList<RXKanbanColumn<String>> columns = FXCollections.observableArrayList();
        for (String title : List.of("A", "B", "C")) {
            RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
            column.getCards().addAll(title + "0", title + "1");
            columns.add(column);
        }
        board.setColumns(columns);
        return board;
    }

    private static Region boxOf(RXKanbanView<?> board, String title) {
        return (Region) headerOf(board, title).getParent();
    }

    // The columns are laid out inside the board's padding, so column x is 0-based at the
    // left content edge and the usable width is the board width minus its insets.
    private static double contentWidth(RXKanbanView<?> board) {
        return board.getWidth() - board.getInsets().getLeft() - board.getInsets().getRight();
    }

    private static boolean horizontalScrollBarVisible(RXKanbanView<?> board) {
        for (Node n : board.lookupAll(".scroll-bar")) {
            if (n instanceof ScrollBar sb && sb.getOrientation() == Orientation.HORIZONTAL && sb.isVisible()) {
                return true;
            }
        }
        return false;
    }

    private static Node headerOf(RXKanbanView<?> board, String title) {
        for (Node h : board.lookupAll(".header")) {
            for (Node l : h.lookupAll(".label")) {
                if (l instanceof Label label && title.equals(label.getText())) {
                    return h;
                }
            }
        }
        return null;
    }

    private static void dragColumn(RXKanbanView<?> board, String from, String pastCenterOf) {
        Node header = headerOf(board, from);
        Node target = headerOf(board, pastCenterOf);
        Bounds hb = header.localToScene(header.getBoundsInLocal());
        Bounds tb = target.localToScene(target.getBoundsInLocal());
        double sx = (hb.getMinX() + hb.getMaxX()) / 2.0;
        double sy = (hb.getMinY() + hb.getMaxY()) / 2.0;
        double targetX = (tb.getMinX() + tb.getMaxX()) / 2.0 + 6.0;
        header.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, header));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12.0, sy, board));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, targetX, sy, board));
        board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, targetX, sy, board));
    }

    // Presses the column's header grabX px right of the column's left edge, drags by dx
    // and releases there.
    private static void dragHeaderBy(RXKanbanView<?> board, String title, double grabX, double dx) {
        Node header = headerOf(board, title);
        Region box = boxOf(board, title);
        Bounds bb = box.localToScene(box.getLayoutBounds());
        Bounds hb = header.localToScene(header.getBoundsInLocal());
        double sx = bb.getMinX() + grabX;
        double sy = (hb.getMinY() + hb.getMaxY()) / 2.0;
        header.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, header));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + Math.signum(dx) * 12.0, sy, board));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + dx, sy, board));
        board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, sx + dx, sy, board));
    }

    private static RXKanbanView<String> twoColumnBoard() {
        RXKanbanView<String> board = new RXKanbanView<>();
        RXKanbanColumn<String> a = new RXKanbanColumn<>("A");
        a.getCards().addAll("A0", "A1", "A2");
        RXKanbanColumn<String> b = new RXKanbanColumn<>("B");
        b.getCards().addAll("B0", "B1");
        board.setColumns(FXCollections.observableArrayList(a, b));
        return board;
    }

    private static double[] center(Node node) {
        Bounds b = node.localToScene(node.getBoundsInLocal());
        return new double[]{(b.getMinX() + b.getMaxX()) / 2.0, (b.getMinY() + b.getMaxY()) / 2.0};
    }

    private static void dragTo(RXKanbanView<?> board, Node source, double[] target) {
        Bounds sb = source.localToScene(source.getBoundsInLocal());
        double sx = (sb.getMinX() + sb.getMaxX()) / 2.0;
        double sy = (sb.getMinY() + sb.getMaxY()) / 2.0;
        source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, sx, sy, source));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, sx + 12, sy + 12, board));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
        board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));
    }

    private static MouseEvent mouse(EventType<MouseEvent> type, double sceneX, double sceneY, Node pick) {
        return new MouseEvent(type, sceneX, sceneY, sceneX, sceneY, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(pick, sceneX, sceneY));
    }

    // A secondary-button press while the primary is still held down (both buttons down).
    private static void secondaryPress(Node target, double sceneX, double sceneY) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, sceneX, sceneY, sceneX, sceneY,
                MouseButton.SECONDARY, 1, false, false, false, false, true, false, true, false, false, true,
                new PickResult(target, sceneX, sceneY)));
    }

    // A secondary-button press on its own (no other button down).
    private static void secondaryClick(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.SECONDARY, 1,
                false, false, false, false, false, false, true, false, true, true,
                new PickResult(target, 5, 5)));
    }

    // Release the secondary button while the primary is still held down.
    private static void secondaryRelease(Node target, double sceneX, double sceneY) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, sceneX, sceneY, sceneX, sceneY,
                MouseButton.SECONDARY, 1, false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, sceneX, sceneY)));
    }

    private static void press(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void doubleClick(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void key(Node target, KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static boolean hasPseudo(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals(name));
    }


    @Test
    public void recycledCardKeepsItsRippleClip() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3);
            StackPane root = host(board, 400, 500);
            pump(root);
            RXKanbanCardCell<?> cell = cellByText(board, "card-0");
            Node rippleLayer = cell.getChildrenUnmodifiable().get(0);
            assertNotNull(rippleLayer.getClip(), "the ripple layer is clipped to the rounded card");
            Event.fireEvent(cell, mouse(MouseEvent.MOUSE_ENTERED, 5, 5, cell));
            int index = cell.getIndex();

            // Moving the hovered card re-indexes its cell at an unchanged size, so it is not re-laid out.
            ObservableList<String> cards = board.getColumns().get(0).getCards();
            cards.add(cards.remove(0));
            pump(root);
            assertNotEquals(index, cell.getIndex(), "the cell was re-indexed");
            Event.fireEvent(cell, mouse(MouseEvent.MOUSE_EXITED, 5, 5, cell));
            Event.fireEvent(cell, mouse(MouseEvent.MOUSE_ENTERED, 5, 5, cell));
            assertNotNull(rippleLayer.getClip(), "the hover overlay of a recycled card stays clipped");
        });
    }

    @Test
    public void cardRecycledMidPressDropsThePressTint() throws Exception {
        AtomicReference<StackPane> root = new AtomicReference<>();
        AtomicReference<RXKanbanView<String>> board = new AtomicReference<>();
        AtomicReference<RXKanbanCardCell<?>> cell = new AtomicReference<>();
        onFx(() -> {
            board.set(board("A", 3));
            root.set(host(board.get(), 400, 500));
            pump(root.get());
            cell.set(cellByText(board.get(), "card-0"));
            Event.fireEvent(cell.get(), mouse(MouseEvent.MOUSE_ENTERED, 5, 5, cell.get()));
            Event.fireEvent(cell.get(), mouse(MouseEvent.MOUSE_PRESSED, 5, 5, cell.get()));
        });
        waitForFx(400);
        onFx(() -> {
            RippleLayer layer = (RippleLayer) cell.get().getChildrenUnmodifiable().get(0);
            Node overlay = layer.lookup(".state-overlay");
            double pressedOpacity = overlay.getOpacity();
            assertTrue(pressedOpacity > 0.0, "the held press tinted the overlay");

            ObservableList<String> cards = board.get().getColumns().get(0).getCards();
            cards.add(cards.remove(0));
            pump(root.get());
            assertTrue(layer.getOverlayTargetOpacity() < pressedOpacity, "the overlay settles on the hover tier");
            assertTrue(overlay.getOpacity() <= layer.getOverlayTargetOpacity(),
                    "the re-indexed card does not inherit the deeper press tint");
        });
    }

    // ==================== Converter refresh ====================

    @Test
    public void converterChangeRefreshesShownCards() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 2);
            StackPane root = host(board, 900, 500);
            pump(root);
            assertEquals("card-0", cellByText(board, "card-0").getText());
            board.setConverter(new StringConverter<>() {
                @Override
                public String toString(String value) {
                    return "<" + value + ">";
                }

                @Override
                public String fromString(String value) {
                    return value;
                }
            });
            pump(root);
            assertEquals("<card-0>", cellByText(board, "card-0").getText(),
                    "a converter set while the board is shown re-renders the shown cards");
        });
    }

    // ==================== Preferred size ====================

    @Test
    public void boardInVBoxWithoutGrowShowsCards() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            VBox root = new VBox(new Label("toolbar"), board);
            new Scene(root, 900, 700);
            pump(root);
            assertTrue(board.prefWidth(-1) >= 2 * 280.0 + 12.0,
                    "the preferred width lays the shown columns out side by side: " + board.prefWidth(-1));
            assertTrue(board.getHeight() > 0.0, "the board gets a preferred height");
            assertNotNull(cellByText(board, "card-2"), "the cards are shown without vgrow");
        });
    }

    // ==================== Drop commit after a source change ====================

    @Test
    public void dropAfterInsertAboveMovesTheDraggedCard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardMovedEvent<?>> events = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, events::add);
            startCardDrag(board, cellByText(board, "A0"));
            a.getCards().add(0, "X");   // a background sync inserts above the dragged card
            pump(root);
            dropAt(board, center(cellByText(board, "B1")));
            pump(root);
            assertEquals(1, events.size(), "one move event");
            assertEquals(1, events.get(0).getFromIndex(), "the event names where the card is now");
            assertEquals(List.of("X", "A1", "A2"), a.getCards(), "the dragged card left its column");
            assertTrue(b.getCards().contains("A0"), "and landed in the target column");
        });
    }

    @Test
    public void dropAfterTheCardWasRemovedFiresNoMove() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardMovedEvent<?>> events = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, events::add);
            startCardDrag(board, cellByText(board, "A0"));
            a.getCards().remove("A0");   // the card is deleted elsewhere during the drag
            pump(root);
            dropAt(board, center(cellByText(board, "B1")));
            pump(root);
            assertTrue(events.isEmpty(), "a card no longer in its column is not reported as moved");
            assertEquals(List.of("A1", "A2"), a.getCards());
            assertEquals(List.of("B0", "B1"), b.getCards());
        });
    }

    @Test
    public void dropValidatorSeesTheCardBecomeFirstAfterARemovalAbove() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            // The first card of a column must stay in it.
            board.setDropValidator(ctx -> ctx.getTargetColumn() == ctx.getSourceColumn() || ctx.getSourceIndex() != 0);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardMovedEvent<?>> events = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, events::add);
            startCardDrag(board, cellByText(board, "A1"));
            a.getCards().remove("A0");   // a background sync makes the dragged card the first
            pump(root);
            dropAt(board, center(cellByText(board, "B1")));
            pump(root);
            assertTrue(events.isEmpty(), "the validator rejects the now-first card");
            assertEquals(List.of("A1", "A2"), a.getCards());
            assertEquals(List.of("B0", "B1"), b.getCards());
        });
    }

    @Test
    public void dropValidatorRunsAgainOnARelease() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            // The first card of a column must stay in it.
            board.setDropValidator(ctx -> ctx.getTargetColumn() == ctx.getSourceColumn() || ctx.getSourceIndex() != 0);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardMovedEvent<?>> events = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, events::add);
            startCardDrag(board, cellByText(board, "A1"));
            double[] target = center(cellByText(board, "B1"));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));   // valid here
            a.getCards().remove("A0");   // a background sync makes the dragged card the first
            pump(root);
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));   // no move first
            pump(root);
            assertTrue(events.isEmpty(), "the release checks the drop again");
            assertEquals(List.of("A1", "A2"), a.getCards());
            assertEquals(List.of("B0", "B1"), b.getCards());
        });
    }

    @Test
    public void releaseFindsTheDropAgainAfterTheTargetColumnShrinks() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            // The validator reads the card the drop lands under.
            List<Integer> seen = new ArrayList<>();
            board.setDropValidator(ctx -> {
                seen.add(ctx.getTargetIndex());
                int index = ctx.getTargetIndex();
                return index == 0 || ctx.getTargetColumn().getCards().get(index - 1) != null;
            });
            StackPane root = host(board, 900, 500);
            pump(root);
            startCardDrag(board, cellByText(board, "A1"));
            Bounds last = cellByText(board, "B1").localToScene(cellByText(board, "B1").getBoundsInLocal());
            double x = (last.getMinX() + last.getMaxX()) / 2.0;
            double y = last.getMaxY() + 4.0;
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, x, y, board));   // after B1, the end of B
            assertEquals(2, seen.get(seen.size() - 1), "the drop starts at the end of a two-card column");
            b.getCards().remove("B1");   // a background sync shrinks the target column
            pump(root);
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, x, y, board));   // no move first
            pump(root);
            assertEquals(1, seen.get(seen.size() - 1), "the release finds the drop in the column as it is now");
            assertEquals(List.of("B0", "A1"), b.getCards());
            assertEquals(List.of("A0", "A2"), a.getCards());
            Pane overlay = (Pane) board.lookup(".drag-overlay");
            assertTrue(overlay.getChildrenUnmodifiable().isEmpty(), "no ghost stranded on the overlay");
        });
    }

    @Test
    public void releaseCancelsWhenTheAimedColumnWasRemoved() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            RXKanbanColumn<String> c = new RXKanbanColumn<>("C");
            c.getCards().addAll("C0", "C1");
            board.getColumns().add(c);
            StackPane root = host(board, 900, 500);
            pump(root);
            List<RXKanbanCardMovedEvent<?>> events = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, events::add);
            startCardDrag(board, cellByText(board, "A1"));
            double[] target = center(cellByText(board, "B0"));
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
            board.getColumns().remove(b);   // a background sync removes B; C takes its place
            pump(root);
            assertEquals(target[0], center(cellByText(board, "C0"))[0], 1.0,
                    "C is now under the pointer");
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));   // no move first
            pump(root);
            assertTrue(events.isEmpty(), "the drop was aimed at B, so it is cancelled");
            assertEquals(List.of("A0", "A1", "A2"), a.getCards());
            assertEquals(List.of("C0", "C1"), c.getCards());
            Pane overlay = (Pane) board.lookup(".drag-overlay");
            assertTrue(overlay.getChildrenUnmodifiable().isEmpty(), "no ghost stranded on the overlay");
        });
    }

    @Test
    public void moveWithinAColumnStaysInRangeAfterCardsAboveLeave() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            a.getCards().add("A3");   // A = [A0, A1, A2, A3]
            StackPane root = host(board, 900, 500);
            pump(root);
            List<int[]> moves = new ArrayList<>();
            board.addEventHandler(RXKanbanCardMovedEvent.CARD_MOVED, e -> {
                // The application applies the move itself, as the event documents.
                moves.add(new int[]{e.getFromIndex(), e.getToIndex()});
                String card = a.getCards().remove(e.getFromIndex());
                a.getCards().add(e.getToIndex(), card);
                e.consume();
            });
            startCardDrag(board, cellByText(board, "A2"));
            Bounds last = cellByText(board, "A3").localToScene(cellByText(board, "A3").getBoundsInLocal());
            double x = (last.getMinX() + last.getMaxX()) / 2.0;
            double y = last.getMaxY() + 4.0;
            board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, x, y, board));   // after A3
            a.getCards().removeAll("A0", "A1");   // a background sync removes the cards above
            pump(root);
            board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, x, y, board));   // no move first
            pump(root);
            assertEquals(1, moves.size());
            assertEquals(0, moves.get(0)[0]);
            assertEquals(1, moves.get(0)[1], "the last place in a column of two, once A2 is taken out");
            assertEquals(List.of("A3", "A2"), a.getCards());
        });
    }

    @Test
    public void dropValidatorSeesTheCardMoveDownAfterAnInsertAbove() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            List<Integer> seen = new ArrayList<>();
            board.setDropValidator(ctx -> {
                seen.add(ctx.getSourceIndex());
                return ctx.getTargetColumn() == ctx.getSourceColumn() || ctx.getSourceIndex() != 0;
            });
            StackPane root = host(board, 900, 500);
            pump(root);
            startCardDrag(board, cellByText(board, "A0"));
            a.getCards().add(0, "X");   // the dragged card is no longer the first
            pump(root);
            seen.clear();
            dropAt(board, center(cellByText(board, "B1")));
            pump(root);
            assertFalse(seen.isEmpty(), "the validator was consulted over column B");
            assertEquals(1, seen.get(seen.size() - 1), "it sees the card's current index");
            assertEquals(List.of("X", "A1", "A2"), a.getCards());
            assertTrue(b.getCards().contains("A0"), "the drop is allowed and the card moves");
        });
    }

    // ==================== Programmatic selection and focus ====================

    @Test
    public void programmaticSelectAndFocusRefreshShownCards() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            StackPane root = host(board, 900, 500);
            pump(root);
            board.select(b, 1);
            assertTrue(cellByText(board, "B1").isSelected(), "selecting highlights the card");
            board.focus(a, 2);
            assertTrue(hasPseudo(cellByText(board, "A2"), "focused"), "focusing moves the focus ring");
            board.select(a, 0);
            assertFalse(cellByText(board, "B1").isSelected(), "the previous card loses the highlight");
            assertTrue(cellByText(board, "A0").isSelected());
            board.focus(null, -1);
            assertFalse(hasPseudo(cellByText(board, "A2"), "focused"), "clearing the focus drops the ring");
        });
    }

    // ==================== Selection follows the card ====================

    @Test
    public void selectionAndFocusFollowTheCardWhenCardsAreInsertedAbove() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 5);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            StackPane root = host(board, 900, 800);
            pump(root);
            press(cellByText(board, "card-2"));
            a.getCards().add(0, "new");
            pump(root);
            assertEquals("card-2", board.getSelectedCard(), "the selection stays on its card");
            assertEquals(3, board.getSelectedCardIndex());
            assertEquals("card-2", board.getFocusedCard(), "so does the focus");
            assertEquals(3, board.getFocusedCardIndex());
            assertTrue(cellByText(board, "card-2").isSelected());
            assertFalse(cellByText(board, "card-1").isSelected(), "no other card takes the highlight");
            assertTrue(hasPseudo(cellByText(board, "card-2"), "focused"));

            a.getCards().remove("new");
            pump(root);
            assertEquals("card-2", board.getSelectedCard(), "a removal above shifts it back");
            assertEquals(2, board.getSelectedCardIndex());
        });
    }

    @Test
    public void removingTheSelectedCardSelectsThePreviousCard() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 5);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            StackPane root = host(board, 900, 800);
            pump(root);
            press(cellByText(board, "card-2"));
            a.getCards().remove(2);
            pump(root);
            assertEquals("card-1", board.getSelectedCard(), "the card before the removed one is selected");
            assertEquals(1, board.getSelectedCardIndex());
            assertEquals("card-1", board.getFocusedCard());

            press(cellByText(board, "card-0"));
            a.getCards().remove(0);
            pump(root);
            assertEquals("card-1", board.getSelectedCard(), "removing the first card selects the new first");
            assertEquals(0, board.getSelectedCardIndex());
        });
    }

    @Test
    public void selectionFollowsTheCardThroughASort() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 5);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            StackPane root = host(board, 900, 800);
            pump(root);
            press(cellByText(board, "card-1"));
            FXCollections.sort(a.getCards(), Comparator.reverseOrder());
            pump(root);
            assertEquals("card-1", board.getSelectedCard());
            assertEquals(3, board.getSelectedCardIndex());
            assertEquals(3, board.getFocusedCardIndex());
        });
    }

    @Test
    public void selectionFollowsTheCardThroughSetAllInANewOrder() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = twoColumnBoard();   // A = [A0, A1, A2]
            RXKanbanColumn<String> a = board.getColumns().get(0);
            String a0 = a.getCards().get(0);
            String a1 = a.getCards().get(1);
            String a2 = a.getCards().get(2);
            StackPane root = host(board, 900, 500);
            pump(root);
            board.select(a, 0);
            board.focus(a, 0);
            a.getCards().setAll(a2, a0, a1);   // the same cards, re-ordered by a replace
            pump(root);
            assertSame(a0, board.getSelectedCard(), "the selection stays on its card");
            assertEquals(1, board.getSelectedCardIndex());
            assertSame(a0, board.getFocusedCard(), "so does the focus");
            assertEquals(1, board.getFocusedCardIndex());

            a.getCards().setAll(new String(a2), new String(a0), new String(a1));   // all new objects
            pump(root);
            assertEquals(1, board.getSelectedCardIndex(), "a replaced card keeps its index");
            assertEquals(1, board.getFocusedCardIndex());
        });
    }

    // ==================== Right-to-left arrows ====================

    @Test
    public void arrowKeysFollowTheMirroredColumnsInRightToLeft() throws Exception {
        onFx(() -> {
            RXKanbanView<String> board = board("A", 3, "B", 3);
            board.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            RXKanbanColumn<String> a = board.getColumns().get(0);
            RXKanbanColumn<String> b = board.getColumns().get(1);
            pump(host(board, 900, 500));
            press(cellByText(board, "card-1"));   // column A, drawn on the right
            key(board, KeyCode.LEFT);
            assertSame(b, board.getFocusedColumn(), "LEFT moves to the column drawn on the left");
            key(board, KeyCode.RIGHT);
            assertSame(a, board.getFocusedColumn(), "RIGHT moves back");
        });
    }

    // Presses the card and drags past the threshold, leaving the drag in progress.
    private static void startCardDrag(RXKanbanView<?> board, Node source) {
        double[] start = center(source);
        source.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, start[0], start[1], source));
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, start[0] + 12, start[1] + 12, board));
    }

    private static void dropAt(RXKanbanView<?> board, double[] target) {
        board.fireEvent(mouse(MouseEvent.MOUSE_DRAGGED, target[0], target[1], board));
        board.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, target[0], target[1], board));
    }

    @SafeVarargs
    private static RXKanbanView<String> board(Object... titleThenCount) {
        RXKanbanView<String> board = new RXKanbanView<>();
        ObservableList<RXKanbanColumn<String>> columns = FXCollections.observableArrayList();
        for (int i = 0; i < titleThenCount.length; i += 2) {
            String title = (String) titleThenCount[i];
            int count = (Integer) titleThenCount[i + 1];
            RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
            for (int c = 0; c < count; c++) {
                column.getCards().add("card-" + c);
            }
            columns.add(column);
        }
        board.setColumns(columns);
        return board;
    }

    private static int realizedCards(RXKanbanView<?> board) {
        return board.lookupAll(".rx-kanban-card-cell").size();
    }

    private static Set<String> labelTexts(RXKanbanView<?> board) {
        Set<String> texts = new HashSet<>();
        for (Node node : board.lookupAll(".label")) {
            if (node instanceof Label label && label.getText() != null) {
                texts.add(label.getText());
            }
        }
        return texts;
    }

    private static RXKanbanCardCell<?> cellByText(RXKanbanView<?> board, String text) {
        for (Node node : board.lookupAll(".rx-kanban-card-cell")) {
            if (node instanceof RXKanbanCardCell<?> cell && !cell.isEmpty() && text.equals(cell.getItem())) {
                return cell;
            }
        }
        return null;
    }

    // The vertical distance between two adjacent realized cards = the row stride.
    private static double cardStride(RXKanbanView<?> board) {
        return cellByText(board, "card-1").getLayoutY() - cellByText(board, "card-0").getLayoutY();
    }

    private static boolean hasVisibleHorizontalScrollBar(RXKanbanView<?> board) {
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar
                    && bar.getOrientation() == Orientation.HORIZONTAL && bar.isVisible()) {
                return true;
            }
        }
        return false;
    }

    private static double horizontalScrollValue(RXKanbanView<?> board) {
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar
                    && bar.getOrientation() == Orientation.HORIZONTAL && bar.isVisible()) {
                return bar.getValue();
            }
        }
        return 0.0;
    }

    private static double horizontalScrollMax(RXKanbanView<?> board) {
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar
                    && bar.getOrientation() == Orientation.HORIZONTAL && bar.isVisible()) {
                return bar.getMax();
            }
        }
        return 0.0;
    }

    private static double verticalScrollValue(RXKanbanView<?> board) {
        for (Node node : board.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar
                    && bar.getOrientation() == Orientation.VERTICAL && bar.isVisible()) {
                return bar.getValue();
            }
        }
        return 0.0;
    }

    private static StackPane host(RXKanbanView<?> board, double w, double h) {
        StackPane root = new StackPane(board);
        new Scene(root, w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static void onFx(FxAction action) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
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
            throw new AssertionError("FX action timed out");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError assertion) {
            throw assertion;
        }
        if (t != null) {
            throw new AssertionError(t);
        }
    }

    private static ScrollEvent horizontalWheel(Node target, double deltaX) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                deltaX, 0.0, deltaX, 0.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
        target.fireEvent(event);
        return event;
    }

    private static ScrollEvent verticalWheel(Node target, double deltaY) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                0.0, deltaY, 0.0, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
        target.fireEvent(event);
        return event;
    }

    private static ScrollEvent shiftLineWheel(Node target, double textDeltaY) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                true, false, false, false,
                false, false,
                0.0, 0.0, 0.0, 0.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.LINES, textDeltaY,
                0,
                null);
        target.fireEvent(event);
        return event;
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

    @FunctionalInterface
    private interface FxAction {
        void run() throws Exception;
    }
}
