package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXPopover page: a confirmation next to the button that asks for it, two
 * arrows restyled in the page stylesheet (a pin and thought bubbles), a
 * popover for each of the twelve placements, shown while the pointer is on its
 * button, and a bar chart whose popover points at the spot that was clicked.
 */
public final class RXPopoverSamples {

    private RXPopoverSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXPopover.description"),
                List.of(example("RXPopover.usage1"),
                        example("RXPopover.usage2")),
                List.of(
                        SampleCard.medium(example("RXPopover.confirmInPlace.title"),
                                example("RXPopover.confirmInPlace.hint"),
                                confirm()),
                        SampleCard.medium(example("RXPopover.customArrows.title"),
                                example("RXPopover.customArrows.hint"),
                                customArrows()),
                        SampleCard.wide(example("RXPopover.placement.title"),
                                example("RXPopover.placement.hint"),
                                placements()),
                        SampleCard.medium(example("RXPopover.pointAtAClick.title"),
                                example("RXPopover.pointAtAClick.hint"),
                                clickedPoints())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Confirm in place ====================

    private static Node confirm() {
        RXTaskButton delete = new RXTaskButton(ui("RXPopover.deleteFile"));
        delete.getStyleClass().addAll("solid", "danger");
        delete.setPendingText(ui("RXPopover.deleting"));
        delete.setSucceededText(ui("RXPopover.fileDeleted"));
        delete.setSucceededDuration(Duration.seconds(1));
        String fileDetails = ui("RXPopover.fileDetails");
        Label status = text(fileDetails, "muted");
        status.setWrapText(true);

        RXButton cancel = plain(ui("common.cancel"));
        RXButton confirm = solid(ui("common.delete"), "danger");
        HBox actions = new HBox(8.0, cancel, confirm);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox card = new VBox(10.0, text(ui("RXPopover.deleteReportPdf"), "copy-strong"),
                text(ui("RXPopover.itMovesToTheTrashFor"), "copy"), actions);
        card.setMaxWidth(260.0);

        RXPopover popover = new RXPopover(card);
        // Every round starts from the file, so the example can be run again.
        popover.setOnShown(event -> status.setText(fileDetails));
        cancel.setOnAction(event -> popover.hide());
        // Pretends to delete for a second on the button that asked. While it
        // works, the button ignores clicks, so the popover cannot open again.
        confirm.setOnAction(event -> {
            popover.hide();
            RXTaskButton.Run run = delete.start();
            PauseTransition work = new PauseTransition(Duration.seconds(1.0));
            work.setOnFinished(done -> {
                run.succeed();
                status.setText(ui("RXPopover.reportPdfMovedToTheTrash"));
            });
            work.play();
        });
        delete.setOnAction(event -> popover.toggle(delete));

        VBox box = new VBox(10.0, delete, status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Custom arrows ====================

    // The arrow shapes are the .arrow-pin and .arrow-thought rules of the page stylesheet.
    private static Node[] customArrows() {
        return new Node[]{
                styled(ui("RXPopover.pin"), "arrow-pin", ui("RXPopover.pinned"), ui("RXPopover.sendTheDraftBeforeFriday")),
                styled(ui("RXPopover.thoughtBubble"), "arrow-thought", ui("RXPopover.justAThought"),
                        ui("RXPopover.maybeTheReviewFitsOnOne"))};
    }

    private static RXButton styled(String label, String arrowClass, String title, String message) {
        RXButton button = plain(label);
        VBox content = new VBox(4.0, text(title, "copy-strong"), text(message, "copy"));
        RXPopover popover = new RXPopover(content);
        popover.getStyleClass().add(arrowClass);
        popover.setPlacement(RXPlacement.TOP);
        button.setOnAction(event -> popover.toggle(button));
        return button;
    }

    // ==================== Placement ====================

    // The buttons ring an empty middle, each on the side its popover opens to.
    private static Node placements() {
        GridPane grid = new GridPane();
        grid.setHgap(8.0);
        grid.setVgap(8.0);
        grid.add(placed(ui("RXPopover.topStart"), RXPlacement.TOP_START), 1, 0);
        grid.add(placed(ui("common.top"), RXPlacement.TOP), 2, 0);
        grid.add(placed(ui("RXPopover.topEnd"), RXPlacement.TOP_END), 3, 0);
        grid.add(placed(ui("RXPopover.leftStart"), RXPlacement.LEFT_START), 0, 1);
        grid.add(placed(ui("common.left"), RXPlacement.LEFT), 0, 2);
        grid.add(placed(ui("RXPopover.leftEnd"), RXPlacement.LEFT_END), 0, 3);
        grid.add(placed(ui("RXPopover.rightStart"), RXPlacement.RIGHT_START), 4, 1);
        grid.add(placed(ui("common.right"), RXPlacement.RIGHT), 4, 2);
        grid.add(placed(ui("RXPopover.rightEnd"), RXPlacement.RIGHT_END), 4, 3);
        grid.add(placed(ui("RXPopover.bottomStart"), RXPlacement.BOTTOM_START), 1, 4);
        grid.add(placed(ui("common.bottom"), RXPlacement.BOTTOM), 2, 4);
        grid.add(placed(ui("RXPopover.bottomEnd"), RXPlacement.BOTTOM_END), 3, 4);
        return grid;
    }

    private static RXButton placed(String label, RXPlacement placement) {
        RXButton button = plain(label);
        button.setPrefWidth(110.0);
        RXPopover popover = new RXPopover(describe(placement));
        popover.setPlacement(placement);
        popover.installHover(button);
        return button;
    }

    // About twice as wide and tall as a button, so the alignments differ visibly.
    private static Node describe(RXPlacement placement) {
        String description = switch (placement) {
            case TOP_START -> ui("RXPopover.aboveStart");
            case TOP -> ui("RXPopover.aboveCenter");
            case TOP_END -> ui("RXPopover.aboveEnd");
            case BOTTOM_START -> ui("RXPopover.belowStart");
            case BOTTOM -> ui("RXPopover.belowCenter");
            case BOTTOM_END -> ui("RXPopover.belowEnd");
            case LEFT_START -> ui("RXPopover.leftTop");
            case LEFT -> ui("RXPopover.leftCenter");
            case LEFT_END -> ui("RXPopover.leftBottom");
            case RIGHT_START -> ui("RXPopover.rightTop");
            case RIGHT -> ui("RXPopover.rightCenter");
            case RIGHT_END -> ui("RXPopover.rightBottom");
        };
        Label detail = text(description, "copy");
        detail.setWrapText(true);
        VBox content = new VBox(10, text(placement.name(), "copy-strong"), detail);
        content.setPrefWidth(260.0);
        return content;
    }

    // ==================== Point at a click ====================

    private static Node clickedPoints() {
        String[] days = {ui("common.mon"), ui("common.tue"), ui("common.wed"), ui("common.thu"), ui("common.fri"),
                ui("common.sat"), ui("common.sun")};
        int[] orders = {84, 112, 128, 96, 140, 62, 48};
        Label day = text("", "copy-strong");
        Label count = text("", "copy");
        RXPopover popover = new RXPopover(new VBox(4.0, day, count));
        popover.setPlacement(RXPlacement.TOP);

        HBox chart = new HBox(12.0);
        chart.setAlignment(Pos.BOTTOM_CENTER);
        for (int i = 0; i < days.length; i++) {
            String name = days[i];
            int value = orders[i];
            Region bar = new Region();
            bar.getStyleClass().addAll("chart-bar", "clickable");
            bar.setPrefSize(24.0, value);
            bar.setMaxHeight(Region.USE_PREF_SIZE);
            // The chart owns the popover, so a click on another bar is not outside it.
            bar.setOnMouseClicked(event -> {
                day.setText(name);
                count.setText(ui("RXPopover.orders").formatted(value));
                popover.showAt(chart, event.getScreenX(), event.getScreenY());
            });
            VBox column = new VBox(6.0, bar, text(name, "muted"));
            column.setAlignment(Pos.BOTTOM_CENTER);
            chart.getChildren().add(column);
        }
        return chart;
    }
}
