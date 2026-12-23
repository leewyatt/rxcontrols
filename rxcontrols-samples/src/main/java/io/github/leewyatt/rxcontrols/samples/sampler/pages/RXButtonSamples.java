package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import javafx.scene.Node;
import javafx.scene.layout.HBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXButton page: a centered ripple on icon buttons, the ripple on plain and filled
 * buttons, and the state overlay without a ripple.
 */
public final class RXButtonSamples {

    private RXButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXButton.description"),
                List.of(example("RXButton.usage1"),
                        example("RXButton.usage2")),
                List.of(
                        SampleCard.medium(example("RXButton.iconButtons.title"),
                                example("RXButton.iconButtons.hint"),
                                new HBox(14.0, iconButton("bold-icon"), iconButton("italic-icon"),
                                        iconButton("underline-icon"), iconButton("link-icon"))),
                        SampleCard.medium(example("RXButton.ripple.title"),
                                example("RXButton.ripple.hint"),
                                row(new RXButton(ui("common.cancel")), new RXButton(ui("RXButton.saveDraft")),
                                        new RXButton(ui("common.upload"), ButtonIcons.icon("upload-icon")))),
                        SampleCard.medium(example("RXButton.filledButtons.title"),
                                example("RXButton.filledButtons.hint"),
                                row(solid(ui("common.publish"), "primary"), solid(ui("common.approve"), "success"),
                                        solid(ui("common.delete"), "danger"))),
                        SampleCard.medium(example("RXButton.overlayOnly.title"),
                                example("RXButton.overlayOnly.hint"),
                                row(quiet(ui("common.previous")), quiet(ui("common.next"))))),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(Node... buttons) {
        return new HBox(10.0, buttons);
    }

    private static RXButton solid(String text, String color) {
        RXButton button = new RXButton(text);
        button.getStyleClass().addAll("solid", color);
        return button;
    }

    private static RXButton iconButton(String icon) {
        RXButton button = new RXButton(null, ButtonIcons.icon(icon));
        button.getStyleClass().add("round");
        button.setRippleCentered(true);
        return button;
    }

    private static RXButton quiet(String text) {
        RXButton button = new RXButton(text);
        button.setRippleEnabled(false);
        return button;
    }
}
