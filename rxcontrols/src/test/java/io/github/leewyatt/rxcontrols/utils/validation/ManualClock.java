package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.util.Duration;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * A clock that only moves when the test says so, and a queue that stands for
 * the tasks waiting for the JavaFX Application Thread. With it a timing
 * scenario runs on one thread, in an order the test fully controls.
 */
final class ManualClock implements ValidationClock {

    private final List<Timer> timers = new ArrayList<>();
    private final Deque<Runnable> queued = new ArrayDeque<>();
    private long now;
    private long nextId;

    @Override
    public Runnable schedule(Duration delay, Runnable task) {
        Timer timer = new Timer(now + (long) delay.toMillis(), nextId++, task);
        timers.add(timer);
        return () -> timers.remove(timer);
    }

    @Override
    public void runLater(Runnable task) {
        queued.add(task);
    }

    /** Moves the clock forward and runs the timers that become due, in the order they are due. */
    void advance(long millis) {
        long target = now + millis;
        while (true) {
            Timer due = timers.stream()
                    .filter(timer -> timer.dueAt <= target)
                    .min(Comparator.comparingLong(Timer::dueAt).thenComparingLong(Timer::id))
                    .orElse(null);
            if (due == null) {
                break;
            }
            timers.remove(due);
            now = Math.max(now, due.dueAt);
            due.task.run();
        }
        now = target;
    }

    /** Runs the tasks waiting for the JavaFX Application Thread, including the ones they queue. */
    void runQueued() {
        while (!queued.isEmpty()) {
            queued.poll().run();
        }
    }

    int queuedCount() {
        return queued.size();
    }

    /** How many timers have neither fired nor been stopped. */
    int timerCount() {
        return timers.size();
    }

    private record Timer(long dueAt, long id, Runnable task) {
    }
}
