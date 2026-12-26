package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Compact demo for {@link RXSpatialView}: the floor plan of a warehouse with 10,400 shelves, of
 * which only those near the visible part have a cell. Drag the plan or turn the wheel to look
 * around, or enter the code of a shelf to go there.
 */
public class RXSpatialViewDemo extends Application {

    private static final int ROWS = 26;
    private static final int COLUMNS = 400;
    private static final int LOW_STOCK = 10;

    private record Shelf(String code, int boxes, Rectangle2D bounds) {
    }

    @Override
    public void start(Stage stage) {
        Map<String, Shelf> shelves = createShelves();
        RXSpatialView<Shelf> plan = new RXSpatialView<>(FXCollections.observableArrayList(shelves.values()));
        plan.setItemBoundsFactory(Shelf::bounds);
        // A margin around the outermost shelves.
        Rectangle2D last = shelves.get("Z-400").bounds();
        plan.setWorldBounds(new Rectangle2D(-30.0, -30.0, last.getMaxX() + 60.0, last.getMaxY() + 60.0));
        plan.setCellFactory(view -> new ShelfCell());

        TextField code = new TextField();
        code.setPromptText("Shelf, for example K-217");
        Button find = new Button("Find");
        find.setDefaultButton(true);
        find.setOnAction(event -> {
            Shelf shelf = shelves.get(code.getText().strip().toUpperCase(Locale.ROOT));
            if (shelf == null) {
                plan.getSelectionModel().clearSelection();
            } else {
                plan.getSelectionModel().select(shelf);
                plan.scrollTo(shelf, RXScrollAlignment.CENTER);
            }
        });

        Label selected = new Label();
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            Shelf shelf = plan.getSelectionModel().getSelectedItem();
            return shelf == null ? "No shelf selected" : shelf.code() + ": " + shelf.boxes() + " boxes";
        }, plan.getSelectionModel().selectedItemProperty()));

        HBox bar = new HBox(8.0, code, find, selected);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12.0));
        HBox.setMargin(selected, new Insets(0.0, 0.0, 0.0, 12.0));
        BorderPane root = new BorderPane(plan);
        root.setTop(bar);
        stage.setScene(new Scene(root, 960.0, 640.0));
        stage.setTitle("RXSpatialView Demo");
        stage.show();
    }

    // Two rows stand back to back with an aisle on either side, and every ten shelves there is a way across.
    private static Map<String, Shelf> createShelves() {
        Map<String, Shelf> shelves = new LinkedHashMap<>();
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                String code = String.format("%c-%03d", 'A' + row, column + 1);
                int boxes = (row * 37 + column * 53) % 97;
                double x = column * 116.0 + column / 10 * 60.0;
                double y = row * 72.0 + (row + 1) / 2 * 64.0;
                shelves.put(code, new Shelf(code, boxes, new Rectangle2D(x, y, 110.0, 66.0)));
            }
        }
        return shelves;
    }

    private static final class ShelfCell extends RXSpatialCell<Shelf> {

        private ShelfCell() {
            setAlignment(Pos.CENTER);
            setTextAlignment(TextAlignment.CENTER);
        }

        @Override
        protected void updateItem(Shelf shelf, boolean empty) {
            super.updateItem(shelf, empty);
            if (empty || shelf == null) {
                setText(null);
                setStyle(null);
                return;
            }
            setText(shelf.code() + "\n" + shelf.boxes() + " boxes");
            String color = shelf.boxes() == 0 ? "#f8d2d0" : shelf.boxes() < LOW_STOCK ? "#fbe7b2" : "#d8efdd";
            setStyle("-fx-background-color: " + color + "; -fx-text-fill: #1f2937;");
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
