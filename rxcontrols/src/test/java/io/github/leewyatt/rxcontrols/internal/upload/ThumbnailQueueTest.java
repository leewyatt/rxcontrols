package io.github.leewyatt.rxcontrols.internal.upload;

import javafx.scene.image.Image;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ThumbnailQueue} with a loader the test ends by hand. What a
 * picture looks like does not matter here, so every load ends without one.
 */
public class ThumbnailQueueTest {

    private final Map<String, Consumer<Image>> loading = new LinkedHashMap<>();
    private final List<String> started = new ArrayList<>();
    private final List<String> delivered = new ArrayList<>();
    private final ThumbnailQueue queue = new ThumbnailQueue((file, size, whenDone) -> {
        started.add(file.getName());
        loading.put(file.getName(), whenDone);
    });

    @Test
    public void twoLoadAtOnceInTheOrderTheyWereAskedFor() {
        request("a");
        request("b");
        request("c");
        request("d");
        assertEquals(List.of("a", "b"), started);

        finish("b");
        assertEquals(List.of("a", "b", "c"), started);
        finish("a");
        finish("c");
        finish("d");
        assertEquals(List.of("a", "b", "c", "d"), started);
        assertEquals(List.of("b", "a", "c", "d"), delivered);
    }

    @Test
    public void onlyAWaitingRequestCanBeWithdrawn() {
        ThumbnailQueue.Request first = request("a");
        request("b");
        ThumbnailQueue.Request third = request("c");
        request("d");

        assertTrue(third.withdraw());
        assertFalse(first.withdraw(), "it is loading");
        finish("a");
        finish("b");
        assertEquals(List.of("a", "b", "d"), started);
        assertEquals(List.of("a", "b"), delivered);
        assertFalse(first.withdraw(), "it was loaded");
    }

    @Test
    public void aDiscardedRequestDeliversNothingAndGivesItsPlaceBack() {
        ThumbnailQueue.Request first = request("a");
        ThumbnailQueue.Request second = request("b");
        ThumbnailQueue.Request third = request("c");
        request("d");
        request("e");

        first.discard();
        second.discard();
        third.discard();
        assertEquals(List.of("a", "b"), started, "loads that have started still hold their places");

        finish("a");
        assertEquals(List.of("a", "b", "d"), started);
        finish("b");
        finish("d");
        finish("e");
        assertEquals(List.of("a", "b", "d", "e"), started);
        assertEquals(List.of("d", "e"), delivered);
    }

    private ThumbnailQueue.Request request(String name) {
        return queue.request(new File(name), 100.0, image -> delivered.add(name));
    }

    private void finish(String name) {
        loading.remove(name).accept(null);
    }
}
