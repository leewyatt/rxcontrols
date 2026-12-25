package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.AnimationTimer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.text;

/**
 * The RXTreeShowingProperty page: a live chart whose timer pauses while nobody can see the chart, and a node whose
 * showing state follows its own visibility, its ancestors' and its place in the scene.
 */
public final class RXTreeShowingPropertySamples {

    private static final PseudoClass ON = PseudoClass.getPseudoClass("on");
    private static final PseudoClass WASTED = PseudoClass.getPseudoClass("wasted");

    private RXTreeShowingPropertySamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXTreeShowingProperty.description"),
                List.of(example("RXTreeShowingProperty.usage1"),
                        example("RXTreeShowingProperty.usage2")),
                List.of(
                        SampleCard.large(example("RXTreeShowingProperty.pauseWorkWhileHidden.title"),
                                example("RXTreeShowingProperty.pauseWorkWhileHidden.hint"),
                                pausing(life)),
                        SampleCard.large(example("RXTreeShowingProperty.whatCountsAsShowing.title"),
                                example("RXTreeShowingProperty.whatCountsAsShowing.hint"),
                                conditions())),
                ReactiveKit.STYLESHEET);
    }

    // ==================== Pause work while hidden ====================

    private enum Tab {
        CHART("RXTreeShowingProperty.liveChart"),
        OTHER("RXTreeShowingProperty.otherTab");

        private final String labelKey;

        Tab(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    private static Node pausing(SampleLifecycle life) {
        RXSegmentedControl<Tab> tabs = new RXSegmentedControl<>();
        for (Tab tab : Tab.values()) {
            tabs.getItems().add(new RXSegmentedItem<>(tab, ui(tab.labelKey)));
        }
        tabs.setValue(Tab.CHART);
        RXSwitchButton pause = new RXSwitchButton(ui("RXTreeShowingProperty.pauseWhileHidden"));
        pause.setSelected(true);

        LiveChart chart = new LiveChart();
        Label note = text("", "muted");
        VBox away = new VBox(6.0, icon("hidden-icon"), text(ui("RXTreeShowingProperty.theChartIsOutOfSight"), "headline"), note);
        away.setAlignment(Pos.CENTER);
        chart.visibleProperty().bind(tabs.valueProperty().isNotEqualTo(Tab.OTHER));
        away.visibleProperty().bind(chart.visibleProperty().not());
        StackPane screen = new StackPane(chart, away);
        screen.getStyleClass().add("screen");

        ReactiveKit.Counter drawn = new ReactiveKit.Counter(ui("RXTreeShowingProperty.framesDrawn"));
        ReactiveKit.Counter wasted = new ReactiveKit.Counter(ui("RXTreeShowingProperty.drawnWhileHidden"));
        wasted.getStyleClass().add("waste");
        Label state = text("", "state");

        ReadOnlyBooleanProperty showing = RXTreeShowingProperty.of(chart);
        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                chart.draw(now);
                drawn.set(drawn.get() + 1);
                if (!showing.get()) {
                    wasted.set(wasted.get() + 1);
                    wasted.pseudoClassStateChanged(WASTED, true);
                }
            }
        };
        boolean[] running = {false};
        boolean[] disposed = {false};
        Runnable follow = () -> {
            boolean shown = showing.get();
            boolean run = !disposed[0] && (shown || !pause.isSelected());
            if (run != running[0]) {
                running[0] = run;
                if (run) {
                    timer.start();
                } else {
                    timer.stop();
                }
            }
            state.setText(!run ? ui("RXTreeShowingProperty.timerPaused") : shown ? ui("RXTreeShowingProperty.timerRunning")
                    : ui("RXTreeShowingProperty.runningUnseen"));
            state.pseudoClassStateChanged(ON, run && shown);
            state.pseudoClassStateChanged(WASTED, run && !shown);
            note.setText(run ? ui("RXTreeShowingProperty.itsTimerIsStillRunning") : ui("RXTreeShowingProperty.itsTimerIsPaused"));
        };
        showing.addListener(obs -> follow.run());
        pause.selectedProperty().addListener(obs -> follow.run());
        life.whenDisposed(() -> {
            disposed[0] = true;
            follow.run();
        });
        follow.run();

        FlowPane header = new FlowPane(12.0, 8.0, tabs, pause);
        header.setAlignment(Pos.CENTER_LEFT);
        FlowPane footer = new FlowPane(20.0, 8.0, drawn, wasted, state);
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(14.0, header, screen, footer);
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(390.0);
        return panel;
    }

    /**
     * Bars that move on every frame, standing in for any drawing that runs on a timer.
     */
    private static final class LiveChart extends Pane {

        private static final int BAR_COUNT = 24;

        private final List<Region> bars = new ArrayList<>();

        LiveChart() {
            getStyleClass().add("live-chart");
            for (int i = 0; i < BAR_COUNT; i++) {
                Region bar = new Region();
                bar.getStyleClass().add("bar");
                // Placed by draw on every frame; a layout pass must not size them back.
                bar.setManaged(false);
                bars.add(bar);
            }
            getChildren().addAll(bars);
        }

        void draw(long now) {
            double seconds = now / 1_000_000_000.0;
            Insets insets = getInsets();
            double width = getWidth() - insets.getLeft() - insets.getRight();
            double height = getHeight() - insets.getTop() - insets.getBottom();
            double step = width / BAR_COUNT;
            double barWidth = Math.max(Math.round(step * 0.7), 1.0);
            for (int i = 0; i < BAR_COUNT; i++) {
                // Two waves at unrelated speeds, so the bars do not settle into a visible loop.
                double level = 0.55 + 0.25 * Math.sin(seconds * 2.1 + i * 0.45)
                        + 0.2 * Math.sin(seconds * 3.7 + i * 1.3);
                double barHeight = Math.max(Math.round(level * height), 4.0);
                bars.get(i).resizeRelocate(Math.round(insets.getLeft() + i * step),
                        insets.getTop() + height - barHeight, barWidth, barHeight);
            }
        }
    }

    // ==================== What counts as showing ====================

    private static Node conditions() {
        Label target = text(ui("RXTreeShowingProperty.node"), "target");
        StackPane targetSlot = slot(ui("RXTreeShowingProperty.node"), target);
        targetSlot.getStyleClass().add("pill");
        targetSlot.setMaxWidth(Region.USE_PREF_SIZE);
        VBox parent = frame(ui("RXTreeShowingProperty.parent"), targetSlot);
        VBox ancestor = frame(ui("RXTreeShowingProperty.ancestor"), slot(ui("RXTreeShowingProperty.parent"), parent));
        StackPane diagram = slot(ui("RXTreeShowingProperty.ancestor"), ancestor);
        diagram.getStyleClass().add("diagram");

        RXCheckBox nodeVisible = check(ui("RXTreeShowingProperty.nodeVisible"));
        RXCheckBox parentVisible = check(ui("RXTreeShowingProperty.parentVisible"));
        RXCheckBox ancestorVisible = check(ui("RXTreeShowingProperty.ancestorVisible"));
        RXCheckBox inScene = check(ui("RXTreeShowingProperty.ancestorInTheScene"));
        target.visibleProperty().bind(nodeVisible.selectedProperty());
        parent.visibleProperty().bind(parentVisible.selectedProperty());
        ancestor.visibleProperty().bind(ancestorVisible.selectedProperty());
        inScene.selectedProperty().addListener((obs, old, attached) -> {
            if (attached) {
                diagram.getChildren().add(ancestor);
                diagram.setMinHeight(Region.USE_COMPUTED_SIZE);
            } else {
                // Keeps the room the ancestor took, so the card does not shrink while it is out of the scene.
                diagram.setMinHeight(diagram.getHeight());
                diagram.getChildren().remove(ancestor);
            }
        });
        GridPane checks = new GridPane();
        checks.setHgap(16.0);
        checks.addRow(0, nodeVisible, parentVisible);
        checks.addRow(1, ancestorVisible, inScene);

        Label visible = text("", "value");
        Label treeShowing = text("", "value");
        HBox visibleRow = readout("node.isVisible()", visible);
        HBox treeShowingRow = readout("treeShowing", treeShowing);
        ReadOnlyBooleanProperty showing = RXTreeShowingProperty.of(target);
        Runnable refresh = () -> {
            visible.setText(String.valueOf(target.isVisible()));
            visible.pseudoClassStateChanged(ON, target.isVisible());
            treeShowing.setText(String.valueOf(showing.get()));
            treeShowing.pseudoClassStateChanged(ON, showing.get());
        };
        target.visibleProperty().addListener(obs -> refresh.run());
        showing.addListener(obs -> refresh.run());
        refresh.run();

        VBox panel = new VBox(14.0, diagram, checks, new VBox(6.0, visibleRow, treeShowingRow));
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(390.0);
        return panel;
    }

    private static VBox frame(String name, Node child) {
        VBox frame = new VBox(6.0, text(name, "caption"), child);
        frame.getStyleClass().add("frame");
        return frame;
    }

    // A hidden or removed level leaves a dashed outline with its name, the ghost, in the room it took.
    private static StackPane slot(String name, Node level) {
        Label ghost = text(name, "ghost");
        ghost.setMinSize(0.0, 0.0);
        ghost.setPrefSize(0.0, 0.0);
        ghost.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        ghost.visibleProperty().bind(level.visibleProperty().not().or(level.parentProperty().isNull()));
        StackPane slot = new StackPane(ghost, level);
        slot.getStyleClass().add("slot");
        return slot;
    }

    private static RXCheckBox check(String value) {
        RXCheckBox box = new RXCheckBox(value);
        box.setSelected(true);
        return box;
    }

    private static HBox readout(String name, Label value) {
        HBox row = new HBox(8.0, text(name, "key"), spacer(), value);
        row.getStyleClass().add("readout");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
