package io.github.leewyatt.rxcontrols.samples.support;

import io.github.leewyatt.rxcontrols.RXFileUploadView;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Pretend uploads for the {@link RXFileUploadView} samples: a timer moves the progress
 * and ends each attempt. The files are not opened, and nothing leaves the computer.
 * A sample that goes out of view cancels its uploads, which ends the timer as well.
 * An application would send the file here instead; the class documentation of
 * {@code RXFileUploadView} shows how.
 */
public final class SimulatedUploads {

    private static final long STEP_MILLIS = 80L;
    // A sample is watched: a small file must not be over at once, nor a large one take minutes.
    private static final double MIN_SECONDS = 0.8;
    private static final double MAX_SECONDS = 12.0;
    private static final double FAILURE_POINT = 0.6;

    private final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "simulated-uploads");
        thread.setDaemon(true);
        return thread;
    });
    private final Random random = new Random();
    private final String failureMessage;

    private double bytesPerSecond = 1_500_000.0;
    private double failureRate;
    private int lastId;

    /**
     * Creates the uploads; none of them fails until a failure rate is set.
     *
     * @param failureMessage the reason a failed upload gives
     */
    public SimulatedUploads(String failureMessage) {
        this.failureMessage = failureMessage;
        // The thread ends soon after the last upload, so a sample has nothing to close.
        timer.setKeepAliveTime(1L, TimeUnit.SECONDS);
        timer.allowCoreThreadTimeOut(true);
        timer.setRemoveOnCancelPolicy(true);
    }

    /**
     * Sets how fast files are uploaded. The time of an upload stays within limits
     * that suit a sample. Applies to the attempts started from now on.
     *
     * @param value the bytes each upload sends in a second
     */
    public void setBytesPerSecond(double value) {
        bytesPerSecond = value;
    }

    /**
     * Sets how many of the attempts started from now on fail.
     *
     * @param value the share that fails, from 0 to 1
     */
    public void setFailureRate(double value) {
        failureRate = value;
    }

    /**
     * Pretends to upload a file. Fits {@link RXFileUploadView#uploadHandlerProperty()}.
     *
     * @param run the attempt
     * @return a stage that completes with a made-up id of the file
     */
    public CompletionStage<String> upload(RXFileUploadView.Run run) {
        double seconds = run.getItem().getSize() / bytesPerSecond;
        double steps = Math.max(MIN_SECONDS, Math.min(seconds, MAX_SECONDS)) * 1000.0 / STEP_MILLIS;
        boolean fails = random.nextDouble() < failureRate;
        String id = "file-" + ++lastId;
        CompletableFuture<String> stage = new CompletableFuture<>();
        int[] step = new int[1];
        ScheduledFuture<?> transfer = timer.scheduleAtFixedRate(() -> {
            double progress = Math.min(++step[0] / steps, 1.0);
            run.updateProgress(progress);
            if (fails && progress >= FAILURE_POINT) {
                run.fail(failureMessage);
                stage.cancel(false);
            } else if (progress >= 1.0) {
                stage.complete(id);
            }
        }, STEP_MILLIS, STEP_MILLIS, TimeUnit.MILLISECONDS);
        // The control cancels the stage together with the attempt.
        stage.whenComplete((result, error) -> transfer.cancel(false));
        return stage;
    }
}
