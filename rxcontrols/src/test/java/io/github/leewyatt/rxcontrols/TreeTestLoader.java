package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadRequest;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A children loader whose requests wait until the test answers them. A request is named after
 * its item, with {@code @cursor} behind it for a page after the first.
 */
final class TreeTestLoader implements Function<LoadRequest<String>, CompletionStage<Page<String>>> {

    final List<String> asked = new ArrayList<>();
    final List<LoadRequest<String>> requests = new ArrayList<>();
    final List<CompletableFuture<Page<String>>> futures = new ArrayList<>();

    @Override
    public CompletionStage<Page<String>> apply(LoadRequest<String> request) {
        Object cursor = request.getCursor();
        asked.add(request.getParent().getValue() + (cursor == null ? "" : "@" + cursor));
        requests.add(request);
        CompletableFuture<Page<String>> future = new CompletableFuture<>();
        futures.add(future);
        return future;
    }

    String asked() {
        return String.join(" ", asked);
    }

    /** Answers the latest request of that name. */
    void answer(String name, Object nextCursor, String... texts) {
        latest(name).complete(page(nextCursor, texts));
    }

    /** Answers with items named {@code <prefix><from>} and on. */
    void answerNumbered(String name, Object nextCursor, String prefix, int from, int count) {
        latest(name).complete(new Page<>(TreeViewTestSupport.items(prefix, from + count).subList(from, from + count),
                nextCursor));
    }

    void fail(String name) {
        latest(name).completeExceptionally(new IllegalStateException(name));
    }

    CompletableFuture<Page<String>> latest(String name) {
        return futures.get(asked.lastIndexOf(name));
    }

    static Page<String> page(Object nextCursor, String... texts) {
        return new Page<>(Stream.of(texts).map(TreeItem::new).toList(), nextCursor);
    }
}
