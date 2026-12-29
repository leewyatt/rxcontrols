package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXBBCodeView}: a topic of a forum. Text can be selected and copied, links
 * open in the browser, and the reply at the bottom is shown while it is typed.
 */
public class RXBBCodeViewDemo extends Application {

    // One parser for all posts: [user=ada] leads to a page of this forum
    private static final BBCodeParser PARSER = BBCodeParser.builder()
            .linkTag("user", name -> "https://example.com/members/" + name)
            .build();

    private static final String QUESTION = """
            Hi all, my list gets slow as soon as it has [b]more than 10,000 rows[/b]. This is how I fill it:

            [code=java]
            for (Row row : rows) {
                list.getItems().add(row);
            }
            [/code]

            What I have tried so far:
            [list=1]
            [*]a [i]background[/i] task, which only moved the problem
            [*]fewer nodes in each cell
            [/list]
            """;

    private static final String ANSWER = """
            [quote=Lena]This is how I fill it[/quote]
            Every [icode]add[/icode] is a change that the list has to handle. Add all rows [u]at once[/u]:

            [code=java]list.getItems().addAll(rows);[/code]

            [table]
            [tr][th]Rows[/th][th align=right]add[/th][th align=right]addAll[/th][/tr]
            [tr][td]1,000[/td][td align=right]40 ms[/td][td align=right]1 ms[/td][/tr]
            [tr][td]10,000[/td][td align=right][color=#e5484d]3.9 s[/color][/td]\
            [td align=right][color=#30a46c]6 ms[/color][/td][/tr]
            [/table]

            There is more about this in the [url=https://openjfx.io]documentation[/url]. \
            Thanks to [user=ada]Ada[/user] for the numbers!

            [spoiler=Why it is that slow]The list asks for its height after [b]each[/b] change.[/spoiler]
            """;

    @Override
    public void start(Stage stage) {
        VBox topic = new VBox(24.0, createPost("Lena", QUESTION), createPost("Marc", ANSWER));
        topic.setPadding(new Insets(24.0));
        ScrollPane scrollPane = new ScrollPane(topic);
        scrollPane.setFitToWidth(true);

        RXBBCodeView preview = createView("");
        preview.setPlaceholder(new Label("Your reply will look like this"));
        preview.setPadding(new Insets(8.0));
        TextArea editor = new TextArea();
        editor.setPromptText("Reply with [b]BBCode[/b], Ctrl or Cmd + Enter to send");
        editor.setWrapText(true);
        editor.setPrefRowCount(4);
        preview.contentProperty().bind(editor.textProperty());

        Runnable send = () -> {
            if (!editor.getText().isBlank()) {
                topic.getChildren().add(createPost("You", editor.getText()));
                editor.clear();
                scrollPane.applyCss();
                scrollPane.layout();
                scrollPane.setVvalue(scrollPane.getVmax());
            }
        };
        editor.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER && event.isShortcutDown()) {
                send.run();
                event.consume();
            }
        });
        Button reply = new Button("Reply");
        reply.setOnAction(event -> send.run());
        HBox input = new HBox(8.0, editor, reply);
        HBox.setHgrow(editor, Priority.ALWAYS);
        ScrollPane previewPane = new ScrollPane(preview);
        previewPane.setFitToWidth(true);
        previewPane.setPrefHeight(96.0);
        VBox bottom = new VBox(8.0, input, previewPane);
        bottom.setPadding(new Insets(12.0));

        BorderPane root = new BorderPane(scrollPane);
        root.setBottom(bottom);
        // The posts are on the same surface as other content. JavaFX cannot show bold or italic text in
        // the system font of some platforms.
        root.setStyle("-fx-font-family: Arial;");
        topic.setStyle("-fx-background-color: -fx-control-inner-background;");
        scrollPane.setFitToHeight(true);
        stage.setScene(new Scene(root, 680.0, 820.0));
        stage.setTitle("RXBBCodeView Demo");
        stage.show();
        scrollPane.requestFocus();
    }

    private Node createPost(String author, String text) {
        RXAvatar avatar = new RXAvatar();
        avatar.setText(author.substring(0, 1));
        Label name = new Label(author);
        name.setStyle("-fx-font-weight: bold;");
        VBox post = new VBox(6.0, name, createView(text));
        HBox row = new HBox(12.0, avatar, post);
        HBox.setHgrow(post, Priority.ALWAYS);
        return row;
    }

    private RXBBCodeView createView(String text) {
        RXBBCodeView view = new RXBBCodeView();
        view.setParser(PARSER);
        view.setContent(text);
        view.setOnLinkActivated(event -> getHostServices().showDocument(event.getHref()));
        return view;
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
