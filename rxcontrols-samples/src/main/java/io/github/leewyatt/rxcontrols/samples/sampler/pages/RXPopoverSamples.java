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

    private static final String FILE_DETAILS = "report.pdf · 2.4 MB";

    private RXPopoverSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A floating card next to the control that opens it, for content the user works with: it takes the focus and closes on Escape or a click elsewhere.",
                List.of("Filter panels, quick edits and small confirmations that belong to one control on the page.",
                        "For a list of commands, use RXMenuButton; for a decision that must stop the page, use RXDialog."),
                List.of(
                        SampleCard.medium("Confirm in place",
                                "A short question with two actions. The focus starts on Cancel; Escape cancels too. After "
                                        + "Delete, the button works for two seconds and then shows that it is done.",
                                confirm()),
                        SampleCard.medium("Custom arrows",
                                "The arrow is a region drawn with -fx-shape, so a style class on the popover can "
                                        + "turn it into a pin or a trail of thought bubbles.",
                                customArrows()),
                        SampleCard.wide("Placement",
                                "Twelve placements: the side of the button and the alignment along it. Point at a "
                                        + "button to open its popover; it flips when there is no room.",
                                placements()),
                        SampleCard.medium("Point at a click",
                                "Click a bar: the popover points at the spot you clicked. Another bar moves it "
                                        + "there; a click outside the chart closes it.",
                                clickedPoints())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Confirm in place ====================

    private static Node confirm() {
        RXTaskButton delete = new RXTaskButton("Delete file");
        delete.getStyleClass().addAll("solid", "danger");
        delete.setPendingText("Deleting…");
        delete.setSucceededText("Deleted");
        delete.setSucceededDuration(Duration.seconds(1));
        Label status = text(FILE_DETAILS, "muted");

        RXButton cancel = plain("Cancel");
        RXButton confirm = solid("Delete", "danger");
        HBox actions = new HBox(8.0, cancel, confirm);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox card = new VBox(10.0, text("Delete report.pdf?", "copy-strong"),
                text("It moves to the trash for 30 days.", "copy"), actions);
        card.setMaxWidth(260.0);

        RXPopover popover = new RXPopover(card);
        // Every round starts from the file, so the example can be run again.
        popover.setOnShown(event -> status.setText(FILE_DETAILS));
        cancel.setOnAction(event -> popover.hide());
        // Pretends to delete for two seconds on the button that asked. While it
        // works, the button ignores clicks, so the popover cannot open again.
        confirm.setOnAction(event -> {
            popover.hide();
            RXTaskButton.Run run = delete.start();
            PauseTransition work = new PauseTransition(Duration.seconds(1.0));
            work.setOnFinished(done -> {
                run.succeed();
                status.setText("report.pdf moved to the trash");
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
                styled("Pin", "arrow-pin", "Pinned", "Send the draft before Friday."),
                styled("Thought bubble", "arrow-thought", "Just a thought", "Maybe the review fits on one page?")};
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
        grid.add(placed("TopStart", RXPlacement.TOP_START), 1, 0);
        grid.add(placed("Top", RXPlacement.TOP), 2, 0);
        grid.add(placed("TopEnd", RXPlacement.TOP_END), 3, 0);
        grid.add(placed("LeftStart", RXPlacement.LEFT_START), 0, 1);
        grid.add(placed("Left", RXPlacement.LEFT), 0, 2);
        grid.add(placed("LeftEnd", RXPlacement.LEFT_END), 0, 3);
        grid.add(placed("RightStart", RXPlacement.RIGHT_START), 4, 1);
        grid.add(placed("Right", RXPlacement.RIGHT), 4, 2);
        grid.add(placed("RightEnd", RXPlacement.RIGHT_END), 4, 3);
        grid.add(placed("BottomStart", RXPlacement.BOTTOM_START), 1, 4);
        grid.add(placed("Bottom", RXPlacement.BOTTOM), 2, 4);
        grid.add(placed("BottomEnd", RXPlacement.BOTTOM_END), 3, 4);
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
        VBox content = new VBox(10, text(placement.name(), "copy-strong"),
                text(sideOf(placement) + alignmentOf(placement), "copy"));
        content.setPrefWidth(260.0);
        return content;
    }

    private static String sideOf(RXPlacement placement) {
        if (placement.isVertical()) {
            return placement.prefersAfter() ? "Below the button," : "Above the button,";
        }
        return placement.prefersAfter() ? "Right of the button," : "Left of the button,";
    }

    private static String alignmentOf(RXPlacement placement) {
        if (placement.alignSign() == 0) {
            return "centered on it.";
        }
        boolean start = placement.alignSign() < 0;
        if (placement.isVertical()) {
            return start ? "aligned to its start edge." : "aligned to its end edge.";
        }
        return start ? "aligned to its top edge." : "aligned to its bottom edge.";
    }

    // ==================== Point at a click ====================

    private static Node clickedPoints() {
        String[] days = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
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
                count.setText(value + " orders");
                popover.showAt(chart, event.getScreenX(), event.getScreenY());
            });
            VBox column = new VBox(6.0, bar, text(name, "muted"));
            column.setAlignment(Pos.BOTTOM_CENTER);
            chart.getChildren().add(column);
        }
        return chart;
    }
}
