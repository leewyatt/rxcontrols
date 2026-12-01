package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTourStep;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Minimal {@link RXTour} demo: a small note editor with a tool bar, a list of
 * notes and a form, and a Take the tour button in the tool bar. The tour has
 * four steps: a welcome in the middle of the window, the New button, the
 * title field, and a last word in the middle again. The card and the
 * highlight slide from step to step; Next, Previous, the arrow keys and
 * Escape drive it. The full property panel lives in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXTourShowcase}.
 */
public class RXTourDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        Button newNote = new Button("New");
        Button save = new Button("Save");
        Button delete = new Button("Delete");
        Button takeTour = new Button("Take the tour");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        ToolBar toolBar = new ToolBar(newNote, save, new Separator(), delete, spacer, takeTour);

        ListView<String> notes = new ListView<>(FXCollections.observableArrayList(
                "Groceries", "Ideas for the weekend", "Meeting notes", "Books to read"));
        notes.setPrefWidth(220.0);
        notes.getSelectionModel().selectFirst();

        TextField title = new TextField("Groceries");
        TextArea text = new TextArea("Milk, bread, apples");
        VBox.setVgrow(text, Priority.ALWAYS);
        VBox form = new VBox(8.0, new Label("Title"), title, new Label("Note"), text);
        form.setPadding(new Insets(16.0));

        BorderPane page = new BorderPane(form);
        page.setTop(toolBar);
        page.setLeft(notes);

        RXTour tour = new RXTour(
                new RXTourStep(null, "Welcome",
                        "A quick look at the note editor. Use the buttons, or the arrow keys, to move on."),
                new RXTourStep(newNote, "New note", "Starts an empty note at the top of the list."),
                new RXTourStep(title, "Title", "Give the note a name. The list on the left shows it."),
                new RXTourStep(null, "That's it",
                        "Take the tour again from the tool bar at any time."));
        takeTour.setOnAction(event -> tour.start(takeTour));

        primaryStage.setScene(new Scene(new RXOverlayPane(page), 900.0, 560.0));
        primaryStage.setTitle("RXTour Demo");
        primaryStage.show();
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
