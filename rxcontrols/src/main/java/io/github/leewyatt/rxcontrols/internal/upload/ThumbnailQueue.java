package io.github.leewyatt.rxcontrols.internal.upload;

import javafx.scene.image.Image;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * Loads thumbnails a few at a time, in the order they were asked for. Decoding
 * a large photo takes a lot of memory for a moment, so a long list must not
 * load all of its pictures at once. Used on the JavaFX application thread only.
 */
public final class ThumbnailQueue {

    private static final int MAX_LOADING = 2;

    /**
     * Loads one picture in the background.
     */
    @FunctionalInterface
    public interface Loader {

        /**
         * Starts to load a picture. The outcome is reported later, never while
         * this method runs.
         *
         * @param file     the picture file
         * @param size     the width and height the picture has to fit into, in pixels
         * @param whenDone takes the picture on the JavaFX application thread, or
         *                 {@code null} if it cannot be loaded
         */
        void load(File file, double size, Consumer<Image> whenDone);
    }

    private final Loader loader;
    private final Deque<Request> waiting = new ArrayDeque<>();
    private int loading;

    /**
     * Creates a queue.
     *
     * @param loader loads the pictures
     */
    public ThumbnailQueue(Loader loader) {
        this.loader = loader;
    }

    /**
     * Asks for a thumbnail.
     *
     * @param file     the picture file
     * @param size     the width and height the picture has to fit into, in pixels
     * @param whenDone takes the picture, or {@code null} if it cannot be loaded;
     *                 not called for a request that was withdrawn or discarded
     * @return the request
     */
    public Request request(File file, double size, Consumer<Image> whenDone) {
        Request request = new Request(file, size, whenDone);
        waiting.add(request);
        startWaiting();
        return request;
    }

    private void startWaiting() {
        while (loading < MAX_LOADING && !waiting.isEmpty()) {
            Request request = waiting.remove();
            loading++;
            loader.load(request.file, request.size, image -> finished(request, image));
        }
    }

    private void finished(Request request, Image image) {
        // Whether or not the picture is still wanted, its place is free again.
        loading--;
        startWaiting();
        if (!request.discarded) {
            request.whenDone.accept(image);
        }
    }

    /**
     * One thumbnail that was asked for. A load that has started is never
     * cancelled: JavaFX would start another one in its place, on top of those
     * this queue allows.
     */
    public final class Request {

        private final File file;
        private final double size;
        private final Consumer<Image> whenDone;
        private boolean discarded;

        private Request(File file, double size, Consumer<Image> whenDone) {
            this.file = file;
            this.size = size;
            this.whenDone = whenDone;
        }

        /**
         * Takes the request back if it is still waiting for its turn.
         *
         * @return {@code false} if the picture is loading or was loaded already
         */
        public boolean withdraw() {
            return waiting.remove(this);
        }

        /**
         * Gives the request up for good: whatever has started to load is not
         * delivered any more.
         */
        public void discard() {
            withdraw();
            discarded = true;
        }
    }
}
