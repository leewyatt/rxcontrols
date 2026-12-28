package io.github.leewyatt.rxcontrols.utils.stream;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link RXSubscription}: combining handles, and what happens when ending one of them fails.
 */
class RXSubscriptionTest {

    @Test
    void combineEndsEverySubscriptionInOrder() {
        List<String> log = new ArrayList<>();
        RXSubscription combined = RXSubscription.combine(() -> log.add("a"), () -> log.add("b"));

        combined.unsubscribe();

        assertEquals(List.of("a", "b"), log);
    }

    @Test
    void andEndsBothSubscriptions() {
        List<String> log = new ArrayList<>();
        RXSubscription first = () -> log.add("first");

        first.and(() -> log.add("second")).unsubscribe();

        assertEquals(List.of("first", "second"), log);
    }

    @Test
    void combineEndsTheRemainingSubscriptionsWhenOneThrows() {
        List<String> log = new ArrayList<>();
        RXSubscription combined = RXSubscription.combine(
                () -> {
                    throw new IllegalStateException("first");
                },
                () -> log.add("b"),
                () -> {
                    throw new IllegalStateException("third");
                });

        IllegalStateException thrown = assertThrows(IllegalStateException.class, combined::unsubscribe);

        assertEquals(List.of("b"), log);
        assertEquals("first", thrown.getMessage());
        assertEquals(1, thrown.getSuppressed().length);
    }

    @Test
    void combineCopesWithTheSameExceptionBeingThrownTwice() {
        List<String> log = new ArrayList<>();
        IllegalStateException shared = new IllegalStateException("shared");
        RXSubscription failing = () -> {
            throw shared;
        };
        RXSubscription combined = RXSubscription.combine(failing, failing, () -> log.add("last"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class, combined::unsubscribe);

        assertEquals(List.of("last"), log);
        assertSame(shared, thrown);
    }

    @Test
    void emptyDoesNothingAndNullsAreRejected() {
        RXSubscription.EMPTY.unsubscribe();

        assertThrows(NullPointerException.class, () -> RXSubscription.combine((RXSubscription) null));
        assertThrows(NullPointerException.class, () -> RXSubscription.EMPTY.and(null));
    }
}
