package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * The RXSearchField page: a word search that records each search, a book search over a slow source whose chosen
 * book reaches the handler as itself, and a field with recent searches and no suggestion source.
 */
public final class RXSearchFieldSamples {

    private static final double FIELD_WIDTH = 260.0;

    private static final long SOURCE_LATENCY_MILLIS = 400;

    private static final List<String> WORDS = List.of(
            "java", "javafx", "javafx css", "javadoc", "java records", "javascript", "jakarta ee", "jvm",
            "kotlin", "gradle", "maven", "spring boot", "junit", "virtual threads", "pattern matching",
            "stream api", "sealed classes", "text blocks", "switch expressions", "modules");

    // Two editions of Effective Java share their title and author; the year and the ISBN tell them apart.
    private static final List<Book> BOOKS = List.of(
            new Book("Effective Java", "Joshua Bloch", 2018, "978-0134685991"),
            new Book("Effective Java", "Joshua Bloch", 2008, "978-0321356680"),
            new Book("Java Concurrency in Practice", "Brian Goetz", 2006, "978-0321349606"),
            new Book("Modern Java in Action", "Raoul-Gabriel Urma", 2018, "978-1617293566"),
            new Book("Java Performance", "Scott Oaks", 2020, "978-1492056119"),
            new Book("Head First Java", "Kathy Sierra", 2022, "978-1491910771"),
            new Book("Clean Code", "Robert C. Martin", 2008, "978-0132350884"),
            new Book("Refactoring", "Martin Fowler", 2018, "978-0134757599"),
            new Book("Domain-Driven Design", "Eric Evans", 2003, "978-0321125217"),
            new Book("The Pragmatic Programmer", "Andrew Hunt", 2019, "978-0135957059"));

    private static final StringConverter<Book> TITLE = new StringConverter<>() {
        @Override
        public String toString(Book book) {
            return book == null ? "" : book.title();
        }

        @Override
        public Book fromString(String text) {
            return null;
        }
    };

    private RXSearchFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A search field whose popup lists the user's recent searches and then every suggestion of a source, "
                        + "which may answer later, and that reports each search once.",
                List.of("Search boxes where users repeat earlier searches, with suggestions from a service or a large list.",
                        "To complete a field from a local list, with no recent searches, use RXAutoCompleteField or RXAutoCompletion."),
                List.of(
                        SampleCard.medium("Recent searches",
                                "Each search is recorded; click into the empty field or press Down to run one again.",
                                wordSearch()),
                        SampleCard.medium("Book search",
                                "Books arrive from a slow source; a chosen book reaches the handler as itself, typed text as a query.",
                                bookSearch()),
                        SampleCard.medium("Recent searches only",
                                "Without a suggestion source, the popup lists the recent searches that match the text.",
                                historyOnly())),
                SampleContent.class.getResource("rx-auto-complete-samples.css").toExternalForm());
    }

    private static Node wordSearch() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText("Search, e.g. \"java\"");
        search.getHistory().setAll("javafx css", "virtual threads");
        search.setSuggestionFactory(query -> {
            String needle = query.toLowerCase(Locale.ROOT);
            return CompletableFuture.completedFuture(WORDS.stream().filter(word -> word.contains(needle)).toList());
        });
        Label searched = picked("Press Enter or pick a row to search");
        search.setOnSubmitted(event -> searched.setText("Searched for \"" + event.getQuery() + "\""));
        return new VBox(10.0, search, searched);
    }

    private static Node bookSearch() {
        RXSearchField<Book> search = sized(new RXSearchField<>());
        search.setPromptText("Title or author");
        search.getHistory().setAll("java concurrency");
        search.setConverter(TITLE);
        search.setSuggestionCellFactory(view -> new BookCell());
        search.setSuggestionFactory(query -> CompletableFuture.supplyAsync(() -> findBooks(query),
                CompletableFuture.delayedExecutor(SOURCE_LATENCY_MILLIS, TimeUnit.MILLISECONDS)));
        Label opened = picked("The source takes " + SOURCE_LATENCY_MILLIS + " ms to answer");
        search.setOnSubmitted(event -> {
            Book book = event.getItem();
            if (book != null) {
                opened.setText("Opened " + book.title() + " (" + book.year() + "), ISBN " + book.isbn());
            } else {
                opened.setText("Searched for \"" + event.getQuery() + "\"");
            }
        });
        return new VBox(10.0, search, opened);
    }

    private static Node historyOnly() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText("Search your files");
        search.getHistory().setAll("quarterly report", "budget 2027", "team offsite", "invoice 1043",
                "design review", "release notes", "onboarding checklist", "travel policy");
        Label searched = picked("Click into the field to see the recent searches");
        search.setOnSubmitted(event -> searched.setText("Searched for \"" + event.getQuery() + "\""));
        return new VBox(10.0, search, searched);
    }

    private static List<Book> findBooks(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        return BOOKS.stream()
                .filter(book -> book.title().toLowerCase(Locale.ROOT).contains(needle)
                        || book.author().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    private static Label picked(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("picked");
        label.setWrapText(true);
        label.setMaxWidth(FIELD_WIDTH);
        return label;
    }

    private static <T extends Region> T sized(T field) {
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }

    private record Book(String title, String author, int year, String isbn) {
    }

    /** A cover block, the title, and the author with the year; the nodes are built once per cell. */
    private static final class BookCell extends RXListCell<Book> {

        private final Region cover = RXSizing.lockToPrefSize(new Region());
        private final Label title = new Label();
        private final Label description = new Label();
        private final HBox bookRow;

        BookCell() {
            cover.setPrefSize(20.0, 28.0);
            // Inline: the popup is a window of its own, and this page's stylesheet does not reach it.
            // Dimmed rather than recolored, so the text stays readable on the highlighted row.
            description.setStyle("-fx-font-size: 0.916667em; -fx-opacity: 0.7;");
            bookRow = new HBox(8.0, cover, new VBox(2.0, title, description));
            bookRow.setAlignment(Pos.CENTER_LEFT);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Book book, boolean empty) {
            super.updateItem(book, empty);
            if (empty || book == null) {
                setText(null);
                setGraphic(null);
            } else {
                double hue = Math.floorMod(book.isbn().hashCode(), 360);
                cover.setBackground(new Background(new BackgroundFill(Color.hsb(hue, 0.45, 0.80),
                        new CornerRadii(2.0), Insets.EMPTY)));
                title.setText(primaryText(book));
                description.setText(book.author() + " · " + book.year());
                setText(null);
                setGraphic(bookRow);
            }
        }
    }
}
