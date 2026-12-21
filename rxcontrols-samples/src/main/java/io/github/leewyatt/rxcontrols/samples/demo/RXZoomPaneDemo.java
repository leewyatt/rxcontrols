package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.samples.support.ZoomControls;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/** Opens a gallery photo in a zoomable dialog with a draggable thumbnail. */
public class RXZoomPaneDemo extends Application {

    private final List<Image> photos = new ArrayList<>();

    @Override
    public void start(Stage stage) {
        GridPane gallery = new GridPane();
        gallery.setHgap(12);
        gallery.setVgap(12);
        gallery.setAlignment(Pos.CENTER);
        for (int i = 0; i < 4; i++) {
            Image image = new Image(getClass().getResource("/images/scenery/" + (i + 1) + ".png").toExternalForm());
            photos.add(image);
            RXImageView thumbnail = new RXImageView(image);
            thumbnail.setPrefSize(300, 166);
            thumbnail.setImageRadius(5);
            Button open = new Button(null, thumbnail);
            open.setAccessibleText("Open photo " + (i + 1));
            open.setPadding(new Insets(4));
            open.setOnAction(event -> preview(open, image));
            gallery.add(open, i % 2, i / 2);
        }
        Label title = new Label("Travel journal");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        VBox page = new VBox(12, title, new Label("Open a photo to explore it in detail."), gallery);
        page.setAlignment(Pos.CENTER);
        stage.setScene(new Scene(new RXOverlayPane(page), 880, 620));
        stage.setTitle("RXZoomPane · Photo viewer");
        stage.show();
    }

    private void preview(Node owner, Image image) {
        RXZoomPane photo = new RXZoomPane(new ImageView(image));
        photo.setWheelZoom(RXZoomPane.WheelZoom.ALWAYS);
        photo.setInitialZoom(1.5);
        photo.setPadding(new Insets(4));
        RXZoomNavigator map = new RXZoomNavigator(photo);
        map.setPreviewMode(RXZoomNavigator.PreviewMode.SNAPSHOT);
        StackPane viewer = new StackPane(photo, map);
        StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(map, new Insets(12));

        RXDialog<Void> dialog = new RXDialog<>();
        dialog.getStylesheets().add(getClass().getResource("rx-zoom-pane-demo.css").toExternalForm());
        Button next = new Button("Next photo");
        next.setOnAction(event -> {
            ImageView current = (ImageView) photo.getContent();
            int index = (photos.indexOf(current.getImage()) + 1) % photos.size();
            photo.setContent(new ImageView(photos.get(index)));
        });
        Button close = new Button("Close");
        close.setOnAction(event -> dialog.close());
        HBox tools = new HBox(12, new ZoomControls(photo), next, close);
        tools.setAlignment(Pos.CENTER);
        tools.setPadding(new Insets(12));
        BorderPane body = new BorderPane(viewer);
        body.setBottom(tools);
        body.setPadding(new Insets(12));
        dialog.setContent(body);
        dialog.setCloseButtonVisible(false);
        dialog.setPrefCardWidth(760);
        dialog.setPrefCardHeight(500);
        dialog.show(owner);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
