package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.SuggestionRow;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.PopupControl;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the content of the search field's popup in a shown popup window: the two
 * kinds of rows and the status under them, the embedded application cells, the
 * measured height of rows of different heights, a virtualized list of ten thousand
 * suggestions, the highlight reported for a screen reader, mouse submission and
 * removal, and keyboard paging of the highlight.
 */
public class SearchPopupContentTest {

    private static final PseudoClass HISTORY = PseudoClass.getPseudoClass("history");
    private static final PseudoClass SUGGESTION = PseudoClass.getPseudoClass("suggestion");
    private static final double TOLERANCE = 1.0;

    private record Book(String title, String isbn) {
    }

    private static final StringConverter<Book> TITLE = new StringConverter<>() {
        @Override
        public String toString(Book book) {
            return book == null ? "" : book.title();
        }

        @Override
        public Book fromString(String text) {
            throw new UnsupportedOperationException();
        }
    };

    /** A two-line book row, written the way the class documentation asks. */
    private static final class BookCell extends RXListCell<Book> {
        private final Label title = new Label();
        private final Label isbn = new Label();
        private final VBox lines = new VBox(title, isbn);

        BookCell() {
            this(false);
        }

        // A wrapping title takes more lines in a narrower list.
        BookCell(boolean wrapTitle) {
            title.setWrapText(wrapTitle);
            isbn.getStyleClass().add("isbn");
            // Named as the library names its own boxes: the popup's rules leave it alone.
            lines.getStyleClass().add("container");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Book item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                title.setText(item.title());
                isbn.setText(item.isbn());
                setGraphic(lines);
            }
        }
    }

    private Stage stage;
    private TextField field;
    // The popup window of the content under test.
    private PopupSupport host;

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
        Platform.setImplicitExit(false);
    }

    /**
     * Closes the window of the test.
     *
     * @throws InterruptedException if the FX wait is interrupted
     */
    @AfterEach
    public void closeStage() throws InterruptedException {
        runOnFx(() -> {
            if (stage != null) {
                stage.hide();
            }
        });
    }

    // ==================== Rows ====================

    @Test
    public void twoKindsOfRowsAndTheStatusUnderThem() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> created = new SearchPopupContent<>(showField());
            List<Row<String>> rows = SearchRows.rows("java", List.of("java 17"), null,
                    List.of("javafx"), 3, true, created::displayText);
            created.setRows(rows, List.of("javafx"));
            created.setStatus("Couldn't load suggestions");
            show(created);
            return created;
        });
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> cells = rowCells();
            assertEquals(2, cells.size(), "the status is not a row");
            RXListCell<?> history = cells.get(0);
            assertTrue(history.getPseudoClassStates().contains(HISTORY));
            assertNotNull(history.lookup(".history-icon"));
            assertEquals("java 17", ((Label) history.lookup(".container > .label")).getText());
            assertNotNull(history.lookup(".remove-button > .icon"));
            assertEquals("Remove java 17", history.lookup(".remove-button").getAccessibleText());

            RXListCell<?> suggestion = cells.get(1);
            assertTrue(suggestion.getPseudoClassStates().contains(SUGGESTION));
            assertFalse(suggestion.getPseudoClassStates().contains(HISTORY));
            assertEquals("javafx", suggestion.getText());
            assertNull(suggestion.lookup(".history-icon"), "no history icon on a suggestion row");

            Region status = statusSlot();
            RXListView<?> list = popupList();
            assertTrue(status.isVisible());
            assertSame(list.getParent(), status.getParent(), "beside the list, not in it");
            assertEquals("Couldn't load suggestions", ((Label) status.lookup(".message")).getText());
            assertTrue(status.getHeight() > 0.0);
            assertTrue(status.getPadding().getLeft() > 0.0, "the theme's rule for the status area applies");
            assertEquals(list.getBoundsInParent().getMaxY(), status.getBoundsInParent().getMinY(), TOLERANCE,
                    "right under the rows");

            content.setStatus(null);
            assertFalse(status.isVisible());
            assertFalse(status.isManaged(), "a hidden status takes no room");
            assertFalse(content.isEmpty());
        });
        runOnFx(() -> dispose(content));
    }

    @Test
    public void theStatusIsNotARowToHighlightOrSubmit() throws InterruptedException {
        AtomicInteger submitted = new AtomicInteger();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> created = new SearchPopupContent<>(showField());
            created.setOnSubmit(row -> submitted.incrementAndGet());
            List<Row<String>> rows = SearchRows.rows("java", List.of("java 17"), null,
                    List.of("javafx"), 3, true, created::displayText);
            created.setRows(rows, List.of("javafx"));
            created.setStatus("failed");
            show(created);
            return created;
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(0, content.moveDown());
            assertEquals(1, content.moveDown());
            assertEquals(-1, content.moveDown(), "Down from the last row leaves the rows, not onto the status");
            assertEquals(1, content.moveUp());
            assertEquals(1, content.page(1), "Page Down stops at the last row");

            Region status = statusSlot();
            fire(status, MouseEvent.MOUSE_PRESSED);
            fire(status, MouseEvent.MOUSE_RELEASED);
            fire(status, MouseEvent.MOUSE_CLICKED);
            assertEquals(1, content.highlightedIndex(), "a click on the status does not move the highlight");
            assertEquals(0, submitted.get(), "and submits nothing");

            fire(rowCells().get(1), MouseEvent.MOUSE_CLICKED);
            assertEquals(1, submitted.get());
            dispose(content);
        });
    }

    @Test
    public void aStatusAloneShowsWithoutTheList() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> created = new SearchPopupContent<>(showField());
            assertTrue(created.isEmpty(), "no rows and no status");
            created.setStatus("failed");
            assertFalse(created.isEmpty(), "a status is something to show");
            show(created);
            return created;
        });
        pulses(3);
        runOnFx(() -> {
            Region status = statusSlot();
            RXListView<?> list = popupList();
            assertFalse(list.isManaged(), "the empty list takes no room");
            assertFalse(list.isVisible());
            assertEquals(status.getHeight(), ((Region) status.getParent()).getHeight(), TOLERANCE,
                    "the popup is as tall as the status");
            assertEquals(-1, content.moveDown(), "nothing to highlight");

            content.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of(), 3, true,
                    content::displayText), List.of());
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertTrue(list.isManaged());
            assertTrue(list.isVisible());
            assertEquals(1, rowCells().size(), "the list is back with its row");
            dispose(content);
        });
    }

    @Test
    public void theApplicationNodeTakesThePlaceOfTheMessage() throws InterruptedException {
        Label custom = new Label("Offline");
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> created = new SearchPopupContent<>(showField());
            created.setStatusContent(custom);
            created.setStatus("failed");
            show(created);
            return created;
        });
        pulses(3);
        runOnFx(() -> {
            Region status = statusSlot();
            assertSame(status, custom.getParent());
            assertNull(status.lookup(".message"), "the message is not shown beside the node");
            assertTrue(custom.getHeight() > 0.0, "the node is laid out");

            content.setStatusContent(null);
            assertNull(custom.getParent(), "the node goes back to the application");
            assertEquals("failed", ((Label) status.lookup(".message")).getText(), "the message is back");

            content.setStatusContent(custom);
            dispose(content);
            assertNull(custom.getParent(), "a disposed popup keeps no node of the application");
        });
    }

    @Test
    public void theApplicationCellIsCreatedOncePerRowAndMirrorsTheRow() throws InterruptedException {
        AtomicInteger created = new AtomicInteger();
        int[] afterShow = new int[1];
        List<Book> books = books(3);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> {
                created.incrementAndGet();
                return new BookCell();
            });
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, books, 3, true, result::displayText),
                    books);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            afterShow[0] = created.get();
            assertTrue(afterShow[0] <= 4, "one cell per suggestion row and the measuring one: " + afterShow[0]);
            List<RXListCell<?>> rows = rowCells();
            assertEquals(4, rows.size());
            assertNull(innerCell(rows.get(0)), "no application cell on a history row");
            for (int i = 1; i < 4; i++) {
                BookCell inner = innerCell(rows.get(i));
                assertNotNull(inner);
                assertEquals(i - 1, inner.getIndex(), "the index among the suggestions");
                assertEquals(books, inner.getListView().getItems());
                assertSame(TITLE, inner.getListView().getConverter());
                assertEquals(books.get(i - 1), inner.getItem());
            }

            content.highlight(2);
            assertTrue(innerCell(rowCells().get(2)).isSelected(), "the row's highlight reaches the cell");
            content.highlight(3);
            assertFalse(innerCell(rowCells().get(2)).isSelected());
            assertTrue(innerCell(rowCells().get(3)).isSelected());

            List<Book> others = books(3).stream().map(book -> new Book(book.title() + "!", book.isbn()))
                    .collect(Collectors.toList());
            content.setRows(SearchRows.rows("java", List.of("java 17"), null, others, 3, true, content::displayText),
                    others);
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals("Java book 0!", innerCell(rowCells().get(1)).getItem().title(),
                    "a reused cell shows the new suggestion");
            assertEquals(afterShow[0], created.get(), "new suggestions reuse the cells");
        });
        List<BookCell> old = onFx(() -> rowCells().stream().map(SearchPopupContentTest::innerCell)
                .filter(cell -> cell != null).collect(Collectors.toList()));
        runOnFx(() -> content.setSuggestionCellFactory(view -> new BookCell()));
        pulses(3);
        runOnFx(() -> {
            List<BookCell> current = rowCells().stream().map(SearchPopupContentTest::innerCell)
                    .filter(cell -> cell != null).collect(Collectors.toList());
            assertEquals(3, current.size());
            for (BookCell cell : current) {
                assertFalse(old.contains(cell), "cells of the previous factory are no longer shown");
            }
            dispose(content);
        });
    }

    /** A history cell written as an application would: one label, kept in a field. */
    private static final class RecentCell extends RXListCell<String> {
        private final Label recent = new Label();

        RecentCell() {
            recent.getStyleClass().add("recent");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                recent.setText("\u00bb " + item);
                setGraphic(recent);
            }
        }
    }

    private static RecentCell recentCell(RXListCell<?> row) {
        return row.lookup(".container") instanceof Parent container
                ? container.getChildrenUnmodifiable().stream().filter(RecentCell.class::isInstance)
                        .map(RecentCell.class::cast).findFirst().orElse(null)
                : null;
    }

    @Test
    public void theApplicationHistoryCellDrawsBetweenTheIconAndTheRemoveButton() throws InterruptedException {
        AtomicInteger created = new AtomicInteger();
        int[] afterShow = new int[1];
        List<String> history = new ArrayList<>(List.of("java 17", "java 8", "java 11"));
        List<String> removed = new ArrayList<>();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnRemove(removed::add);
            result.setHistoryCellFactory(view -> {
                created.incrementAndGet();
                return new RecentCell();
            });
            result.setRows(SearchRows.rows("java", history, null, List.of("javafx"), 3, true, result::displayText),
                    List.of("javafx"));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            afterShow[0] = created.get();
            assertTrue(afterShow[0] <= 5, "one cell per history row and the measuring ones: " + afterShow[0]);
            List<RXListCell<?>> rows = rowCells();
            assertEquals(4, rows.size());
            for (int i = 0; i < 3; i++) {
                RXListCell<?> row = rows.get(i);
                RecentCell inner = recentCell(row);
                assertNotNull(inner, "row " + i);
                assertEquals(history.get(i), inner.getItem());
                assertEquals(i, inner.getIndex(), "the index among the recent searches");
                assertEquals(history, inner.getListView().getItems());
                assertNull(row.lookup(".container > .label"), "the built-in text gives way");
                List<Node> parts = ((Parent) row.lookup(".container")).getChildrenUnmodifiable();
                assertEquals(3, parts.size());
                assertTrue(parts.get(0).getStyleClass().contains("history-icon"), "the icon stays the popup's");
                assertSame(inner, parts.get(1));
                assertTrue(parts.get(2).getStyleClass().contains("remove-button"), "and so does the remove button");
                assertTrue(inner.getWidth() > 0.0 && inner.getHeight() > 0.0, "the cell is laid out");
                assertTrue(inner.isMouseTransparent(), "the row takes the clicks");
            }
            assertNull(recentCell(rows.get(3)), "no history cell on a suggestion row");
            assertEquals("javafx", rows.get(3).getText());

            content.highlight(1);
            assertTrue(recentCell(rowCells().get(1)).isSelected(), "the row's highlight reaches the cell");
            content.highlight(2);
            assertFalse(recentCell(rowCells().get(1)).isSelected());

            fire(rowCells().get(0).lookup(".remove-button"), MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of("java 17"), removed, "the remove button still removes");

            content.setRows(SearchRows.rows("", List.of("kotlin", "scala", "groovy"), null, List.of(), 3,
                    true, content::displayText), List.of());
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals("kotlin", recentCell(rowCells().get(0)).getItem(), "a reused cell shows the new entry");
            assertEquals(afterShow[0], created.get(), "new rows reuse the cells");
            content.setHistoryCellFactory(null);
        });
        pulses(3);
        runOnFx(() -> {
            RXListCell<?> row = rowCells().get(0);
            assertNull(recentCell(row));
            assertEquals("kotlin", ((Label) row.lookup(".container > .label")).getText(),
                    "without a factory the built-in text is back");
            dispose(content);
        });
    }

    // ==================== Height ====================

    @Test
    public void popupHeightIsTheSumOfTheVisibleRows() throws InterruptedException {
        List<String> words = numbered("java word", 20);
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setRows(SearchRows.rows("java", numbered("java history", 5), null, words, 3, true,
                    result::displayText), words);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertEquals(sumOfFirstRows(8) + insets(list), list.getHeight(), TOLERANCE,
                    "3 recent searches and 5 suggestions");
            content.setVisibleRowCount(4);
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(sumOfFirstRows(4) + insets(popupList()), popupList().getHeight(), TOLERANCE);
            dispose(content);
        });
    }

    @Test
    public void eightRowsFitAtFractionalScaleAndANinthScrolls() throws InterruptedException {
        List<String> history = numbered("java history", 3);
        List<String> words = numbered("java word", 5);
        SearchPopupContent<String> content = onFx(() -> {
            TextField field = showField();
            SearchPopupContent<String> result = new SearchPopupContent<>(field);
            field.setStyle("-fx-font-size: 12px;");
            result.setRows(SearchRows.rows("java", history, null, words, 3, true, result::displayText), words);
            show(result);
            Window window = popupRoot().getScene().getWindow();
            window.setRenderScaleX(1.5);
            window.setRenderScaleY(1.5);
            popupRoot().requestLayout();
            return result;
        });
        pulses(4);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertFalse(list.lookup(".scroll-bar").isVisible());
            assertEquals(sumOfFirstRows(8), list.getHeight() - insets(list), 1e-8);
            List<String> longer = numbered("java word", 6);
            content.setRows(SearchRows.rows("java", history, null, longer, 3, true, content::displayText), longer);
        });
        pulses(4);
        runOnFx(() -> {
            assertTrue(popupList().lookup(".scroll-bar").isVisible());
            dispose(content);
        });
    }

    @Test
    public void mixedRowHeightsAddUpAndTheStatusComesOnTop() throws InterruptedException {
        List<Book> books = books(10);
        double[] listHeight = new double[1];
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText), books);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> rows = rowCells();
            double history = rows.get(0).getHeight();
            double book = rows.get(2).getHeight();
            assertTrue(book > history + 5.0, "precondition: a book row is taller: " + history + " / " + book);
            RXListView<?> list = popupList();
            assertEquals(2 * history + 6 * book + insets(list), list.getHeight(), TOLERANCE);
            assertEquals(book, list.getEstimatedCellSize(), TOLERANCE, "estimated from the first suggestion");
            listHeight[0] = list.getHeight();
            assertEquals(listHeight[0], ((Region) list.getParent()).getHeight(), TOLERANCE,
                    "without a status the popup is as tall as the list");

            content.setStatus("failed");
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            Region status = statusSlot();
            assertEquals(listHeight[0], list.getHeight(), TOLERANCE, "the eight rows keep their room");
            assertTrue(status.getHeight() > 0.0);
            assertEquals(listHeight[0] + status.getHeight(), ((Region) list.getParent()).getHeight(), TOLERANCE,
                    "the status is added under the eight rows");
            dispose(content);
        });
    }

    @Test
    public void sixTwoLineBooksShowTheirSecondLine() throws InterruptedException {
        List<Book> books = books(6);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText), books);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            List<RXListCell<?>> rows = rowCells();
            assertEquals(6, rows.size());
            double bottom = list.getHeight() - list.snappedBottomInset();
            for (RXListCell<?> row : rows) {
                Node isbn = row.lookup(".isbn");
                Bounds bounds = list.sceneToLocal(isbn.localToScene(isbn.getLayoutBounds()));
                assertTrue(bounds.getMaxY() <= bottom + TOLERANCE,
                        "the ISBN of " + row.getIndex() + " ends at " + bounds.getMaxY() + ", list at " + bottom);
            }
            dispose(content);
        });
    }

    @Test
    public void anApplicationCellLinesUpWithTheRecentSearches() throws InterruptedException {
        List<Book> books = books(2);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, books, 3, true, result::displayText),
                    books);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> rows = rowCells();
            Node icon = rows.get(0).lookup(".history-icon");
            Node title = rows.get(1).lookup(".container > .label");
            double iconX = icon.localToScene(icon.getLayoutBounds()).getMinX();
            double titleX = title.localToScene(title.getLayoutBounds()).getMinX();
            assertEquals(iconX, titleX, TOLERANCE, "the book starts where the history icon does");
            assertEquals(0.0, ((VBox) title.getParent()).getSpacing(), "the book's own box keeps its spacing");
            dispose(content);
        });
    }

    @Test
    public void aLargerFontGrowsThePopupWithItsRows() throws InterruptedException {
        List<Book> books = books(10);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText), books);
            show(result);
            return result;
        });
        pulses(3);
        double before = onFx(() -> popupList().getHeight());
        runOnFx(() -> popupList().getParent().setStyle("-fx-font-size: 24px;"));
        pulses(4);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertTrue(list.getHeight() > before + 20.0, before + " -> " + list.getHeight());
            assertEquals(sumOfFirstRows(8) + insets(list), list.getHeight(), TOLERANCE);
            dispose(content);
        });
    }

    @Test
    public void wrappingRowsAreMeasuredAtTheWidthTheyGet() throws InterruptedException {
        SearchPopupContent<Book> content = onFx(() -> {
            TextField anchor = showField();
            SearchPopupContent<Book> result = new SearchPopupContent<>(anchor);
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell(true));
            List<Book> books = longTitles(90, 3);
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText), books);
            // Its preferred width, not the window's, so the test can change it.
            anchor.setMaxWidth(Region.USE_PREF_SIZE);
            anchor.getScene().getRoot().layout();
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            BookCell book = innerCell(rowCells().get(0));
            assertTrue(book.title.getHeight() > 1.5 * book.isbn.getHeight(), "precondition: the title wraps");
            assertListFitsRows(3, "first open");
            field.setPrefWidth(240.0);
        });
        pulses(4);
        runOnFx(() -> {
            assertListFitsRows(3, "a narrower field");
            field.setPrefWidth(400.0);
        });
        pulses(4);
        runOnFx(() -> assertListFitsRows(3, "a wider field"));

        for (int length = 40; length <= 100; length += 2) {
            int titleLength = length;
            runOnFx(() -> {
                List<Book> books = longTitles(titleLength, 12);
                content.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, content::displayText), books);
            });
            pulses(3);
            runOnFx(() -> assertListFitsRows(8, "twelve books of " + titleLength + " characters"));
        }
        runOnFx(() -> dispose(content));
    }

    // ==================== Virtualization ====================

    @Test
    public void tenThousandBooksScrollInOneList() throws InterruptedException {
        List<Book> books = books(10_000);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText), books);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertEquals(10_002, list.getItems().size());
            assertEquals(1, popupRoot().lookupAll(".rx-list-view").size(), "one scrollable list");
            List<RXListCell<?>> first = fullyVisibleRows(list);
            assertEquals(8, first.size());
            assertTrue(first.get(0).getItem() instanceof HistoryRow);
            assertTrue(first.get(1).getItem() instanceof HistoryRow);
            assertTrue(first.get(7).getItem() instanceof SuggestionRow);
            list.scrollTo(10_001);
        });
        pulses(4);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            assertTrue(fullyVisibleRows(list).stream().anyMatch(cell -> cell.getIndex() == 10_001),
                    "the last book can be reached");
            content.scrollToTop();
        });
        pulses(4);
        runOnFx(() -> {
            assertTrue(fullyVisibleRows(popupList()).get(0).getItem() instanceof HistoryRow,
                    "back at the top the recent searches show");
            dispose(content);
        });
    }

    @Test
    public void cellCountDoesNotGrowWithTheNumberOfSuggestions() throws InterruptedException {
        assertEquals(createdCells(100), createdCells(10_000));
    }

    private List<Integer> createdCells(int count) throws InterruptedException {
        AtomicInteger created = new AtomicInteger();
        List<Book> books = books(count);
        List<Integer> counts = new ArrayList<>();
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setSuggestionCellFactory(view -> {
                created.incrementAndGet();
                return new BookCell();
            });
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText), books);
            show(result);
            return result;
        });
        pulses(3);
        counts.add(onFx(created::get));
        runOnFx(() -> popupList().scrollTo(count - 1));
        pulses(4);
        counts.add(onFx(created::get));
        runOnFx(content::scrollToTop);
        pulses(4);
        counts.add(onFx(created::get));
        runOnFx(() -> {
            dispose(content);
            stage.hide();
        });
        return counts;
    }

    // ==================== Mouse ====================

    @Test
    public void aClickSubmitsTheRowOnce() throws InterruptedException {
        List<Row<String>> submitted = new ArrayList<>();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnSubmit(submitted::add);
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx", "javadoc"), 3,
                    true, result::displayText), List.of("javafx", "javadoc"));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            RXListCell<?> row = rowCells().get(2);
            fire(row, MouseEvent.MOUSE_PRESSED);
            assertEquals(-1, content.highlightedIndex(), "a press does not move the highlight");
            fire(row, MouseEvent.MOUSE_RELEASED);
            fire(row, MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of(new SuggestionRow<>("javadoc", 1)), submitted);
            fire(rowCells().get(0), MouseEvent.MOUSE_CLICKED);
            assertEquals(new HistoryRow<String>("java 17"), submitted.get(1));
            dispose(content);
        });
    }

    @Test
    public void theRemoveButtonRemovesWithoutSubmitting() throws InterruptedException {
        List<Row<String>> submitted = new ArrayList<>();
        List<String> history = new ArrayList<>(List.of("java 17", "java 8", "java 11"));
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnSubmit(submitted::add);
            result.setOnRemove(text -> {
                history.remove(text);
                result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText),
                        List.of());
            });
            result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText), List.of());
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            content.highlight(2);
            Node remove = rowCells().get(0).lookup(".remove-button");
            fire(remove, MouseEvent.MOUSE_PRESSED);
            assertEquals(2, content.highlightedIndex(), "a press on the remove button keeps the highlight");
            fire(remove, MouseEvent.MOUSE_RELEASED);
            fire(remove, MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of("java 8", "java 11"), history);
            assertTrue(submitted.isEmpty(), "neither the removed row nor the next one is submitted");
            dispose(content);
        });
    }

    @Test
    public void removingTheHighlightedRowKeepsTheIndex() throws InterruptedException {
        List<String> history = new ArrayList<>(List.of("a", "b", "c"));
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText), List.of());
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            content.highlight(1);
            assertEquals(1, removeHighlighted(content, history), "the next row moves up into the highlight");
            assertEquals("c", content.rowText(content.highlightedRow()));
            assertEquals(0, removeHighlighted(content, List.of("a"), history), "the last row: the new last row");
            assertEquals(-1, removeHighlighted(content, history), "no row left");
            assertTrue(content.rows().isEmpty());
            dispose(content);
        });
    }

    private static int removeHighlighted(SearchPopupContent<String> content, List<String> history) {
        int index = content.highlightedIndex();
        history.remove(content.rowText(content.highlightedRow()));
        content.setRows(SearchRows.rows("", history, null, List.of(), 3, true, content::displayText), List.of());
        return content.highlightNear(index);
    }

    private static int removeHighlighted(SearchPopupContent<String> content, List<String> expectedAfter,
            List<String> history) {
        content.highlight(history.size() - 1);
        int result = removeHighlighted(content, history);
        assertEquals(expectedAfter, history);
        return result;
    }

    // ==================== Screen reader ====================

    @Test
    public void everyHighlightChangeIsReportedAndItsCellIsFound() throws InterruptedException {
        AtomicInteger changes = new AtomicInteger();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnHighlightChanged(changes::incrementAndGet);
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx", "javadoc"), 3,
                    true, result::displayText), List.of("javafx", "javadoc"));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            assertNull(content.highlightedCell());
            assertEquals(0, content.moveDown());
            assertEquals(1, changes.get());
            assertSame(rowCells().get(0), content.highlightedCell());
            content.highlight(0);
            assertEquals(1, changes.get(), "the same row again is no change");
            content.page(1);
            assertEquals(2, changes.get());
            assertSame(rowCells().get(2), content.highlightedCell());
            content.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx"), 3, true,
                    content::displayText), List.of("javafx"));
            assertEquals(3, changes.get(), "new rows drop the highlight");
            assertNull(content.highlightedCell());
            content.highlight(0);
            assertEquals(4, changes.get());
            dispose(content);
            assertEquals(4, changes.get(), "dispose drops the rows and the highlight silently");
        });
    }

    @Test
    public void aHighlightWithoutACellYetIsReportedAgainOnceItHasOne() throws InterruptedException {
        List<String> reported = new ArrayList<>();
        AtomicReference<SearchPopupContent<String>> holder = new AtomicReference<>();
        List<String> suggestions = numbered("javafx", 15);
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            holder.set(result);
            result.setOnHighlightChanged(() -> {
                Node cell = holder.get().highlightedCell();
                reported.add(cell == null ? "none" : String.valueOf(((RXListCell<?>) cell).getItem()));
            });
            result.setRows(SearchRows.rows("java", List.of("java 17", "java 21"), null, suggestions, 3,
                    true, result::displayText), suggestions);
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            content.highlight(12);
            assertEquals(List.of("none"), reported, "the row is not laid out when the highlight moves");
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(2, reported.size(), "reported again after the layout");
            assertEquals(String.valueOf(content.highlightedRow()), reported.get(1));
            assertSame(content.highlightedRow(), ((RXListCell<?>) content.highlightedCell()).getItem());
            content.highlight(0);
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals("HistoryRow[text=java 17]", reported.get(reported.size() - 1), "precondition: row 0 has its cell");
            reported.clear();
            content.setRows(SearchRows.rows("java", List.of("java 21"), null, suggestions, 3,
                    true, content::displayText), suggestions);
            content.highlightNear(0);
            assertEquals("none", reported.get(reported.size() - 1),
                    "the cell at the index still shows the removed search");
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(String.valueOf(content.highlightedRow()), reported.get(reported.size() - 1));
            assertTrue(reported.get(reported.size() - 1).contains("java 21"));
            dispose(content);
        });
    }

    // ==================== Paging ====================

    @Test
    public void pageMovesToTheEdgeThenByAPage() throws InterruptedException {
        List<String> words = numbered("java word", 40);
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setRows(SearchRows.rows("java", List.of(), null, words, 3, true, result::displayText), words);
            show(result);
            return result;
        });
        pulses(3);
        int[] bottom = new int[1];
        runOnFx(() -> {
            assertEquals(0, content.page(1), "from no highlight to the first row");
            RXListView.VisibleRange range = popupList().getVisibleRange();
            bottom[0] = range.lastIndex();
            assertEquals(bottom[0], content.page(1), "first to the last visible row");
        });
        pulses(3);
        runOnFx(() -> {
            RXListView.VisibleRange range = popupList().getVisibleRange();
            int step = Math.max(1, range.lastIndex() - range.firstIndex());
            assertEquals(Math.min(39, bottom[0] + step), content.page(1), "then a page further");
        });
        pulses(3);
        runOnFx(() -> {
            for (int i = 0; i < 10; i++) {
                content.page(1);
            }
            assertEquals(39, content.highlightedIndex(), "stops at the end");
            assertEquals(39, content.page(1));
        });
        pulses(3);
        runOnFx(() -> {
            int top = popupList().getVisibleRange().firstIndex();
            assertEquals(top, content.page(-1), "Page Up first to the first visible row");
            for (int i = 0; i < 10; i++) {
                content.page(-1);
            }
            assertEquals(0, content.highlightedIndex(), "stops at the top");
            dispose(content);
        });
    }

    // ==================== Helpers ====================

    private TextField showField() {
        field = new TextField("java");
        field.setPrefWidth(360.0);
        stage = new Stage();
        Scene scene = new Scene(new StackPane(field), 420, 120);
        stage.setScene(scene);
        stage.show();
        return field;
    }

    // Opens the content under the field the way the search field does.
    private void show(SearchPopupContent<?> content) {
        host = new PopupSupport(content);
        host.setPopupStyleClass("rx-search-field-popup");
        host.setOffset(0.0, 4.0);
        host.show(field);
    }

    private void dispose(SearchPopupContent<?> content) {
        host.dispose();
        content.dispose();
    }

    private static Parent popupRoot() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl control && window.isShowing()
                    && control.getStyleClass().contains("rx-search-field-popup")) {
                return window.getScene().getRoot();
            }
        }
        throw new AssertionError("search popup window not found");
    }

    private static RXListView<?> popupList() {
        return (RXListView<?>) popupRoot().lookup(".rx-list-view");
    }

    // The rows the list shows, top to bottom: not the measuring cells, not parked cells.
    private static List<RXListCell<?>> rowCells() {
        RXListView<?> list = popupList();
        return list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getListView() == list
                        && cell.isVisible() && !cell.isEmpty())
                .map(node -> (RXListCell<?>) node)
                .sorted(Comparator.comparingInt(RXListCell::getIndex))
                .collect(Collectors.toList());
    }

    private static List<RXListCell<?>> fullyVisibleRows(RXListView<?> list) {
        double top = list.snappedTopInset();
        double bottom = list.getHeight() - list.snappedBottomInset();
        return rowCells().stream().filter(cell -> {
            Bounds bounds = list.sceneToLocal(cell.localToScene(cell.getLayoutBounds()));
            return bounds.getMinY() >= top - TOLERANCE && bounds.getMaxY() <= bottom + TOLERANCE;
        }).collect(Collectors.toList());
    }

    private static double sumOfFirstRows(int count) {
        return rowCells().stream().limit(count).mapToDouble(RXListCell::getHeight).sum();
    }

    private static void assertListFitsRows(int visibleRows, String message) {
        RXListView<?> list = popupList();
        List<RXListCell<?>> rows = rowCells();
        assertEquals(0, rows.get(0).getIndex(), message + ": the list is at the top");
        assertEquals(sumOfFirstRows(visibleRows) + insets(list), list.getHeight(), TOLERANCE, message);
    }

    // Titles of words, so they wrap between words.
    private static List<Book> longTitles(int length, int count) {
        String words = "Effective Java programming patterns for modern applications ".repeat(4);
        return IntStream.range(0, count)
                .mapToObj(i -> new Book((i + " " + words).substring(0, length).strip(), "978-" + i))
                .collect(Collectors.toList());
    }

    private static double insets(RXListView<?> list) {
        return list.snappedTopInset() + list.snappedBottomInset();
    }

    private static BookCell innerCell(RXListCell<?> row) {
        return row.getGraphic() instanceof BookCell cell ? cell : null;
    }

    private static Region statusSlot() {
        return (Region) popupRoot().lookup(".status-slot");
    }

    private static List<String> numbered(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> prefix + " " + i).collect(Collectors.toList());
    }

    private static List<Book> books(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Book("Java book " + i, "978-" + i))
                .collect(Collectors.toList());
    }

    private static void fire(Node node, EventType<MouseEvent> type) {
        node.fireEvent(new MouseEvent(type, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, type != MouseEvent.MOUSE_RELEASED && type != MouseEvent.MOUSE_CLICKED,
                false, false, true, false, true, null));
    }

    private static void pulses(int count) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> new AnimationTimer() {
            private int frames;

            @Override
            public void handle(long now) {
                frames++;
                if (frames >= count) {
                    stop();
                    latch.countDown();
                }
            }
        }.start());
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("pulses did not arrive");
        }
    }

    private static <R> R onFx(Callable<R> action) throws InterruptedException {
        AtomicReference<R> result = new AtomicReference<>();
        runOnFx(() -> {
            try {
                result.set(action.call());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        return result.get();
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
        if (!latch.await(20, TimeUnit.SECONDS)) {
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
