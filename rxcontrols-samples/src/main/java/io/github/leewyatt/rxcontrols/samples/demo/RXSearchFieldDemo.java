package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog.SampleFile;
import io.github.leewyatt.rxcontrols.utils.RXPreferences;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Application;
import javafx.application.Platform;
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

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

/**
 * Searches a sample file catalog with asynchronous suggestions and thumbnails. Choosing a file previews it.
 * Submitting typed text shows the query. Recent searches persist between runs.
 */
public class RXSearchFieldDemo extends Application {

    private static final double THUMBNAIL_WIDTH = 28.0;
    private static final double THUMBNAIL_HEIGHT = 40.0;
    private static final int PREVIEW_WIDTH = 96;
    private static final int PREVIEW_HEIGHT = 136;

    private static final double FIELD_WIDTH = 380.0;

    @Override
    public void start(Stage stage) {
        stage.setScene(createScene(Preferences.userNodeForPackage(RXSearchFieldDemo.class)));
        stage.setTitle("RXSearchField Demo");
        stage.show();
    }

    // The recent searches are kept in a list saved under the given node.
    static Scene createScene(Preferences preferences) {
        Thumbnails thumbnails = new Thumbnails();
        Details details = new Details(thumbnails);

        RXSearchField<SampleFile> search = new RXSearchField<>();
        search.setPromptText("Search sample files, e.g. \"check\"");
        search.setPrefWidth(FIELD_WIDTH);
        search.setHistory(RXPreferences.observableList(preferences, "search-field-demo-file-history"));
        search.setConverter(FileCatalog.FILE_NAME);
        search.setSuggestionCellFactory(view -> new FileCell(thumbnails));
        search.setSuggestionFactory(FileCatalog::search);
        search.setOnSubmitted(event -> {
            SampleFile file = event.getItem();
            if (file != null) {
                details.showFile(file);
            } else {
                details.showSearch(event.getQuery());
            }
        });

        Label hint = new Label("Search by file name or folder. Recent searches are saved between visits.");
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

    // ==================== Thumbnails ====================

    private static final class Thumbnails {

        private final Map<SampleFile, CompletableFuture<Image>> loads = new HashMap<>();

        CompletableFuture<Image> load(SampleFile file) {
            return loads.computeIfAbsent(file, item -> CompletableFuture.supplyAsync(() -> render(item),
                    CompletableFuture.delayedExecutor(loadMillis(item), TimeUnit.MILLISECONDS)));
        }

        // Vary the latency so thumbnails can arrive after a row has been reused.
        private static long loadMillis(SampleFile file) {
            return 150 + Math.floorMod(file.hashCode(), 600);
        }

        private static Image render(SampleFile file) {
            WritableImage page = new WritableImage(PREVIEW_WIDTH, PREVIEW_HEIGHT);
            PixelWriter pixels = page.getPixelWriter();
            final int margin = 10;
            final int bodyWidth = PREVIEW_WIDTH - 2 * margin;
            final int bodyTop = 40;
            final int bodyBottom = PREVIEW_HEIGHT - margin;
            Color accent = Color.hsb(Math.floorMod(file.hashCode(), 360), 0.55, 0.65);
            fill(pixels, 0, 0, PREVIEW_WIDTH, PREVIEW_HEIGHT, Color.WHITE);
            fill(pixels, 0, 0, PREVIEW_WIDTH, bodyTop - margin, accent);
            for (int y = bodyTop; y < bodyBottom; y += 12) {
                fill(pixels, margin, y, bodyWidth, 2, Color.LIGHTGRAY);
            }
            if (file.name().endsWith(".csv")) {
                final int columns = 3;
                for (int column = 1; column < columns; column++) {
                    fill(pixels, margin + column * bodyWidth / columns, bodyTop, 1,
                            bodyBottom - bodyTop, Color.LIGHTGRAY);
                }
            }
            return page;
        }

        private static void fill(PixelWriter pixels, int left, int top, int width, int height, Color color) {
            for (int y = top; y < top + height; y++) {
                for (int x = left; x < left + width; x++) {
                    pixels.setColor(x, y, color);
                }
            }
        }
    }

    private static StackPane thumbnailFrame(ImageView thumbnail, double width, double height) {
        thumbnail.setFitWidth(width);
        thumbnail.setFitHeight(height);
        StackPane frame = new StackPane(thumbnail);
        frame.getStyleClass().add("thumbnail-frame");
        frame.setPrefSize(width, height);
        return RXSizing.lockToPrefSize(frame);
    }

    // ==================== Suggestion cell ====================

    private static final class FileCell extends RXListCell<SampleFile> {

        private final Thumbnails thumbnails;
        private final ImageView thumbnail = new ImageView();
        private final Label title = new Label();
        private final Label description = new Label();
        private final HBox fileRow;

        FileCell(Thumbnails thumbnails) {
            this.thumbnails = thumbnails;
            description.getStyleClass().add("description");
            VBox lines = new VBox(2.0, title, description);
            fileRow = new HBox(10.0, thumbnailFrame(thumbnail, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT), lines);
            fileRow.getStyleClass().add("file-row");
            fileRow.setAlignment(Pos.CENTER_LEFT);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(SampleFile file, boolean empty) {
            super.updateItem(file, empty);
            setText(null);
            if (empty || file == null) {
                thumbnail.setImage(null);
                setGraphic(null);
            } else {
                title.setText(primaryText(file));
                description.setText(file.folder());
                showThumbnail(file);
                setGraphic(fileRow);
            }
        }

        private void showThumbnail(SampleFile file) {
            CompletableFuture<Image> load = thumbnails.load(file);
            Image ready = load.getNow(null);
            thumbnail.setImage(ready);
            if (ready == null) {
                // Return to the FX thread and check whether the row still shows the requested file.
                load.thenAcceptAsync(image -> {
                    if (getItem() == file) {
                        thumbnail.setImage(image);
                    }
                }, Platform::runLater);
            }
        }
    }

    // ==================== Details panel ====================

    private static final class Details extends HBox {

        private final Thumbnails thumbnails;
        private final ImageView thumbnail = new ImageView();
        private final StackPane thumbnailFrame = thumbnailFrame(thumbnail, PREVIEW_WIDTH, PREVIEW_HEIGHT);
        private final Label title = new Label("Choose a file to preview, or press Enter to search");
        private final Label description = new Label();
        private SampleFile shown;

        Details(Thumbnails thumbnails) {
            super(16.0);
            this.thumbnails = thumbnails;
            getStyleClass().add("details");
            title.getStyleClass().add("title");
            title.setWrapText(true);
            description.getStyleClass().add("description");
            description.managedProperty().bind(description.visibleProperty());
            thumbnailFrame.managedProperty().bind(thumbnailFrame.visibleProperty());
            description.setVisible(false);
            thumbnailFrame.setVisible(false);
            VBox text = new VBox(6.0, title, description);
            HBox.setHgrow(text, Priority.ALWAYS);
            getChildren().setAll(thumbnailFrame, text);
        }

        void showFile(SampleFile file) {
            shown = file;
            title.setText(file.name());
            description.setText(file.folder());
            description.setVisible(true);
            thumbnailFrame.setVisible(true);
            CompletableFuture<Image> load = thumbnails.load(file);
            Image ready = load.getNow(null);
            thumbnail.setImage(ready);
            if (ready == null) {
                // Return to the FX thread and check whether the preview still belongs to this file.
                load.thenAcceptAsync(image -> {
                    if (shown == file) {
                        thumbnail.setImage(image);
                    }
                }, Platform::runLater);
            }
        }

        void showSearch(String query) {
            shown = null;
            thumbnail.setImage(null);
            thumbnailFrame.setVisible(false);
            title.setText("Search: " + query);
            description.setVisible(false);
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
