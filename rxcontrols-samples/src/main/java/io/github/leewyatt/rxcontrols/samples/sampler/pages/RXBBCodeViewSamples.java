package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBBCodeViewShowcase;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXBBCodeView page shows the showcase's field notes, release notes, a quiz with hidden
 * answers, text that arrives in pieces, an activity feed whose tags are labels, a progress bar
 * and an invitation with a button, a forum post with a photo and links, and an editor with a
 * live preview.
 */
public final class RXBBCodeViewSamples {

    private static final double TEXT_WIDTH = 400.0;

    // Formatted words arrive as a whole, everything else a few letters at a time
    private static final Pattern PIECE = Pattern.compile("\\[(\\w+)[^\\]]*][^\\[]*\\[/\\1]|[^\\[]{1,4}");

    private RXBBCodeViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXBBCodeView.description"),
                List.of(
                        fieldNotes(),
                        SampleCard.large(example("RXBBCodeView.releaseNotes.title"),
                                example("RXBBCodeView.releaseNotes.hint"),
                                column(new RXBBCodeView(ui("RXBBCodeView.releaseNotes")))),
                        SampleCard.large(example("RXBBCodeView.quiz.title"),
                                example("RXBBCodeView.quiz.hint"),
                                column(new RXBBCodeView(ui("RXBBCodeView.quiz")))),
                        SampleCard.large(example("RXBBCodeView.textInPieces.title"),
                                example("RXBBCodeView.textInPieces.hint"),
                                answer()),
                        SampleCard.large(example("RXBBCodeView.ownTags.title"),
                                example("RXBBCodeView.ownTags.hint"),
                                feed()),
                        SampleCard.large(example("RXBBCodeView.forumPost.title"),
                                example("RXBBCodeView.forumPost.hint"),
                                post()),
                        SampleCard.large(example("RXBBCodeView.livePreview.title"),
                                example("RXBBCodeView.livePreview.hint"),
                                editor())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Field notes ====================

    private static SampleCard fieldNotes() {
        final double maxImageSize = 200.0;
        RXBBCodeView view = RXBBCodeViewShowcase.createSamplePreview();
        view.setMaxImageWidth(maxImageSize);
        view.setMaxImageHeight(maxImageSize);
        SampleCard fieldNotes = SampleCard.canvas(example("RXBBCodeView.fieldNotes.title"),
                example("RXBBCodeView.fieldNotes.hint"),
                new VBox(10.0, view, linkTarget(view)));
        fieldNotes.getStyleClass().add("field-notes");
        return fieldNotes;
    }

    // ==================== Forum post ====================

    private static Node post() {
        RXBBCodeView view = new RXBBCodeView();
        // The photo comes with the samples, so nothing is loaded from the address in the text
        view.setImageFactory(address -> SampleImages.scenery(1));
        view.setMaxImageWidth(260.0);
        view.setMaxImageHeight(160.0);
        view.setContent(ui("RXBBCodeView.post"));
        return column(view, linkTarget(view));
    }

    private static Label linkTarget(RXBBCodeView view) {
        Label target = text(ui("RXBBCodeView.clickALink"), "hint");
        view.setOnLinkActivated(event -> target.setText(event.getHref()));
        return target;
    }

    // ==================== Live preview ====================

    private static Node editor() {
        TextArea editor = new TextArea(ui("RXBBCodeView.draft"));
        editor.setWrapText(true);
        editor.setPrefRowCount(5);
        HBox tools = new HBox(6.0, tool("B", editor), tool("I", editor), tool("U", editor), tool("S", editor));
        RXBBCodeView preview = new RXBBCodeView();
        preview.contentProperty().bind(editor.textProperty());
        VBox frame = new VBox(preview);
        frame.getStyleClass().add("receipt");
        return column(tools, editor, frame);
    }

    /** Puts the selected words between the tags of a format, which the button is named after. */
    private static RXButton tool(String name, TextArea editor) {
        RXButton button = plain(name);
        button.setOnAction(event -> {
            String tag = name.toLowerCase();
            String words = editor.getSelectedText();
            int start = editor.getSelection().getStart() + tag.length() + 2;
            editor.replaceSelection("[" + tag + "]" + words + "[/" + tag + "]");
            editor.requestFocus();
            editor.selectRange(start, start + words.length());
        });
        return button;
    }

    // ==================== Text in pieces ====================

    private static Node answer() {
        String whole = ui("RXBBCodeView.answer");
        List<String> pieces = PIECE.matcher(whole).results().map(MatchResult::group).toList();
        RXBBCodeView view = new RXBBCodeView(whole);
        int[] next = {0};
        Timeline typing = new Timeline(new KeyFrame(Duration.millis(45.0),
                event -> view.setContent(view.getContent() + pieces.get(next[0]++))));
        typing.setCycleCount(pieces.size());
        RXButton again = plain(ui("RXBBCodeView.playAgain"));
        again.disableProperty().bind(typing.statusProperty().isEqualTo(Animation.Status.RUNNING));
        again.setOnAction(event -> {
            next[0] = 0;
            view.setContent("");
            typing.playFromStart();
        });
        // The card keeps its height while the text grows
        Region frame = new VBox(view);
        frame.setMinHeight(150.0);
        HBox actions = new HBox(spacer(), again);
        return column(frame, actions);
    }

    // ==================== Tags of the application ====================

    private static Node feed() {
        Set<String> joined = new HashSet<>();
        RXBBCodeView view = new RXBBCodeView();
        view.setParser(BBCodeParser.builder()
                .linkTag("user", name -> "app:people/" + name)
                .linkTag("task", number -> "app:tasks/" + number)
                .inlineTag("status", BBCodeParser.Content.NONE, context -> statusTag(context.getTag().value()))
                .inlineTag("progress", BBCodeParser.Content.NONE, context -> progressBar(context.getTag().value()))
                .blockTag("invite", BBCodeParser.Content.MARKUP, context -> invitation(context, joined))
                .build());
        view.setContent(ui("RXBBCodeView.feed"));
        return column(view, linkTarget(view));
    }

    private static Node statusTag(String status) {
        Label tag = text(switch (status) {
            case "blocked" -> ui("RXBBCodeView.blocked");
            case "in-review" -> ui("RXBBCodeView.inReview");
            default -> ui("common.done");
        }, "status-tag");
        tag.pseudoClassStateChanged(PseudoClass.getPseudoClass(status), true);
        return tag;
    }

    private static Node progressBar(String percent) {
        // The author of a text can write anything: without a node, the tag is left out
        if (percent == null || !percent.matches("\\d{1,2}|100")) {
            return null;
        }
        ProgressBar bar = new ProgressBar(Integer.parseInt(percent) / 100.0);
        bar.setPrefWidth(80.0);
        // The text puts the bar in line with the words around it
        return new Label(percent + "%", bar);
    }

    private static Node invitation(BBCodeTagContext context, Set<String> joined) {
        // The view can create this node anew, so the button only shows what the application knows
        String id = context.getTag().value();
        RXButton button = plain(joinText(joined.contains(id)));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> {
            if (!joined.remove(id)) {
                joined.add(id);
            }
            button.setText(joinText(joined.contains(id)));
        });
        HBox invitation = new HBox(12.0, context.getContent(), button);
        invitation.setAlignment(Pos.CENTER_LEFT);
        invitation.getStyleClass().add("invitation");
        HBox.setHgrow(context.getContent(), Priority.ALWAYS);
        return invitation;
    }

    private static String joinText(boolean isJoined) {
        return ui(isJoined ? "RXBBCodeView.joined" : "RXBBCodeView.join");
    }

    // ==================== Helpers ====================

    private static VBox column(Node... nodes) {
        VBox column = new VBox(14.0, nodes);
        column.setAlignment(Pos.TOP_LEFT);
        column.setPrefWidth(TEXT_WIDTH);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }
}
