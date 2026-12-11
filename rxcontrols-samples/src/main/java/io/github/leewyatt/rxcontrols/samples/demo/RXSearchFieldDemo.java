package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.samples.support.SearchHistoryStore;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

/**
 * Demo for {@link RXSearchField}: a book search. Typing asks a slow catalog service (it answers after 400 ms and
 * filters on a background executor); each suggestion shows the book's cover, its title, and its author and ISBN.
 * Covers arrive later, as downloads would, and a reused row never shows the cover of the book it showed before.
 * Choosing a book shows it in the panel beside the field, including the right one of two editions with the same
 * title; pressing Enter on typed text shows a text search there. Recent searches are saved to the user's
 * preferences and come back the next time the demo starts.
 */
public class RXSearchFieldDemo extends Application {

    private record Book(String title, String author, String isbn) {
    }

    // Two editions of Effective Java share their title and author; only the ISBN tells them apart.
    private static final List<Book> CATALOG = List.of(
            new Book("Effective Java", "Joshua Bloch", "978-0134685991"),
            new Book("Effective Java", "Joshua Bloch", "978-0321356680"),
            new Book("Java Concurrency in Practice", "Brian Goetz", "978-0321349606"),
            new Book("Modern Java in Action", "Raoul-Gabriel Urma", "978-1617293566"),
            new Book("Java Performance", "Scott Oaks", "978-1492056119"),
            new Book("Head First Java", "Kathy Sierra", "978-1491910771"),
            new Book("Core Java, Volume I", "Cay S. Horstmann", "978-0137673629"),
            new Book("Thinking in Java", "Bruce Eckel", "978-0131872486"),
            new Book("Clean Code", "Robert C. Martin", "978-0132350884"),
            new Book("Refactoring", "Martin Fowler", "978-0134757599"),
            new Book("Patterns of Enterprise Application Architecture", "Martin Fowler", "978-0321127426"),
            new Book("Design Patterns", "Erich Gamma", "978-0201633610"),
            new Book("The Pragmatic Programmer", "Andrew Hunt", "978-0135957059"),
            new Book("Domain-Driven Design", "Eric Evans", "978-0321125217"),
            new Book("Working Effectively with Legacy Code", "Michael Feathers", "978-0131177055"),
            new Book("Test Driven Development: By Example", "Kent Beck", "978-0321146533"),
            new Book("Release It!", "Michael T. Nygard", "978-1680502398"),
            new Book("Designing Data-Intensive Applications", "Martin Kleppmann", "978-1449373320"),
            new Book("Code Complete", "Steve McConnell", "978-0735619678"),
            new Book("The Mythical Man-Month", "Frederick P. Brooks Jr.", "978-0201835953"),
            new Book("Programming Pearls", "Jon Bentley", "978-0201657883"),
            new Book("Introduction to Algorithms", "Thomas H. Cormen", "978-0262046305"),
            new Book("Structure and Interpretation of Computer Programs", "Harold Abelson", "978-0262510875"),
            new Book("The Art of Computer Programming, Volume 1", "Donald E. Knuth", "978-0201896831"));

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

    private static final long SERVICE_LATENCY_MILLIS = 400;

    // Covers keep a book's proportions; a row shows a small one, the panel a large one.
    private static final double COVER_WIDTH = 28.0;
    private static final double COVER_HEIGHT = 40.0;
    private static final double LARGE_COVER_WIDTH = 96.0;
    private static final double LARGE_COVER_HEIGHT = 136.0;

    private static final double FIELD_WIDTH = 380.0;

    @Override
    public void start(Stage stage) {
        Preferences history = Preferences.userNodeForPackage(RXSearchFieldDemo.class).node("search-field-demo-history");
        stage.setScene(createScene(history));
        stage.setTitle("RXSearchField Demo");
        stage.show();
    }

