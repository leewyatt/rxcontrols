package io.github.leewyatt.rxcontrols.samples.support;

import io.github.leewyatt.rxcontrols.RXZoomPane;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

/** A compact toolbar driven by the zoom pane's displayed view. */
public final class ZoomControls extends HBox {

    public ZoomControls(RXZoomPane pane) {
        this(pane, "Zoom out", "Zoom in", "Fit", "Show all content");
    }

    public ZoomControls(RXZoomPane pane, String zoomOut, String zoomIn, String fitText, String fitHint) {
        super(6);
        setAlignment(Pos.CENTER);
        Button smaller = button(zoomOut, "M1 7H15V9H1Z M0 0L0 0 M16 16L16 16");
        Button larger = button(zoomIn, "M7 1H9V7H15V9H9V15H7V9H1V7H7Z M0 0L0 0 M16 16L16 16");
        Label percent = new Label();
        percent.setAlignment(Pos.CENTER);
        percent.setMinWidth(54);
        Button fit = new Button(fitText);
        fit.setTooltip(new Tooltip(fitHint));
        smaller.setOnAction(event -> pane.zoomOut());
        larger.setOnAction(event -> pane.zoomIn());
        fit.setOnAction(event -> pane.fitToViewport());

        ReadOnlyObjectProperty<RXZoomPane.View> state = pane.viewProperty();
        percent.textProperty().bind(Bindings.createStringBinding(() ->
                state.get() == null ? "—" : "%.0f%%".formatted(100 * state.get().zoom()), state));
        smaller.disableProperty().bind(Bindings.createBooleanBinding(() ->
                state.get() == null || state.get().zoom() <= state.get().minZoom(), state));
        larger.disableProperty().bind(Bindings.createBooleanBinding(() ->
                state.get() == null || state.get().zoom() >= state.get().maxZoom(), state));
        fit.disableProperty().bind(state.isNull());
        getChildren().addAll(smaller, percent, larger, fit);
    }

    private static Button button(String name, String shape) {
        Button button = new Button(null, SampleIcons.icon(shape, 14, "-fx-text-base-color"));
        button.setAccessibleText(name);
        return button;
    }
}
