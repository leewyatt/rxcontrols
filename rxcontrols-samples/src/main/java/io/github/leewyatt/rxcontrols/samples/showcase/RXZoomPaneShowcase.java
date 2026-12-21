package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.ZoomControls;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.util.StringConverter;

import java.util.List;

/** Explores viewport commands, scroll routing and the optional navigator on a shared photo. */
public class RXZoomPaneShowcase extends RXShowcaseApplication {

    private final boolean navigation;
    private RXZoomPane pane;
    private RXZoomNavigator map;
    private ImageView picture;

    public RXZoomPaneShowcase() {
        this(false);
    }

    public RXZoomPaneShowcase(boolean navigation) {
        this.navigation = navigation;
    }

    @Override
    protected String title() {
        return navigation ? "RXZoomNavigator" : "RXZoomPane";
    }

    @Override
    protected String subtitle() {
        return navigation ? "Drag the frame or click another part of the map."
                : "Double-click the photo to switch between detail and fit.";
    }

    @Override
    protected double controlPaneWidth() {
        return 330;
    }

    @Override
    protected Node createPreview() {
        picture = new ImageView(image(2));
        pane = new RXZoomPane(picture);
        map = new RXZoomNavigator(pane);
        map.setPreviewMode(navigation ? PreviewMode.SNAPSHOT : PreviewMode.OUTLINE);
        StackPane viewer = new StackPane(pane, map);
        StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(map, new Insets(12));
        ZoomControls tools = new ZoomControls(pane);
        tools.setPadding(new Insets(16, 0, 0, 0));
        BorderPane body = new BorderPane(viewer);
        body.setBottom(tools);
        return body;
    }

    private Image image(int index) {
        return new Image(getClass().getResource("/images/scenery/" + index + ".png").toExternalForm());
    }

    @Override
    protected List<Section> createSections() {
        ComboBox<RXZoomPane.WheelZoom> wheel = new ComboBox<>();
        wheel.getItems().setAll(RXZoomPane.WheelZoom.values());
        wheel.setValue(pane.getWheelZoom());
        pane.wheelZoomProperty().bind(wheel.valueProperty());

        Button replace = new Button("Next photo");
        List<Image> images = List.of(picture.getImage(), image(1), image(3), image(4));
        replace.setOnAction(event -> {
            int next = (images.indexOf(picture.getImage()) + 1) % images.size();
            picture = new ImageView(images.get(next));
            pane.setContent(picture);
        });
        Slider maxZoom = createSlider(1, 32, pane.getMaxZoom());
        pane.maxZoomProperty().bind(maxZoom.valueProperty());
        ComboBox<Double> initial = new ComboBox<>();
        initial.getItems().setAll(0.0, 1.0, 1.5, 2.0);
        initial.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double zoom) {
                return zoom == null || zoom <= 0 ? "Fit" : "%.0f%%".formatted(zoom * 100);
            }

            @Override
            public Double fromString(String string) {
                return null;
            }
        });
        initial.setValue(pane.getInitialZoom());
        initial.valueProperty().addListener((obs, old, zoom) -> pane.setInitialZoom(zoom));
        Label initialHint = new Label("Applies to the next photo.");
        initialHint.setWrapText(true);
        Button actual = new Button("100%");
        actual.setOnAction(event -> pane.zoomTo(1));
        Label area = new Label();
        pane.viewProperty().addListener((obs, old, view) -> {
            if (view != null) {
                Rectangle2D b = view.visibleBounds();
                area.setText("%.0f × %.0f at (%.0f, %.0f)".formatted(
                        b.getWidth(), b.getHeight(), b.getMinX(), b.getMinY()));
            } else {
                area.setText("—");
            }
        });
        Section viewport = section("Viewport", createGrid(row("Wheel zoom", wheel),
                row("Max zoom", maxZoom, createValueLabel(maxZoom, "%.1f×")), row("Initial zoom", initial),
                row(initialHint), row("Content", replace), row("Size", actual), row("Visible", area)));

        ComboBox<PreviewMode> modes = new ComboBox<>();
        modes.getItems().setAll(PreviewMode.values());
        modes.setValue(map.getPreviewMode());
        map.previewModeProperty().bind(modes.valueProperty());
        CheckBox connect = new CheckBox("Connect to viewport");
        connect.setSelected(true);
        connect.setOnAction(event -> map.setZoomPane(connect.isSelected() ? pane : null));
        Button refresh = new Button("Refresh preview");
        refresh.setOnAction(event -> map.refreshPreview());
        refresh.disableProperty().bind(map.zoomPaneProperty().isNull()
                .or(map.previewModeProperty().isNotEqualTo(PreviewMode.SNAPSHOT)));
        Section navigator = section("Navigator", createGrid(row(connect), row("Preview", modes), row(refresh)));
        return navigation ? List.of(navigator, viewport) : List.of(viewport, navigator);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
