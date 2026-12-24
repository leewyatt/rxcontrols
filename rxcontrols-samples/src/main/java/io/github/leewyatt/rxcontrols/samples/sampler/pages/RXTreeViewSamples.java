package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.RXTreeView.LoadRequest;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTreeView page: the files of a project behind a filter field, a company directory whose
 * departments load their people page by page, and shop categories to rearrange by dragging, with
 * an undo for the last move.
 */
public final class RXTreeViewSamples {

    private static final double WIDTH = 360.0;
    private static final double HEIGHT = 320.0;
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
                        SampleCard.medium(example("RXTreeView.projectFiles.title"),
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

    private static Node projectFiles() {
        TreeItem<String> project = branch("orchard",
                branch("src",
                        branch("main",
                                leaves("java", "App.java", "Basket.java", "BasketView.java", "Order.java",
                                        "OrderService.java", "Settings.java"),
                                leaves("resources", "app.css", "basket.fxml", "logo.png")),
                        branch("test",
                                leaves("java", "BasketTest.java", "OrderServiceTest.java"))),
                leaves("docs", "getting-started.md", "orders.md"),
                new TreeItem<>("README.md"),
                new TreeItem<>("pom.xml"));
        project.setExpanded(true);
        RXTreeView<String> files = sized(new RXTreeView<>(project), WIDTH, HEIGHT);
        files.setCellFactory(view -> new FileCell());
        files.setPlaceholder(new Label(ui("RXTreeView.nothingFound")));

        RXFilterField filter = new RXFilterField();
        filter.setPromptText(ui("RXTreeView.filterByName"));
        filter.setMaxWidth(WIDTH);
        filter.textProperty().addListener((obs, old, value) -> {
            String wanted = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
            files.setFilter(wanted.isEmpty() ? null
                    : item -> item.getValue().toLowerCase(Locale.ROOT).contains(wanted));
        });
        return new VBox(12.0, filter, files);
    }

    private static final class FileCell extends RXTreeCell<String> {

        private final Region folder = icon("folder-icon");
        private final Region file = icon("file-icon");

        @Override
        protected void updateItem(String name, boolean empty) {
            super.updateItem(name, empty);
            setText(empty ? null : name);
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
        RXTreeView<Entry> directory = sized(new RXTreeView<>(company), WIDTH, HEIGHT);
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
        return new VBox(12.0, categories, bar);
    }
}
