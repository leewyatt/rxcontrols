package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXToggleButton;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXToggleButton page: round icon toggles, format toggles, a joined single-choice
 * group and text that follows the state.
 */
public final class RXToggleButtonSamples {

    private RXToggleButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXToggleButton.description"),
                List.of(example("RXToggleButton.usage1"),
                        example("RXToggleButton.usage2")),
                List.of(
                        SampleCard.medium(example("RXToggleButton.iconToggles.title"),
                                example("RXToggleButton.iconToggles.hint"),
                                row(12.0, iconToggle("grid-icon", true), iconToggle("list-icon", false),
                                        iconToggle("pin-icon", false))),
                        SampleCard.medium(example("RXToggleButton.formatToggles.title"),
                                example("RXToggleButton.formatToggles.hint"),
                                row(6.0, toggle(ui("RXToggleButton.bold"), true), toggle(ui("RXToggleButton.italic"),
                                        false), toggle(ui("RXToggleButton.underline"), false))),
                        SampleCard.medium(example("RXToggleButton.joinedGroup.title"),
                                example("RXToggleButton.joinedGroup.hint"),
                                joinedGroup()),
                        SampleCard.medium(example("RXToggleButton.textFollowsState.title"),
                                example("RXToggleButton.textFollowsState.hint"),
                                row(10.0, follow(false), follow(true)))),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(double gap, Node... nodes) {
        HBox row = new HBox(gap, nodes);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXToggleButton toggle(String text, boolean selected) {
        RXToggleButton toggle = new RXToggleButton(text);
        toggle.setSelected(selected);
        return toggle;
    }

    private static Node joinedGroup() {
        ToggleGroup group = new ToggleGroup();
        HBox bar = new HBox();
        bar.getStyleClass().add("joined");
        List<String> options = List.of(ui("common.dayLabel"), ui("common.weekLabel"), ui("common.monthLabel"), ui("common.yearLabel"));
        for (int i = 0; i < options.size(); i++) {
            RXToggleButton toggle = toggle(options.get(i), i == 1);
            toggle.setToggleGroup(group);
            if (i == 0) {
                toggle.getStyleClass().add("first");
            } else if (i == options.size() - 1) {
                toggle.getStyleClass().add("last");
            }
            bar.getChildren().add(toggle);
        }
        // Clicking the selected toggle again would leave the group with no choice.
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });
        bar.setAlignment(Pos.CENTER);
        return bar;
    }

    private static RXToggleButton follow(boolean selected) {
        RXToggleButton toggle = new RXToggleButton();
        toggle.getStyleClass().add("follow");
        toggle.textProperty().bind(Bindings.when(toggle.selectedProperty())
                .then(ui("RXToggleButton.following")).otherwise(ui("common.follow")));
        toggle.setSelected(selected);
        return toggle;
    }

    private static RXToggleButton iconToggle(String icon, boolean selected) {
        RXToggleButton toggle = new RXToggleButton(null, ButtonIcons.icon(icon));
        toggle.getStyleClass().add("round");
        toggle.setRippleCentered(true);
        toggle.setSelected(selected);
        return toggle;
    }
}
