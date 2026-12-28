package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.utils.RXPreferences;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

/**
 * Filters a table of books by title and description while the user types. Pressing Enter, or moving on to the
 * table, remembers the filter; the search icon or Down lists the remembered filters, which persist between runs.
 */
public class RXFilterFieldDemo extends Application {

    private record Book(String title, String description) {
    }

    private static final List<Book> BOOKS = List.of(
            new Book("Java for the Curious", "A first tour of the language, one small program at a time."),
            new Book("Practical Java Testing", "Unit tests, test doubles and what to do when a test is slow."),
            new Book("The JavaFX Layout Notebook", "How panes size their children, with a worked example for each."),
            new Book("Styling Desktop Apps", "Themes, color roles and dark mode with JavaFX and CSS."),
            new Book("Concurrency Without Tears", "Threads, tasks and virtual threads in modern Java."),
            new Book("Records and Patterns", "Data-oriented programming with Java 17 and later."),
            new Book("Build Tools Compared", "Maven and Gradle side by side, task by task."),
            new Book("Small Data, Big Tables", "Sorting, filtering and paging lists that keep growing."),
            new Book("A Short History of Time Zones", "Why clocks disagree, and how software copes with it."),
            new Book("Time to Bake", "Forty breads and cakes, ordered by how long they take."),
            new Book("The Patient Sourdough", "Starters, schedules and the science of a slow rise."),
            new Book("Cooking for Two", "Weeknight dinners that are ready in half an hour."),
            new Book("Tea Around the World", "Leaves, water and the time each cup needs."),
            new Book("The Weekend Gardener", "What to plant each month when time is short."),
            new Book("The Pocket Birdwatcher", "Two hundred garden birds and when to look for them."),
            new Book("Night Sky Atlas", "Star charts for every season and how to read them."),
            new Book("Maps Without Roads", "Walking routes through six mountain ranges."),
            new Book("Rivers of the North", "A travel journal by canoe, with maps."),
            new Book("The Quiet Workshop", "Hand tools, simple joints and twelve projects in wood."),
            new Book("Letters in Lead", "A history of type, from metal to pixels."));

    @Override
    public void start(Stage stage) {
        stage.setScene(createScene(Preferences.userNodeForPackage(RXFilterFieldDemo.class)));
        stage.setTitle("RXFilterField Demo");
        stage.show();
    }

    // The remembered filters are kept in a list saved under the given node.
    static Scene createScene(Preferences preferences) {
        FilteredList<Book> shown = new FilteredList<>(FXCollections.observableArrayList(BOOKS));

        RXFilterField filter = new RXFilterField();
        filter.setPromptText("Filter by title or description, e.g. \"time\"");
        filter.setPrefWidth(320.0);
        filter.setHistory(RXPreferences.observableList(preferences, "filter-field-demo-book-history"));
        filter.textProperty().addListener((obs, old, text) -> shown.setPredicate(matching(text)));

        Label count = new Label();
        count.getStyleClass().add("count");
        count.textProperty().bind(Bindings.size(shown).asString("%d of " + BOOKS.size() + " books"));
        HBox bar = new HBox(12.0, filter, count);
        bar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<Book, String> title = new TableColumn<>("Title");
        title.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().title()));
        title.setMinWidth(180.0);
        title.setMaxWidth(260.0);
        TableColumn<Book, String> description = new TableColumn<>("Description");
        description.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().description()));
        TableView<Book> table = new TableView<>(shown);
        table.getColumns().add(title);
        table.getColumns().add(description);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No book matches the filter"));
        VBox.setVgrow(table, Priority.ALWAYS);

        Label hint = new Label("Press Enter, or click into the table, to remember a filter. Click the search icon "
                + "or press Down to use one again. Remembered filters are saved between visits.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        // The table takes the spare height; the hint keeps all of its lines.
        hint.setMinHeight(Region.USE_PREF_SIZE);

        VBox root = new VBox(12.0, bar, table, hint);
        root.getStyleClass().add("filter-demo");

        Scene scene = new Scene(root, 720, 480);
        scene.getStylesheets().add(RXFilterFieldDemo.class.getResource("rx-filter-field-demo.css").toExternalForm());
        return scene;
    }

    private static Predicate<Book> matching(String text) {
        String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return book -> book.title().toLowerCase(Locale.ROOT).contains(needle)
                || book.description().toLowerCase(Locale.ROOT).contains(needle);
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
