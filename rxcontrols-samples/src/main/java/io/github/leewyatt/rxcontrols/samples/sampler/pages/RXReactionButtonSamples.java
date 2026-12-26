package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXReactionButton;
import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.animation.burst.BurstAnimation;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXReactionButton page: a photo post liked by double click, a text post with like,
 * repost and bookmark buttons and their counts, and the burst effects in custom colors.
 */
public final class RXReactionButtonSamples {

    private static final double POST_WIDTH = 320.0;
    private static final double TEXT_POST_WIDTH = 440.0;

    private RXReactionButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXReactionButton.description"),
                List.of(example("RXReactionButton.usage1"),
                        example("RXReactionButton.usage2")),
                List.of(
                        SampleCard.large(example("RXReactionButton.doubleClickToLike.title"),
                                example("RXReactionButton.doubleClickToLike.hint"),
                                photoPost()),
                        SampleCard.large(example("RXReactionButton.countsOnAPost.title"),
                                example("RXReactionButton.countsOnAPost.hint"),
                                textPost()),
                        SampleCard.wide(example("RXReactionButton.burstEffects.title"),
                                example("RXReactionButton.burstEffects.hint"),
                                burst(ui("RXReactionButton.classic"), BurstAnimation.CLASSIC, "rose"),
                                burst(ui("RXReactionButton.sparkles"), BurstAnimation.SPARKLES, "orange"),
                                burst(ui("RXReactionButton.confetti"), BurstAnimation.CONFETTI, "amber"),
                                burst(ui("RXReactionButton.fireworks"), BurstAnimation.FIREWORKS, "lime"),
                                burst(ui("common.hearts"), BurstAnimation.HEARTS, "teal"),
                                burst(ui("RXReactionButton.bubbles"), BurstAnimation.BUBBLES, "sky"),
                                burst(ui("RXReactionButton.rays"), BurstAnimation.RAYS, "violet"),
                                burst(ui("RXReactionButton.explosion"), BurstAnimation.EXPLOSION, "pink"))),
                ButtonIcons.STYLESHEET);
    }

    private static RXReactionButton styled(String styleClass) {
        RXReactionButton button = new RXReactionButton();
        button.getStyleClass().add(styleClass);
        return button;
    }

    private static RXReactionButton counted(RXReactionButton button, int count) {
        button.setText(String.valueOf(count));
        button.selectedProperty().addListener((obs, was, now) ->
                button.setText(String.valueOf(now ? count + 1 : count)));
        return button;
    }

    private static Node photoPost() {
        RXImageView photo = new RXImageView(SampleImages.scenery(1));
        photo.setImageRadius(12.0);
        photo.setPrefSize(POST_WIDTH, 190.0);
        RXRibbonBadge ribbon = new RXRibbonBadge(photo, ui("RXReactionButton.doubleClickThePhoto"));
        ribbon.getStyleClass().add("warning");

        RXReactionButton like = counted(new RXReactionButton(), 86);
        RXReactionButton save = styled(RXReactionButton.STYLE_CLASS_BOOKMARK);
        photo.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                if (like.isSelected()) {
                    like.playBurst();
                } else {
                    like.fire();
                }
            }
        });
        Label caption = new Label(ui("RXReactionButton.morningAtTheBeach"));
        caption.getStyleClass().add("post-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(4.0, caption, spacer, like, save);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox post = new VBox(10.0, ribbon, actions);
        post.setMaxWidth(POST_WIDTH);
        return post;
    }

    private static Node textPost() {
        RXAvatar avatar = new RXAvatar(SampleImages.image("/images/avatar.png"));
        avatar.setPrefSize(40.0, 40.0);
        Label name = new Label(SampleAuthor.NAME);
        name.getStyleClass().add("post-title");
        Label meta = new Label(ui("RXReactionButton.postMeta").formatted(SampleAuthor.X_HANDLE));
        meta.getStyleClass().add("result");
        HBox author = new HBox(10.0, avatar, new VBox(1.0, name, meta));
        author.setAlignment(Pos.CENTER_LEFT);

        Label body = new Label(ui("RXReactionButton.finallyFinishedTheCabinTripPhoto"));
        body.getStyleClass().add("post-body");
        body.setWrapText(true);

        RXReactionButton like = counted(new RXReactionButton(), 128);
        like.setBurstAnimation(BurstAnimation.HEARTS);
        // No repost icon is built in; a style class gives the button its own shape and color.
        RXReactionButton repost = counted(styled("repost"), 14);
        repost.setBurstAnimation(BurstAnimation.RAYS);
        RXReactionButton save = counted(styled(RXReactionButton.STYLE_CLASS_BOOKMARK), 36);
        save.setBurstAnimation(BurstAnimation.SPARKLES);
        HBox actions = new HBox(12.0, like, repost, save);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox post = new VBox(12.0, author, body, actions);
        post.getStyleClass().add("text-post");
        post.setPrefWidth(TEXT_POST_WIDTH);
        post.setMaxWidth(Region.USE_PREF_SIZE);
        return post;
    }

    private static RXReactionButton burst(String name, BurstAnimation animation, String color) {
        RXReactionButton button = new RXReactionButton(name);
        button.setBurstAnimation(animation);
        button.getStyleClass().add(color);
        // Clicking would otherwise leave the focus ring on the button the user just tried.
        button.setFocusTraversable(false);
        return button;
    }
}
