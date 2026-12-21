package io.github.leewyatt.rxcontrols.utils.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A user name lookup whose answers the test gives by hand, in any order and
 * at any time. It records every request, and can hand out requests that
 * ignore cancellation. Answers given from a test thread arrive the way a
 * background thread delivers them.
 */
final class FakeUsernameService {

    private final List<Request> requests = new ArrayList<>();
    private boolean cancellable = true;

    /**
     * Asks whether a user name is free.
     *
     * @param username the name to look up
     * @return completes with {@code true} if the name is free
     */
    CompletableFuture<Boolean> isAvailable(String username) {
        Request request = new Request(username, cancellable);
        synchronized (requests) {
            requests.add(request);
        }
        return request.future;
    }

    /** Sets whether the requests handed out from now on react to {@code cancel}. */
    void setCancellable(boolean value) {
        cancellable = value;
    }

    /** Every request made so far, oldest first. */
    List<Request> requests() {
        synchronized (requests) {
            return List.copyOf(requests);
        }
    }

    Request request(int index) {
        return requests().get(index);
    }

    /** The names that were asked about, oldest first. */
    List<String> requestedNames() {
        return requests().stream().map(Request::username).toList();
    }

    /** Answers every request that is still open. */
    void answerOpen(boolean free) {
        for (Request request : requests()) {
            if (request.open()) {
                request.answer(free);
            }
        }
    }

    /** One lookup. */
    static final class Request {

        private final String username;
        private final RequestFuture future;

        private Request(String username, boolean cancellable) {
            this.username = username;
            this.future = new RequestFuture(cancellable);
        }

        String username() {
            return username;
        }

        void answer(boolean free) {
            future.complete(free);
        }

        void fail(Throwable error) {
            future.completeExceptionally(error);
        }

        /** Whether the request still waits for an answer. */
        boolean open() {
            return !future.isDone();
        }

        /** Whether somebody called {@code cancel}. */
        boolean cancelRequested() {
            return future.cancelRequested;
        }

        /** Whether the request was cancelled before it was answered. */
        boolean cancelled() {
            return future.isCancelled();
        }
    }

    private static final class RequestFuture extends CompletableFuture<Boolean> {

        private final boolean cancellable;
        private volatile boolean cancelRequested;

        private RequestFuture(boolean cancellable) {
            this.cancellable = cancellable;
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            cancelRequested = true;
            return cancellable && super.cancel(mayInterruptIfRunning);
        }
    }
}
