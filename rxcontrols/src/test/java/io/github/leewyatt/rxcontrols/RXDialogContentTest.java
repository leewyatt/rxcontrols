package io.github.leewyatt.rxcontrols;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the default layout of {@link RXDialogContent}, including spacing and
 * alignment as the header, body and trailing slots change.
 */
public class RXDialogContentTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        // Pin Modena so the layout's -rx-* role tokens resolve deterministically when a
        // CSS pass runs (independent of a prior test class's user-agent stylesheet).
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    @Test
    public void defaultsAreEmpty() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent();
            assertNull(layout.getHeaderText());
            assertNull(layout.getContentText());
            assertNull(layout.getContent());
            assertNull(layout.getHeaderTrailing());
            assertNotNull(layout.getUserAgentStylesheet(), "standalone use needs a UA stylesheet");
        });
    }

    @Test
    public void convenienceConstructorSetsText() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Title", "Body");
            assertEquals("Title", layout.getHeaderText());
            assertEquals("Body", layout.getContentText());
            assertEquals("Title", ((Label) layout.lookup(".heading > .title")).getText());
            assertEquals("Body", ((Label) layout.lookup(".body > .message")).getText());
        });
    }

    @Test
    public void contentNodeIsMountedInBody() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent();
            Region content = new Region();
            layout.setContent(content);
            assertNotNull(content.getParent(), "content node should be mounted in the body");
        });
    }

    @Test
    public void headerNodeOverridesHeaderText() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent();
            layout.setHeaderText("ignored when a header node is set");
            Label header = new Label("custom");
            layout.setHeader(header);
            assertNotNull(header.getParent(), "header node should be mounted in the heading");
        });
    }


    @Test
    public void headingAndBodyPaddingResolveThroughContainer() throws Exception {
        // Guards selector liveness: the structural rules target .rx-dialog-content >
        // .container > .heading / .body, so an unclassed intermediate container (or a
        // wrong combinator) would silently leave every sub-structure unstyled.
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Title", "Body");
            StackPane root = new StackPane(layout);
            new Scene(root, 320, 240);
            root.applyCss();
            root.layout();

            Node heading = layout.lookup(".heading");
            Node body = layout.lookup(".body");
            assertNotNull(heading, "heading sub-structure should exist");
            assertNotNull(body, "body sub-structure should exist");
            assertTrue(((Region) heading).getInsets().getTop() > 0.0,
                    "heading padding must apply (dead-selector regression guard)");
            assertTrue(((Region) body).getInsets().getLeft() > 0.0,
                    "body padding must apply (dead-selector regression guard)");
            assertEquals(12.0, ((Label) layout.lookup(".heading > .title")).getGraphicTextGap(), 0.001,
                    "title rule must apply (dead-selector regression guard)");
        });
    }

    @Test
    public void headingKeepsBottomPaddingWhenTheBodyIsRemoved() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Save changes?", "Your changes will be lost.");
            StackPane root = new StackPane(layout);
            new Scene(root, 320, 240);
            root.applyCss();
            Region heading = (Region) layout.lookup(".heading");
            Region body = (Region) layout.lookup(".body");
            double bottom = body.getInsets().getBottom();
            assertTrue(bottom > 0);
            assertEquals(0, heading.getInsets().getBottom());

            layout.setContentText("");
            root.applyCss();
            assertEquals(bottom, heading.getInsets().getBottom());

            layout.setContent(new Label("Unsaved document"));
            root.applyCss();
            assertEquals(0, heading.getInsets().getBottom(), "the body supplies its own bottom padding");
        });
    }

    @Test
    public void shortMessageAlignsWithHeadingButCustomContentStaysCentered() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Status", "Saved");
            StackPane root = new StackPane(layout);
            new Scene(root, 320, 240);
            root.applyCss();
            root.layout();
            Node title = layout.lookup(".heading > .title");
            Node message = layout.lookup(".body > .message");
            assertEquals(title.localToScene(0, 0).getX(), message.localToScene(0, 0).getX(), 1.0);

            Label custom = new Label("Saved");
            layout.setContent(custom);
            root.applyCss();
            root.layout();
            assertEquals(layout.getWidth() / 2, custom.getLayoutX() + custom.getWidth() / 2, 1.0);
        });
    }

    @Test
    public void wrappedContentMakesLayoutHorizontallyBiased() throws Exception {
        // Without a HORIZONTAL content bias the parent computes the wrapped body height at
        // an unconstrained width and the body is clipped. The override propagates the inner
        // column's bias, so the parent threads the laid-out width into computePrefHeight.
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Title",
                    "A fairly long body paragraph that wraps across several lines once its width is constrained.");
            assertEquals(Orientation.HORIZONTAL, layout.getContentBias(),
                    "wrapped contentText should make the layout HORIZONTAL-biased");
        });
    }

    @Test
    public void headerTrailingMountsACustomNodeInTheHeading() throws Exception {
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Title", "Body");
            Region menu = new Region();
            menu.getStyleClass().add("header-menu");
            assertNull(layout.lookup(".header-menu"), "no trailing node by default");

            layout.setHeaderTrailing(menu);
            StackPane root = new StackPane(layout);
            new Scene(root, 320, 240);
            root.applyCss();
            root.layout();

            assertSame(menu, layout.lookup(".header-menu"),
                    "headerTrailing mounts a custom node at the heading's trailing edge");
            assertNotNull(menu.getParent(), "the trailing node is laid out in the heading");

            layout.setHeaderTrailing(null);
            assertNull(layout.lookup(".header-menu"), "clearing headerTrailing removes it");
        });
    }

    @Test
    public void graphicRidesInsideTheTitleLabel() throws Exception {
        // The title's icon is the title label's own graphic (so -fx-content-display can move it
        // before / after / above the text), not a separate slot — no .graphic-wrapper exists.
        runOnFx(() -> {
            RXDialogContent layout = new RXDialogContent("Title", "Body");
            Region graphic = new Region();
            layout.setGraphic(graphic);
            StackPane root = new StackPane(layout);
            new Scene(root, 320, 240);
            root.applyCss();
            root.layout();

            assertNull(layout.lookup(".graphic-wrapper"), "there is no separate graphic wrapper");
            Label title = (Label) layout.lookup(".heading > .title");
            assertNotNull(title, "the title label exists");
            assertSame(graphic, title.getGraphic(), "the graphic is the title label's graphic");
        });
    }

    private static void runOnFx(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception) {
            throw (Exception) error;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
