package io.github.leewyatt.rxcontrols.layout;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * What the tests of the form containers share: laying a form out at a width under the
 * theme, and finding the parts of its items.
 */
final class FormTestSupport {

    private FormTestSupport() {
    }

    static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    /**
     * Gives the region a width and the height it prefers there, in a scene with a font
     * size of 12, and lays it out. A second call for the same region resizes it.
     */
    static void layout(Region region, double width) {
        if (region.getStyle().isEmpty()) {
            region.setStyle("-fx-font-size: 12px;");
        }
        if (region.getScene() == null) {
            new Scene(new Pane(region), 1200.0, 900.0);
        }
        region.applyCss();
        region.resize(width, region.prefHeight(width));
        region.layout();
    }

    static Label label(RXFormItem item) {
        return part(item, "form-label", Label.class);
    }

    static Region mark(RXFormItem item) {
        return part(item, "required-mark", Region.class);
    }

    static Label help(RXFormItem item) {
        return part(item, "help-label", Label.class);
    }

    static Region messages(RXFormItem item) {
        return part(item, "validation-messages", Region.class);
    }

    private static <T extends Node> T part(RXFormItem item, String styleClass, Class<T> type) {
        for (Node child : item.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains(styleClass)) {
                return type.cast(child);
            }
        }
        throw new AssertionError("no " + styleClass);
    }

    static double left(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMinX();
    }

    static double right(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMaxX();
    }

    static double top(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMinY();
    }

    static double bottom(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMaxY();
    }

    static double middle(Node node) {
        return (top(node) + bottom(node)) / 2.0;
    }

    /**
     * Returns where the baseline of the first shown text of a node is drawn.
     */
    static double textBaseline(Node node) {
        Text text = firstText(node);
        if (text == null) {
            throw new AssertionError("no text in " + node);
        }
        return text.localToScene(0.0, text.getLayoutBounds().getMinY() + text.getBaselineOffset()).getY();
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

    static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        Throwable thrown = error.get();
        if (thrown instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (thrown != null) {
            throw new RuntimeException(thrown);
        }
    }
}
