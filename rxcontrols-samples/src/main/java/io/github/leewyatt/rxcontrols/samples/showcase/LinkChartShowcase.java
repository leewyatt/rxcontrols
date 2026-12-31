package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXLinkChart;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;

import java.util.List;

/**
 * What the showcases of the charts of links have in common: the section for the nodes, and links
 * that only lead from a node to a later one, so that they never form a loop.
 *
 * @param <C> the type of the chart
 */
abstract class LinkChartShowcase<C extends RXLinkChart> extends ChartShowcase<RXChartLink, C> {

    private int newNodes;

    LinkChartShowcase(C chart, List<String> nodes, String description) {
        super(chart, description);
        chart.getNodes().setAll(nodes.stream().map(RXChartNode::new).toList());
    }

    final Section nodesSection() {
        Button hide = new Button("Show or hide the first node");
        hide.setOnAction(event -> {
            RXChartNode first = chart.getNodes().get(0);
            first.setVisible(!first.isVisible());
        });
        Button add = new Button("Add a node");
        add.setOnAction(event -> chart.getData().add(new RXChartLink(
                nodeName(random.nextInt(chart.getNodes().size())), "Node " + ++newNodes, amount())));
        ColorPicker color = new ColorPicker(Color.web("#346cdf"));
        color.setOnAction(event -> chart.getNodes().get(0).setColor(color.getValue()));
        TextField incoming = new TextField();
        incoming.textProperty().bindBidirectional(chart.incomingTextProperty());
        TextField outgoing = new TextField();
        outgoing.textProperty().bindBidirectional(chart.outgoingTextProperty());
        return section("Nodes", createGrid(
                number("Width", chart.nodeWidthProperty(), 2.0, 40.0, "%.0f px"),
                number("Gap", chart.nodeGapProperty(), 0.0, 40.0, "%.0f px"),
                number("Corners", chart.nodeRadiusProperty(), 0.0, 20.0, "%.0f px"),
                row(checkBox("Names", chart.labelsVisibleProperty())),
                row(hide),
                row(add),
                row("Color of the first node", color),
                row("Tooltip: in", incoming),
                row("Tooltip: out", outgoing)));
    }

    @Override
    RXChartLink newElement(String name) {
        int source = random.nextInt(chart.getNodes().size() - 1);
        int target = source + 1 + random.nextInt(chart.getNodes().size() - source - 1);
        return new RXChartLink(nodeName(source), nodeName(target), amount());
    }

    @Override
    void change(RXChartLink element) {
        element.setValue(amount());
    }

    private String nodeName(int index) {
        return chart.getNodes().get(index).getName();
    }

    private int amount() {
        return 10 + random.nextInt(91);
    }
}
