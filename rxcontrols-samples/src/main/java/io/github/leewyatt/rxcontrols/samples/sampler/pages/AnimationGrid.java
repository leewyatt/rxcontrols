package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAnimatedButton;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import io.github.leewyatt.rxcontrols.layout.RXCol;
import io.github.leewyatt.rxcontrols.layout.RXColSpec;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.util.Duration;

import java.util.List;

/**
 * A grid of twelve buttons that each show one animation. They play one after another
 * each time the page is shown, so the animations are seen before anything is hovered.
 */
final class AnimationGrid {

    // Two, three, four or six columns: twelve buttons leave no hole in any of them. Each
    // step waits until the columns hold the longest translated names.
    private static final RXBreakpointProfile PROFILE = RXBreakpointProfile.builder()
            .columnCount(12)
            .breakpoint(RXBreakpoint.XS, 0.0)
            .breakpoint(RXBreakpoint.SM, 660.0)
            .breakpoint(RXBreakpoint.MD, 900.0)
            .breakpoint(RXBreakpoint.LG, 1320.0)
            .build();

    private AnimationGrid() {
    }

    static Node create(SampleLifecycle life, List<? extends RXAnimatedButton> buttons) {
        RXRow grid = new RXRow();
        grid.getStyleClass().add("animation-grid");
        grid.setBreakpointProfile(PROFILE);
        grid.setHgap(12.0);
        grid.setVgap(12.0);
        Timeline tour = new Timeline();
        Duration start = Duration.millis(400.0);
        for (RXAnimatedButton button : buttons) {
            button.setMaxWidth(Double.MAX_VALUE);
            RXCol col = new RXCol(button);
            col.setXs(RXColSpec.of(6));
            col.setSm(RXColSpec.of(4));
            col.setMd(RXColSpec.of(3));
            col.setLg(RXColSpec.of(2));
            grid.getChildren().add(col);
            tour.getKeyFrames().add(new KeyFrame(start, event -> button.playAnimation()));
            start = start.add(Duration.millis(120.0));
        }
        life.whenShown(tour::playFromStart);
        life.whenHidden(tour::stop);
        return grid;
    }
}
