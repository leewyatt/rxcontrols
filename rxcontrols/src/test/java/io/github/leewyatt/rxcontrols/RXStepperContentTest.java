package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXStepperSkin;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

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
 * Tests for the content area of {@link RXStepperSkin} with the horizontal
 * header, outside a window: which contents are attached in both preserve
 * modes, sizes and geometry, list changes, and how the skin gives the
 * application's nodes back on replacement and disposal. A stepper that is not
 * in a showing window never animates, so every change here is immediate.
 */
public class RXStepperContentTest {

    private static final double FONT_SIZE = 12.0;
    private static final double PIXEL = 1.0;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Attached contents ====================

    @Test
    public void onlyTheCurrentContentIsAttached() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(100.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", second));
            layOut(stepper, 600.0);
            Parent content = content(stepper);
            assertNotNull(content);
            assertEquals(1, content.getChildrenUnmodifiable().size());
            assertTrue(isInside(first, content));
            assertNull(second.getParent());

            stepper.next();
            assertNull(first.getParent(), "a step left without an animation gives its content back at once");
            assertTrue(isInside(second, content));
            assertEquals(1, content.getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void wrappersAreUnstyledAndLeaveTheContentAlone() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            first.setTranslateX(3.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", page(100.0)));
            layOut(stepper, 600.0);
            Parent wrapper = first.getParent();
            assertTrue(wrapper instanceof StackPane);
            assertTrue(wrapper.getStyleClass().isEmpty());
            assertSame(content(stepper), wrapper.getParent());
            stepper.next();
            stepper.previous();
            assertEquals(3.0, first.getTranslateX(), "the application's transform stays");
        });
    }

