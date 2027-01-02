package io.github.leewyatt.rxcontrols.internal.reveal;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests how much of a node {@link NodeSight} finds in view behind a clip of 100 by 100
 * pixels, as the viewport of a scroll pane is one.
 */
public class NodeSightTest {

    private static final double EPSILON = 1e-6;

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void measuresThePartInsideEveryClip() throws Exception {
        runFx(() -> {
            Region node = new Region();
            Pane content = new Pane(node);
            Pane viewport = new Pane(content);
            viewport.setClip(new Rectangle(100.0, 100.0));
            Pane root = new Pane(viewport);
            assertEquals(0.0, NodeSight.visiblePart(node), EPSILON, "without a window");
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 300.0, 300.0));
            stage.show();

            assertPart(1.0, node, 0.0, 0.0, 50.0, 50.0);
            assertPart(0.5, node, 0.0, 75.0, 50.0, 50.0);
            assertPart(0.25, node, 75.0, 75.0, 50.0, 50.0);
            assertPart(0.5, node, 0.0, -25.0, 50.0, 50.0);
            assertPart(0.0, node, 0.0, 100.0, 50.0, 50.0);
            assertPart(1.0, node, 0.0, -200.0, 50.0, 500.0);
            assertPart(0.3, node, 0.0, 70.0, 50.0, 500.0);
            assertPart(1.0, node, 10.0, 10.0, 0.0, 0.0);
            assertPart(0.0, node, 10.0, 110.0, 0.0, 0.0);

            content.setLayoutY(-60.0);
            assertPart(0.5, node, 0.0, 135.0, 50.0, 50.0);
            content.setLayoutY(0.0);

            node.setTranslateY(500.0);
            assertPart(1.0, node, 0.0, 0.0, 50.0, 50.0);
            node.setTranslateY(0.0);

            viewport.setLayoutY(260.0);
            assertPart(0.8, node, 0.0, 0.0, 50.0, 50.0);
            viewport.setLayoutY(0.0);

            viewport.setClip(new Rectangle(100.0, 0.0));
            assertPart(0.0, node, 0.0, 0.0, 50.0, 50.0);
            Rectangle transparent = new Rectangle(100.0, 100.0);
            transparent.setOpacity(0.0);
            viewport.setClip(transparent);
            assertPart(0.0, node, 0.0, 0.0, 50.0, 50.0);
            viewport.setClip(null);
            viewport.setScaleY(0.0);
            assertPart(0.0, node, 0.0, 0.0, 50.0, 50.0);
            viewport.setScaleY(1.0);

            content.setVisible(false);
            assertPart(0.0, node, 0.0, 0.0, 50.0, 50.0);
            stage.close();
        });
    }

    @Test
    void aClipFlattensALayerInFrontOfATiltedCard() throws Exception {
        runFx(() -> {
            Region node = new Region();
            node.setPrefSize(100.0, 80.0);
            Pane layer = new Pane(node);
            Pane card = new Pane(layer);
            card.getTransforms().add(new Rotate(45.0, 50.0, 40.0, 0.0, Rotate.Y_AXIS));
            card.setLayoutX(-60.0);
            Stage stage = PulseTestSupport.show(new Pane(card));
            for (double cutOff : new double[] {0.0, 1.0}) {
                card.setClip(new Rectangle(cutOff, 0.0, 100.0 - cutOff, 80.0));
                layer.setTranslateZ(0.0);
                double flat = NodeSight.visiblePart(node);
                assertEquals(0.36, flat, 0.01);
                layer.setTranslateZ(-20.0);
                assertEquals(flat, NodeSight.visiblePart(node), EPSILON, cutOff + " pixels cut off");
            }
            stage.close();
        });
    }

    @Test
    void everythingInASubSceneIsInView() throws Exception {
        runFx(() -> {
            Region node = new Region();
            Stage stage = new Stage();
            stage.setScene(new Scene(new Pane(new SubScene(new Pane(node), 100.0, 100.0)), 300.0, 300.0));
            stage.show();
            // Around the origin, where a camera may look at it.
            assertPart(1.0, node, -25.0, -25.0, 50.0, 50.0);
            stage.close();
        });
    }

    private static void assertPart(double expected, Region node, double x, double y, double width, double height) {
        node.resizeRelocate(x, y, width, height);
        assertEquals(expected, NodeSight.visiblePart(node), EPSILON);
    }
}
