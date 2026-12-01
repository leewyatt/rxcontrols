package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTourStep;
import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;

/**
 * The RXTour page: a short tour of a small window, a step that waits for the
 * user to click its target, and a tour shown only once. Each window is an
 * overlay pane of its own, so its tour covers only that window.
 */
public final class RXTourSamples {

    private static final double FRAME_HEIGHT = 320.0;

    private RXTourSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A step-by-step guided tour: each step dims the window, leaves its target uncovered and shows "
                        + "a card next to it; the card and the highlight slide from step to step.",
                List.of("Showing new users around a window, or what changed in a new version.",
                        "For a single hint next to a node use RXPopover; for content that needs an answer use "
                                + "RXDialog."),
                List.of(
                        SampleCard.canvas("A short tour",
                                "Four steps: a welcome in the middle, a tool bar button, a field, and a last word. "
                                        + "Next, Previous, the arrow keys and Escape drive it.",
                                shortTour()),
                        SampleCard.large("A step that waits",
                                "advanceOn = ActionEvent.ACTION: the step has no Next button and goes on once "
                                        + "the user clicks Add.",
                                waitingStep()),
                        SampleCard.large("Show it once",
                                "The tour does not remember that it was shown: record it in an ENDED handler, "
                                        + "for example only when the reason is FINISHED.",
                                showOnce())),
                NavKit.STYLESHEET);
    }

    // ==================== A short tour ====================

    private static Node shortTour() {
        Button newButton = new Button("New");
        Button save = new Button("Save");
        Button start = new Button("Take the tour");
        HBox bar = new HBox(8.0, newButton, save, spacer(), start);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(6.0, 12.0, 6.0, 12.0));
        TextField name = new TextField("Untitled");
        ListView<String> folders = new ListView<>(FXCollections.observableArrayList("Inbox", "Projects"));
        folders.setPrefWidth(140.0);
        VBox form = new VBox(6.0, text("Name", "muted"), name);
        form.setPadding(new Insets(16.0));
        BorderPane window = new BorderPane(form);
        window.setTop(bar);
        window.setLeft(folders);

        RXTour tour = new RXTour(
                new RXTourStep(null, "Welcome", "A short look at this window."),
                new RXTourStep(newButton, "New", "Starts an empty document."),
                new RXTourStep(name, "Name", "Every document has a name."),
                new RXTourStep(null, "That's it", "Take the tour again from the tool bar."));
        RXOverlayPane pane = new RXOverlayPane(window);
        start.setOnAction(event -> tour.start(pane));
        return wideFrame(FRAME_HEIGHT, pane);
    }

    // ==================== A step that waits ====================

    private static Node waitingStep() {
        ObservableList<String> items = FXCollections.observableArrayList("First task");
        ListView<String> list = new ListView<>(items);
        Button add = new Button("Add");
        add.setOnAction(event -> items.add("Task " + (items.size() + 1)));
        Button start = new Button("Start");
        HBox bar = new HBox(8.0, add, spacer(), start);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(6.0, 12.0, 6.0, 12.0));
        BorderPane window = new BorderPane(list);
        window.setTop(bar);

        RXTourStep click = new RXTourStep(add, "Add a task", "Click Add to go on.");
        click.setAdvanceOn(ActionEvent.ACTION);
        RXTour tour = new RXTour(click, new RXTourStep(list, "There it is", "The new task is in the list."));
        RXOverlayPane pane = new RXOverlayPane(window);
        start.setOnAction(event -> tour.start(pane));
        return frame(380.0, 220.0, pane);
    }

    // ==================== Show it once ====================

    private static Node showOnce() {
        Label code = text("tour.setOnEnded(event -> {\n"
                + "    if (event.getReason() == RXTour.EndReason.FINISHED) {\n"
                + "        Preferences.userNodeForPackage(App.class)\n"
                + "                .putBoolean(\"tourShown\", true);\n"
                + "    }\n"
                + "});", "code");
        Label state = text("Not shown yet", "muted");
        boolean[] shown = new boolean[1];
        Button open = new Button("Open the window");
        Button reset = new Button("Forget");
        HBox bar = new HBox(8.0, open, reset, state);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        bar.setPadding(new Insets(6.0, 12.0, 6.0, 12.0));
        Label body = text("The tour starts when the window opens, until it has been finished once.", "muted");
        body.setWrapText(true);
        VBox content = new VBox(body);
        content.setPadding(new Insets(16.0));
        BorderPane window = new BorderPane(content);
        window.setTop(bar);

        RXTour tour = new RXTour(
                new RXTourStep(open, "Hello", "Finish this tour and it does not come back."),
                new RXTourStep(reset, "Forget", "Forget makes it come back."));
        // In the sample the flag is kept in memory; an application stores it,
        // as the code above does.
        tour.addEventHandler(RXTourEvent.ENDED, event -> {
            if (event.getReason() == RXTour.EndReason.FINISHED) {
                shown[0] = true;
                state.setText("Shown: the tour stays away");
            }
        });
        RXOverlayPane pane = new RXOverlayPane(window);
        open.setOnAction(event -> {
            if (!shown[0]) {
                tour.start(pane);
            }
        });
        reset.setOnAction(event -> {
            shown[0] = false;
            state.setText("Not shown yet");
        });
        return new VBox(10.0, frame(380.0, 150.0, pane), code);
    }

    // ==================== Helpers ====================

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }
}
