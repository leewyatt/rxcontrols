package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXFilterField page: a list filtered on every keystroke, a field whose earlier filters come back on request,
 * a field with a match count in its trailing slot, and a table filtered by words from any of its columns.
 */
public final class RXFilterFieldSamples {

    private static final double FIELD_WIDTH = 260.0;

    private static final List<String> WORDS = List.of(
            "java", "javafx", "javafx css", "javadoc", "java records", "javascript", "jakarta ee", "jvm",
            "kotlin", "gradle", "maven", "spring boot", "junit", "virtual threads", "pattern matching",
            "stream api", "sealed classes", "text blocks", "switch expressions", "modules");

    private static final double TABLE_WIDTH = 390.0;

    private static final List<Book> BOOKS = List.of(
            new Book("Nineteen Eighty-Four", "George Orwell", 1949),
            new Book("Animal Farm", "George Orwell", 1945),
            new Book("Dune", "Frank Herbert", 1965),
            new Book("Foundation", "Isaac Asimov", 1951),
            new Book("I, Robot", "Isaac Asimov", 1950),
            new Book("Brave New World", "Aldous Huxley", 1932),
            new Book("Rebecca", "Daphne du Maurier", 1938),
            new Book("The Hobbit", "J. R. R. Tolkien", 1937),
            new Book("Fahrenheit 451", "Ray Bradbury", 1953),
            new Book("The Left Hand of Darkness", "Ursula K. Le Guin", 1969),
            new Book("Neuromancer", "William Gibson", 1984));

    private RXFilterFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXFilterField.description"),
                List.of(
                        SampleCard.medium(example("RXFilterField.liveFilter.title"),
                                example("RXFilterField.liveFilter.hint"),
                                liveFilter()),
                        SampleCard.medium(example("RXFilterField.earlierFilters.title"),
                                example("RXFilterField.earlierFilters.hint"),
                                earlierFilters()),
                        SampleCard.medium(example("RXFilterField.matchCount.title"),
                                example("RXFilterField.matchCount.hint"),
                                matchCount()),
                        SampleCard.medium(example("RXFilterField.bookTable.title"),
                                example("RXFilterField.bookTable.hint"),
                                bookTable())),
                SampleContent.class.getResource("rx-filter-field-samples.css").toExternalForm());
    }

    private static Node liveFilter() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText(ui("RXFilterField.filterEGJava"));
        return new VBox(10.0, filter, filteredList(filter));
    }

    private static Node earlierFilters() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText(ui("RXFilterField.filterTheList"));
        filter.getHistory().setAll("javafx", "virtual threads", "classes");
        Label remembered = new Label();
        remembered.getStyleClass().add("readout");
        remembered.setWrapText(true);
        remembered.setMaxWidth(FIELD_WIDTH);
        remembered.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXFilterField.remembered").formatted(String.join(", ", filter.getHistory())),
                filter.getHistory()));
        return new VBox(10.0, filter, filteredList(filter), remembered);
    }

    private static Node matchCount() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText(ui("RXFilterField.filterTheList"));
        ListView<String> list = filteredList(filter);
        Label count = new Label();
        count.getStyleClass().add("match-count");
        count.textProperty().bind(Bindings.size(list.getItems()).asString("%d / " + WORDS.size()));
        filter.setTrailing(count);
        return new VBox(10.0, filter, list);
    }

    private record Book(String title, String author, int year) {

        boolean matches(String word) {
            return title.toLowerCase(Locale.ROOT).contains(word)
                    || author.toLowerCase(Locale.ROOT).contains(word)
                    || String.valueOf(year).contains(word);
        }
    }

    private static Node bookTable() {
        RXFilterField filter = sized(new RXFilterField(), TABLE_WIDTH);
        filter.setPromptText(ui("RXFilterField.filterEGOrwell1949"));
        FilteredList<Book> shown = new FilteredList<>(FXCollections.observableArrayList(BOOKS));
        filter.textProperty().addListener((obs, old, text) -> {
            List<String> words = Stream.of(text.toLowerCase(Locale.ROOT).split("\\s+")).toList();
            shown.setPredicate(book -> words.stream().allMatch(book::matches));
        });
        SortedList<Book> sorted = new SortedList<>(shown);
        RXTableView<Book> table = sized(new RXTableView<>(sorted), TABLE_WIDTH);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setPrefHeight(150.0);
        table.setPlaceholder(new Label(ui("RXFilterField.nothingMatches")));
        RXTableColumn<Book, String> title = column(ui("RXFilterField.bookTitle"), 160.0, Book::title);
        title.setFlexGrow(1.0);
        table.getColumns().addAll(List.of(
                title,
                column(ui("RXFilterField.author"), 135.0, Book::author),
                column(ui("common.yearLabel"), 65.0, Book::year)));
        return new VBox(10.0, filter, table);
    }

    private static <T> RXTableColumn<Book, T> column(String text, double width, Function<Book, T> value) {
        RXTableColumn<Book, T> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    // A list of the words that contain the field's text.
    private static ListView<String> filteredList(RXFilterField filter) {
        FilteredList<String> shown = new FilteredList<>(FXCollections.observableArrayList(WORDS));
        filter.textProperty().addListener((obs, old, text) -> {
            String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
            shown.setPredicate(word -> word.contains(needle));
        });
        ListView<String> list = sized(new ListView<>(shown));
        list.setPrefHeight(150.0);
        list.setPlaceholder(new Label(ui("RXFilterField.nothingMatches")));
        return list;
    }

    private static <T extends Region> T sized(T node) {
        return sized(node, FIELD_WIDTH);
    }

    private static <T extends Region> T sized(T node, double width) {
        node.setPrefWidth(width);
        node.setMaxWidth(Region.USE_PREF_SIZE);
        return node;
    }
}
