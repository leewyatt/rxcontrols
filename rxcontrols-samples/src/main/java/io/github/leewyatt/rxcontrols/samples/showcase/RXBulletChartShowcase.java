package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXBulletItem;
import javafx.scene.control.TextField;

import java.util.List;

/**
 * Showcase for {@link RXBulletChart}: values against their targets. The panel covers the maximum, the
 * bars, the texts of the legend and what all charts share.
 */
public class RXBulletChartShowcase extends ChartShowcase<RXBulletItem, RXBulletChart> {

    /**
     * Creates the showcase.
     */
    public RXBulletChartShowcase() {
        super(new RXBulletChart(new RXBulletItem("Direct sales", 92, 88),
                new RXBulletItem("Online shop", 82, 76), new RXBulletItem("Retail", 68, 83),
                new RXBulletItem("Partners", 56, 62), new RXBulletItem("No target", 35, Double.NaN)),
                "Values against their targets");
    }

    @Override
    List<Section> chartSections() {
        TextField actual = new TextField();
        actual.textProperty().bindBidirectional(chart.actualTextProperty());
        TextField target = new TextField();
        target.textProperty().bindBidirectional(chart.targetTextProperty());
        return List.of(
                section("Bars", createGrid(
                        number("Maximum (0 = auto)", chart.maxValueProperty(), 0.0, 200.0, "%.0f"),
                        number("Thickness", chart.barThicknessProperty(), 2.0, 40.0, "%.0f px"),
                        number("Corners", chart.barRadiusProperty(), 0.0, 20.0, "%.0f px"),
                        row(checkBox("Values at the end", chart.valueLabelsVisibleProperty())))),
                section("Texts", createGrid(row("Bar", actual), row("Target", target))));
    }

    @Override
    boolean listsElements() {
        return false;
    }

    @Override
    RXBulletItem newElement(String name) {
        return new RXBulletItem(name, 10 + random.nextInt(91), 10 + random.nextInt(91));
    }

    @Override
    void change(RXBulletItem element) {
        changeItem(element);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
