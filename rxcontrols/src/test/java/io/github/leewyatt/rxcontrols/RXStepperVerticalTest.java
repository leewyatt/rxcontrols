package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXStepperSkin;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.layOut;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.relayOut;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the vertical layout of {@link RXStepperSkin} outside a window,
 * where nothing animates: one row per step, the geometry of open and folded
 * rows, where the content starts, both preserve modes, list changes, a
 * squeezed stepper, and switching the orientation at runtime.
 */
public class RXStepperVerticalTest {

    private static final double FONT_SIZE = 12.0;
    private static final double PIXEL = 1.0;
    private static final double CONNECTOR_LENGTH = 24.0 / 12.0 * FONT_SIZE;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Structure ====================

    @Test
    public void everyStepIsARowAndOnlyTheCurrentContentIsAttached() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(80.0);
            RXStepper stepper = vertical(step("A", first), step("B", second), new RXStep("C"));
            layOut(stepper, 400.0);
            assertNull(stepper.lookup(".rx-stepper > .header"));
            assertNull(stepper.lookup(".rx-stepper > .content"));
            List<Parent> rows = rows(stepper);
            assertEquals(3, rows.size());
            assertEquals(List.of("step", "connector", "content-wrapper"), roles(rows.get(0)));
            assertEquals(List.of("step", "content-wrapper"), roles(rows.get(2)), "no connector after the last step");
            assertSame(wrapper(rows.get(0)), first.getParent());
            assertNull(second.getParent());
            assertTrue(stepper.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals("vertical")));

            stepper.next();
            assertNull(first.getParent());
            assertSame(wrapper(rows.get(1)), second.getParent());
            assertFalse(wrapper(rows.get(0)).isVisible());
        });
    }

    // ==================== Geometry ====================

    @Test
    public void openRowHoldsItsContentAndAConnectorSegment() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            RXStepper stepper = vertical(step("A", first), step("B", page(80.0)), new RXStep("C"));
            layOut(stepper, 400.0);
            List<Parent> rows = rows(stepper);
            Region header = (Region) rows.get(0).lookup(".step");
            double headerHeight = header.getHeight();
            assertEquals(headerHeight + 100.0 + CONNECTOR_LENGTH, height(rows.get(0)), PIXEL);
            assertEquals(headerHeight + CONNECTOR_LENGTH, height(rows.get(1)), PIXEL, "a folded row");
            assertEquals(headerHeight, height(rows.get(2)), PIXEL, "the last row has no connector");
            assertEquals(height(rows.get(0)), rows.get(1).getLayoutY(), PIXEL);

            Bounds title = rows.get(0).lookup(".title").localToScene(rows.get(0).lookup(".title").getLayoutBounds());
            Bounds content = first.localToScene(first.getLayoutBounds());
            assertEquals(title.getMinX(), content.getMinX(), PIXEL, "content starts under the title");
            assertEquals(header.getBoundsInParent().getMaxY(), content.getMinY(), PIXEL);

            Region connector = (Region) rows.get(0).lookup(".connector");
            Node indicator = rows.get(0).lookup(".indicator");
            Bounds icon = indicator.localToScene(indicator.getLayoutBounds());
            Bounds line = connector.localToScene(connector.getLayoutBounds());
            assertEquals(icon.getCenterX(), line.getCenterX(), PIXEL);
            assertEquals(1.0, connector.getWidth(), PIXEL);
            assertEquals(headerHeight, connector.getLayoutY(), PIXEL);
            assertEquals(100.0 + CONNECTOR_LENGTH, connector.getHeight(), PIXEL, "the connector runs past the content");
            assertNull(wrapper(rows.get(0)).getClip(), "a settled row that fits is not clipped");
        });
    }

    @Test
    public void headersSpanTheirRows() throws Exception {
        fx(() -> {
            RXStepper stepper = vertical(step("A", page(40.0)), new RXStep("A longer title"));
            layOut(stepper, 400.0);
            for (Parent row : rows(stepper)) {
                Region header = (Region) row.lookup(".step");
                assertEquals(((Region) row).getWidth(), header.getWidth(), PIXEL);
                assertTrue(header.getWidth() > header.prefWidth(-1) + PIXEL, "wider than the header needs");
                Node indicator = row.lookup(".indicator");
                double iconX = indicator.localToScene(0.0, 0.0).getX() - header.localToScene(0.0, 0.0).getX();
                assertEquals(header.snappedLeftInset(), iconX, PIXEL, "the icon stays at the start");
            }
        });
    }

    @Test
    public void prefSizeCoversTheRowsAndTheOpenContent() throws Exception {
        fx(() -> {
            Region wide = page(100.0);
            wide.setPrefWidth(500.0);
            RXStepper stepper = vertical(step("A", wide), new RXStep("B"));
            layOut(stepper, 700.0);
            List<Parent> rows = rows(stepper);
            double indent = wide.localToScene(0.0, 0.0).getX() - stepper.localToScene(0.0, 0.0).getX();
            assertEquals(indent + 500.0, stepper.prefWidth(-1), PIXEL);
            assertEquals(height(rows.get(0)) + height(rows.get(1)), stepper.prefHeight(-1), PIXEL);
            stepper.next();
            relayOut(stepper, 700.0);
            assertTrue(stepper.prefWidth(-1) < 500.0, "folded content no longer counts");
        });
    }

    @Test
    public void wrappingContentIsMeasuredAtItsWidth() throws Exception {
        fx(() -> {
            Label text = new Label("A long explanation that has to wrap onto several lines in a narrow stepper.");
            text.setWrapText(true);
            RXStepper stepper = vertical(step("A", text), new RXStep("B"));
            layOut(stepper, 200.0);
            double width = text.getWidth();
            assertTrue(width < 200.0);
            assertEquals(text.prefHeight(width), text.getHeight(), PIXEL);
            assertTrue(text.getHeight() > text.prefHeight(-1) + PIXEL, "the label wraps");
        });
    }

    @Test
    public void squeezedStepperShrinksTheOpenContentToItsMinimum() throws Exception {
        fx(() -> {
            Region first = page(200.0);
            first.setMinHeight(50.0);
            RXStepper stepper = vertical(step("A", first), new RXStep("B"));
            layOut(stepper, 400.0);
            double full = stepper.prefHeight(-1);
            assertEquals(full - 150.0, stepper.minHeight(-1), PIXEL);
            stepper.resize(400.0, full - 100.0);
            stepper.layout();
            assertEquals(100.0, first.getHeight(), PIXEL);
            stepper.resize(400.0, full - 200.0);
            stepper.layout();
            assertEquals(50.0, first.getHeight(), PIXEL, "never below its minimum");
        });
    }

    @Test
    public void rowsTallerThanTheirContentStillFitAStepperAboveItsMinimum() throws Exception {
        fx(() -> {
            Region last = page(40.0);
            last.setMinHeight(20.0);
            RXStepper stepper = vertical(step("A", page(40.0)), step("B", last));
            stepper.setAnimated(false);
            layOut(stepper, 400.0);
            stepper.next();
            for (Parent row : rows(stepper)) {
                ((Region) row).setPrefHeight(140.0);
            }
            relayOut(stepper, 400.0);
            assertTrue(stepper.minHeight(400.0) < 260.0, "room above the minimum");
            stepper.resize(400.0, 260.0);
            stepper.layout();
            Parent lastRow = rows(stepper).get(1);
            assertTrue(lastRow.getBoundsInParent().getMaxY() <= 260.0 + PIXEL, "the last row ends inside");
            assertTrue(stepper.sceneToLocal(last.localToScene(last.getLayoutBounds())).getMaxY() <= 260.0 + PIXEL,
                    "the open content ends inside");
        });
    }

    @Test
    public void anOpenRowGivenLessThanItsContentFitsTheContent() throws Exception {
        fx(() -> {
            Region first = page(120.0);
            first.setMinHeight(20.0);
            RXStepper stepper = vertical(step("A", first), new RXStep("B"));
            layOut(stepper, 400.0);
            ((Region) rows(stepper).get(0)).setPrefHeight(140.0);
            relayOut(stepper, 400.0);
            Parent next = rows(stepper).get(1);
            double nextTop = next.localToScene(next.getLayoutBounds()).getMinY();
            assertTrue(first.getHeight() < 120.0, "squeezed");
            assertTrue(first.localToScene(first.getLayoutBounds()).getMaxY() <= nextTop + PIXEL,
                    "the content ends above the next header");
        });
    }

    // ==================== Preserve mode ====================

    @Test
    public void preserveContentKeepsFoldedContentHidden() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(80.0);
            RXStepper stepper = vertical(step("A", first), step("B", second));
            stepper.setPreserveContent(true);
            layOut(stepper, 400.0);
            List<Parent> rows = rows(stepper);
            assertSame(wrapper(rows.get(1)), second.getParent());
            assertFalse(wrapper(rows.get(1)).isVisible());
            assertEquals(((Region) rows.get(1).lookup(".step")).getHeight(), height(rows.get(1)), PIXEL,
                    "hidden content takes no room");

            stepper.next();
            assertSame(wrapper(rows.get(0)), first.getParent());
            assertFalse(wrapper(rows.get(0)).isVisible());
            assertTrue(wrapper(rows.get(1)).isVisible());
            stepper.setPreserveContent(false);
            assertNull(first.getParent());
            assertSame(wrapper(rows.get(1)), second.getParent());
        });
    }

    // ==================== Changes ====================

    @Test
    public void listChangesKeepRowsInStepOrder() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region third = page(60.0);
            RXStep a = step("A", first);
            RXStep b = new RXStep("B");
            RXStep c = step("C", third);
            RXStepper stepper = vertical(a, b, c);
            layOut(stepper, 400.0);
            stepper.goTo(1);
            stepper.getSteps().remove(c);
            assertNull(third.getParent());
            List<Parent> rows = rows(stepper);
            assertEquals(2, rows.size());
            assertEquals(List.of("step", "content-wrapper"), roles(rows.get(1)), "B became the last row");
            assertSame(b, stepper.getCurrentStep());

            stepper.getSteps().add(0, step("Z", page(40.0)));
            rows = rows(stepper);
            assertEquals(3, rows.size());
            assertEquals(List.of("step", "connector", "content-wrapper"), roles(rows.get(1)));
            stepper.getSteps().clear();
            assertTrue(rows(stepper).isEmpty());
            assertNull(first.getParent());
        });
    }

    @Test
    public void contentChangesAreFollowed() throws Exception {
        fx(() -> {
            RXStep a = new RXStep("A");
            RXStepper stepper = vertical(a, new RXStep("B"));
            layOut(stepper, 400.0);
            Region later = page(100.0);
            a.setContent(later);
            assertSame(wrapper(rows(stepper).get(0)), later.getParent());
            assertTrue(wrapper(rows(stepper).get(0)).isVisible());
            a.setContent(null);
            assertNull(later.getParent());
            relayOut(stepper, 400.0);
            Region header = (Region) rows(stepper).get(0).lookup(".step");
            assertEquals(header.getHeight() + CONNECTOR_LENGTH, height(rows(stepper).get(0)), PIXEL);
        });
    }

    @Test
    public void orientationChangesAtRuntime() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(80.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", second));
            layOut(stepper, 400.0);
            Node firstHeader = stepper.lookup(".rx-stepper > .header > .step");

            stepper.setOrientation(Orientation.VERTICAL);
            relayOut(stepper, 400.0);
            assertNull(stepper.lookup(".rx-stepper > .header"));
            assertNull(stepper.lookup(".rx-stepper > .content"));
            assertEquals(2, rows(stepper).size());
            assertSame(firstHeader, rows(stepper).get(0).lookup(".step"), "the headers are kept");
            assertSame(wrapper(rows(stepper).get(0)), first.getParent());
            stepper.next();
            assertSame(wrapper(rows(stepper).get(1)), second.getParent());

            stepper.setOrientation(Orientation.HORIZONTAL);
            relayOut(stepper, 400.0);
            assertTrue(rows(stepper).isEmpty());
            Parent content = (Parent) stepper.lookup(".rx-stepper > .content");
            assertNotNull(content);
            assertSame(content, second.getParent().getParent());
            assertNull(first.getParent());
            assertEquals(3, ((Parent) stepper.lookup(".rx-stepper > .header")).getChildrenUnmodifiable().size(),
                    "two headers and the connector between them");
            stepper.previous();
            assertSame(content, first.getParent().getParent());
        });
    }

    @Test
    public void disposalGivesTheContentBack() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(80.0);
            RXStepper stepper = vertical(step("A", first), step("B", second));
            stepper.setPreserveContent(true);
            layOut(stepper, 400.0);
            stepper.getSkin().dispose();
            assertNull(first.getParent());
            assertNull(second.getParent());
            assertTrue(rows(stepper).isEmpty());
        });
    }

    // ==================== Helpers ====================

    private static RXStepper vertical(RXStep... steps) {
        RXStepper stepper = new RXStepper(steps);
        stepper.setOrientation(Orientation.VERTICAL);
        return stepper;
    }

    private static RXStep step(String title, Node content) {
        RXStep step = new RXStep(title);
        step.setContent(content);
        return step;
    }

    private static Region page(double height) {
        Region page = new Region();
        page.setPrefSize(200.0, height);
        page.setMinHeight(Region.USE_PREF_SIZE);
        return page;
    }

    static List<Parent> rows(RXStepper stepper) {
        List<Parent> rows = new ArrayList<>();
        for (Node node : stepper.getChildrenUnmodifiable()) {
            if (node.getStyleClass().contains("step-row")) {
                rows.add((Parent) node);
            }
        }
        return rows;
    }

    static Region wrapper(Parent row) {
        return (Region) row.lookup(".content-wrapper");
    }

    private static double height(Parent row) {
        return ((Region) row).getHeight();
    }

    private static List<String> roles(Parent row) {
        List<String> roles = new ArrayList<>();
        for (Node child : row.getChildrenUnmodifiable()) {
            for (String role : List.of("step", "connector", "content-wrapper")) {
                if (child.getStyleClass().contains(role)) {
                    roles.add(role);
                }
            }
        }
        return roles;
    }
}
