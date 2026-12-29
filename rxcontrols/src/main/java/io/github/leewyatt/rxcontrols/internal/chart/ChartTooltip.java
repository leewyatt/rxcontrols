package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

/**
 * The tooltip of a chart, drawn inside the chart: a heading and one line per value. It
 * stands next to the pointer and changes sides where it would leave the chart.
 */
public final class ChartTooltip extends VBox {

    private static final CornerRadii KEY_RADII = new CornerRadii(2.0);
    private static final double DISTANCE = 14.0;

    private final Label title = new Label();
    private final VBox rows = new VBox();
    private final FadeTransition fade = new FadeTransition(Duration.millis(120.0), this);
    private boolean shown;

    /**
     * Creates a hidden tooltip.
     */
    public ChartTooltip() {
        getStyleClass().add("chart-tooltip");
        title.getStyleClass().add("title");
        rows.getStyleClass().add("rows");
        getChildren().addAll(title, rows);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        setOpacity(0.0);
        fade.setOnFinished(event -> setVisible(shown));
    }

    /**
     * Shows the values next to a point.
     *
     * @param heading  the heading, or {@code null} for none
     * @param values   the lines
     * @param x        the x position in the parent
     * @param y        the y position in the parent
     * @param width    the width of the parent
     * @param height   the height of the parent
     * @param animated whether to fade in
     */
    public void show(String heading, List<TooltipRow> values, double x, double y, double width, double height,
                     boolean animated) {
        boolean titled = heading != null && !heading.isEmpty();
        title.setText(heading);
        title.setVisible(titled);
        title.setManaged(titled);
        while (rows.getChildren().size() > values.size()) {
            rows.getChildren().remove(rows.getChildren().size() - 1);
        }
        while (rows.getChildren().size() < values.size()) {
            rows.getChildren().add(new Row());
        }
        for (int i = 0; i < values.size(); i++) {
            ((Row) rows.getChildren().get(i)).show(values.get(i));
        }
        setVisible(true);
        // The size is needed now, and new lines have no style yet.
        applyCss();
        // Long names end in an ellipsis rather than push the values out of the chart.
        double w = Math.min(snapSizeX(prefWidth(-1.0)), width);
        double h = snapSizeY(prefHeight(w));
        double left = x + DISTANCE + w <= width ? x + DISTANCE : x - DISTANCE - w;
        double top = y - DISTANCE - h >= 0.0 ? y - DISTANCE - h : y + DISTANCE;
        resizeRelocate(snapPositionX(Math.max(0.0, Math.min(left, width - w))),
                snapPositionY(Math.max(0.0, Math.min(top, height - h))), w, h);
        turn(true, animated);
    }

    /**
     * Hides the tooltip.
     *
     * @param animated whether to fade out
     */
    public void hide(boolean animated) {
        turn(false, animated);
    }

    private void turn(boolean show, boolean animated) {
        if (shown == show) {
            return;
        }
        shown = show;
        fade.stop();
        if (animated) {
            fade.setToValue(show ? 1.0 : 0.0);
            fade.play();
        } else {
            setOpacity(show ? 1.0 : 0.0);
            setVisible(show);
        }
    }

    private static final class Row extends HBox {

        private final Region key = RXSizing.lockToPrefSize(new Region());
        private final Label name = new Label();
        private final Label value = new Label();

        private Row() {
            getStyleClass().add("row");
            key.getStyleClass().add("key");
            name.getStyleClass().add("name");
            name.setMaxWidth(Double.MAX_VALUE);
            setHgrow(name, Priority.ALWAYS);
            value.getStyleClass().add("value");
            value.setMinWidth(USE_PREF_SIZE);
            getChildren().addAll(key, name, value);
        }

        private void show(TooltipRow row) {
            boolean keyed = row.color() != null;
            key.setVisible(keyed);
            key.setManaged(keyed);
            if (keyed) {
                key.setBackground(new Background(new BackgroundFill(row.color(), KEY_RADII, Insets.EMPTY)));
            }
            name.setText(row.name());
            value.setText(row.value());
        }
    }
}
