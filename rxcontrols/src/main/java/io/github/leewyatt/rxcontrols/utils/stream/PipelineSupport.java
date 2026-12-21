package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.application.Platform;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.function.IntFunction;

/**
 * Checks and helpers shared by the stream implementations.
 */
final class PipelineSupport {

    private PipelineSupport() {
    }

    /**
     * Fails when the caller is not on the JavaFX Application Thread.
     *
     * @param operation the operation being attempted, used in the message
     */
    static void checkFxThread(String operation) {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException(operation + " must be called on the JavaFX Application Thread, but was"
                    + " called on \"" + Thread.currentThread().getName() + "\". Use RXSubject.post(...) to hand"
                    + " values over from a background thread.");
        }
    }

    /**
     * Validates a time argument: it must be non-null, finite and not negative.
     *
     * @param duration the duration to check
     * @param name     the parameter name, used in the message
     * @return the given duration
     */
    static Duration requireValid(Duration duration, String name) {
        Objects.requireNonNull(duration, name + " cannot be null");
        if (duration.isUnknown() || duration.isIndefinite() || duration.lessThan(Duration.ZERO)) {
            throw new IllegalArgumentException(name + " must be a finite, non-negative duration: " + duration);
        }
        return duration;
    }

    /**
     * Hands a failure of subscriber code to the current thread's uncaught exception handler.
     *
     * @param failure the exception thrown by the subscriber
     */
    static void reportUncaught(Throwable failure) {
        Thread thread = Thread.currentThread();
        thread.getUncaughtExceptionHandler().uncaughtException(thread, failure);
    }

    /**
     * Wraps a subscription that comes from user code, so that an exception thrown while ending it is reported
     * instead of interrupting the release of the rest of a pipeline.
     *
     * @param subscription the subscription to protect
     * @return a subscription that never throws
     */
    static RXSubscription guarded(RXSubscription subscription) {
        Objects.requireNonNull(subscription, "subscription cannot be null");
        return () -> {
            try {
                subscription.unsubscribe();
            } catch (RuntimeException e) {
                reportUncaught(e);
            }
        };
    }

    /**
     * Releases what a subscription had set up when a later step of setting it up failed. The caller of
     * {@code subscribe} receives no handle in that case, so nobody else could release it. A failure of the release
     * itself is attached to the original failure, which the caller of this method rethrows.
     *
     * @param failure the failure that interrupted the set-up
     * @param partial ends what was set up before the failure
     */
    static void releaseAfter(Throwable failure, RXSubscription partial) {
        try {
            partial.unsubscribe();
        } catch (RuntimeException | Error e) {
            if (e != failure) {
                failure.addSuppressed(e);
            }
        }
    }

    /**
     * Subscribes several sources one after the other. If one of them fails, the sources subscribed before it are
     * released and the failure is passed on.
     *
     * @param count     the number of sources
     * @param subscribe subscribes the source at the given index
     * @return a handle that ends all the subscriptions, in the order in which they were made
     */
    static RXSubscription subscribeAll(int count, IntFunction<RXSubscription> subscribe) {
        RXSubscription[] subscriptions = new RXSubscription[count];
        for (int i = 0; i < count; i++) {
            try {
                subscriptions[i] = subscribe.apply(i);
            } catch (RuntimeException | Error e) {
                releaseAfter(e, RXSubscription.combine(Arrays.copyOf(subscriptions, i)));
                throw e;
            }
        }
        return RXSubscription.combine(subscriptions);
    }

    /**
     * Strips the wrappers that {@code CompletableFuture} adds around the real cause of a failure.
     *
     * @param error the error reported by a future
     * @return the underlying cause
     */
    static Throwable unwrap(Throwable error) {
        Throwable current = error;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