    // The recent searches are read from and saved to the given node.
    static Scene createScene(Preferences historyNode) {
        Covers covers = new Covers();
        Details details = new Details(covers);

        ObservableList<String> history = FXCollections.observableArrayList(SearchHistoryStore.load(historyNode));
        history.addListener((ListChangeListener<String>) change -> SearchHistoryStore.save(historyNode, history));

        RXSearchField<Book> search = new RXSearchField<>();
        search.setPromptText("Title, author or ISBN");
        search.setPrefWidth(FIELD_WIDTH);
        search.setHistory(history);
        search.setConverter(TITLE);
        search.setSuggestionCellFactory(view -> new BookCell(covers));
        // The service filters on its own executor and answers on that thread; the field shows only the latest answer.
        search.setSuggestionFactory(query -> CompletableFuture.supplyAsync(() -> find(query),
                CompletableFuture.delayedExecutor(SERVICE_LATENCY_MILLIS, TimeUnit.MILLISECONDS)));
        search.setOnSubmitted(event -> {
            Book book = event.getItem();
            if (book != null) {
                details.showBook(book);
            } else {
                details.showSearch(event.getQuery());
            }
        });

        Label hint = new Label("Recent searches are saved and come back the next time the demo starts.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        VBox searchColumn = new VBox(10.0, search, hint);
        searchColumn.setPrefWidth(FIELD_WIDTH);
        searchColumn.setMinWidth(FIELD_WIDTH);

        HBox.setHgrow(details, Priority.ALWAYS);
        HBox root = new HBox(24.0, searchColumn, details);
        root.getStyleClass().add("search-demo");
        root.setFillHeight(false);

        Scene scene = new Scene(root, 820, 420);
        scene.getStylesheets().add(RXSearchFieldDemo.class.getResource("rx-search-field-demo.css").toExternalForm());
        return scene;
    }

    private static List<Book> find(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        String digits = needle.replace("-", "");
        return CATALOG.stream()
                .filter(book -> book.title().toLowerCase(Locale.ROOT).contains(needle)
                        || book.author().toLowerCase(Locale.ROOT).contains(needle)
                        || (!digits.isEmpty() && book.isbn().replace("-", "").contains(digits)))
                .toList();
    }

    // ==================== Covers ====================

    // Covers load in the background, as downloads would, one load per book. Used on the JavaFX thread only.
    private static final class Covers {

        private final Map<String, CompletableFuture<Image>> loads = new HashMap<>();

        CompletableFuture<Image> load(Book book) {
            return loads.computeIfAbsent(book.isbn(), isbn -> CompletableFuture.supplyAsync(() -> paint(book),
                    CompletableFuture.delayedExecutor(downloadMillis(book), TimeUnit.MILLISECONDS)));
        }

        // Between 150 and 750 ms, so covers arrive in a different order than their rows appear.
        private static long downloadMillis(Book book) {
            return 150 + Math.floorMod(book.isbn().hashCode(), 600);
        }

        private static Image paint(Book book) {
            double hue = Math.floorMod(book.isbn().hashCode(), 360);
            Color color = Color.hsb(hue, 0.45, 0.80);
            int width = (int) LARGE_COVER_WIDTH;
            int height = (int) LARGE_COVER_HEIGHT;
            WritableImage image = new WritableImage(width, height);
            PixelWriter writer = image.getPixelWriter();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    writer.setColor(x, y, color);
                }
            }
            return image;
        }
    }

    private static StackPane coverFrame(ImageView cover, double width, double height) {
        cover.setFitWidth(width);
        cover.setFitHeight(height);
        StackPane frame = new StackPane(cover);
        frame.getStyleClass().add("cover-frame");
        frame.setPrefSize(width, height);
        return RXSizing.lockToPrefSize(frame);
    }

    // ==================== Suggestion cell ====================

    // Cover, title, and author with ISBN. The nodes are fields: updateItem runs each time the cell shows another book.
    private static final class BookCell extends RXListCell<Book> {

        private final Covers covers;
        private final ImageView cover = new ImageView();
        private final Label title = new Label();
        private final Label description = new Label();
        private final HBox bookRow;

        BookCell(Covers covers) {
            this.covers = covers;
            description.getStyleClass().add("description");
            VBox lines = new VBox(2.0, title, description);
            bookRow = new HBox(10.0, coverFrame(cover, COVER_WIDTH, COVER_HEIGHT), lines);
            bookRow.getStyleClass().add("book-row");
            bookRow.setAlignment(Pos.CENTER_LEFT);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Book book, boolean empty) {
            super.updateItem(book, empty);
            if (empty || book == null) {
                cover.setImage(null);
                setText(null);
                setGraphic(null);
            } else {
                title.setText(primaryText(book));
                description.setText(book.author() + " · ISBN " + book.isbn());
                showCover(book);
                setText(null);
                setGraphic(bookRow);
            }
        }

        private void showCover(Book book) {
            CompletableFuture<Image> load = covers.load(book);
            // Swapped while the cell is bound to the book, so a reused cell never keeps the previous book's cover.
            Image ready = load.getNow(null);
            cover.setImage(ready);
            if (ready == null) {
                // A cover that arrives later is shown only if the cell still shows the book it was loaded for.
                load.thenAcceptAsync(image -> {
                    if (getItem() == book) {
                        cover.setImage(image);
                    }
                }, Platform::runLater);
            }
        }
    }

    // ==================== Details panel ====================

    // Shows the chosen book, or the text of a search the user submitted as typed.
    private static final class Details extends HBox {

        private final Covers covers;
        private final ImageView cover = new ImageView();
        private final StackPane coverFrame = coverFrame(cover, LARGE_COVER_WIDTH, LARGE_COVER_HEIGHT);
        private final Label title = new Label("Choose a book, or press Enter to search for the text");
        private final Label authorDescription = new Label();
        private final Label isbnDescription = new Label();
        private Book shown;

        Details(Covers covers) {
            super(16.0);
            this.covers = covers;
            getStyleClass().add("details");
            title.getStyleClass().add("title");
            title.setWrapText(true);
            authorDescription.getStyleClass().add("description");
            isbnDescription.getStyleClass().add("description");
            authorDescription.managedProperty().bind(authorDescription.visibleProperty());
            isbnDescription.managedProperty().bind(isbnDescription.visibleProperty());
            coverFrame.managedProperty().bind(coverFrame.visibleProperty());
            authorDescription.setVisible(false);
            isbnDescription.setVisible(false);
            coverFrame.setVisible(false);
            VBox text = new VBox(6.0, title, authorDescription, isbnDescription);
            HBox.setHgrow(text, Priority.ALWAYS);
            getChildren().setAll(coverFrame, text);
        }

        void showBook(Book book) {
            shown = book;
            title.setText(book.title());
            authorDescription.setText(book.author());
            isbnDescription.setText("ISBN " + book.isbn());
            authorDescription.setVisible(true);
            isbnDescription.setVisible(true);
            coverFrame.setVisible(true);
            CompletableFuture<Image> load = covers.load(book);
            Image ready = load.getNow(null);
            cover.setImage(ready);
            if (ready == null) {
                load.thenAcceptAsync(image -> {
                    if (shown == book) {
                        cover.setImage(image);
                    }
                }, Platform::runLater);
            }
        }

        void showSearch(String query) {
            shown = null;
            cover.setImage(null);
            coverFrame.setVisible(false);
            title.setText("Search: " + query);
            authorDescription.setVisible(false);
            isbnDescription.setVisible(false);
        }
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
