package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSnackbarHost;
import io.github.leewyatt.rxcontrols.RXSnackbarRequest;
import io.github.leewyatt.rxcontrols.RXSnackbarSeverity;
import io.github.leewyatt.rxcontrols.RXSnackbarStrategy;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXSnackbarHost page: every card is a small screen with an RXOverlayPane and
 * so a host of its own, showing undo after a delete, the four severities,
 * host positions, queue and replace, a message that stays until closed and a bar with
 * custom content.
 */
public final class RXSnackbarHostSamples {

    private static final double SCREEN_WIDTH = 420.0;
    private static final double SCREEN_HEIGHT = 240.0;
    private static final String OFFLINE_KEY = "offline";
    private static final String UPLOAD_KEY = "upload";

    private RXSnackbarHostSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSnackbarHost.description"),
                List.of(example("RXSnackbarHost.usage1"),
                        example("RXSnackbarHost.usage2")),
                List.of(
                        SampleCard.large(example("RXSnackbarHost.undoADelete.title"),
                                example("RXSnackbarHost.undoADelete.hint"),
                                undo()),
                        SampleCard.large(example("RXSnackbarHost.severities.title"),
                                example("RXSnackbarHost.severities.hint"),
                                severities()),
                        SampleCard.large(example("RXSnackbarHost.position.title"),
                                example("RXSnackbarHost.position.hint"),
                                positions()),
                        SampleCard.large(example("RXSnackbarHost.queueOrReplace.title"),
                                example("RXSnackbarHost.queueOrReplace.hint"),
                                strategies()),
                        SampleCard.large(example("RXSnackbarHost.staysUntilClosed.title"),
                                example("RXSnackbarHost.staysUntilClosed.hint"),
                                offline()),
                        SampleCard.large(example("RXSnackbarHost.customContent.title"),
                                example("RXSnackbarHost.customContent.hint"),
                                upload())),
                FeedbackKit.STYLESHEET);
    }

    private static StackPane screen(Node content) {
        RXOverlayPane overlay = new RXOverlayPane(content);
        RXSnackbarHost host = overlay.getOrCreateSnackbarHost();
        host.setMargin(new Insets(12.0));
        host.setMaxSnackbarWidth(SCREEN_WIDTH - 24.0);
        return FeedbackKit.screen(SCREEN_WIDTH, SCREEN_HEIGHT, overlay);
    }

    private static RXSnackbarHost hostOf(Node content) {
        return RXOverlayPane.find(content).orElseThrow().getOrCreateSnackbarHost();
    }

    private static Node centered(Node... nodes) {
        FlowPane flow = new FlowPane(8.0, 8.0, nodes);
        flow.setAlignment(Pos.CENTER);
        flow.setPadding(new Insets(16.0, 16.0, 60.0, 16.0));
        return flow;
    }

    // ==================== Undo a delete ====================

    private static Node undo() {
        VBox list = new VBox(0.0);
        String[][] mails = {
                {ui("common.designReview"), ui("RXSnackbarHost.notesFromTodaySSessionAre")},
                {ui("RXSnackbarHost.invoice1042"), ui("RXSnackbarHost.yourInvoiceIsReady")},
                {ui("RXSnackbarHost.weekendTrip"), ui("RXSnackbarHost.trainTicketsAreBookedForSaturday")}};
        for (String[] mail : mails) {
            list.getChildren().add(mailRow(list, mail[0], mail[1]));
        }
        VBox content = new VBox(list);
        content.setPadding(new Insets(8.0));
        StackPane.setAlignment(content, Pos.TOP_CENTER);
        return screen(content);
    }

    private static Node mailRow(VBox list, String title, String summary) {
        RXButton delete = new RXButton(null, icon("delete-icon"));
        delete.getStyleClass().add("flat-icon");
        VBox texts = new VBox(2.0, text(title, "copy-strong"), text(summary, "muted"));
        HBox row = new HBox(12.0, icon("mail-icon"), texts, spacer(), delete);
        row.getStyleClass().add("panel-row");
        row.setAlignment(Pos.CENTER_LEFT);
        delete.setOnAction(event -> {
            int index = list.getChildren().indexOf(row);
            list.getChildren().remove(row);
            // The focused button leaves with its row; the focus moves to the row that
            // takes its place instead of wandering off with the page's scroll.
            List<Node> rows = list.getChildren();
            (rows.isEmpty() ? list : rows.get(Math.min(index, rows.size() - 1)).lookup(".flat-icon")).requestFocus();
            RXSnackbars.show(list, RXSnackbarRequest.builder(ui("RXSnackbarHost.conversationDeleted"))
                    .action(ui("RXSnackbarHost.undo"), () -> list.getChildren().add(Math.min(index, list.getChildren().size()), row))
                    .build());
        });
        return row;
    }

    // ==================== Severities ====================

    private static Node severities() {
        RXButton success = plain(ui("common.save"));
        RXButton info = plain(ui("RXSnackbarHost.checkForUpdates"));
        RXButton warning = plain(ui("RXSnackbarHost.copyABigFile"));
        RXButton error = plain(ui("common.upload"));
        Node content = centered(success, info, warning, error);
        success.setOnAction(event -> RXSnackbars.success(content, ui("RXSnackbarHost.changesSaved")));
        info.setOnAction(event -> RXSnackbars.info(content, ui("RXSnackbarHost.version24IsAvailable")));
        warning.setOnAction(event -> RXSnackbars.warning(content, ui("RXSnackbarHost.only2GbOfStorageLeft")));
        error.setOnAction(event -> RXSnackbars.error(content, ui("RXSnackbarHost.uploadFailedTheFileIsToo")));
        return screen(content);
    }

    // ==================== Position ====================

    private static Node positions() {
        RXButton topCenter = plain(ui("common.topCenter"));
        RXButton topRight = plain(ui("RXSnackbarHost.topRight"));
        RXButton bottomLeft = plain(ui("RXSnackbarHost.bottomLeft"));
        RXButton bottomCenter = plain(ui("RXSnackbarHost.bottomCenter"));
        Node content = centered(topCenter, topRight, bottomLeft, bottomCenter);
        StackPane screen = screen(content);
        RXSnackbarHost host = hostOf(content);
        place(topCenter, host, Pos.TOP_CENTER);
        place(topRight, host, Pos.TOP_RIGHT);
        place(bottomLeft, host, Pos.BOTTOM_LEFT);
        place(bottomCenter, host, Pos.BOTTOM_CENTER);
        return screen;
    }

    private static void place(RXButton button, RXSnackbarHost host, Pos position) {
        button.setOnAction(event -> {
            host.dismiss();
            host.setPosition(position);
            host.show(ui("RXSnackbarHost.shownAtThe") + button.getText().toLowerCase(Locale.ROOT));
        });
    }

    // ==================== Queue or replace ====================

    private static Node strategies() {
        RXButton queue = plain(ui("RXSnackbarHost.send3Queued"));
        RXButton replace = plain(ui("RXSnackbarHost.send3Replace"));
        Node content = centered(queue, replace);
        StackPane screen = screen(content);
        RXSnackbarHost host = hostOf(content);
        host.setDefaultDuration(Duration.seconds(1.6));
        queue.setOnAction(event -> sendThree(host, RXSnackbarStrategy.QUEUE));
        replace.setOnAction(event -> sendThree(host, RXSnackbarStrategy.REPLACE));
        return screen;
    }

    private static void sendThree(RXSnackbarHost host, RXSnackbarStrategy strategy) {
        host.clear();
        host.setStrategy(strategy);
        for (int i = 1; i <= 3; i++) {
            host.show(ui("RXSnackbarHost.message") + i + ui("RXSnackbarHost.of3"));
        }
    }

    // ==================== Stays until closed ====================

    private static Node offline() {
        RXButton lose = solid(ui("RXSnackbarHost.loseConnection"), "rose");
        RXButton back = plain(ui("RXSnackbarHost.connectionBack"));
        Node content = centered(lose, back);
        lose.setOnAction(event -> RXSnackbars.show(content, RXSnackbarRequest.builder(ui("RXSnackbarHost.youAreOffline"))
                .severity(RXSnackbarSeverity.WARNING)
                .duration(Duration.INDEFINITE)
                .closeButtonVisible(true)
                .key(OFFLINE_KEY)
                .strategy(RXSnackbarStrategy.REPLACE)
                .build()));
        back.setOnAction(event -> {
            if (RXSnackbars.dismiss(content, OFFLINE_KEY)) {
                RXSnackbars.success(content, ui("RXSnackbarHost.backOnline"));
            }
        });
        return screen(content);
    }

    // ==================== Custom content ====================

    private static Node upload() {
        RXButton start = solid(ui("RXSnackbarHost.upload3Files"), "sky");
        start.setGraphic(icon("upload-icon"));
        Node content = centered(start);
        FocusHandOff.onDisable(start, content);
        start.setOnAction(event -> {
            start.setDisable(true);
            RXCircularProgressIndicator spinner = new RXCircularProgressIndicator();
            spinner.getStyleClass().add("on-snackbar");
            spinner.setMinSize(18.0, 18.0);
            spinner.setPrefSize(18.0, 18.0);
            spinner.setTrackStrokeWidth(2.0);
            spinner.setProgressStrokeWidth(2.0);
            Label message = text(ui("RXSnackbarHost.uploading3Files"), "snackbar-text");
            HBox body = new HBox(12.0, spinner, message);
            body.setAlignment(Pos.CENTER_LEFT);
            RXSnackbars.show(content, RXSnackbarRequest.builder(ui("RXSnackbarHost.uploading3Files"))
                    .content(body)
                    .duration(Duration.INDEFINITE)
                    .key(UPLOAD_KEY)
                    .build());
            PauseTransition wait = new PauseTransition(Duration.seconds(2.5));
            wait.setOnFinished(done -> {
                RXSnackbars.dismiss(content, UPLOAD_KEY);
                RXSnackbars.success(content, ui("RXSnackbarHost.3FilesUploaded"));
                start.setDisable(false);
            });
            wait.play();
        });
        return screen(content);
    }
}
