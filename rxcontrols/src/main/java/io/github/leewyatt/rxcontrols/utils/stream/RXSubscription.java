package io.github.leewyatt.rxcontrols.utils.stream;

import java.util.Objects;

/**
 * The handle returned by {@code subscribe}. Calling {@link #unsubscribe()} stops the pipeline and releases
 * everything it holds: listeners, timers and running tasks.
 *
 * <p>This is not {@code javafx.util.Subscription}, which exists from JavaFX 21 on. Where that type is wanted, a
 * method reference converts one into the other: {@code subscription::unsubscribe}.
 */
@FunctionalInterface
public interface RXSubscription {

    /**
     * A subscription that holds nothing.
     */
    RXSubscription EMPTY = () -> { };

    /**
     * Ends the subscription. Calling it again has no effect.
     */
    void unsubscribe();

    /**
     * Combines this subscription with another one.
     *
     * @param other the subscription to end together with this one
     * @return a subscription that ends both
     * @throws NullPointerException if {@code other} is {@code null}
     */
    default RXSubscription and(RXSubscription other) {
        Objects.requireNonNull(other, "other cannot be null");
        return combine(this, other);
    }

    /**
     * Combines several subscriptions into one. If one of them throws, the remaining ones are still ended and the
     * first exception is rethrown afterwards, with any later ones attached as suppressed.
     *
     * @param subscriptions the subscriptions to end together
     * @return a subscription that ends all of them, in the given order
     * @throws NullPointerException if {@code subscriptions} or one of its elements is {@code null}
     */
    static RXSubscription combine(RXSubscription... subscriptions) {
        Objects.requireNonNull(subscriptions, "subscriptions cannot be null");
        RXSubscription[] copy = subscriptions.clone();
        for (RXSubscription subscription : copy) {
            Objects.requireNonNull(subscription, "subscriptions cannot contain null");
        }
        return () -> {
            RuntimeException failure = null;
            for (RXSubscription subscription : copy) {
                try {
                    subscription.unsubscribe();
                } catch (RuntimeException e) {
                    if (failure == null) {
                        failure = e;
                    } else if (e != failure) {
                        // An exception cannot suppress itself; the same instance may be thrown more than once.
                        failure.addSuppressed(e);
                    }
                }
            }
            if (failure != null) {
                throw failure;
            }
        };
    }
}
