package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.RXSearchField.HistoryRow;
import io.github.leewyatt.rxcontrols.RXSearchField.Row;
import io.github.leewyatt.rxcontrols.RXSearchField.SuggestionRow;
import io.github.leewyatt.rxcontrols.RXSearchFieldCell;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.PopupControl;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
 * kinds of rows and the status under them, the application's cells (a subclass of
 * the built-in cell with one hook overridden, and a cell of its own), the measured
 * height of rows of different heights, a virtualized list of ten thousand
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

    private static final StringConverter<String> UPPER = new StringConverter<>() {
        @Override
        public String toString(String text) {
            return text == null ? "" : text.toUpperCase(Locale.ROOT);
        }

        @Override
        public String fromString(String text) {
            throw new UnsupportedOperationException();
        }
    };

    /** A two-line book row, written the way the class documentation asks: one hook overridden. */
    private static final class BookCell extends RXSearchFieldCell<Book> {
        private final Label title = new Label();
        private final Label isbn = new Label();
        private final VBox lines = new VBox(title, isbn);

        BookCell() {
            this(false);
        }

        // A wrapping title takes more lines in a narrower list.
        BookCell(boolean wrapTitle) {
            getStyleClass().add("book-cell");
            title.setWrapText(wrapTitle);
            isbn.getStyleClass().add("isbn");
            // Named as the library names its own boxes: the popup's rules leave it alone.
            lines.getStyleClass().add("container");
        }

        @Override
        protected void updateSuggestion(Book item) {
            title.setText(item.title());
            isbn.setText(item.isbn());
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(lines);
        }

        boolean showsBook() {
            return getGraphic() == lines;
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
            created.setRows(rows);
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
            assertEquals("java 17", ((Label) history.lookup(".history-container > .content-slot > .history-label"))
                    .getText());
            assertNotNull(history.lookup(".history-container > .remove-button > .icon"));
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
            created.setRows(rows);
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
                    content::displayText));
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

    // ==================== Application cells ====================

    @Test
    public void aSubclassWithOneHookDrawsItsRowsAndKeepsTheOthersBuiltIn() throws InterruptedException {
        AtomicInteger created = new AtomicInteger();
        int[] afterShow = new int[1];
        List<Book> books = books(3);
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setCellFactory(view -> {
                created.incrementAndGet();
                return new BookCell();
            });
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, books, 3, true, result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            afterShow[0] = created.get();
            assertTrue(afterShow[0] <= 6, "one cell per row and the two measuring ones: " + afterShow[0]);
            List<RXListCell<?>> rows = rowCells();
            assertEquals(4, rows.size());
            RXListCell<?> history = rows.get(0);
            assertTrue(history instanceof BookCell cell && !cell.showsBook(), "the same class shows the history row");
            assertTrue(history.getPseudoClassStates().contains(HISTORY));
            assertNotNull(history.lookup(".history-container > .history-icon"), "built in");
            assertEquals("java 17", ((Label) history.lookup(".history-label")).getText());
            assertNotNull(history.lookup(".history-container > .remove-button"));
            for (int i = 1; i < 4; i++) {
                BookCell cell = (BookCell) rows.get(i);
                assertTrue(cell.showsBook(), "row " + i);
                assertTrue(cell.getPseudoClassStates().contains(SUGGESTION));
                assertNull(cell.lookup(".history-container"), "no history row on a suggestion");
                assertEquals(i, cell.getIndex(), "the row in the list, recent searches counted");
                assertSame(popupList(), cell.getListView(), "the popup's list");
                assertSame(books.get(i - 1), ((SuggestionRow<Book>) cell.getItem()).item());
                assertEquals(books.get(i - 1).title(), cell.title.getText());
                assertEquals(books.get(i - 1).title(), cell.queryAccessibleAttribute(AccessibleAttribute.TEXT),
                        "read by its converter text");
            }

            content.highlight(2);
            assertTrue(rowCells().get(2).isSelected(), "the highlight is the cell's selected state");
            content.highlight(3);
            assertFalse(rowCells().get(2).isSelected());
            assertTrue(rowCells().get(3).isSelected());

            List<Book> others = books(3).stream().map(book -> new Book(book.title() + "!", book.isbn()))
                    .collect(Collectors.toList());
            content.setRows(SearchRows.rows("java", List.of("java 17"), null, others, 3, true, content::displayText));
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals("Java book 0!", ((BookCell) rowCells().get(1)).title.getText(),
                    "a reused cell shows the new suggestion");
            assertEquals(afterShow[0], created.get(), "new suggestions reuse the cells");
        });
        List<RXListCell<?>> old = onFx(SearchPopupContentTest::rowCells);
        runOnFx(() -> content.setCellFactory(view -> {
            created.incrementAndGet();
            return new BookCell();
        }));
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> current = rowCells();
            assertEquals(4, current.size());
            for (RXListCell<?> cell : current) {
                assertFalse(old.contains(cell), "cells of the previous factory are no longer shown");
            }
            assertTrue(created.get() >= afterShow[0] + 6, "the list's cells and the two measuring ones are new");
            assertEquals(sumOfFirstRows(4) + insets(popupList()), popupList().getHeight(), TOLERANCE,
                    "measured with the new cells");
            dispose(content);
        });
    }

    /** A history row with its own text part: the icon and the remove button stay built in. */
    private static final class RecentCell extends RXSearchFieldCell<String> {
        private final Label recent = new Label();

        RecentCell() {
            recent.getStyleClass().add("recent");
        }

        @Override
        protected void updateHistory(String text) {
            recent.setText("\u00bb " + text);
            showHistoryContent(recent);
        }
    }

    @Test
    public void aHistoryHookDrawsBetweenTheIconAndTheRemoveButton() throws InterruptedException {
        AtomicInteger created = new AtomicInteger();
        int[] afterShow = new int[1];
        List<String> history = new ArrayList<>(List.of("java 17", "java 8", "java 11"));
        List<String> removed = new ArrayList<>();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnRemove(removed::add);
            result.setCellFactory(view -> {
                created.incrementAndGet();
                return new RecentCell();
            });
            result.setRows(SearchRows.rows("java", history, null, List.of("javafx"), 3, true, result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            afterShow[0] = created.get();
            List<RXListCell<?>> rows = rowCells();
            assertEquals(4, rows.size());
            for (int i = 0; i < 3; i++) {
                RecentCell row = (RecentCell) rows.get(i);
                assertEquals("\u00bb " + history.get(i), row.recent.getText(), "row " + i);
                assertNull(row.lookup(".history-label"), "the built-in text gives way");
                List<Node> parts = ((Parent) row.lookup(".history-container")).getChildrenUnmodifiable();
                assertEquals(3, parts.size());
                assertTrue(parts.get(0).getStyleClass().contains("history-icon"), "the icon stays built in");
                assertTrue(parts.get(1).getStyleClass().contains("content-slot"));
                assertSame(parts.get(1), row.recent.getParent(), "the application's node is between them");
                assertTrue(parts.get(2).getStyleClass().contains("remove-button"), "and so does the remove button");
                assertTrue(row.recent.getWidth() > 0.0 && row.recent.getHeight() > 0.0, "the node is laid out");
                assertFalse(parts.get(2).isVisible(), "the remove button waits for the pointer or the highlight");
                assertEquals("Recent search: " + history.get(i), row.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            }
            assertEquals("javafx", rows.get(3).getText(), "the suggestion row is the built-in text");
            assertNull(rows.get(3).getGraphic());

            content.highlight(1);
        });
        pulses(2);
        runOnFx(() -> {
            assertTrue(rowCells().get(1).lookup(".remove-button").isVisible(), "shown on the highlighted row");
            fire(rowCells().get(0).lookup(".remove-button"), MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of("java 17"), removed, "the remove button still removes");

            content.setRows(SearchRows.rows("", List.of("kotlin", "scala", "groovy"), null, List.of(), 3,
                    true, content::displayText));
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals("\u00bb kotlin", ((RecentCell) rowCells().get(0)).recent.getText(),
                    "a reused cell shows the new entry");
            assertEquals(afterShow[0], created.get(), "new rows reuse the cells");
            content.setCellFactory(null);
        });
        pulses(3);
        runOnFx(() -> {
            RXListCell<?> row = rowCells().get(0);
            assertEquals(RXSearchFieldCell.class, row.getClass(), "without a factory the built-in cell is back");
            assertEquals("kotlin", ((Label) row.lookup(".history-label")).getText());
            dispose(content);
        });
    }

    /** Draws the whole history row itself, with names the library also uses, and its own remove button. */
    private static final class OwnHistoryCell extends RXSearchFieldCell<String> {
        private final Label text = new Label();
        private final Button remove = new Button("x");
        private final HBox container = new HBox(text, remove);

        OwnHistoryCell() {
            container.getStyleClass().add("container");
            remove.getStyleClass().add("remove-button");
            remove.setFocusTraversable(false);
            remove.setOnAction(event -> removeHistory());
        }

        @Override
        protected void updateHistory(String entry) {
            text.setText(entry);
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(container);
        }

        void removeNow() {
            removeHistory();
        }
    }

    @Test
    public void aHistoryHookThatDrawsTheWholeRowIsLeftAloneByTheBuiltInRules() throws InterruptedException {
        List<String> removed = new ArrayList<>();
        List<Row<String>> submitted = new ArrayList<>();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setOnRemove(removed::add);
            result.setOnSubmit(submitted::add);
            result.setCellFactory(view -> new OwnHistoryCell());
            result.setRows(SearchRows.rows("java", List.of("java 17", "java 8"), null, List.of("javafx"), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            OwnHistoryCell row = (OwnHistoryCell) rowCells().get(1);
            assertTrue(row.getPseudoClassStates().contains(HISTORY), "still a history row");
            assertNull(row.lookup(".history-container"), "the built-in row is not shown");
            assertEquals(0.0, row.container.getSpacing(), "its own box gets no spacing from the built-in row's rule");
            assertTrue(row.remove.isVisible(), "its own remove button is not hidden");

            fire(row.remove, MouseEvent.MOUSE_PRESSED);
            fire(row.remove, MouseEvent.MOUSE_RELEASED);
            fire(row.remove, MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of("java 8"), removed, "removeHistory() removes the row's recent search, once");
            assertTrue(submitted.isEmpty(), "a click on a button in the row does not submit the row");
            assertEquals(-1, content.highlightedIndex());
            fire(row.container, MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of(new HistoryRow<String>("java 8")), submitted, "a click beside it does");

            OwnHistoryCell suggestion = (OwnHistoryCell) rowCells().get(2);
            assertEquals("javafx", suggestion.getText(), "the suggestion row is built in");
            suggestion.removeNow();
            assertEquals(List.of("java 8"), removed, "nothing to remove on a suggestion row");
            dispose(content);
        });
    }

    /** A cell entirely of the application's own. */
    private static final class PlainCell extends RXListCell<Row<String>> {
        @Override
        protected void updateItem(Row<String> row, boolean empty) {
            super.updateItem(row, empty);
            if (empty || row == null) {
                setText(null);
            } else if (row instanceof HistoryRow<String>) {
                setText("recent: " + primaryText(row));
            } else {
                setText("found: " + primaryText(row));
            }
        }
    }

    @Test
    public void aCellOfTheApplicationsOwnIsARowOfTheList() throws InterruptedException {
        List<Row<String>> submitted = new ArrayList<>();
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setConverter(UPPER);
            result.setOnSubmit(submitted::add);
            result.setCellFactory(view -> new PlainCell());
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx", "javadoc"), 3,
                    true, result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> rows = rowCells();
            assertEquals(List.of("recent: java 17", "found: JAVAFX", "found: JAVADOC"),
                    rows.stream().map(RXListCell::getText).collect(Collectors.toList()),
                    "primaryText is the row's text: the recent search, or the converter text");
            RXListCell<?> row = rows.get(2);
            assertEquals(2, row.getIndex());
            assertSame(popupList(), row.getListView());

            fire(row, MouseEvent.MOUSE_PRESSED);
            assertEquals(-1, content.highlightedIndex(), "a press does not move the highlight");
            assertFalse(row.isSelected());
            fire(row, MouseEvent.MOUSE_RELEASED);
            fire(row, MouseEvent.MOUSE_CLICKED);
            assertEquals(List.of(new SuggestionRow<>("javadoc")), submitted, "a click submits once");

            content.highlight(2);
            assertTrue(row.isSelected(), "the keys' highlight selects the cell");
            assertSame(row, content.highlightedCell());
            dispose(content);
        });
    }

    /** Sets a graphic beside the text and leaves the content display alone. */
    private static final class DotCell extends RXSearchFieldCell<String> {
        private final Region dot = new Region();

        @Override
        protected void updateSuggestion(String item) {
            setText(suggestionText(item));
            setGraphic(dot);
        }
    }

    @Test
    public void aReusedCellStartsEachKindOfRowFromTheSameState() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setCellFactory(view -> new DotCell());
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx"), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        DotCell first = onFx(() -> {
            DotCell cell = (DotCell) rowCells().get(0);
            assertEquals(ContentDisplay.GRAPHIC_ONLY, cell.getContentDisplay(), "the built-in history row");
            assertNull(cell.getText());
            content.setRows(SearchRows.rows("java", List.of(), null, List.of("javafx"), 3, true,
                    content::displayText));
            return cell;
        });
        pulses(3);
        runOnFx(() -> {
            assertSame(first, rowCells().get(0), "precondition: the cell is reused");
            assertEquals(ContentDisplay.LEFT, first.getContentDisplay(), "back at the default for the hook");
            assertEquals("javafx", first.getText());
            assertSame(first.dot, first.getGraphic());
            assertTrue(first.getPseudoClassStates().contains(SUGGESTION));
            assertFalse(first.getPseudoClassStates().contains(HISTORY));
            content.setRows(SearchRows.rows("", List.of("java 17"), null, List.of(), 3, true, content::displayText));
        });
        pulses(3);
        runOnFx(() -> {
            assertSame(first, rowCells().get(0));
            assertEquals(ContentDisplay.GRAPHIC_ONLY, first.getContentDisplay());
            assertNull(first.getText(), "no text left from the suggestion");
            assertNotNull(first.lookup(".history-container"), "the history row is the graphic again");
            first.updateIndex(-1);
            assertNull(first.getText());
            assertNull(first.getGraphic(), "an empty cell shows nothing");
            dispose(content);
        });
    }

    /**
     * Draws some rows itself and hands the others to the built-in row: a suggestion with
     * a cover gets a graphic, and a pinned recent search is plain text.
     */
    private static final class MixedCell extends RXSearchFieldCell<String> {
        private final Label cover = new Label();

        @Override
        protected void updateSuggestion(String item) {
            if (item.startsWith("cover")) {
                cover.setText("[" + item + "]");
                setText(null);
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setGraphic(cover);
            } else {
                super.updateSuggestion(item);
            }
        }

        @Override
        protected void updateHistory(String text) {
            if (text.startsWith("pinned")) {
                // The built-in row of the entry before was graphic-only.
                setContentDisplay(ContentDisplay.LEFT);
                setGraphic(null);
                setText(text);
            } else {
                super.updateHistory(text);
            }
        }
    }

    @Test
    public void aReusedCellShowsARowTheHookHandsToTheBuiltInOne() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setCellFactory(view -> new MixedCell());
            result.setRows(SearchRows.rows("book", List.of("book recent"), null, List.of("cover book"), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        List<RXListCell<?>> cells = onFx(() -> {
            List<RXListCell<?>> rows = rowCells();
            assertEquals(2, rows.size());
            assertNotNull(rows.get(0).lookup(".history-container"), "precondition: the built-in history row");
            assertSame(((MixedCell) rows.get(1)).cover, rows.get(1).getGraphic(), "precondition: a graphic-only row");
            content.setRows(SearchRows.rows("book", List.of("pinned book"), null, List.of("plain book"), 3, true,
                    content::displayText));
            return rows;
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(cells, rowCells(), "precondition: the cells are reused");
            assertEquals("pinned book", shownText(cells.get(0)), "a recent search as text after the built-in row");
            assertEquals("plain book", shownText(cells.get(1)), "the built-in text after a graphic-only suggestion");
            dispose(content);
        });
    }

    // The text the cell's own text node shows, or null when the skin left the node out.
    private static String shownText(RXListCell<?> cell) {
        for (Node child : cell.getChildrenUnmodifiable()) {
            if (child instanceof Text text && child.isVisible()) {
                return text.getText();
            }
        }
        return null;
    }

    @Test
    public void aLayoutPassLeavesTheShownRowsAsTheyAre() throws InterruptedException {
        int[] changes = new int[1];
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of("java 17", "java 8"), null, books(3), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            List<RXListCell<?>> rows = rowCells();
            assertEquals(5, rows.size());
            for (RXListCell<?> row : rows) {
                row.getChildrenUnmodifiable().addListener((ListChangeListener<Node>) change -> changes[0]++);
            }
            // The list lays its rows out again, and binds each of them again, for the highlight.
            content.highlight(1);
        });
        pulses(3);
        runOnFx(() -> {
            assertTrue(rowCells().get(1).isSelected(), "precondition: the rows were laid out again");
            assertEquals(0, changes[0], "a row that shows the same kind of row keeps its nodes in place");
            dispose(content);
        });
    }

    @Test
    public void withoutACellFromTheFactoryTheBuiltInCellShows() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            SearchPopupContent<String> result = new SearchPopupContent<>(showField());
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx"), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            assertBuiltInRows("no factory");
            content.setCellFactory(view -> null);
        });
        pulses(3);
        runOnFx(() -> {
            assertBuiltInRows("a factory that returns null");
            assertEquals(sumOfFirstRows(2) + insets(popupList()), popupList().getHeight(), TOLERANCE);
            content.setCellFactory(view -> new PlainCell());
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(PlainCell.class, rowCells().get(0).getClass(), "precondition: the application's cells");
            content.setCellFactory(null);
        });
        pulses(3);
        runOnFx(() -> {
            assertBuiltInRows("the factory set back to null");
            dispose(content);
        });
    }

    private static void assertBuiltInRows(String message) {
        List<RXListCell<?>> rows = rowCells();
        assertEquals(2, rows.size(), message);
        for (RXListCell<?> row : rows) {
            assertEquals(RXSearchFieldCell.class, row.getClass(), message);
        }
        assertEquals("java 17", ((Label) rows.get(0).lookup(".history-label")).getText(), message);
        assertEquals("javafx", rows.get(1).getText(), message);
    }

    @Test
    public void equalSuggestionsStayRowsOfTheirOwn() throws InterruptedException {
        List<Book> books = IntStream.range(0, 20).mapToObj(i -> new Book("Java", "978-0"))
                .collect(Collectors.toList());
        List<Row<Book>> submitted = new ArrayList<>();
        SearchPopupContent<Book> content = onFx(() -> {
            SearchPopupContent<Book> result = new SearchPopupContent<>(showField());
            result.setConverter(TITLE);
            result.setOnSubmit(submitted::add);
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(20, content.rows().size());
            content.moveDown();
            assertEquals(1, content.moveDown(), "precondition: the second of two equal rows");
            assertSame(books.get(1), ((SuggestionRow<Book>) content.highlightedRow()).item());
            assertSame(rowCells().get(1), content.highlightedCell(), "the cell of the second row, not of the first");
            assertFalse(rowCells().get(0).isSelected());
            content.highlight(15);
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(15, content.highlightedIndex());
            assertSame(books.get(15), ((SuggestionRow<Book>) content.highlightedRow()).item(),
                    "a row off the first screen");
            RXListCell<?> cell = (RXListCell<?>) content.highlightedCell();
            assertEquals(15, cell.getIndex());
            assertSame(content.rows().get(15), cell.getItem());
            fire(cell, MouseEvent.MOUSE_CLICKED);
            assertEquals(1, submitted.size());
            assertSame(books.get(15), ((SuggestionRow<Book>) submitted.get(0)).item(),
                    "the clicked instance is handed over");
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
                    result::displayText));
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
            result.setRows(SearchRows.rows("java", history, null, words, 3, true, result::displayText));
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
            content.setRows(SearchRows.rows("java", history, null, longer, 3, true, content::displayText));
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
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText));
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
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText));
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
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, books, 3, true, result::displayText));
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
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText));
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
    public void aRowHeightStyleBelowThePopupReachesTheMeasuringCells() throws InterruptedException {
        final int visibleRows = RXSearchField.DEFAULT_VISIBLE_ROW_COUNT;
        List<Book> books = books(visibleRows + 1);
        SearchPopupContent<Book> content = onFx(() -> {
            TextField anchor = showField();
            String css = ".rx-search-field-popup .book-cell { -fx-font-size: 22px; }";
            anchor.getScene().getStylesheets().add("data:text/css;base64,"
                    + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8)));
            // The popup looks its colors up in the owner's scene: style it again first.
            anchor.getScene().getRoot().applyCss();
            SearchPopupContent<Book> result = new SearchPopupContent<>(anchor);
            result.setConverter(TITLE);
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            RXListView<?> list = popupList();
            BookCell book = (BookCell) rowCells().get(0);
            assertEquals(0, book.getIndex(), "the list is at the top");
            assertEquals(22.0, book.title.getFont().getSize(), 0.01, "precondition: the rule applies to the rows");
            // The screen can cap the popup before all the equal-height, non-wrapping rows fit.
            assertEquals(visibleRows * book.getHeight() + insets(list), list.prefHeight(list.getWidth()),
                    TOLERANCE, "rows with a larger font");
            dispose(content);
        });
    }

    @Test
    public void aListStylesheetGivesTheRowsNoCheckBoxes() throws InterruptedException {
        SearchPopupContent<String> content = onFx(() -> {
            TextField anchor = showField();
            String css = ".rx-list-view { -rx-selection-visual-mode: checkbox; }";
            anchor.getScene().getStylesheets().add("data:text/css;base64,"
                    + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8)));
            anchor.getScene().getRoot().applyCss();
            SearchPopupContent<String> result = new SearchPopupContent<>(anchor);
            result.setRows(SearchRows.rows("java", List.of("java 17"), null, List.of("javafx"), 3, true,
                    result::displayText));
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(RXListView.SelectionVisualMode.ROW, popupList().getSelectionVisualMode());
            List<RXListCell<?>> cells = rowCells();
            assertEquals(2, cells.size(), "precondition: a history row and a suggestion row");
            for (RXListCell<?> cell : cells) {
                assertNull(cell.lookup(".selection-indicator > .check-box"), "row " + cell.getIndex());
            }
            dispose(content);
        });
    }

    @Test
    public void wrappingRowsAreMeasuredAtTheWidthTheyGet() throws InterruptedException {
        SearchPopupContent<Book> content = onFx(() -> {
            TextField anchor = showField();
            SearchPopupContent<Book> result = new SearchPopupContent<>(anchor);
            result.setConverter(TITLE);
            result.setCellFactory(view -> new BookCell(true));
            List<Book> books = longTitles(90, 3);
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText));
            // Its preferred width, not the window's, so the test can change it.
            anchor.setMaxWidth(Region.USE_PREF_SIZE);
            anchor.getScene().getRoot().layout();
            show(result);
            return result;
        });
        pulses(3);
        runOnFx(() -> {
            BookCell book = (BookCell) rowCells().get(0);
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
                content.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, content::displayText));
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
            result.setCellFactory(view -> new BookCell());
            result.setRows(SearchRows.rows("java", numbered("java history", 2), null, books, 3, true,
                    result::displayText));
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
            result.setCellFactory(view -> {
                created.incrementAndGet();
                return new BookCell();
            });
            result.setRows(SearchRows.rows("java", List.of(), null, books, 3, true, result::displayText));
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
                    true, result::displayText));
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
            assertEquals(List.of(new SuggestionRow<>("javadoc")), submitted);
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
                result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText));
            });
            result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText));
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
            result.setRows(SearchRows.rows("", history, null, List.of(), 3, true, result::displayText));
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
        content.setRows(SearchRows.rows("", history, null, List.of(), 3, true, content::displayText));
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
                    true, result::displayText));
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
                    content::displayText));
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
                    true, result::displayText));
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
                    true, content::displayText));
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
            result.setRows(SearchRows.rows("java", List.of(), null, words, 3, true, result::displayText));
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
