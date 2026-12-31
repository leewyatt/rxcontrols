package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Helpers for tests that need real animation pulses: run code on the FX thread,
 * show a root in a real window, and let time pass on the test thread so the
 * animation timer keeps pulsing in between.
 */
public final class PulseTestSupport {

    private PulseTestSupport() {
    }

    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        // Closing a test's window must not shut the toolkit down for the next test.
        Platform.setImplicitExit(false);
    }

    public static <T> T onFx(Callable<T> task) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                result.set(task.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
        return result.get();
    }

    public static void runFx(Runnable task) throws InterruptedException {
        onFx(() -> {
            task.run();
            return null;
        });
    }

    /** Shows {@code root} in a new window; call on the FX thread. */
    public static Stage show(Parent root) {
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 240.0, 240.0));
        stage.show();
        return stage;
    }

    /** Lets real pulses run for about {@code millis} milliseconds. */
    public static void waitPulses(long millis) throws InterruptedException {
        Thread.sleep(millis);
    }
}
