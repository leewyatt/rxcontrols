package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.RXTreeView.LoadRequest;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTreeView page: a file browser with a filter field and a preview of what is selected, a
 * company directory whose departments load their people page by page, and shop categories to
 * rearrange by dragging, with an undo for the last move.
 */
public final class RXTreeViewSamples {

    private static final double WIDTH = 360.0;
    private static final double HEIGHT = 320.0;
    private static final double GAP = 12.0;
    private static final double BAR_HEIGHT = 36.0;
    private static final int PAGE_SIZE = 30;
    private static final List<String> PEOPLE = List.of("Ada Brooks", "Ben Carter", "Clara Dunn", "Dario Field",
            "Elena Frost", "Felix Hart", "Grace Holt", "Hugo Lane", "Iris Vale", "Jonas Reed", "Kara West",
            "Liam Ford", "Mia Chen", "Nora Quinn", "Omar Haddad", "Paula Diaz", "Ravi Patel");

    private RXTreeViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTreeView.description"),
                List.of(example("RXTreeView.usage1"),
                        example("RXTreeView.usage2")),
                List.of(
                        SampleCard.canvas(example("RXTreeView.projectFiles.title"),
                                example("RXTreeView.projectFiles.hint"),
                                projectFiles()),
                        SampleCard.medium(example("RXTreeView.companyDirectory.title"),
                                example("RXTreeView.companyDirectory.hint"),
                                companyDirectory()),
                        SampleCard.medium(example("RXTreeView.shopCategories.title"),
                                example("RXTreeView.shopCategories.hint"),
                                shopCategories())),
                DataViewKit.STYLESHEET);
    }

    @SafeVarargs
    private static TreeItem<String> branch(String name, TreeItem<String>... children) {
        TreeItem<String> item = new TreeItem<>(name);
        item.getChildren().setAll(children);
        return item;
    }

    private static TreeItem<String> leaves(String name, String... children) {
        TreeItem<String> item = new TreeItem<>(name);
        for (String child : children) {
            item.getChildren().add(new TreeItem<>(child));
        }
        return item;
    }

    // ==================== Project files ====================

    /** A folder or a file; a folder and a picture have no text. */
    private record ProjectFile(String name, String text) {
    }

    private static Node projectFiles() {
        TreeItem<ProjectFile> basket = file("Basket.java", """
                package orchard;

                public class Basket {

                    private final Map<Fruit, Integer> fruits = new TreeMap<>();

                    public void add(Fruit fruit, int count) {
                        fruits.merge(fruit, count, Integer::sum);
                    }

                    public int size() {
                        int size = 0;
                        for (int count : fruits.values()) {
                            size += count;
                        }
                        return size;
                    }
                }
                """);
        TreeItem<ProjectFile> project = folder("orchard",
                folder("src",
                        folder("main",
                                folder("java",
                                        file("App.java", """
                                                package orchard;

                                                public class App extends Application {

                                                    @Override
                                                    public void start(Stage stage) {
                                                        BasketView view = new BasketView(new Basket());
                                                        stage.setScene(new Scene(view, 480, 320));
                                                        stage.show();
                                                    }
                                                }
                                                """),
                                        basket,
                                        file("BasketView.java", """
                                                package orchard;

                                                public class BasketView extends VBox {

                                                    public BasketView(Basket basket) {
                                                        Label size = new Label(basket.size() + " fruits");
                                                        getChildren().add(size);
                                                    }
                                                }
                                                """),
                                        file("Order.java", """
                                                package orchard;

                                                public record Order(int number, Basket basket) {
                                                }
                                                """)),
                                folder("resources",
                                        file("app.css", """
                                                .basket-view {
                                                    -fx-spacing: 12;
                                                    -fx-padding: 24;
                                                }
                                                """),
                                        file("blossom.png", null))),
                        folder("test",
                                file("BasketTest.java", """
                                        package orchard;

                                        class BasketTest {

                                            @Test
                                            void countsEveryFruit() {
                                                Basket basket = new Basket();
                                                basket.add(Fruit.APPLE, 3);
                                                basket.add(Fruit.PEAR, 2);
                                                assertEquals(5, basket.size());
                                            }
                                        }
                                        """))),
                folder("docs",
                        file("getting-started.md", """
                                # Getting started

                                1. Install JDK 17 or later.
                                2. Run mvn javafx:run.
                                3. Pick some fruit.
                                """),
                        file("orders.md", """
                                # Orders

                                An order keeps a basket until it is picked up.
                                """)),
                file("README.md", """
                        # Orchard

                        A small shop for fruit straight from the tree.

                        - docs: how to start, and how orders work
                        - src: the application and its tests
                        """),
                file("pom.xml", """
                        <project>
                            <modelVersion>4.0.0</modelVersion>
                            <groupId>com.example</groupId>
                            <artifactId>orchard</artifactId>
                            <version>1.0.0</version>
                        </project>
                        """));

        RXTreeView<ProjectFile> files = new RXTreeView<>(project);
        // Every row that is there at the start fits.
        files.setPrefSize(280.0, 366.0);
        files.setCellFactory(view -> new FileCell());
        files.setPlaceholder(new Label(ui("RXTreeView.nothingFound")));

        RXFilterField filter = new RXFilterField();
        filter.setPromptText(ui("RXTreeView.filterByName"));
        filter.textProperty().addListener((obs, old, value) -> {
            String wanted = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
            files.setFilter(wanted.isEmpty() ? null
                    : item -> item.getValue().name().toLowerCase(Locale.ROOT).contains(wanted));
        });

        MultipleSelectionModel<TreeItem<ProjectFile>> selection = files.getSelectionModel();
        Region preview = preview(selection, item -> {
            selection.select(item);
            if (!files.isItemVisible(item)) {
                filter.clear();
            }
            files.scrollTo(item);
        });
        selection.select(basket);

        VBox side = new VBox(GAP, filter, files);
        side.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(preview, Priority.ALWAYS);
        return new HBox(GAP, side, preview);
    }

    // Shows the path of the selected item and below it its text, its picture or its children.
    private static Region preview(MultipleSelectionModel<TreeItem<ProjectFile>> selection,
                                  Consumer<TreeItem<ProjectFile>> open) {
        RXBreadcrumbBar<TreeItem<ProjectFile>> path = new RXBreadcrumbBar<>();
        path.setConverter(DataViewKit.converter(item -> item.getValue().name()));
        path.setOnNavigate(event -> open.accept(event.getItem()));

        BorderPane preview = new BorderPane();
        preview.getStyleClass().add("file-preview");
        preview.setPrefWidth(0.0);
        InvalidationListener show = obs -> {
            TreeItem<ProjectFile> item = selection.getSelectedItem();
            path.getItems().setAll(pathOf(item));
            preview.setTop(item == null ? null : path);
            preview.setCenter(item == null ? text(ui("common.nothingSelected"), "hint") : content(item, open));
        };
        selection.selectedItemProperty().addListener(show);
        show.invalidated(null);
        return preview;
    }

    private static Node content(TreeItem<ProjectFile> item, Consumer<TreeItem<ProjectFile>> open) {
        VBox content = new VBox(2.0);
        content.getStyleClass().add("content");
        if (!item.isLeaf()) {
            for (TreeItem<ProjectFile> child : item.getChildren()) {
                Hyperlink link = new Hyperlink(child.getValue().name(),
                        icon(child.isLeaf() ? "file-icon" : "folder-icon"));
                link.setOnAction(event -> open.accept(child));
                content.getChildren().add(link);
            }
        } else if (item.getValue().text() == null) {
            RXImageView picture = new RXImageView(SampleImages.scenery(4));
            VBox.setVgrow(picture, Priority.ALWAYS);
            content.getChildren().add(picture);
            return content;
        } else {
            RXTextView code = new RXTextView(item.getValue().text().stripTrailing());
            code.getStyleClass().add("mono");
            content.getChildren().add(code);
        }
        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("plain-scroll");
        return scroll;
    }

    private static List<TreeItem<ProjectFile>> pathOf(TreeItem<ProjectFile> item) {
        LinkedList<TreeItem<ProjectFile>> path = new LinkedList<>();
        for (TreeItem<ProjectFile> next = item; next != null; next = next.getParent()) {
            path.addFirst(next);
        }
        return path;
    }

    @SafeVarargs
    private static TreeItem<ProjectFile> folder(String name, TreeItem<ProjectFile>... children) {
        TreeItem<ProjectFile> folder = new TreeItem<>(new ProjectFile(name, null));
        folder.getChildren().setAll(children);
        return folder;
    }

    private static TreeItem<ProjectFile> file(String name, String text) {
        return new TreeItem<>(new ProjectFile(name, text));
    }

    private static final class FileCell extends RXTreeCell<ProjectFile> {

        private final Region folder = icon("folder-icon");
        private final Region file = icon("file-icon");

        @Override
        protected void updateItem(ProjectFile value, boolean empty) {
            super.updateItem(value, empty);
            setText(empty ? null : value.name());
            setGraphic(empty ? null : getTreeItem().isLeaf() ? file : folder);
        }
    }

    // ==================== Company directory ====================

    private record Entry(String name, int people) {
    }

    private static Node companyDirectory() {
        TreeItem<Entry> company = new TreeItem<>(new Entry("", 0));
        for (Entry department : List.of(new Entry(ui("common.engineering"), 240),
                new Entry(ui("common.sales"), 130), new Entry(ui("common.marketing"), 65),
                new Entry(ui("common.support"), 85))) {
            company.getChildren().add(new TreeItem<>(department));
        }
        // As tall as the categories next to it with their bar.
        RXTreeView<Entry> directory = sized(new RXTreeView<>(company), WIDTH, HEIGHT + GAP + BAR_HEIGHT);
        directory.setShowRoot(false);
        directory.setConverter(DataViewKit.converter(entry ->
                entry.people() == 0 ? entry.name() : entry.name() + "  ·  " + entry.people()));
        directory.setBranchFilter(item -> item.getValue().people() > 0);
        directory.setChildrenLoader(RXTreeViewSamples::load);
        return directory;
    }

    // Stands in for a server that sends the people of a department in pages.
    private static CompletionStage<Page<Entry>> load(LoadRequest<Entry> request) {
        int people = request.getParent().getValue().people();
        int start = request.getCursor() == null ? 0 : (Integer) request.getCursor();
        int end = Math.min(people, start + PAGE_SIZE);
        return CompletableFuture.supplyAsync(() -> new Page<>(IntStream.range(start, end)
                .mapToObj(i -> new TreeItem<>(new Entry((i + 1) + ". " + PEOPLE.get(i % PEOPLE.size()), 0)))
                .toList(), end < people ? end : null), CompletableFuture.delayedExecutor(700L, TimeUnit.MILLISECONDS));
    }

    // ==================== Shop categories ====================

    private static Node shopCategories() {
        TreeItem<String> electronics = leaves(ui("common.electronics"),
                ui("common.phones"), ui("common.laptops"), ui("common.headphones"));
        TreeItem<String> clothing = leaves(ui("RXTreeView.clothing"),
                ui("RXTreeView.shirts"), ui("RXTreeView.shoes"));
        electronics.setExpanded(true);
        clothing.setExpanded(true);
        TreeItem<String> shop = branch("", electronics, clothing,
                new TreeItem<>(ui("common.kitchen")), new TreeItem<>(ui("RXTreeView.books")));
        RXTreeView<String> categories = sized(new RXTreeView<>(shop), WIDTH, HEIGHT);
        categories.setShowRoot(false);
        categories.setItemDragEnabled(true);

        ObjectProperty<ItemMove<String>> lastMove = new SimpleObjectProperty<>();
        categories.setOnItemMoved(event -> lastMove.set(event.getMove()));
        Label moved = text("", "hint");
        moved.textProperty().bind(Bindings.createStringBinding(() -> lastMove.get() == null ? ""
                : ui("RXTreeView.moved").formatted(lastMove.get().getItem().getValue()), lastMove));
        moved.setMinWidth(0.0);
        moved.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(moved, Priority.ALWAYS);
        RXButton undo = plain(ui("RXTreeView.undo"));
        undo.setMinWidth(Region.USE_PREF_SIZE);
        undo.disableProperty().bind(lastMove.isNull());
        undo.setOnAction(event -> {
            lastMove.get().undo();
            lastMove.set(null);
        });
        HBox bar = new HBox(12.0, moved, undo);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setMaxWidth(WIDTH);
        bar.setMinHeight(BAR_HEIGHT);
        return new VBox(GAP, categories, bar);
    }
}
