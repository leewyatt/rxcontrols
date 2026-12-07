package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

/**
 * The two things asynchronous rules need from the platform: a timer, and a
 * way back to the JavaFX Application Thread. Tests replace it with a clock
 * they move by hand. Forms without asynchronous rules never use it.
 */
interface ValidationClock {

    /** The clock of a running JavaFX application. */
    ValidationClock FX = new ValidationClock() {
        @Override
        public Runnable schedule(Duration delay, Runnable task) {
            PauseTransition timer = new PauseTransition(delay);
            timer.setOnFinished(event -> task.run());
            timer.play();
            return timer::stop;
        }

        @Override
        public void runLater(Runnable task) {
            Platform.runLater(task);
        }
    };

    /**
     * Runs a task on the JavaFX Application Thread after a delay.
     *
     * @param delay the time to wait, positive
     * @param task  the task
     * @return stops the timer if the task has not run yet
     */
    Runnable schedule(Duration delay, Runnable task);

    /**
     * Hands a task over to the JavaFX Application Thread. May be called from
     * any thread.
     *
     * @param task the task
     */
    void runLater(Runnable task);
}
