package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.stream.RXEmitter;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * A file tree publishes each selection to two independent subscribers, the editor and the breadcrumb bar.
 * A second subject carries navigation requests back to the tree. Each window owns its streams and drafts.
 */
public class ComponentCommunicationDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        MainWindow window = new MainWindow();
        Scene scene = new Scene(window, 860, 600);
        scene.getStylesheets().add(getClass().getResource("component-communication.css").toExternalForm());
        primaryStage.setScene(scene);
        primaryStage.setTitle("RXStreams - Component Communication");
        primaryStage.setOnHidden(event -> window.dispose());
        primaryStage.show();
    }

    // ==================== Window and subscriptions ====================

    private static final class MainWindow extends BorderPane {

        private final RXSubscription subscriptions;

        MainWindow() {
            getStyleClass().add("main-window");
            RXSubject<TreeItem<String>> selected = RXStreams.subject();
            RXSubject<TreeItem<String>> navigation = RXStreams.subject();

            FileTreeView files = new FileTreeView();
            EditorView editor = new EditorView();
            StatusBar status = new StatusBar(navigation);

            subscriptions = RXSubscription.combine(
                    selected.subscribe(editor::openItem),
                    selected.subscribe(status::showPath),
                    navigation.subscribe(files::reveal),
                    files.publishSelections(selected),
                    editor.documentLengths().subscribe(status::showLength));

            Label explorer = new Label("Explorer");
            explorer.getStyleClass().add("title");
            VBox sidebar = new VBox(explorer, files);
            sidebar.getStyleClass().add("sidebar");
            VBox.setVgrow(files, Priority.ALWAYS);
            setTop(header());
            setLeft(sidebar);
            setCenter(editor);
            setBottom(status);
            files.openFirstFile();
        }

        private HBox header() {
            Label title = new Label("Field notes");
            title.getStyleClass().add("title");
            Label description = new Label("Select a file. RXSubject updates the editor and breadcrumb together.");
            description.getStyleClass().add("description");
            description.setWrapText(true);
            VBox heading = new VBox(3.0, title, description);
            heading.getStyleClass().add("heading");
            HBox.setHgrow(heading, Priority.ALWAYS);
            Label scope = new Label("Session only");
            scope.getStyleClass().add("scope");
            scope.setMinWidth(Region.USE_PREF_SIZE);
            HBox header = new HBox(14.0, icon("notebook-icon"), heading, scope);
            header.getStyleClass().add("header");
            header.setAlignment(Pos.CENTER_LEFT);
            return header;
        }

        void dispose() {
            subscriptions.unsubscribe();
        }
    }

    // ==================== File tree ====================

    private static final class Document extends TreeItem<String> {

        private String text;

        Document(String name, String text) {
            super(name, icon("file-icon"));
            this.text = text;
        }
    }

    private static final class FileTreeView extends TreeView<String> {

        private final Document first = new Document("Ridge walk.txt", """
                Saturday, 18 May   /   Pine Lake

                Take the blue trail from the north shore. At the old footbridge, \
                turn left and climb through the pines to the ridge.

                Along the way

                08:30    Meet at the boathouse
                10:00    Stop at the overlook
                12:15    Lunch by the waterfall

                Bring a warm layer. It gets windy above the tree line.""");

        FileTreeView() {
            getStyleClass().add("file-tree-view");
            setRoot(folder("Pine Lake",
                    folder("Routes", first,
                            new Document("Lake loop.txt", "Walk clockwise from the jetty.\n\n"
                                    + "The west shore has a small beach with a good view of the ridge."),
                            new Document("Return trip.txt", "Follow the river back to the station.\n\n"
                                    + "The last train leaves at 17:40.")),
                    folder("Packing",
                            new Document("Day pack.txt", "Water bottle\nRain jacket\nMap and compass\nWarm layer"),
                            new Document("Lunch.txt", "Bread and cheese\nApples\nA flask of tea")),
                    folder("Journal",
                            new Document("First morning.txt", "Mist hung over the lake until nine. "
                                    + "We heard the first boat long before we could see it."),
                            new Document("Birds.txt",
                                    "North shore\n\nGrey heron\nCommon kingfisher\nGreat crested grebe"))));
        }

        @SafeVarargs
        private static TreeItem<String> folder(String name, TreeItem<String>... children) {
            TreeItem<String> folder = new TreeItem<>(name, icon("folder-icon"));
            folder.getChildren().setAll(children);
            folder.setExpanded(true);
            return folder;
        }

        RXSubscription publishSelections(RXEmitter<TreeItem<String>> selected) {
            return RXStreams.values(getSelectionModel().selectedItemProperty()).subscribe(selected::emit);
        }

        void openFirstFile() {
            getSelectionModel().select(first);
        }

        void reveal(TreeItem<String> folder) {
            folder.setExpanded(true);
            getSelectionModel().select(folder);
            scrollTo(getRow(folder));
            requestFocus();
        }
    }

    // ==================== Editor ====================

    private static final class EditorView extends VBox {

        private final Label title = new Label();
        private final TextArea body = new TextArea();
        private Document current;

        EditorView() {
            getStyleClass().add("editor-view");
            title.getStyleClass().add("title");
            body.setWrapText(true);
            VBox.setVgrow(body, Priority.ALWAYS);
            getChildren().addAll(title, body);
        }

        RXObservableStream<Number> documentLengths() {
            return RXStreams.values(body.lengthProperty(), true);
        }

        void openItem(TreeItem<String> item) {
            if (current != null) {
                current.text = body.getText();
            }
            current = item instanceof Document file ? file : null;
            title.setText(item == null ? "No selection" : item.getValue());
            body.setEditable(current != null);
            body.setPromptText(current == null ? "Choose a file in the explorer to start editing." : "");
            body.setText(current == null ? "" : current.text);
        }
    }

    // ==================== Status bar ====================

    private static final class StatusBar extends HBox {

        private final RXBreadcrumbBar<String> breadcrumbBar = new RXBreadcrumbBar<>();
        private final List<TreeItem<String>> path = new ArrayList<>();
        private final Label length = new Label();

        StatusBar(RXEmitter<TreeItem<String>> navigation) {
            super(12.0);
            getStyleClass().add("status-bar");
            setAlignment(Pos.CENTER_LEFT);
            breadcrumbBar.setOnNavigate(event -> navigation.emit(path.get(event.getIndex())));
            HBox.setHgrow(breadcrumbBar, Priority.ALWAYS);
            length.setMinWidth(Region.USE_PREF_SIZE);
            getChildren().addAll(breadcrumbBar, length);
        }

        void showPath(TreeItem<String> item) {
            path.clear();
            for (TreeItem<String> node = item; node != null; node = node.getParent()) {
                path.add(0, node);
            }
            breadcrumbBar.getItems().setAll(path.stream().map(TreeItem::getValue).toList());
            length.setVisible(item instanceof Document);
            length.setManaged(length.isVisible());
        }

        void showLength(Number count) {
            length.setText(count + (count.intValue() == 1 ? " character" : " characters"));
        }
    }

    private static Region icon(String styleClass) {
        Region icon = new Region();
        icon.getStyleClass().add(styleClass);
        RXSizing.lockToPrefSize(icon);
        icon.setMouseTransparent(true);
        return icon;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
