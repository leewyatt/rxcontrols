package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.converter;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTableView page: a book list with a frozen title column, sorting and a summary
 * row, whose toolbar switches between single selection and check boxes on every row;
 * and monthly sales under quarter headers, with the target pinned above the teams.
 */
public final class RXTableViewSamples {

    private static final double TABLE_WIDTH = 640.0;

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep",
            "Oct", "Nov", "Dec"};

    private record Book(String title, String author, String genre, int year, int pages, double rating) {
    }

    private record Sales(String team, int[] months) {

        int total() {
            int total = 0;
            for (int value : months) {
                total += value;
            }
            return total;
        }
    }

    private RXTableViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A virtualized table with frozen columns, sorting, nested headers, pinned rows and a summary row.",
                List.of("Records with many fields to compare side by side: orders, inventory, reports, logs.",
                        "One field per row reads better in RXListView; a few fixed rows fit a GridPane."),
                List.of(
                        SampleCard.wide("Books",
                                "Click a header to sort, Shift-click to add a column. The title stays put while the "
                                        + "rest scrolls; Multiple adds a check box to every row.",
                                books()),
                        SampleCard.wide("Monthly sales",
                                "Months grouped under quarter headers; the target row stays pinned above the "
                                        + "teams and the summary row adds up each month.",
                                sales())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Books ====================

    private static Node books() {
        ObservableList<Book> books = FXCollections.observableArrayList(
                new Book("The Left Hand of Darkness", "Ursula K. Le Guin", "Science fiction", 1969, 304, 4.1),
                new Book("Middlemarch", "George Eliot", "Novel", 1871, 880, 4.0),
                new Book("The Remains of the Day", "Kazuo Ishiguro", "Novel", 1989, 258, 4.1),
                new Book("Dune", "Frank Herbert", "Science fiction", 1965, 412, 4.3),
                new Book("Beloved", "Toni Morrison", "Novel", 1987, 324, 3.9),
                new Book("The Name of the Rose", "Umberto Eco", "Mystery", 1980, 536, 4.2),
                new Book("Pride and Prejudice", "Jane Austen", "Novel", 1813, 432, 4.3),
                new Book("The Hobbit", "J. R. R. Tolkien", "Fantasy", 1937, 310, 4.3),
                new Book("Rebecca", "Daphne du Maurier", "Mystery", 1938, 449, 4.2),
                new Book("Neuromancer", "William Gibson", "Science fiction", 1984, 271, 3.9),
                new Book("A Wizard of Earthsea", "Ursula K. Le Guin", "Fantasy", 1968, 183, 4.0),
                new Book("Never Let Me Go", "Kazuo Ishiguro", "Novel", 2005, 288, 3.8),
                new Book("The Big Sleep", "Raymond Chandler", "Mystery", 1939, 231, 4.0),
                new Book("Foundation", "Isaac Asimov", "Science fiction", 1951, 255, 4.2),
                new Book("Jane Eyre", "Charlotte Brontë", "Novel", 1847, 532, 4.1),
                new Book("The Lathe of Heaven", "Ursula K. Le Guin", "Science fiction", 1971, 184, 4.1));
        RXTableView<Book> table = sized(new RXTableView<>(books), TABLE_WIDTH, 380.0);

        RXTableColumn<Book, String> title = column("Title", 200.0, Book::title);
        title.setFrozenSide(RXTableColumn.FrozenSide.START);
        title.setSummaryFactory(rows -> rows.size() + " books");
        RXTableColumn<Book, Integer> year = column("Year", 70.0, Book::year);
        year.getStyleClass().add("numeric");
        RXTableColumn<Book, Integer> pages = column("Pages", 70.0, Book::pages);
        pages.getStyleClass().add("numeric");
        pages.setSummaryFactory(rows -> String.format("%,d", rows.stream().mapToInt(Book::pages).sum()));
        RXTableColumn<Book, Double> rating = column("Rating", 70.0, Book::rating);
        rating.setConverter(converter(value -> String.format("%.1f", value)));
        rating.getStyleClass().add("numeric");
        rating.setSummaryFactory(rows -> String.format("avg %.2f",
                rows.stream().mapToDouble(Book::rating).average().orElse(0.0)));
        table.getColumns().addAll(List.of(title, column("Author", 160.0, Book::author),
                column("Genre", 120.0, Book::genre), year, pages, rating));
        table.setSummaryRowVisible(true);
        table.getSortOrder().add(year);
        table.getSelectionModel().select(0);

        Label selected = text("", "hint");
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            List<Book> picked = table.getSelectionModel().getSelectedItems();
            if (picked.isEmpty()) {
                return "No book selected";
            }
            return picked.size() == 1 ? "Selected: " + picked.get(0).title() : picked.size() + " books selected";
        }, table.getSelectionModel().getSelectedItems()));

        VBox box = new VBox(12.0, booksToolbar(table, selected), table, selected);
        box.setPrefWidth(TABLE_WIDTH);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node booksToolbar(RXTableView<Book> table, Label selected) {
        RXSegmentedControl<SelectionMode> mode = new RXSegmentedControl<>(
                RXSegmentedItem.of(SelectionMode.SINGLE, "Single"),
                RXSegmentedItem.of(SelectionMode.MULTIPLE, "Multiple"));
        mode.setValue(SelectionMode.SINGLE);
        mode.valueProperty().addListener((obs, old, picked) -> {
            table.getSelectionModel().setSelectionMode(picked);
            // A filled row for one choice, a check box on every row for several.
            table.setSelectionColumnVisible(picked == SelectionMode.MULTIPLE);
        });

        RXButton copy = plain("Copy selected");
        copy.setOnAction(event -> table.copy());
        copy.disableProperty().bind(Bindings.isEmpty(table.getSelectionModel().getSelectedItems()));

        for (Region region : List.of(mode, copy)) {
            region.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox bar = new HBox(10.0, mode, spacer(), copy);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    // ==================== Monthly sales ====================

    private static Node sales() {
        String[] teams = {"North", "South", "East", "West", "Central", "Online", "Partners", "Export"};
        ObservableList<Sales> rows = FXCollections.observableArrayList();
        for (int t = 0; t < teams.length; t++) {
            int[] months = new int[MONTHS.length];
            for (int m = 0; m < months.length; m++) {
                // Steady figures that differ by team and drift through the year.
                months[m] = 80 + (t * 37 + m * 23) % 90 + m * 4;
            }
            rows.add(new Sales(teams[t], months));
        }
        int[] targets = new int[MONTHS.length];
        for (int m = 0; m < targets.length; m++) {
            targets[m] = 120 + m * 5;
        }

        RXTableView<Sales> table = sized(new RXTableView<>(rows), TABLE_WIDTH, 340.0);
        table.getPinnedTopItems().add(new Sales("Target", targets));
        table.setSummaryRowVisible(true);

        RXTableColumn<Sales, String> team = column("Team", 100.0, Sales::team);
        team.setFrozenSide(RXTableColumn.FrozenSide.START);
        team.setSummaryFactory(list -> "Total");
        table.getColumns().add(team);
        for (int quarter = 0; quarter < 4; quarter++) {
            RXTableColumn<Sales, Integer> group = new RXTableColumn<>("Q" + (quarter + 1));
            for (int m = quarter * 3; m < quarter * 3 + 3; m++) {
                int month = m;
                group.getColumns().add(numeric(MONTHS[m], 64.0, sales -> sales.months()[month]));
            }
            table.getColumns().add(group);
        }
        RXTableColumn<Sales, Integer> total = numeric("Year", 80.0, Sales::total);
        total.setFrozenSide(RXTableColumn.FrozenSide.END);
        table.getColumns().add(total);
        return table;
    }

    private static RXTableColumn<Sales, Integer> numeric(String text, double width, ToIntFunction<Sales> value) {
        RXTableColumn<Sales, Integer> column = column(text, width, value::applyAsInt);
        column.getStyleClass().add("numeric");
        column.setSummaryFactory(list -> String.format("%,d", list.stream().mapToInt(value).sum()));
        return column;
    }

    private static <S, T> RXTableColumn<S, T> column(String text, double width, Function<S, T> value) {
        RXTableColumn<S, T> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }
}
