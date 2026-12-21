package io.github.leewyatt.rxcontrols;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Measures baseline alignment: a control laid out beside a label in a row that aligns its
 * children by baseline.
 */
final class BaselineTestSupport {

    private BaselineTestSupport() {
    }

    /**
     * Lays the control out after a label in a baseline-aligned row, with a single CSS and
     * layout pass (the row asks for the baseline before the control has ever been laid
     * out), and returns how far the control's first shown text lies below the label's.
     *
     * @param control the control, with some text showing
     * @return the vertical offset in pixels; 0 when the two texts share a baseline
     */
    static double textOffsetFromLabel(Region control) {
        Label label = new Label("Agy");
        HBox row = new HBox(8.0, label, control);
        row.setAlignment(Pos.BASELINE_LEFT);
        new Scene(row, 800.0, 300.0);
        row.applyCss();
        row.layout();
        Text controlText = firstText(control);
        assertNotNull(controlText, "the control shows no text");
        return baselineY(controlText) - baselineY(firstText(label));
    }

    private static Text firstText(Node node) {
        if (!node.isVisible()) {
            return null;
        }
        if (node instanceof Text text) {
            return text.getText() == null || text.getText().isEmpty() ? null : text;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Text found = firstText(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static double baselineY(Text text) {
        return text.localToScene(0.0, text.getLayoutBounds().getMinY() + text.getBaselineOffset()).getY();
    }
}
