package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXTransferViewSkin;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies view refresh, result observer reentry and event cleanup after replacement. */
class RXTransferViewSkinTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void nullPlaceholdersLeaveEmptyAndFilteredListsBlank() throws Exception {
        runFx(() -> {
            var page = fields();
            assertNull(page.source.getPlaceholder());
            assertNull(page.target.getPlaceholder());
            var source = new Label("No available fields");
            var target = new RXPlaceholder("No export fields");
            var custom = new SimpleObjectProperty<Node>(source);
            page.view.sourcePlaceholderProperty().bind(custom);
            page.view.setTargetPlaceholder(target);
            assertNull(source.getParent());
            assertNull(target.getParent());

            page.view.replaceTargetKeys(List.of());
            page.left.setText("missing");
            assertSame(page.source.lookup(".placeholder"), source.getParent());
            assertSame(page.target.lookup(".placeholder"), target.getParent());

            custom.set(null);
            assertNull(source.getParent());
            assertNull(page.source.getPlaceholder());
            assertSame(target, page.target.getPlaceholder());
            page.view.setTargetPlaceholder(null);
            assertNull(target.getParent());
            assertNull(page.target.getPlaceholder());
        });
    }

    @Test
    void replacingTheSkinReleasesAndReattachesBothPlaceholders() throws Exception {
        runFx(() -> {
            var view = new RXTransferView<String, String>(item -> item);
            var source = new Label("Nothing available");
            var target = new Label("Nothing assigned");
            view.setSourcePlaceholder(source);
            view.setTargetPlaceholder(target);
            var first = new TransferTestSupport<>(view);
            assertSame(first.source.getScene(), source.getScene());
            assertSame(first.target.getScene(), target.getScene());

            view.setSkin(null);
            assertNull(source.getParent());
            assertNull(target.getParent());
            assertNull(first.source.getPlaceholder());
            assertNull(first.target.getPlaceholder());
            view.setSkin(new RXTransferViewSkin<>(view));
            var next = new TransferTestSupport<>(view);
            assertSame(next.source.lookup(".placeholder"), source.getParent());
            assertSame(next.target.lookup(".placeholder"), target.getParent());
        });
    }

    @Test
    void sameResultRefreshesNewObjectsAndHasDistinctResetSemantics() throws Exception {
        runFx(() -> {
            var page = members();
            var view = page.view;
            AtomicInteger count = new AtomicInteger();
            view.targetKeysProperty().addListener((o, old, keys) -> count.incrementAndGet());
            page.left.setText("Alex");
            page.right.setText("Sam");
            page.allSource.fire();
            page.allTarget.fire();
            assertThrows(IllegalArgumentException.class, () -> view.load(MEMBERS.subList(0, 4), ASSIGNED));
            assertEquals("Alex", page.left.getText());
            assertEquals(2, page.source.getSelectionModel().getSelectedIndices().size());
            assertTrue(page.allTarget.isSelected());
            view.replaceTargetKeys(ASSIGNED);
            assertEquals("Alex", page.left.getText());
            assertEquals("Sam", page.right.getText());
            assertFalse(page.allSource.isSelected());
            assertTrue(page.remove.isDisabled());
            page.allSource.fire();
            var renamed = new Member("02", "Alexa", "Design");
            view.load(List.of(MEMBERS.get(4), MEMBERS.get(5), renamed), ASSIGNED);
            assertEquals("", page.left.getText());
            assertEquals("", page.right.getText());
            assertSame(renamed, page.source.getItems().get(0));
            assertTrue(page.add.isDisabled());
            assertEquals(0, count.get());
        });
    }

    @Test
    void onlyAnInstalledSkinMayMoveItems() throws Exception {
        runFx(() -> {
            var page = fields();
            var view = page.view;
            var replacement = new RXTransferViewSkin<>(view) {};
            assertEquals(1, view.lookupAll(".rx-transfer-view > .container").size());
            page.allSource.fire();
            view.setSkin(replacement);
            var next = new TransferTestSupport<>(view);
            page.add.fire();
            assertEquals(ORDER, view.getTargetKeys());
            next.allSource.fire();
            next.add.fire();
            assertEquals(FIELDS.size(), view.getTargetKeys().size());
            view.setSkin(null);
            view.load(FIELDS, ORDER);
            view.setSkin(new RXTransferViewSkin<>(view));
            var last = new TransferTestSupport<>(view);
            assertEquals(ORDER, last.target.getItems());
            assertTrue(last.source.getSelectionModel().isEmpty());
        });
    }

    @Test
    void loadingAnotherProjectFromAResultListenerWins() throws Exception {
        runFx(() -> {
            var page = fields();
            page.view.targetKeysProperty().addListener((o, old, keys) -> {
                if (keys.contains("id")) {
                    page.view.load(List.of("tax", "amount"), List.of("amount"));
                }
            });
            page.left.setText("id");
            page.allSource.fire();
            page.add.fire();
            assertEquals(List.of("amount"), page.view.getTargetKeys());
            assertEquals(List.of("amount"), page.target.getItems());
            assertEquals(List.of("tax"), page.source.getItems());
            assertEquals("", page.message.getText());
            assertEquals("", page.left.getText());
        });
    }
}
