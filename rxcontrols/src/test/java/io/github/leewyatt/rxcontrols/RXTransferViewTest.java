package io.github.leewyatt.rxcontrols;

import javafx.geometry.Orientation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.FIELDS;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.ORDER;
import static org.junit.jupiter.api.Assertions.*;

/** Checks the public result and application commands independently of any skin. */
class RXTransferViewTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void catalogAndResultWorkBeforeSkinInstallation() throws Exception {
        runFx(() -> {
            assertThrows(NullPointerException.class, () -> new RXTransferView<>(null));
            RXTransferView<String, String> noKey = new RXTransferView<>(item -> null);
            assertThrows(NullPointerException.class, () -> noKey.load(FIELDS, List.of()));

            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            assertTrue(view.isSearchable());
            assertTrue(view.isSelectAllEnabled());
            assertTrue(view.isSummaryVisible());
            assertNull(view.getSourceHeaderGraphic());
            assertNull(view.getTargetHeaderGraphic());
            assertFalse(view.isTransferOnDoubleClick());
            assertTrue(view.isSourceReorderable());
            assertTrue(view.isTargetReorderable());
            assertEquals(Orientation.HORIZONTAL, view.getOrientation());
            assertNull(view.getSourcePlaceholder());
            assertNull(view.getTargetPlaceholder());
            assertNull(view.getCellFactory());
            assertNull(view.getConverter());
            assertNull(view.getFilterFactory());
            assertNull(view.getAddValidator());
            assertNull(view.getRemoveValidator());
            assertSame(view, view.targetKeysProperty().getBean());
            assertEquals("targetKeys", view.targetKeysProperty().getName());
            assertTrue(view.getTargetKeys().isEmpty());
            List<List<String>> changes = new ArrayList<>();
            view.targetKeysProperty().addListener((o, old, keys) -> changes.add(keys));
            view.setAddValidator(item -> false);
            view.setRemoveValidator(item -> false);
            view.load(FIELDS, ORDER);
            view.replaceTargetKeys(ORDER);
            assertThrows(IllegalArgumentException.class, () -> view.load(List.of("a"), ORDER));
            assertEquals(ORDER, view.getTargetKeys());
            view.replaceTargetKeys(List.of());
            assertEquals(List.of(ORDER, List.of()), changes);
            assertNull(view.getSkin());
        });
    }
}
