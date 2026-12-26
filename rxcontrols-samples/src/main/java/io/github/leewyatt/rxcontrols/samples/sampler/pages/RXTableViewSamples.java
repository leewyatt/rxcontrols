package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBoxTableCell;
import io.github.leewyatt.rxcontrols.RXComboBoxTableCell;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTextFieldTableCell;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.converter;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTableView page: a book list with a frozen title column, sorting and a summary
 * row, whose toolbar switches between single selection and check boxes on every row;
 * monthly sales under quarter headers, with the target pinned above the teams; and a
 * reading list edited in place through a text field, a combo box and a check box.
 */
public final class RXTableViewSamples {

    private static final double TABLE_WIDTH = 640.0;

    private static final Month[] MONTHS = Month.values();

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

    // A row of properties: the table stores a committed value in the property its column
    // shows.
    private static final class Reading {

        private final StringProperty title;
        private final StringProperty genre;
        private final ObjectProperty<Integer> pages;
        private final BooleanProperty read;

        private Reading(String title, String genre, int pages, boolean read) {
            this.title = new SimpleStringProperty(title);
            this.genre = new SimpleStringProperty(genre);
            this.pages = new SimpleObjectProperty<>(pages);
            this.read = new SimpleBooleanProperty(read);
        }
    }

    // Text that is not a whole number from 1 is rejected and stays in the editor.
    private static final StringConverter<Integer> PAGES_CONVERTER = new StringConverter<>() {
        @Override
        public String toString(Integer value) {
            return value == null ? "" : value.toString();
        }

        @Override
        public Integer fromString(String text) {
            int value = Integer.parseInt(text.trim());
            if (value < 1) {
                throw new IllegalArgumentException(text);
            }
            return value;
        }
    };

