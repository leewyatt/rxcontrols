package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXStatePane.State;
import io.github.leewyatt.rxcontrols.skins.RXPagedPaneSkin;
import javafx.application.Platform;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.scene.Scene;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the default skin of {@link RXPagedPane} in a scene that is never shown: where the
 * state pane and the bar are placed, the bar's alignment and the gap above it, the size the
 * pane asks for, and that another skin shows the same view without loading again.
 */
public class RXPagedPaneSkinTest {

    private static final double WIDTH = 640.0;
    private static final double HEIGHT = 420.0;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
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

    // ==================== Layout ====================

    @Test
    public void theStatePaneFillsTheSpaceAboveTheBar() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXStatePane statePane = pane.getStatePane();
            RXPagination bar = pane.getPagination();
            assertEquals(List.of(statePane, bar), pane.getChildrenUnmodifiable());

            assertEquals(0.0, statePane.getLayoutY(), 0.01);
            assertEquals(WIDTH, statePane.getWidth(), 0.01);
            assertEquals(HEIGHT, statePane.getHeight() + bar.getHeight(), 0.01);
            assertEquals(statePane.getHeight(), bar.getLayoutY(), 0.01);

            // The bar keeps its preferred width and sits at the right by default.
            assertEquals(bar.prefWidth(-1), bar.getWidth(), 1.0);
            assertTrue(bar.getWidth() < WIDTH, "bar width " + bar.getWidth());
            assertEquals(WIDTH, bar.getLayoutX() + bar.getWidth(), 1.0);

