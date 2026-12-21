package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXTransferViewSkin;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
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
            TransferTestSupport<String> page = fields();
            assertNull(page.source.getPlaceholder());
            assertNull(page.target.getPlaceholder());
            Label source = new Label("No available fields");
            RXPlaceholder target = new RXPlaceholder("No export fields");
            ObjectProperty<Node> custom = new SimpleObjectProperty<>(source);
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
            RXTransferView<String, String> view = new RXTransferView<>(item -> item);
            Label source = new Label("Nothing available");
            Label target = new Label("Nothing assigned");
            view.setSourcePlaceholder(source);
            view.setTargetPlaceholder(target);
            TransferTestSupport<String> first = new TransferTestSupport<>(view);
            assertSame(first.source.getScene(), source.getScene());
            assertSame(first.target.getScene(), target.getScene());

            view.setSkin(null);
            assertNull(source.getParent());
            assertNull(target.getParent());
            assertNull(first.source.getPlaceholder());
            assertNull(first.target.getPlaceholder());
            view.setSkin(new RXTransferViewSkin<>(view));
            TransferTestSupport<String> next = new TransferTestSupport<>(view);
            assertSame(next.source.lookup(".placeholder"), source.getParent());
            assertSame(next.target.lookup(".placeholder"), target.getParent());
        });
    }

    @Test
    void bothSearchFieldsFollowTheSharedPrompt() throws Exception {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            runFx(() -> {
                TransferTestSupport<String> page = fields();
                assertEquals("搜索", page.view.getSearchPromptText());
                assertEquals("搜索", page.left.getPromptText());
                assertEquals("搜索", page.right.getPromptText());

                page.view.setSearchPromptText("Name or ID");
                assertEquals("Name or ID", page.left.getPromptText());
                assertEquals("Name or ID", page.right.getPromptText());
                page.view.setSearchPromptText(null);
                assertNull(page.left.getPromptText());
                assertNull(page.right.getPromptText());

                page.view.setSkin(null);
                assertFalse(page.left.promptTextProperty().isBound());
                page.view.setSkin(new RXTransferViewSkin<>(page.view));
                page.view.setSearchPromptText("Department");
                TransferTestSupport<String> next = new TransferTestSupport<>(page.view);
                assertEquals("Department", next.left.getPromptText());
                assertEquals("Department", next.right.getPromptText());
                assertNull(page.left.getPromptText());
            });
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void sameResultRefreshesNewObjectsAndHasDistinctResetSemantics() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
            RXTransferView<Member, String> view = page.view;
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
            Member renamed = new Member("02", "Alexa", "Design");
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
            TransferTestSupport<String> page = fields();
            RXTransferView<String, String> view = page.view;
            RXTransferViewSkin<String, String> replacement = new RXTransferViewSkin<>(view) {};
            assertEquals(1, view.lookupAll(".rx-transfer-view > .container").size());
            page.allSource.fire();
            view.setSkin(replacement);
            TransferTestSupport<String> next = new TransferTestSupport<>(view);
            page.add.fire();
            assertEquals(ORDER, view.getTargetKeys());
            next.allSource.fire();
            next.add.fire();
            assertEquals(FIELDS.size(), view.getTargetKeys().size());
            view.setSkin(null);
            view.load(FIELDS, ORDER);
            view.setSkin(new RXTransferViewSkin<>(view));
            TransferTestSupport<String> last = new TransferTestSupport<>(view);
            assertEquals(ORDER, last.target.getItems());
            assertTrue(last.source.getSelectionModel().isEmpty());
        });
    }

    @Test
    void loadingAnotherProjectFromAResultListenerWins() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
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
            assertEquals("", page.left.getText());
        });
    }
}
