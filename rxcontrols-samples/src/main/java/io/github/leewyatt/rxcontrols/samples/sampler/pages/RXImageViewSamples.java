package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXImageView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.fixedWidth;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.roundClip;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.wrapped;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.scenery;

/**
 * The RXImageView page: the three fit modes side by side, rounded corners, a matted
 * print made with image insets, a product gallery and an article card.
 */
public final class RXImageViewSamples {

    private static final int PHOTO_COUNT = 4;

    private RXImageViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXImageView.description"),
                List.of(example("RXImageView.usage1"),
                        example("RXImageView.usage2")),
                List.of(
                        SampleCard.wide(example("RXImageView.fitModes.title"),
                                example("RXImageView.fitModes.hint"),
                                fit(RXImageFit.COVER, ui("RXImageView.coverDefault")),
                                fit(RXImageFit.CONTAIN, "CONTAIN"),
                                fit(RXImageFit.STRETCH, "STRETCH")),
                        SampleCard.medium(example("RXImageView.roundedCorners.title"),
                                example("RXImageView.roundedCorners.hint"),
                                rounded(0.0, "0"), rounded(12.0, "12"), rounded(34.0, "34")),
                        SampleCard.medium(example("RXImageView.mattedPrint.title"),
                                example("RXImageView.mattedPrint.hint"),
                                matted()),
                        SampleCard.large(example("RXImageView.productGallery.title"),
                                example("RXImageView.productGallery.hint"),
                                gallery()),
                        SampleCard.large(example("RXImageView.articleCard.title"),
                                example("RXImageView.articleCard.hint"),
                                article())),
                MediaKit.STYLESHEET);
    }

    // ==================== Fit modes ====================

    private static Node fit(RXImageFit fit, String caption) {
        RXImageView view = new RXImageView(scenery(1));
        view.setImageFit(fit);
        view.setPrefSize(150.0, 170.0);
        view.getStyleClass().add("letterbox");
        VBox box = new VBox(8.0, view, text(caption, "code"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Rounded corners ====================

    private static Node rounded(double radius, String caption) {
        RXImageView view = new RXImageView(scenery(2));
        view.setPrefSize(68.0, 68.0);
        view.setImageRadius(radius);
        VBox box = new VBox(6.0, view, text(caption, "code"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Matted print ====================

    private static Node matted() {
        RXImageView view = new RXImageView(scenery(3));
        view.setPrefSize(180.0, 150.0);
        view.setImageInsets(new Insets(12.0, 12.0, 12.0, 12.0));
        view.getStyleClass().add("mat");
        VBox box = new VBox(8.0, view, text(ui("RXImageView.autumnRiver2024"), "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Product gallery ====================

    private static Node gallery() {
        List<Image> photos = new ArrayList<>();
        for (int i = 1; i <= PHOTO_COUNT; i++) {
            photos.add(scenery(i));
        }
        RXImageView main = new RXImageView(photos.get(0));
        main.setPrefSize(300.0, 180.0);
        main.setImageRadius(10.0);

        HBox thumbs = new HBox(8.0);
        thumbs.setAlignment(Pos.CENTER);
        for (Image photo : photos) {
            RXImageView thumb = new RXImageView(photo);
            thumb.setPrefSize(60.0, 44.0);
            thumb.setImageRadius(6.0);
            thumb.setMouseTransparent(true);
            StackPane frame = new StackPane(thumb);
            frame.getStyleClass().add("thumb");
            if (photo == photos.get(0)) {
                frame.getStyleClass().add("selected");
            }
            frame.setOnMouseClicked(event -> {
                main.setImage(photo);
                thumbs.getChildren().forEach(node -> node.getStyleClass().remove("selected"));
                frame.getStyleClass().add("selected");
            });
            thumbs.getChildren().add(frame);
        }
        VBox box = new VBox(10.0, main, thumbs);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Article card ====================

    private static Node article() {
        RXImageView cover = new RXImageView(scenery(4));
        cover.setPrefSize(280.0, 130.0);
        VBox texts = new VBox(4.0,
                text(ui("RXImageView.travel"), "eyebrow"),
                wrapped(ui("RXImageView.threeQuietValleysWorthTheLong"), "headline"),
                text(ui("RXImageView.leeWyatt6MinRead"), "muted"));
        texts.getStyleClass().add("article-body");
        VBox card = new VBox(cover, texts);
        card.getStyleClass().add("article");
        return roundClip(fixedWidth(card, 280.0), 10.0);
    }
}