            // The gap above the bar is its top padding, which follows the font size; the
            // parts of the bar keep their height under it.
            double gap = bar.getPadding().getTop();
            assertEquals(0.666667 * Font.getDefault().getSize(), gap, 1.0);
            Region parts = (Region) bar.getChildrenUnmodifiable().get(0);
            assertEquals(gap, parts.getLayoutY(), 1.0);
            assertEquals(parts.prefHeight(-1), parts.getHeight(), 1.0);
            assertEquals(bar.getHeight(), parts.getLayoutY() + parts.getHeight(), 1.0);
        });
    }

    @Test
    public void theBarFollowsItsHalignment() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXPagination bar = pane.getPagination();

            pane.setPaginationHalignment(HPos.LEFT);
            relayout(pane);
            assertEquals(0.0, bar.getLayoutX(), 1.0);

            pane.setPaginationHalignment(HPos.CENTER);
            relayout(pane);
            assertEquals((WIDTH - bar.getWidth()) / 2.0, bar.getLayoutX(), 1.0);

            pane.setPaginationHalignment(null);
            relayout(pane);
            assertEquals(WIDTH, bar.getLayoutX() + bar.getWidth(), 1.0, "null counts as the default");

            pane.setStyle("-rx-pagination-halignment: left;");
            relayout(pane);
            assertEquals(HPos.LEFT, pane.getPaginationHalignment());
            assertEquals(0.0, bar.getLayoutX(), 1.0);
            assertTrue(RXPagedPane.getClassCssMetaData().stream()
                    .anyMatch(data -> "-rx-pagination-halignment".equals(data.getProperty())));
        });
    }

    @Test
    public void aBarThatIsNotManagedLeavesItsSpaceToTheContent() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.getPagination().setManaged(false);
            relayout(pane);
            assertEquals(HEIGHT, pane.getStatePane().getHeight(), 0.01);
        });
    }

    @Test
    public void thePaneAsksForTheSizeOfItsParts() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXStatePane statePane = pane.getStatePane();
            RXPagination bar = pane.getPagination();
            // The height the bar is given: its parts and the padding above them.
            assertEquals(statePane.prefHeight(-1) + bar.getHeight(), pane.prefHeight(-1), 1.0);
            assertEquals(Math.max(statePane.prefWidth(-1), bar.prefWidth(-1)), pane.prefWidth(-1), 1.0);
            assertEquals(statePane.minHeight(-1) + bar.minHeight(-1), pane.minHeight(-1), 1.0);
            assertEquals(Math.max(statePane.minWidth(-1), bar.minWidth(-1)), pane.minWidth(-1), 1.0);
        });
    }

    @Test
    public void contentWhoseHeightFollowsItsWidthStaysAboveTheBar() throws Exception {
        runOnFx(() -> {
            // Cards in a flow: at the width the pane is given they wrap into more rows than at
            // their preferred width.
            FlowPane cards = new FlowPane(5.0, 5.0);
            for (int i = 0; i < 10; i++) {
                Region card = new Region();
                card.setPrefSize(80.0, 40.0);
                cards.getChildren().add(card);
            }
            RXPagedPane<String> pane = new RXPagedPane<>();
            pane.setContent(cards);
            VBox root = new VBox(pane);
            new Scene(root, 275.0, 550.0);
            root.applyCss();
            root.layout();

            assertEquals(Orientation.HORIZONTAL, pane.getContentBias());
            Region last = (Region) cards.getChildren().get(cards.getChildren().size() - 1);
            double cardsBottom = last.localToScene(last.getLayoutBounds()).getMaxY();
            RXPagination bar = pane.getPagination();
            double barTop = bar.localToScene(bar.getLayoutBounds()).getMinY();
            assertTrue(cardsBottom <= barTop + 0.5, "last card ends at " + cardsBottom + ", bar starts at " + barTop);
        });
    }

    // ==================== Another skin ====================

    @Test
    public void anotherSkinShowsTheSameViewWithoutLoadingAgain() throws Exception {
        List<CompletableFuture<Result<String>>> futures = new ArrayList<>();
        AtomicReference<RXPagedPane<String>> mounted = new AtomicReference<>();
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.setPageFactory(request -> {
                CompletableFuture<Result<String>> future = new CompletableFuture<>();
                futures.add(future);
                return future;
            });
            mounted.set(pane);
        });
        RXPagedPane<String> pane = mounted.get();
        runOnFx(() -> futures.get(0).completeExceptionally(new IllegalStateException("offline")));
        flush();
        // A retry is running: the error view is under the overlay.
        runOnFx(pane::reload);
        runOnFx(() -> {
            assertEquals(State.ERROR, pane.getStatePane().getState());
            assertTrue(pane.getStatePane().isLoading());

            pane.setSkin(new RXPagedPaneSkin(pane) { });
            relayout(pane);
            assertEquals(List.of(pane.getStatePane(), pane.getPagination()), pane.getChildrenUnmodifiable(),
                    "the old skin gave the nodes back and the new one took them");
            assertEquals(State.ERROR, pane.getStatePane().getState(), "the view is the pane's, not the skin's");
            assertTrue(pane.getStatePane().isLoading());
            assertEquals(2, futures.size(), "another skin does not load again");
            assertEquals(HEIGHT, pane.getStatePane().getHeight() + pane.getPagination().getHeight(), 0.01);
        });
        runOnFx(() -> futures.get(1).complete(new Result<>(List.of("a"), 30)));
        flush();
        runOnFx(() -> assertEquals(State.CONTENT, pane.getStatePane().getState()));
    }

    // setSkin ignores a second skin of the installed class.
    @Test
    public void aSkinThatIsNeverInstalledLeavesTheNodesWhereTheyAre() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXPagedPaneSkin spare = new RXPagedPaneSkin(pane);
            pane.setSkin(spare);
            relayout(pane);
            assertTrue(pane.getSkin() != spare);
            assertEquals(List.of(pane.getStatePane(), pane.getPagination()), pane.getChildrenUnmodifiable());
            assertSame(pane, pane.getStatePane().getParent());
        });
    }

    // ==================== Helpers ====================

    private static RXPagedPane<String> mounted() {
        RXPagedPane<String> pane = new RXPagedPane<>();
        pane.setContent(new Region());
        pane.getModel().setTotalItems(200);
        new Scene(new StackPane(pane), WIDTH, HEIGHT);
        relayout(pane);
        return pane;
    }

    private static void relayout(RXPagedPane<?> pane) {
        pane.getScene().getRoot().applyCss();
        pane.getScene().getRoot().layout();
    }

    private static void flush() throws Exception {
        for (int hop = 0; hop < 4; hop++) {
            runOnFx(() -> { });
        }
    }

    private static void runOnFx(Runnable action) throws Exception {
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
        if (error.get() instanceof AssertionError assertion) {
            throw assertion;
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
