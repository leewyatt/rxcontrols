package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Base class for tests that drive pipelines on the JavaFX Application Thread.
 */
abstract class RXStreamsTestBase {

    private static final long TIMEOUT_SECONDS = 10;
    private static final long POLL_MILLIS = 10;

    /**
     * An action that may throw.
     */
    @FunctionalInterface
    interface FxAction {
        void run() throws Exception;
    }

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // The toolkit is shared by all test classes in the JVM.
        }
        Platform.setImplicitExit(false);
    }

    /**
     * Runs an action on the FX thread and waits for it; a failure is rethrown in the calling thread.
     */
    static void onFx(FxAction action) {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            assertTrue(done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "FX thread did not respond");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        }
        Throwable thrown = failure.get();
        if (thrown instanceof Error error) {
            throw error;
        }
        if (thrown instanceof RuntimeException runtime) {
            throw runtime;
        }
        if (thrown != null) {
            throw new IllegalStateException(thrown);
        }
    }

    /**
     * Waits until everything that is currently queued on the FX thread has run.
     */
    static void flushFx() {
        onFx(() -> { });
    }

    /**
     * Polls a condition on the FX thread until it holds.
     */
    static void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            boolean[] holds = new boolean[1];
            onFx(() -> holds[0] = condition.getAsBoolean());
            if (holds[0]) {
                return;
            }
            sleep(POLL_MILLIS);
        }
        fail("condition not met within " + TIMEOUT_SECONDS + " seconds");
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        }
    }

    /**
     * Completes a future from a background thread and waits until that thread has finished, so that the
     * resulting hand-over to the FX thread is already queued when this method returns.
     */
    static <T> void completeInBackground(CompletableFuture<T> future, T value) {
        runInBackground(() -> future.complete(value));
    }

    static void failInBackground(CompletableFuture<?> future, Throwable error) {
        runInBackground(() -> future.completeExceptionally(error));
    }

    static void runInBackground(Runnable action) {
        Thread thread = new Thread(action, "rxstreams-test-background");
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        }
    }

    /**
     * A future that stands for work that cannot be stopped: {@code cancel} has no effect on it.
     */
    static <T> CompletableFuture<T> uncancellable() {
        return new CompletableFuture<>() {
            @Override
            public boolean cancel(boolean mayInterruptIfRunning) {
                return false;
            }
        };
    }

    /**
     * Collects what a subscriber receives.
     */
    static final class Recorder<T> {
        final List<T> values = new ArrayList<>();
        final List<Throwable> errors = new ArrayList<>();
        final List<Boolean> onFxThread = new ArrayList<>();

        void onNext(T value) {
            values.add(value);
            onFxThread.add(Platform.isFxApplicationThread());
        }

        void onError(Throwable error) {
            errors.add(error);
            onFxThread.add(Platform.isFxApplicationThread());
        }
    }
}
