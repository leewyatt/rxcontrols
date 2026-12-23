package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBarSpinner;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.animation.page.AnimBounce;
import io.github.leewyatt.rxcontrols.animation.page.AnimCube;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimFlip;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.AnimWipe;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXTaskButton page: the four faces side by side, work of different lengths, a
 * progress ring that fills, texts and icons, retry, cancelling, the pending state
 * on its own, custom indicators, colored buttons and swap animations.
 * All work is a timer or a sleeping thread; nothing is sent anywhere.
 */
public final class RXTaskButtonSamples {

    private static final long WORK_MILLIS = 1500L;
    private static final int PROGRESS_STEPS = 10;
    private static final long STEP_MILLIS = 220L;

    private RXTaskButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXTaskButton.description"),
                List.of(example("RXTaskButton.usage1"),
                        example("RXTaskButton.usage2")),
                List.of(
                        SampleCard.wide(example("RXTaskButton.states.title"),
                                example("RXTaskButton.states.hint"),
                                states(life)),
                        SampleCard.medium(example("RXTaskButton.fastAndSlow.title"),
                                example("RXTaskButton.fastAndSlow.hint"),
                                row(timed("50 ms", 50.0), timed("220 ms", 220.0), timed("300 ms", 300.0),
                                        timed("2 s", 2000.0))),
                        SampleCard.medium(example("RXTaskButton.progress.title"),
                                example("RXTaskButton.progress.hint"),
                                row(upload(), export())),
                        SampleCard.medium(example("RXTaskButton.textAndIcons.title"),
                                example("RXTaskButton.textAndIcons.hint"),
                                row(withTexts(), iconOnly(), iconAndText())),
                        SampleCard.medium(example("RXTaskButton.failAndRetry.title"),
                                example("RXTaskButton.failAndRetry.hint"),
                                retry()),
                        SampleCard.medium(example("RXTaskButton.cancellable.title"),
                                example("RXTaskButton.cancellable.hint"),
                                cancellable()),
                        SampleCard.medium(example("RXTaskButton.pendingStateOnly.title"),
                                example("RXTaskButton.pendingStateOnly.hint"),
                                pendingOnly()),
                        SampleCard.medium(example("RXTaskButton.customIndicator.title"),
                                example("RXTaskButton.customIndicator.hint"),
                                row(dots(), bars())),
                        SampleCard.medium(example("RXTaskButton.colors.title"),
                                example("RXTaskButton.colors.hint"),
                                row(solid(ui("common.publish"), ui("common.published"), "primary"),
                                        solid(ui("common.approve"), ui("RXTaskButton.approved"), "success"),
                                        solid(ui("common.delete"), ui("common.deleted"), "danger"))),
                        SampleCard.wide(example("RXTaskButton.animatedSwap.title"),
                                example("RXTaskButton.animatedSwap.hint"),
                                animated(ui("common.slide"), new AnimSlide(Orientation.VERTICAL)),
                                animated(ui("common.flip"), new AnimFlip(Orientation.HORIZONTAL)),
                                animated(ui("common.cube"), new AnimCube(Orientation.VERTICAL)),
                                animated(ui("common.bounce"), new AnimBounce(Orientation.VERTICAL)),
                                animated(ui("common.fade"), new AnimFade()),
                                animated(ui("common.wipe"), new AnimWipe()))),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(Node... nodes) {
        HBox row = new HBox(10.0, nodes);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // Stands in for the callback of real work.
    private static void after(double millis, Runnable callback) {
        PauseTransition pause = new PauseTransition(Duration.millis(millis));
        pause.setOnFinished(event -> callback.run());
        pause.play();
    }

    private static RXTaskButton succeeding(String text, double millis) {
        RXTaskButton button = new RXTaskButton(text);
        button.setOnAction(event -> {
            RXTaskButton.Run run = button.start();
            after(millis, run::succeed);
        });
        return button;
    }

    // ==================== States ====================

    private static Node states(SampleLifecycle life) {
        RXTaskButton idle = saveButton();
        runOnClick(idle, WORK_MILLIS, () -> true);

        // Longer work, so the pending face can be looked at; chance decides
        // how it ends. A run starts each time the page opens, unless one is
        // still under way.
        RXTaskButton pending = saveButton();
        runOnClick(pending, 5000.0, () -> ThreadLocalRandom.current().nextBoolean());
        life.whenShown(() -> {
            if (!pending.isRunning()) {
                pending.fire();
            }
        });

        // An indefinite duration keeps a result face until the next run.
        RXTaskButton failed = saveButton();
        failed.setFailedDuration(Duration.INDEFINITE);
        runOnClick(failed, WORK_MILLIS, () -> false);
        failed.start().fail();

        RXTaskButton succeeded = saveButton();
        succeeded.setSucceededDuration(Duration.INDEFINITE);
        runOnClick(succeeded, WORK_MILLIS, () -> true);
        succeeded.start().succeed();

        HBox row = new HBox(32.0, withState(idle), withState(pending), withState(failed), withState(succeeded));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXTaskButton saveButton() {
        RXTaskButton button = new RXTaskButton(ui("common.save"));
        button.setPendingText(ui("common.savingProgress"));
        button.setSucceededText(ui("common.saved"));
        button.setFailedText(ui("RXTaskButton.notSaved"));
        return button;
    }

    // Every click runs the work once more; the supplier says how that run ends.
    private static void runOnClick(RXTaskButton button, double millis, BooleanSupplier succeeds) {
        button.setOnAction(event -> {
            RXTaskButton.Run run = button.start();
            after(millis, succeeds.getAsBoolean() ? run::succeed : run::fail);
        });
    }

    private static Node withState(RXTaskButton button) {
        Label state = new Label();
        state.getStyleClass().add("caption");
        state.textProperty().bind(Bindings.createStringBinding(() -> title(button.getState()),
                button.stateProperty()));
        VBox box = new VBox(8.0, button, state);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // PENDING -> "Pending"
    private static String title(RXTaskButton.State state) {
        return switch (state) {
            case IDLE -> ui("RXTaskButton.idle");
            case PENDING -> ui("RXTaskButton.pending");
            case SUCCEEDED -> ui("RXTaskButton.succeeded");
            case FAILED -> ui("RXTaskButton.failed");
        };
    }

    // ==================== Fast and slow ====================

    private static Node timed(String text, double millis) {
        RXTaskButton button = succeeding(text, millis);
        button.setSucceededText(ui("common.done"));
        return button;
    }

    // ==================== Progress ====================

    private static Node upload() {
        RXTaskButton button = new RXTaskButton(ui("common.upload"), ButtonIcons.icon("upload-icon"));
        button.setPendingText(ui("RXTaskButton.uploading"));
        button.setSucceededText(ui("RXTaskButton.uploaded"));
        button.setOnAction(event -> {
            Task<Void> upload = new Task<>() {
                @Override
                protected Void call() throws InterruptedException {
                    for (int step = 0; step <= PROGRESS_STEPS; step++) {
                        updateProgress(step, PROGRESS_STEPS);
                        Thread.sleep(STEP_MILLIS);
                    }
                    return null;
                }
            };
            // The button follows the task; running it stays with the application.
            button.track(upload);
            Thread thread = new Thread(upload, "upload-sample");
            thread.setDaemon(true);
            thread.start();
        });
        return button;
    }

    private static Node export() {
        RXTaskButton button = new RXTaskButton(ui("RXTaskButton.export"), ButtonIcons.icon("download-icon"));
        button.setPendingText(ui("RXTaskButton.exporting"));
        button.setSucceededText(ui("RXTaskButton.exported"));
        button.setOnAction(event -> {
            RXTaskButton.Run run = button.start();
            after(1200.0, () -> reportInSteps(run));
        });
        return button;
    }

    private static void reportInSteps(RXTaskButton.Run run) {
        int[] step = {0};
        Timeline work = new Timeline(new KeyFrame(Duration.millis(STEP_MILLIS), event -> {
            step[0]++;
            run.updateProgress(step[0] / (double) PROGRESS_STEPS);
        }));
        work.setCycleCount(PROGRESS_STEPS);
        work.setOnFinished(event -> after(350.0, run::succeed));
        work.play();
    }

    // ==================== Text and icons ====================

    private static Node withTexts() {
        RXTaskButton button = succeeding(ui("common.save"), WORK_MILLIS);
        button.setPendingText(ui("common.savingProgress"));
        button.setSucceededText(ui("common.saved"));
        return button;
    }

    private static Node iconOnly() {
        RXTaskButton button = succeeding(null, WORK_MILLIS);
        button.setGraphic(ButtonIcons.icon("share-icon"));
        button.setAccessibleText(ui("common.share"));
        return button;
    }

    private static Node iconAndText() {
        RXTaskButton button = succeeding(ui("common.share"), WORK_MILLIS);
        button.setGraphic(ButtonIcons.icon("share-icon"));
        button.setPendingText(ui("RXTaskButton.sharing"));
        button.setSucceededText(ui("RXTaskButton.shared"));
        return button;
    }

    // ==================== Fail and retry ====================

    private static Node retry() {
        RXTaskButton button = new RXTaskButton(ui("RXTaskButton.connect"));
        button.setPendingText(ui("RXTaskButton.connecting"));
        button.setFailedText(ui("common.retry"));
        button.setOnAction(event -> button.track(failingRequest()));
        return button;
    }

    // Completes exceptionally on a background thread, like a request that fails.
    private static CompletableFuture<Void> failingRequest() {
        return CompletableFuture.runAsync(() -> {
            throw new IllegalStateException(ui("RXTaskButton.noConnection"));
        }, CompletableFuture.delayedExecutor(WORK_MILLIS, TimeUnit.MILLISECONDS));
    }

    // ==================== Cancellable ====================

    private static Node cancellable() {
        HBox row = new HBox(32.0, labelled(download(true), ui("RXTaskButton.cancellable")),
                labelled(download(false), ui("RXTaskButton.notCancellable")));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXTaskButton download(boolean cancellable) {
        RXTaskButton button = succeeding(ui("common.download"), 5000.0);
        button.setGraphic(ButtonIcons.icon("download-icon"));
        button.setCancellable(cancellable);
        button.setPendingText(ui("RXTaskButton.downloading"));
        button.setSucceededText(ui("RXTaskButton.downloaded"));
        return button;
    }

    private static Node labelled(Node node, String text) {
        Label label = new Label(text);
        label.getStyleClass().add("caption");
        VBox box = new VBox(8.0, node, label);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Pending state only ====================

    private static Node pendingOnly() {
        RXTaskButton button = new RXTaskButton(ui("RXTaskButton.applySettings"));
        button.setSucceededDuration(Duration.ZERO);
        button.setFailedDuration(Duration.ZERO);
        button.setOnAction(event -> {
            RXTaskButton.Run run = button.start();
            after(WORK_MILLIS, () -> {
                run.succeed();
                RXSnackbars.success(button, ui("RXTaskButton.settingsApplied"));
            });
        });
        return button;
    }

    // ==================== Custom indicator ====================

    private static Node dots() {
        RXDotPulse indicator = new RXDotPulse();
        indicator.setDotSize(4.0);
        indicator.setDotGap(3.0);
        RXTaskButton button = succeeding(ui("common.send"), 2500.0);
        button.setPendingIndicator(decorative(indicator));
        button.setSucceededText(ui("common.sent"));
        return button;
    }

    private static Node bars() {
        RXBarSpinner indicator = new RXBarSpinner();
        indicator.setBarWidth(3.0);
        indicator.setBarHeight(14.0);
        indicator.setBarGap(2.0);
        RXTaskButton button = succeeding(ui("RXTaskButton.record"), 2500.0);
        button.setPendingIndicator(decorative(indicator));
        button.setPendingText(ui("RXTaskButton.listening"));
        button.setSucceededText(ui("RXTaskButton.recorded"));
        return button;
    }

    // A control inside the button would otherwise take the Tab key and the
    // clicks that land on it.
    private static Node decorative(Node indicator) {
        indicator.setFocusTraversable(false);
        indicator.setMouseTransparent(true);
        return indicator;
    }

    // ==================== Colors ====================

    private static Node solid(String text, String succeededText, String color) {
        RXTaskButton button = succeeding(text, WORK_MILLIS);
        button.setSucceededText(succeededText);
        button.getStyleClass().addAll("solid", color);
        return button;
    }

    // ==================== Animated swap ====================

    private static Node animated(String name, PageAnimation animation) {
        RXTaskButton button = succeeding(name, WORK_MILLIS);
        button.setSucceededText(ui("common.done"));
        button.setAnimation(animation);
        button.setPrefWidth(110.0);
        return button;
    }
}