    private RXTableViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTableView.description"),
                List.of(example("RXTableView.usage1"),
                        example("RXTableView.usage2")),
                List.of(
                        SampleCard.wide(example("RXTableView.books.title"),
                                example("RXTableView.books.hint"),
                                books()),
                        SampleCard.wide(example("RXTableView.monthlySales.title"),
                                example("RXTableView.monthlySales.hint"),
                                sales()),
                        SampleCard.wide(example("RXTableView.readingList.title"),
                                example("RXTableView.readingList.hint"),
                                readingList())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Books ====================

    private static Node books() {
        String scienceFiction = ui("RXTableView.scienceFiction");
        String novel = ui("RXTableView.novel");
        String mystery = ui("RXTableView.mystery");
        String fantasy = ui("RXTableView.fantasy");
        ObservableList<Book> books = FXCollections.observableArrayList(
                new Book("The Left Hand of Darkness", "Ursula K. Le Guin", scienceFiction, 1969, 304, 4.1),
                new Book("Middlemarch", "George Eliot", novel, 1871, 880, 4.0),
                new Book("The Remains of the Day", "Kazuo Ishiguro", novel, 1989, 258, 4.1),
                new Book("Dune", "Frank Herbert", scienceFiction, 1965, 412, 4.3),
                new Book("Beloved", "Toni Morrison", novel, 1987, 324, 3.9),
                new Book("The Name of the Rose", "Umberto Eco", mystery, 1980, 536, 4.2),
                new Book("Pride and Prejudice", "Jane Austen", novel, 1813, 432, 4.3),
                new Book("The Hobbit", "J. R. R. Tolkien", fantasy, 1937, 310, 4.3),
                new Book("Rebecca", "Daphne du Maurier", mystery, 1938, 449, 4.2),
                new Book("Neuromancer", "William Gibson", scienceFiction, 1984, 271, 3.9),
                new Book("A Wizard of Earthsea", "Ursula K. Le Guin", fantasy, 1968, 183, 4.0),
                new Book("Never Let Me Go", "Kazuo Ishiguro", novel, 2005, 288, 3.8),
                new Book("The Big Sleep", "Raymond Chandler", mystery, 1939, 231, 4.0),
                new Book("Foundation", "Isaac Asimov", scienceFiction, 1951, 255, 4.2),
                new Book("Jane Eyre", "Charlotte Brontë", novel, 1847, 532, 4.1),
                new Book("The Lathe of Heaven", "Ursula K. Le Guin", scienceFiction, 1971, 184, 4.1));
        RXTableView<Book> table = sized(new RXTableView<>(books), TABLE_WIDTH, 380.0);

        RXTableColumn<Book, String> title = column(ui("RXTableView.title"), 200.0, Book::title);
        title.setFrozenSide(RXTableColumn.FrozenSide.START);
        title.setSummaryFactory(rows -> count("RXTableView.book", rows.size()));
        RXTableColumn<Book, Integer> year = column(ui("RXTableView.year"), 70.0, Book::year);
        year.getStyleClass().add("numeric");
        RXTableColumn<Book, Integer> pages = column(ui("RXTableView.pages"), 70.0, Book::pages);
        pages.getStyleClass().add("numeric");
        pages.setSummaryFactory(rows -> String.format("%,d", rows.stream().mapToInt(Book::pages).sum()));
        RXTableColumn<Book, Double> rating = column(ui("RXTableView.rating"), 70.0, Book::rating);
        rating.setConverter(converter(value -> String.format("%.1f", value)));
        rating.getStyleClass().add("numeric");
        rating.setSummaryFactory(rows -> ui("RXTableView.average").formatted(
                rows.stream().mapToDouble(Book::rating).average().orElse(0.0)));
        table.getColumns().addAll(List.of(title, column(ui("RXTableView.author"), 160.0, Book::author),
                column(ui("RXTableView.genre"), 120.0, Book::genre), year, pages, rating));
        table.setSummaryRowVisible(true);
        table.getSortOrder().add(year);
        table.getSelectionModel().select(0);

        Label selected = text("", "hint");
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            List<Book> picked = table.getSelectionModel().getSelectedItems();
            if (picked.isEmpty()) {
                return ui("RXTableView.noBookSelected");
            }
            return picked.size() == 1 ? ui("RXTableView.selected").formatted(picked.get(0).title())
                    : ui("RXTableView.booksSelected").formatted(picked.size());
        }, table.getSelectionModel().getSelectedItems()));

        VBox box = new VBox(12.0, booksToolbar(table, selected), table, selected);
        box.setPrefWidth(TABLE_WIDTH);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node booksToolbar(RXTableView<Book> table, Label selected) {
        RXSegmentedControl<SelectionMode> mode = new RXSegmentedControl<>(
                RXSegmentedItem.of(SelectionMode.SINGLE, ui("common.single")),
                RXSegmentedItem.of(SelectionMode.MULTIPLE, ui("common.multiple")));
        mode.setValue(SelectionMode.SINGLE);
        mode.valueProperty().addListener((obs, old, picked) -> {
            table.getSelectionModel().setSelectionMode(picked);
            // A filled row for one choice, a check box on every row for several.
            table.setSelectionColumnVisible(picked == SelectionMode.MULTIPLE);
        });

        RXButton copy = plain(ui("RXTableView.copySelected"));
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
        String[] teams = {ui("RXTableView.north"), ui("RXTableView.south"), ui("RXTableView.east"),
                ui("RXTableView.west"), ui("RXTableView.central"), ui("RXTableView.online"),
                ui("RXTableView.partners"), ui("RXTableView.export")};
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
        table.getPinnedTopItems().add(new Sales(ui("RXTableView.target"), targets));
        table.setSummaryRowVisible(true);

        RXTableColumn<Sales, String> team = column(ui("RXTableView.team"), 100.0, Sales::team);
        team.setFrozenSide(RXTableColumn.FrozenSide.START);
        team.setSummaryFactory(list -> ui("RXTableView.total"));
        table.getColumns().add(team);
        for (int quarter = 0; quarter < 4; quarter++) {
            RXTableColumn<Sales, Integer> group = new RXTableColumn<>(
                    ui("RXTableView.quarter").formatted(quarter + 1));
            for (int m = quarter * 3; m < quarter * 3 + 3; m++) {
                int month = m;
                String name = MONTHS[m].getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault());
                group.getColumns().add(numeric(name, 64.0, sales -> sales.months()[month]));
            }
            table.getColumns().add(group);
        }
        RXTableColumn<Sales, Integer> total = numeric(ui("RXTableView.fullYear"), 80.0, Sales::total);
        total.setFrozenSide(RXTableColumn.FrozenSide.END);
        table.getColumns().add(total);
        return table;
    }

    // ==================== Reading list ====================

    private static Node readingList() {
        String scienceFiction = ui("RXTableView.scienceFiction");
        String novel = ui("RXTableView.novel");
        String mystery = ui("RXTableView.mystery");
        String fantasy = ui("RXTableView.fantasy");
        ObservableList<Reading> rows = FXCollections.observableArrayList(
                new Reading("Dune", scienceFiction, 412, true),
                new Reading("Middlemarch", novel, 880, false),
                new Reading("The Name of the Rose", mystery, 536, true),
                new Reading("The Hobbit", fantasy, 310, true),
                new Reading("Rebecca", mystery, 449, false),
                new Reading("Never Let Me Go", novel, 288, false),
                new Reading("A Wizard of Earthsea", fantasy, 183, true),
                new Reading("Foundation", scienceFiction, 255, false));
        RXTableView<Reading> table = sized(new RXTableView<>(rows), TABLE_WIDTH, 300.0);
        table.setEditable(true);
        table.setSummaryRowVisible(true);

        RXTableColumn<Reading, String> title = new RXTableColumn<>(ui("RXTableView.title"));
        title.setCellValueFactory(features -> features.getValue().title);
        title.setCellFactory(RXTextFieldTableCell.forTableColumn());
        title.setPrefWidth(240.0);
        title.setFlexGrow(1.0);
        title.setSummaryFactory(list -> count("RXTableView.book", list.size()));

        RXTableColumn<Reading, String> genre = new RXTableColumn<>(ui("RXTableView.genre"));
        genre.setCellValueFactory(features -> features.getValue().genre);
        genre.setCellFactory(RXComboBoxTableCell.forTableColumn(scienceFiction, novel, mystery, fantasy));
        genre.setPrefWidth(150.0);

        RXTableColumn<Reading, Integer> pages = new RXTableColumn<>(ui("RXTableView.pages"));
        pages.setCellValueFactory(features -> features.getValue().pages);
        pages.setConverter(PAGES_CONVERTER);
        pages.setCellFactory(RXTextFieldTableCell.forTableColumn());
        pages.setPrefWidth(90.0);
        pages.getStyleClass().add("numeric");
        pages.setSummaryFactory(list -> String.format("%,d",
                list.stream().mapToInt(reading -> reading.pages.get()).sum()));

        RXTableColumn<Reading, Boolean> read = new RXTableColumn<>(ui("RXTableView.read"));
        read.setCellValueFactory(features -> features.getValue().read);
        read.setCellFactory(RXCheckBoxTableCell.forTableColumn());
        read.setPrefWidth(90.0);
        read.setSummaryFactory(list -> list.stream().filter(reading -> reading.read.get()).count()
                + " / " + list.size());

        table.getColumns().addAll(List.of(title, genre, pages, read));
        table.getSelectionModel().select(0);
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