    @Test
    public void preserveContentKeepsEveryContentAttached() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(200.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", second), new RXStep("C"));
            stepper.setPreserveContent(true);
            layOut(stepper, 600.0);
            Parent content = content(stepper);
            assertEquals(2, content.getChildrenUnmodifiable().size());
            assertTrue(isShown(first));
            assertFalse(isShown(second));
            assertFalse(second.getParent().isManaged());

            stepper.next();
            assertFalse(isShown(first));
            assertTrue(isShown(second));
            stepper.next();
            assertFalse(isShown(first));
            assertFalse(isShown(second), "a step without content shows nothing");

            stepper.setPreserveContent(false);
            assertNull(first.getParent());
            assertNull(second.getParent());
            stepper.setPreserveContent(true);
            assertTrue(isInside(first, content));
            assertTrue(isInside(second, content));
        });
    }

    @Test
    public void contentChangesAreFollowed() throws Exception {
        fx(() -> {
            RXStep a = step("A", page(100.0));
            RXStep b = new RXStep("B");
            RXStepper stepper = new RXStepper(a, b);
            layOut(stepper, 600.0);
            Parent content = content(stepper);

            Region later = page(100.0);
            b.setContent(later);
            assertNull(later.getParent(), "a step that is not current keeps its content out");
            stepper.next();
            assertTrue(isInside(later, content));

            Region replacement = page(100.0);
            b.setContent(replacement);
            assertNull(later.getParent());
            assertTrue(isInside(replacement, content));
            b.setContent(null);
            assertNull(replacement.getParent());
            assertTrue(content.getChildrenUnmodifiable().isEmpty());
        });
    }

    @Test
    public void listChangesSwitchDirectlyAndGiveRemovedContentBack() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(100.0);
            Region third = page(100.0);
            RXStep a = step("A", first);
            RXStep b = step("B", second);
            RXStep c = step("C", third);
            RXStepper stepper = new RXStepper(a, b, c);
            stepper.setPreserveContent(true);
            layOut(stepper, 600.0);
            stepper.next();

            stepper.getSteps().remove(c);
            assertNull(third.getParent(), "a step taken out takes its content along");
            stepper.getSteps().remove(b);
            assertSame(a, stepper.getCurrentStep());
            assertTrue(isShown(first));
            assertNull(second.getParent());
            stepper.getSteps().clear();
            assertNull(first.getParent());
            assertTrue(content(stepper).getChildrenUnmodifiable().isEmpty());
        });
    }

    // ==================== Size and geometry ====================

    @Test
    public void contentSitsBelowTheHeaders() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            RXStepper stepper = new RXStepper(step("A", first), new RXStep("B"));
            layOut(stepper, 600.0);
            Region header = (Region) stepper.lookup(".rx-stepper > .header");
            Region content = (Region) content(stepper);
            assertEquals(header.getHeight(), content.getLayoutY(), PIXEL);
            assertEquals(600.0, content.getWidth(), PIXEL);
            assertEquals(stepper.getHeight() - header.getHeight(), content.getHeight(), PIXEL);
            Bounds bounds = first.localToScene(first.getLayoutBounds());
            Bounds headerBounds = header.localToScene(header.getLayoutBounds());
            assertEquals(headerBounds.getMaxY() + 16.0 / 12.0 * FONT_SIZE, bounds.getMinY(), PIXEL);
            assertNotNull(content.getClip(), "a moving page stays inside the content area");
        });
    }

    @Test
    public void prefHeightFollowsTheCurrentContent() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(step("A", page(100.0)), step("B", page(200.0)), new RXStep("C"));
            layOut(stepper, 600.0);
            Region header = (Region) stepper.lookup(".rx-stepper > .header");
            double headerHeight = header.prefHeight(-1);
            double gap = 16.0 / 12.0 * FONT_SIZE;
            assertEquals(headerHeight + gap + 100.0, stepper.prefHeight(-1), PIXEL);
            stepper.next();
            relayOut(stepper, 600.0);
            assertEquals(headerHeight + gap + 200.0, stepper.prefHeight(-1), PIXEL);
            stepper.next();
            relayOut(stepper, 600.0);
            assertEquals(headerHeight, stepper.prefHeight(-1), PIXEL, "no content, no gap");

            stepper.setPreserveContent(true);
            relayOut(stepper, 600.0);
            assertEquals(headerHeight + gap + 200.0, stepper.prefHeight(-1), PIXEL, "the largest content counts");
        });
    }

    @Test
    public void headerOnlyStepperIsJustTheHeaders() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"));
            layOut(stepper, 600.0);
            Region header = (Region) stepper.lookup(".rx-stepper > .header");
            assertEquals(header.prefHeight(-1), stepper.prefHeight(-1), PIXEL);
            assertEquals(header.prefHeight(-1), stepper.minHeight(-1), PIXEL);
            assertTrue(content(stepper).getChildrenUnmodifiable().isEmpty());
        });
    }

    @Test
    public void wideContentWidensTheStepper() throws Exception {
        fx(() -> {
            Region wide = page(100.0);
            wide.setPrefWidth(900.0);
            wide.setMinWidth(700.0);
            RXStepper stepper = new RXStepper(step("A", wide), new RXStep("B"));
            layOut(stepper, 600.0);
            assertEquals(900.0, stepper.prefWidth(-1), PIXEL);
            assertEquals(700.0, stepper.minWidth(-1), PIXEL);
        });
    }

    // ==================== Replacement and disposal ====================

    @Test
    public void disposalGivesTheContentBack() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(100.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", second));
            stepper.setPreserveContent(true);
            layOut(stepper, 600.0);
            stepper.getSkin().dispose();
            assertNull(first.getParent());
            assertNull(second.getParent());
            assertNull(stepper.lookup(".rx-stepper > .content"));
        });
    }

    @Test
    public void replacementSkinShowsTheSameContent() throws Exception {
        fx(() -> {
            Region first = page(100.0);
            Region second = page(100.0);
            RXStepper stepper = new RXStepper(step("A", first), step("B", second));
            layOut(stepper, 600.0);
            stepper.next();
            stepper.setSkin(new ReplacementSkin(stepper));
            relayOut(stepper, 600.0);
            List<Node> contents = stepper.lookupAll(".rx-stepper > .content").stream().toList();
            assertEquals(1, contents.size(), "the old content area is gone");
            assertTrue(isInside(second, (Parent) contents.get(0)));
            assertNull(first.getParent());
            stepper.previous();
            assertTrue(isInside(first, (Parent) contents.get(0)));
        });
    }

    // ==================== Helpers ====================

    /** A skin of another class, so setSkin installs it instead of keeping the first. */
    private static final class ReplacementSkin extends RXStepperSkin {
        ReplacementSkin(RXStepper control) {
            super(control);
        }
    }

    private static RXStep step(String title, Node content) {
        RXStep step = new RXStep(title);
        step.setContent(content);
        return step;
    }

    private static Region page(double height) {
        Region page = new Region();
        page.setPrefSize(200.0, height);
        page.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return page;
    }

    private static Parent content(RXStepper stepper) {
        return (Parent) stepper.lookup(".rx-stepper > .content");
    }

    private static boolean isInside(Node node, Parent ancestor) {
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == ancestor) {
                return true;
            }
        }
        return false;
    }

    private static boolean isShown(Node node) {
        Parent wrapper = node.getParent();
        return wrapper != null && wrapper.isVisible() && wrapper.isManaged();
    }
}
