package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/**
 * The legend of a chart whose colors stand for values: the colors in a row, with a text at
 * each end.
 */
public final class ScaleLegend extends HBox {

    private static final CornerRadii LEVEL_RADII = new CornerRadii(3.0);

    private final Label less = new Label();
    private final Label more = new Label();

    ScaleLegend() {
        getStyleClass().addAll("legend", "scale");
        getChildren().addAll(less, more);
    }

    void show(Color[] colors, String lessText, String moreText) {
        show(less, lessText);
        show(more, moreText);
        int levels = getChildren().size() - 2;
        getChildren().remove(1, 1 + Math.max(0, levels - colors.length));
        boolean grown = levels < colors.length;
        for (int i = levels; i < colors.length; i++) {
            Region level = RXSizing.lockToPrefSize(new Region());
            level.getStyleClass().add("level");
            getChildren().add(1, level);
        }
        for (int i = 0; i < colors.length; i++) {
            ((Region) getChildren().get(1 + i)).setBackground(
                    new Background(new BackgroundFill(colors[i], LEVEL_RADII, Insets.EMPTY)));
        }
        if (grown) {
            // The chart measures the legend in the same layout pass, before the next CSS pass.
            applyCss();
        }
    }

    private static void show(Label label, String text) {
        boolean shown = text != null && !text.isEmpty();
        label.setText(text);
        label.setVisible(shown);
        label.setManaged(shown);
    }
}
