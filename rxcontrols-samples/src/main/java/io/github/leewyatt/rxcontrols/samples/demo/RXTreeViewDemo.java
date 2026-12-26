package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Minimal {@link RXTreeView} demo: a company directory that a server hands out in pages.
 * Expanding a department asks for its first people, and scrolling to the end of a department
 * asks for the next ones, for every open department on its own. Filtering, moving items and the
 * other features are in {@link io.github.leewyatt.rxcontrols.samples.showcase.RXTreeViewShowcase}.
 */
public class RXTreeViewDemo extends Application {

    @Override
    public void start(Stage stage) {
        TreeItem<Entry> company = new TreeItem<>(Server.COMPANY);
        company.setExpanded(true);

        RXTreeView<Entry> directory = new RXTreeView<>(company);
        directory.setBranchFilter(item -> item.getValue().isDepartment());
        directory.setChildrenLoader(request -> Server
                .childrenOf(request.getParent().getValue(), (Integer) request.getCursor())
                .thenApply(reply -> new Page<>(reply.entries().stream().map(TreeItem::new).toList(), reply.next())));

        Label selected = new Label();
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            TreeItem<Entry> item = directory.getSelectionModel().getSelectedItem();
            return item == null ? "Select a department or a person" : pathOf(item);
        }, directory.getSelectionModel().selectedItemProperty()));

        VBox root = new VBox(12.0, directory, selected);
        root.setPadding(new Insets(16.0));
        VBox.setVgrow(directory, Priority.ALWAYS);
        stage.setScene(new Scene(root, 420.0, 560.0));
        stage.setTitle("RXTreeView Demo");
        stage.show();
    }

    private static String pathOf(TreeItem<Entry> item) {
        String name = item.getValue().name();
        return item.getParent() == null ? name : pathOf(item.getParent()) + "  /  " + name;
    }

    /**
     * A department with a number of people, or a person.
     */
    private record Entry(String name, int people) {

        boolean isDepartment() {
            return people > 0;
        }

        @Override
        public String toString() {
            return isDepartment() ? name + " (" + people + ")" : name;
        }
    }

    /**
     * Some children and where the next ones start, {@code null} after the last ones.
     */
    private record Reply(List<Entry> entries, Integer next) {
    }

    /**
     * Stands in for the server: it takes its time and never sends more than one page.
     */
    private static final class Server {

        static final Entry COMPANY = new Entry("Northwind Studio", 486);
        private static final int PAGE_SIZE = 40;
        private static final List<Entry> DEPARTMENTS = List.of(new Entry("Research and development", 240),
                new Entry("Sales", 130), new Entry("Customer support", 85), new Entry("Finance", 31));
        private static final List<String> FIRST_NAMES = List.of("Ada", "Ben", "Clara", "Dario", "Elena", "Felix",
                "Grace", "Hugo", "Iris", "Jonas", "Kara", "Liam", "Mia");
        private static final List<String> LAST_NAMES = List.of("Brooks", "Carter", "Diaz", "Frost", "Grant", "Hart",
                "Lane", "Moss", "North", "Price", "Quinn", "Reed", "Stone", "Vale", "West", "Young", "Berg", "Cole",
                "Hill");

        static CompletionStage<Reply> childrenOf(Entry parent, Integer from) {
            int start = from == null ? 0 : from;
            return CompletableFuture.supplyAsync(() -> pageOf(parent, start),
                    CompletableFuture.delayedExecutor(600L, TimeUnit.MILLISECONDS));
        }

        private static Reply pageOf(Entry parent, int start) {
            if (parent == COMPANY) {
                return new Reply(DEPARTMENTS, null);
            }
            int end = Math.min(parent.people(), start + PAGE_SIZE);
            Stream<Entry> people = IntStream.range(start, end).mapToObj(i -> new Entry(
                    FIRST_NAMES.get(i % FIRST_NAMES.size()) + " " + LAST_NAMES.get(i % LAST_NAMES.size()), 0));
            return new Reply(people.toList(), end < parent.people() ? end : null);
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
