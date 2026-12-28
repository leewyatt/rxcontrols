package io.github.leewyatt.rxcontrols.samples.sampler;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests for the related components of the sampler pages and the card that links to them. */
public class SamplerRelationsTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        Platform.setImplicitExit(false);
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    /** Only the home page and the pages without a counterpart have no related components. */
    @Test
    public void everyOtherPageHasRelatedComponents() {
        Set<String> alone = new TreeSet<>();
        for (SamplerEntry entry : SamplerCatalog.entries()) {
            if (SamplerRelations.of(entry.key()).isEmpty()) {
                alone.add(entry.key());
            }
        }
        assertEquals(Set.of("Overview", "RXColor", "RXSmoothScroller", "RXStreams", "RXTreeShowingProperty"), alone);
    }

    /** Both ends show a relation, and the one that says more hides the similarity. */
    @Test
    public void relationsShowFromBothEnds() {
        assertEquals(List.of("RXOverlayPane"), SamplerRelations.of("RXDialog").get(SamplerRelation.REQUIRES));
        assertTrue(SamplerRelations.of("RXOverlayPane").get(SamplerRelation.REQUIRED_BY).contains("RXDialog"));

        Map<SamplerRelation, List<String>> dialog = SamplerRelations.of("RXDialog");
        assertEquals(List.of("RXBackdrop"), dialog.get(SamplerRelation.CONTAINS));
        assertFalse(dialog.get(SamplerRelation.SIMILAR).contains("RXBackdrop"));
        assertTrue(SamplerRelations.of("RXBackdrop").get(SamplerRelation.PART_OF).contains("RXDialog"));
    }

    /** Every link of every card leads to the page it names, and no card names a component twice. */
    @Test
    public void everyLinkOpensThePageItNames() throws Exception {
        runOnFx(() -> {
            List<SamplerEntry> entries = SamplerCatalog.entries();
            for (SamplerEntry page : entries) {
                List<SamplerEntry> opened = new ArrayList<>();
                List<String> names = new ArrayList<>();
                for (Node node : new SamplerRelatedCard(page, entries, opened::add).getChildren()) {
                    if (node instanceof Hyperlink link) {
                        link.fire();
                        names.add(link.getText());
                    }
                }
                assertEquals(names, opened.stream().map(SamplerEntry::name).toList(), page.name());
                assertEquals(names.size(), Set.copyOf(names).size(), page.name());
                assertFalse(names.contains(page.name()), page.name());
            }
        });
    }

    /** The link under the title opens the card; a link in the card closes it and opens the page. */
    @Test
    public void cardClosesWhenAPageIsPicked() throws Exception {
        runOnFx(() -> {
            List<SamplerEntry> entries = SamplerCatalog.entries();
            List<String> opened = new ArrayList<>();
            SamplerPage page = new SamplerPage(entry(entries, "RXBadge"), entries, picked -> opened.add(picked.key()));
            Stage stage = new Stage();
            stage.setScene(new Scene(page, 960.0, 600.0));
            stage.show();
            try {
                assertNull(openCard());
                ((Hyperlink) page.lookup(".related-link")).fire();
                SamplerRelatedCard card = openCard();
                List<String> names = card.getChildren().stream()
                        .filter(node -> node.getStyleClass().contains("name"))
                        .map(node -> node instanceof Hyperlink link ? link.getText() : ((Label) node).getText())
                        .toList();
                assertEquals(List.of("RXBadge", "RXRibbonBadge"), names);

                card.getChildren().stream().filter(Hyperlink.class::isInstance).map(Hyperlink.class::cast)
                        .findFirst().orElseThrow().fire();
                assertEquals(List.of("RXRibbonBadge"), opened);
                assertNull(openCard());
            } finally {
                stage.hide();
                page.dispose();
            }
        });
    }

    /** A page without related components has no link to them. */
    @Test
    public void pageWithoutRelatedComponentsHasNoLink() throws Exception {
        runOnFx(() -> {
            List<SamplerEntry> entries = SamplerCatalog.entries();
            SamplerPage page = new SamplerPage(entry(entries, "RXColor"), entries, picked -> {
            });
            assertNull(page.lookup(".related-link"));
            page.dispose();
        });
    }

    // ==================== Helpers ====================

    private static SamplerEntry entry(List<SamplerEntry> entries, String key) {
        return entries.stream().filter(entry -> entry.key().equals(key)).findFirst().orElseThrow();
    }

    private static SamplerRelatedCard openCard() {
        for (Window window : Window.getWindows()) {
            Node card = window.getScene().getRoot().lookup(".related-card");
            if (card != null) {
                return (SamplerRelatedCard) card;
            }
        }
        return null;
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Throwable[] error = new Throwable[1];
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error[0] = throwable;
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(60, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error[0] != null) {
            throw new AssertionError(error[0]);
        }
    }
}
