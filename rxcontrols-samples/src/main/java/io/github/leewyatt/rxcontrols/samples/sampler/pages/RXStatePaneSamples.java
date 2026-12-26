package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXStatePane page: fast and slow requests with an anti-flicker delay, the default
 * empty and error views with retry, an import with determinate progress, a background
 * save that keeps the editor usable and a custom empty view.
 */
public final class RXStatePaneSamples {

    private static final double PANE_WIDTH = 360.0;
    private static final double PANE_HEIGHT = 220.0;
    private static final int CONTACT_COUNT = 40;

    private RXStatePaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXStatePane.description"),
                List.of(example("RXStatePane.usage1"),
                        example("RXStatePane.usage2")),
                List.of(
                        SampleCard.large(example("RXStatePane.fastAndSlowRequests.title"),
                                example("RXStatePane.fastAndSlowRequests.hint"),
                                requests()),
                        SampleCard.large(example("RXStatePane.errorAndRetry.title"),
                                example("RXStatePane.errorAndRetry.hint"),
                                retry()),
                        SampleCard.large(example("RXStatePane.emptyResult.title"),
                                example("RXStatePane.emptyResult.hint"),
                                empty()),
                        SampleCard.large(example("RXStatePane.importWithProgress.title"),
                                example("RXStatePane.importWithProgress.hint"),
                                importing()),
                        SampleCard.large(example("RXStatePane.savingInTheBackground.title"),
                                example("RXStatePane.savingInTheBackground.hint"),
                                saving()),
                        SampleCard.large(example("RXStatePane.customEmptyView.title"),
                                example("RXStatePane.customEmptyView.hint"),
                                customEmpty())),
                FeedbackKit.STYLESHEET);
    }

    private static RXStatePane pane(Node content) {
        RXStatePane pane = new RXStatePane();
        pane.setContent(content);
        pane.getStyleClass().add("sample-panel");
        pane.setPrefSize(PANE_WIDTH, PANE_HEIGHT);
        pane.setMinHeight(PANE_HEIGHT);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    private static Node rows(String... lines) {
        VBox list = new VBox(0.0);
        for (int i = 0; i + 1 < lines.length; i += 2) {
            VBox texts = new VBox(2.0, text(lines[i], "copy-strong"), text(lines[i + 1], "muted"));
            HBox row = new HBox(12.0, icon("file-icon"), texts);
            row.getStyleClass().add("panel-row");
            row.setAlignment(Pos.CENTER_LEFT);
            list.getChildren().add(row);
        }
        return list;
    }

    private static Node articles() {
        return rows(ui("common.designingCalmInterfaces"), ui("RXStatePane.6MinRead"),
                ui("RXStatePane.aFieldGuideToEmptyStates"), ui("RXStatePane.4MinRead"),
                ui("RXStatePane.loadingWithoutTheFlicker"), ui("RXStatePane.8MinRead"));
    }

    private static Node withActions(Node pane, Node... actions) {
        HBox bar = new HBox(8.0, actions);
        bar.setAlignment(Pos.CENTER);
        VBox box = new VBox(14.0, pane, bar);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Fast and slow requests ====================

    private static Node requests() {
        RXStatePane pane = pane(articles());
        pane.setLoadingText(ui("RXStatePane.fetchingArticles"));
        pane.setLoadingDelay(Duration.millis(300.0));
        pane.setLoadingMinDuration(Duration.millis(600.0));
        RXButton fast = plain(ui("RXStatePane.fastRequest01S"));
        fast.setOnAction(event -> fetch(pane, Duration.millis(100.0)));
        RXButton slow = solid(ui("RXStatePane.slowRequest15S"), "indigo");
        slow.setOnAction(event -> fetch(pane, Duration.seconds(1.5)));
        return withActions(pane, fast, slow);
    }

    private static void fetch(RXStatePane pane, Duration latency) {
        pane.showLoading();
        PauseTransition wait = new PauseTransition(latency);
        wait.setOnFinished(event -> {
            pane.hideLoading();
            pane.showContent();
        });
        wait.play();
    }

    // ==================== Error and retry ====================

    private static Node retry() {
        RXStatePane pane = pane(rows(ui("RXStatePane.order2041"), ui("RXStatePane.shippedToday"),
                ui("RXStatePane.order2038"), ui("common.delivered"),
                ui("RXStatePane.order2032"), ui("common.delivered")));
        pane.setLoadingText(ui("RXStatePane.tryingAgain"));
        pane.setOnRetry(event -> fetch(pane, Duration.seconds(1.2)));
        pane.showError();
        RXButton fail = plain(ui("RXStatePane.failAgain"));
        fail.setOnAction(event -> pane.showError());
        fail.disableProperty().bind(pane.stateProperty().isEqualTo(RXStatePane.State.ERROR));
        FocusHandOff.onDisable(fail, pane);
        return withActions(pane, fail);
    }

    // ==================== Empty result ====================

    private static Node empty() {
        RXStatePane pane = pane(rows("invoice-1042.pdf", ui("common.paid"), "invoice-1043.pdf", ui("RXStatePane.dueIn5Days"),
                "invoice-1044.pdf", ui("common.draft")));
        pane.showEmpty();
        RXButton show = solid(ui("RXStatePane.showInvoices"), "teal");
        show.setOnAction(event -> pane.showContent());
        RXButton clear = plain(ui("RXStatePane.deleteAll"));
        clear.setOnAction(event -> pane.showEmpty());
        show.disableProperty().bind(pane.stateProperty().isEqualTo(RXStatePane.State.CONTENT));
        clear.disableProperty().bind(pane.stateProperty().isEqualTo(RXStatePane.State.EMPTY));
        FocusHandOff.onDisable(show, clear);
        FocusHandOff.onDisable(clear, show);
        return withActions(pane, show, clear);
    }

    // ==================== Import with progress ====================

    private static Node importing() {
        RXStatePane pane = pane(rows(SampleAuthor.NAME, SampleAuthor.X_HANDLE, ui("common.designTeam"), ui("RXStatePane.12Members"),
                ui("RXStatePane.supportDesk"), "support@example.com"));
        RXButton start = solid(ui("RXStatePane.importContacts"), "orange");
        start.setGraphic(icon("upload-icon"));
        FocusHandOff.onDisable(start, pane);
        start.setOnAction(event -> {
            start.setDisable(true);
            pane.setProgress(0.0);
            pane.showLoading();
            Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(3.0),
                    new KeyValue(pane.progressProperty(), 1.0)));
            timeline.setOnFinished(done -> {
                pane.hideLoading();
                start.setDisable(false);
            });
            timeline.play();
        });
        String importing = ui("RXStatePane.importing");
        pane.progressProperty().addListener((obs, oldValue, newValue) -> {
            long imported = Math.round(newValue.doubleValue() * CONTACT_COUNT);
            pane.setLoadingText(importing.formatted(imported, CONTACT_COUNT));
        });
        return withActions(pane, start);
    }

    // ==================== Saving in the background ====================

    private static Node saving() {
        TextArea editor = new TextArea(ui("RXStatePane.meetingNotesShipTheBetaOn"));
        editor.setWrapText(true);
        RXStatePane pane = pane(editor);
        pane.setDimmed(false);
        pane.setBlocking(false);
        pane.setLoadingText(ui("common.saving"));
        RXButton save = solid(ui("common.save"), "violet");
        save.setOnAction(event -> fetch(pane, Duration.seconds(2.0)));
        return withActions(pane, text(ui("RXStatePane.keepTypingWhileItSaves"), "muted"), spacer(), save);
    }

    // ==================== Custom empty view ====================

    private static Node customEmpty() {
        RXStatePane pane = pane(rows(ui("common.websiteRedesign"), ui("RXStatePane.dueNextWeek"), ui("common.mobileApp"),
                ui("RXStatePane.inReview"),
                ui("common.brandRefresh"), ui("common.planning")));
        Region graphic = icon("folder-icon");
        graphic.getStyleClass().addAll("hero", "amber");
        RXPlaceholder placeholder = new RXPlaceholder(ui("RXStatePane.noProjectsYet"), graphic);
        placeholder.setDescription(ui("RXStatePane.projectsGroupYourBoardsAndFiles"));
        RXButton create = solid(ui("RXStatePane.createProject"), "amber");
        placeholder.getActions().add(create);
        pane.setEmptyContent(placeholder);
        pane.showEmpty();
        RXButton reset = plain(ui("RXStatePane.archiveAll"));
        reset.disableProperty().bind(pane.stateProperty().isEqualTo(RXStatePane.State.EMPTY));
        FocusHandOff.onDisable(reset, pane);
        // The empty view, Create project with it, goes away with the projects back, so
        // the focus moves on to Archive all, which comes back with them.
        create.setOnAction(event -> {
            pane.showContent();
            reset.requestFocus();
        });
        reset.setOnAction(event -> pane.showEmpty());
        return withActions(pane, reset);
    }
}
