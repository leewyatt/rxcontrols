package io.github.leewyatt.rxcontrols.chart;

import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;

import java.util.List;

/** Lays charts out without a window, where every change goes straight to its end, and finds their parts. */
final class ChartTestSupport {

    private ChartTestSupport() {
    }

    /** Puts the chart into a scene of the size and lays it out. */
    static <C extends Region> C place(C chart, double width, double height) {
        new Scene(new StackPane(chart), width, height);
        chart.setPrefSize(width, height);
        layout(chart);
        return chart;
    }

    static void layout(Node chart) {
        chart.getScene().getRoot().applyCss();
        chart.getScene().getRoot().layout();
    }

    /** The visible parts with the style class, in their order. */
    static List<Node> parts(Node chart, String selector) {
        return chart.lookupAll(selector).stream().filter(ChartTestSupport::isShown).toList();
    }

    static List<String> texts(Node chart, String selector) {
        return parts(chart, selector).stream()
                .map(node -> node instanceof Text text ? text.getText() : ((Labeled) node).getText())
                .toList();
    }

    private static boolean isShown(Node node) {
        for (Node each = node; each != null; each = each.getParent()) {
            if (!each.isVisible() || each.getOpacity() == 0.0) {
                return false;
            }
        }
        return true;
    }

    /** Sends a mouse event to a point of the plot. */
    static void mouse(Node chart, EventType<MouseEvent> type, double x, double y) {
        Node plot = chart.lookup(".plot");
        send(plot, type, plot.localToScene(x, y));
    }

    static void enter(Node node) {
        send(node, MouseEvent.MOUSE_ENTERED, node.localToScene(1.0, 1.0));
    }

    static void click(Node node) {
        send(node, MouseEvent.MOUSE_CLICKED, node.localToScene(1.0, 1.0));
    }

    private static void send(Node node, EventType<MouseEvent> type, Point2D point) {
        MouseButton button = type == MouseEvent.MOUSE_CLICKED ? MouseButton.PRIMARY : MouseButton.NONE;
        node.fireEvent(new MouseEvent(type, point.getX(), point.getY(), point.getX(), point.getY(), button,
                button == MouseButton.PRIMARY ? 1 : 0, false, false, false, false, false, false, false, true, false,
                true, null));
    }
}
