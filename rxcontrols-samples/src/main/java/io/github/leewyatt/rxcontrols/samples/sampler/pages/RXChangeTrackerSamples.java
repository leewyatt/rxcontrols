package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.Snapshot;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.TrackedValue;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.text;

/**
 * The RXChangeTracker page: a profile that can be edited further while a pretend server saves
 * it, and settings that can be undone one by one.
 */
public final class RXChangeTrackerSamples {

    private static final Duration ANSWER = Duration.seconds(2.0);

    private enum Density {
        COMPACT, NORMAL
    }

    private RXChangeTrackerSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXChangeTracker.description"),
                List.of(example("RXChangeTracker.usage1"),
                        example("RXChangeTracker.usage2")),
                List.of(
                        SampleCard.large(example("RXChangeTracker.profile.title"),
                                example("RXChangeTracker.profile.hint"),
                                profile(life)),
                        SampleCard.large(example("RXChangeTracker.settings.title"),
                                example("RXChangeTracker.settings.hint"),
                                settings(life))),
                LayoutKit.STYLESHEET);
    }

    // ==================== Profile ====================

    private static Node profile(SampleLifecycle life) {
        RXTextField name = new RXTextField("Ann Lee");
        RXTextField city = new RXTextField("Paris");
        RXSelectBox<String> team = new RXSelectBox<>();
        team.getItems().setAll(ui("common.design"), ui("common.code"), ui("common.music"));
        team.getSelectionModel().select(0);

        RXChangeTracker changes = new RXChangeTracker();
        TrackedValue<String> trackedName = changes.track(name.textProperty());
        changes.track(city.textProperty());
        // A selection has no property to write to.
        changes.track(() -> team.getSelectionModel().getSelectedItem(),
                item -> team.getSelectionModel().clearAndSelect(team.getItems().indexOf(item)),
                team.getSelectionModel().selectedItemProperty());

        RXTaskButton save = new RXTaskButton(ui("common.save"));
        save.getStyleClass().add("solid");
        save.disableProperty().bind(changes.dirtyProperty().not());
        PauseTransition request = new PauseTransition(ANSWER);
        save.setOnAction(event -> {
            Snapshot sent = changes.snapshot();
            String sentName = name.getText();
            RXTaskButton.Run run = save.start();
            request.setOnFinished(finished -> {
                run.succeed();
                if (changes.accept(sent)) {
                    trackedName.adopt(sentName.strip().toUpperCase(Locale.ROOT));
                }
            });
            request.playFromStart();
        });
        life.whenDisposed(() -> {
            request.stop();
            changes.dispose();
        });
        RXButton reset = plain(ui("RXChangeTracker.reset"));
        reset.disableProperty().bind(changes.dirtyProperty().not());
        reset.setOnAction(event -> changes.reset());
        Label state = text("", "muted");
        state.textProperty().bind(Bindings.when(changes.dirtyProperty())
                .then(ui("RXChangeTracker.unsavedChanges")).otherwise(ui("RXChangeTracker.everythingIsSaved")));

        HBox buttons = new HBox(8.0, save, reset);
        VBox panel = new VBox(new RXFormPane(
                new RXFormItem(ui("common.name"), name),
                new RXFormItem(ui("common.city"), city),
                new RXFormItem(ui("RXChangeTracker.team"), team),
                new RXFormItem(null, new VBox(10.0, buttons, state))));
        panel.getStyleClass().add("panel");
        return panel;
    }

    // ==================== Settings ====================

    private static Node settings(SampleLifecycle life) {
        RXSwitchButton lineNumbers = new RXSwitchButton();
        lineNumbers.setSelected(true);
        RXSegmentedControl<Density> density = new RXSegmentedControl<>(
                RXSegmentedItem.of(Density.COMPACT, ui("RXChangeTracker.compact")),
                RXSegmentedItem.of(Density.NORMAL, ui("RXChangeTracker.normal")));
        density.setValue(Density.NORMAL);
        Slider zoom = new Slider(50.0, 200.0, 100.0);
        zoom.setPrefWidth(120.0);

        RXChangeTracker changes = new RXChangeTracker();
        // The thumb hardly ever comes back to the very same number.
        TrackedValue<Number> trackedZoom = changes.track(zoom.valueProperty(),
                (first, second) -> Math.round(first.doubleValue()) == Math.round(second.doubleValue()));
        life.whenDisposed(changes::dispose);

        RXButton reset = plain(ui("RXChangeTracker.undoAll"));
        reset.disableProperty().bind(changes.dirtyProperty().not());
        reset.setOnAction(event -> changes.reset());
        VBox panel = new VBox(14.0,
                setting(ui("RXChangeTracker.lineNumbers"), lineNumbers, changes.track(lineNumbers.selectedProperty())),
                setting(ui("RXChangeTracker.rowHeight"), density, changes.track(density.valueProperty())),
                setting(ui("RXChangeTracker.zoom"), zoom, trackedZoom),
                reset);
        panel.getStyleClass().add("panel");
        return panel;
    }

    /** A setting in a plain row, with a button that is there while the setting is edited. */
    private static Node setting(String name, Node input, TrackedValue<?> tracked) {
        RXButton undo = plain(ui("RXChangeTracker.undo"));
        undo.setMinWidth(Region.USE_PREF_SIZE);
        undo.visibleProperty().bind(tracked.dirtyProperty());
        undo.setOnAction(event -> tracked.reset());
        HBox row = new HBox(10.0, text(name, "copy"), spacer(), input, undo);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
