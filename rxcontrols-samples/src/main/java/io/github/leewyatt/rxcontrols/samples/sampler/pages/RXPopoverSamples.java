package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXTextField;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXPopover page: a confirmation next to the button that asks for it, a filter
 * panel with check boxes and a text field, popovers on each side of their button,
 * and the reason the last popover closed.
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
                "A floating card next to the control that opens it, for content the user works with: it takes the focus and closes on Escape or a click elsewhere.",
                List.of("Filter panels, quick edits and small confirmations that belong to one control on the page.",
                        "For a list of commands, use RXMenuButton; for a decision that must stop the page, use RXDialog."),
                List.of(
                        SampleCard.medium("Confirm in place",
                                "A short question with two actions. The focus starts on Cancel; Escape cancels too.",
                                confirm()),
                        SampleCard.medium("Filter panel",
                                "Any content works. Before JavaFX 24, text fields in a popover cannot take "
                                        + "input-method (IME) text; plain typing works.",
                                filter()),
                        SampleCard.medium("Placement",
                                "placement opens the card on any side of its button, with its arrow pointing back "
                                        + "at the button, and it flips when there is no room.",
                                placements()),
                        SampleCard.medium("Close reason",
                                "onHidden tells why the card closed: Escape, a click outside, or the code.",
                                closeReason())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Confirm in place ====================

    private static Node confirm() {
        RXButton delete = solid("Delete file", "danger");
        Label status = text("report.pdf · 2.4 MB", "muted");

        RXButton cancel = plain("Cancel");
        RXButton confirm = solid("Delete", "danger");
        HBox actions = new HBox(8.0, cancel, confirm);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox card = new VBox(10.0, text("Delete report.pdf?", "copy-strong"),
                text("It moves to the trash for 30 days.", "copy"), actions);
        card.setMaxWidth(260.0);

        RXPopover popover = new RXPopover(card);
        cancel.setOnAction(event -> popover.hide());
        confirm.setOnAction(event -> {
            popover.hide();
            status.setText("report.pdf moved to the trash");
            delete.setDisable(true);
        });
        delete.setOnAction(event -> popover.toggle(delete));

        VBox box = new VBox(10.0, delete, status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Filter panel ====================

    private static Node filter() {
        RXButton open = plain("Filter");
        Label summary = text("Showing: Open, Draft", "muted");

        RXCheckBox openIssues = new RXCheckBox("Open");
        openIssues.setSelected(true);
        RXCheckBox closed = new RXCheckBox("Closed");
        RXCheckBox draft = new RXCheckBox("Draft");
        draft.setSelected(true);
        RXTextField assignee = new RXTextField();
        assignee.setPromptText("Assignee");
        RXButton reset = plain("Reset");
        RXButton apply = solid("Apply");
        HBox actions = new HBox(8.0, reset, apply);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox panel = new VBox(10.0, text("Status", "copy-strong"), openIssues, closed, draft,
                text("Assignee", "copy-strong"), assignee, actions);
        panel.setPrefWidth(220.0);

        RXPopover popover = new RXPopover(panel);
        reset.setOnAction(event -> {
            openIssues.setSelected(true);
            closed.setSelected(false);
            draft.setSelected(false);
            assignee.clear();
        });
        apply.setOnAction(event -> {
            StringBuilder shown = new StringBuilder();
            for (RXCheckBox box : List.of(openIssues, closed, draft)) {
                if (box.isSelected()) {
                    shown.append(shown.length() == 0 ? "" : ", ").append(box.getText());
                }
            }
            String who = assignee.getText() == null || assignee.getText().isBlank()
                    ? "" : " · " + assignee.getText().trim();
            summary.setText("Showing: " + (shown.length() == 0 ? "nothing" : shown) + who);
            popover.hide();
        });
        open.setOnAction(event -> popover.toggle(open));

        VBox box = new VBox(10.0, open, summary);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Placement ====================

    // Handed to the card as separate nodes: its flow wraps them on a narrow card and
    // centers every row.
    private static Node[] placements() {
        return new Node[]{placed("Above", "Opens above its button", RXPlacement.TOP),
                placed("Below", "Opens below its button", RXPlacement.BOTTOM),
                placed("Left", "Opens to the left", RXPlacement.LEFT),
                placed("Right", "Opens to the right", RXPlacement.RIGHT)};
    }

    private static RXButton placed(String label, String message, RXPlacement placement) {
        RXButton button = plain(label);
        RXPopover popover = new RXPopover(text(message, "copy"));
        popover.setPlacement(placement);
        button.setOnAction(event -> popover.toggle(button));
        return button;
    }

    // ==================== Close reason ====================

    private static Node closeReason() {
        RXButton open = plain("Open");
        Label reason = text("Last close: none yet", "muted");

        RXButton done = solid("Close from code");
        VBox card = new VBox(10.0, text("Press Escape, click outside, or use the button.", "copy"), done);
        card.setAlignment(Pos.CENTER_LEFT);

        RXPopover popover = new RXPopover(card);
        done.setOnAction(event -> popover.hide());
        popover.setOnHidden(event -> reason.setText("Last close: " + event.getReason()));
        open.setOnAction(event -> popover.toggle(open));

        VBox box = new VBox(10.0, open, reason);
        box.setAlignment(Pos.CENTER);
        return box;
    }
}
