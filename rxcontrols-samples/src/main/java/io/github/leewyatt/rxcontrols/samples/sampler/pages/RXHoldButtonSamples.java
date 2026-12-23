package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXHoldButton;
import io.github.leewyatt.rxcontrols.animation.fill.FillAnimation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXHoldButton page: a destructive action behind a hold, custom faces, short and long
 * hold times, and other fill directions. Every button has its own icon on each face.
 */
public final class RXHoldButtonSamples {

    private RXHoldButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXHoldButton.description"),
                List.of(example("RXHoldButton.usage1"),
                        example("RXHoldButton.usage2")),
                List.of(
                        SampleCard.medium(example("RXHoldButton.holdToConfirm.title"),
                                example("RXHoldButton.holdToConfirm.hint"),
                                confirm()),
                        SampleCard.medium(example("RXHoldButton.customFaces.title"),
                                example("RXHoldButton.customFaces.hint"),
                                publish()),
                        SampleCard.medium(example("RXHoldButton.holdDuration.title"),
                                example("RXHoldButton.holdDuration.hint"),
                                row(hold(ui("RXHoldButton.quick06S"), "bolt-icon", "orange", 600.0),
                                        hold(ui("RXHoldButton.slow3S"), "timer-icon", "indigo", 3000.0))),
                        SampleCard.medium(example("RXHoldButton.fillDirection.title"),
                                example("RXHoldButton.fillDirection.hint"),
                                row(directed(ui("RXHoldButton.unlock"), "lock-icon", "teal", FillAnimation.BOTTOM_TO_TOP),
                                        directed(ui("common.launch"), "send-icon", "violet", FillAnimation.CENTER_OUT)))),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(Node... buttons) {
        return new HBox(10.0, buttons);
    }

    private static Node confirm() {
        RXHoldButton button = faces(new RXHoldButton(ui("RXHoldButton.deleteProject")), "delete-icon", "danger");
        button.setHoldingText(ui("RXHoldButton.keepHoldingToDelete"));
        button.setCompletedText(ui("common.deleted"));
        Label result = new Label(ui("RXHoldButton.theProjectIsStillHere"));
        result.getStyleClass().add("result");
        button.setOnAction(event -> result.setText(ui("RXHoldButton.deletedNotReally")));
        VBox box = new VBox(10.0, button, result);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node publish() {
        RXHoldButton button = faces(new RXHoldButton(ui("RXHoldButton.publishNow")), "send-icon", "sky");
        button.setHoldingText(ui("RXHoldButton.publishingInAMoment"));
        button.setCompletedText(ui("common.published"));
        return button;
    }

    private static RXHoldButton hold(String text, String icon, String color, double millis) {
        RXHoldButton button = faces(new RXHoldButton(text), icon, color);
        button.setHoldDuration(Duration.millis(millis));
        return button;
    }

    private static RXHoldButton directed(String text, String icon, String color, FillAnimation animation) {
        RXHoldButton button = faces(new RXHoldButton(text), icon, color);
        button.setFillAnimation(animation);
        return button;
    }

    /** Gives the button an icon on all three faces, a color and a short completed face. */
    private static RXHoldButton faces(RXHoldButton button, String icon, String color) {
        button.setGraphic(ButtonIcons.icon(icon));
        button.setHoldingGraphic(ButtonIcons.icon("timer-icon"));
        button.setCompletedGraphic(ButtonIcons.icon("check-icon"));
        button.setFeedbackDuration(Duration.seconds(1.5));
        button.getStyleClass().add(color);
        return button;
    }
}
