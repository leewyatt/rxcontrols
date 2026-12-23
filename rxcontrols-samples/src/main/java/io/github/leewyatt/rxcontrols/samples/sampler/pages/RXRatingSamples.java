package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBurstOptions;
import io.github.leewyatt.rxcontrols.RXBursts;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.animation.burst.BurstAnimation;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.AMBER;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.ORANGE;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.ROSE;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXRating page: a review with a label that follows the hover preview and a burst
 * that grows with the score, a read-only average on a product card, a face for each
 * score, the whole, half and any-fraction steps, a media library with a rating on every
 * row, and other icons, colors and sizes.
 */
public final class RXRatingSamples {

    private static final String[] RATING_KEYS = {"RXRating.terrible", "common.poor", "RXRating.okay", "common.good", "RXRating.excellent"};
    private static final RXBurstOptions TOP_BURST = RXBurstOptions.builder()
            .animation(BurstAnimation.FIREWORKS)
            .palette(List.of(AMBER, ORANGE, ROSE)).scale(1.6).build();

    private RXRatingSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXRating.description"),
                List.of(example("RXRating.usage1"),
                        example("RXRating.usage2")),
                List.of(
                        SampleCard.large(example("RXRating.reviewWithAPreviewAnd.title"),
                                example("RXRating.reviewWithAPreviewAnd.hint"),
                                review()),
                        SampleCard.large(example("RXRating.readOnlyAverageScore.title"),
                                example("RXRating.readOnlyAverageScore.hint"),
                                product()),
                        SampleCard.large(example("RXRating.aFaceForEachScore.title"),
                                example("RXRating.aFaceForEachScore.hint"),
                                faces()),
                        SampleCard.large(example("RXRating.wholeHalfAndAnyStep.title"),
                                example("RXRating.wholeHalfAndAnyStep.hint"),
                                steps()),
                        SampleCard.large(example("RXRating.ratingsThatCannotBeCleared.title"),
                                example("RXRating.ratingsThatCannotBeCleared.hint"),
                                library()),
                        SampleCard.large(example("RXRating.iconsColorsAndSizes.title"),
                                example("RXRating.iconsColorsAndSizes.hint"),
                                looks())),
                SelectionIcons.STYLESHEET);
    }

    private static Node review() {
        RXRating rating = new RXRating();
        rating.getStyleClass().add("large");
        rating.setAccessibleText(ui("RXRating.yourRating"));

        Label word = text("", "heading");
        word.textProperty().bind(Bindings.createStringBinding(
                () -> describe(rating.getHoverValue() != null ? rating.getHoverValue() : rating.getValue()),
                rating.hoverValueProperty(), rating.valueProperty()));

        // Every rating sparkles from its icon, which is found by the style class of
        // its position, and the burst grows with the score; clearing stays quiet.
        rating.setOnAction(event -> {
            Double now = rating.getValue();
            if (now != null) {
                int score = now.intValue();
                RXBursts.play(rating.lookup(".rx-rating > .item" + score),
                        score >= rating.getMax() ? TOP_BURST : starBurst(score));
            }
        });

        VBox box = new VBox(10.0, text(ui("common.howWasYourStay"), "heading"), rating, word);
        box.getStyleClass().add("form-panel");
        box.setAlignment(Pos.CENTER);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    /** Sparkles that grow with the score: 0.8 for one star, 0.2 more for each further one. */
    private static RXBurstOptions starBurst(int score) {
        return RXBurstOptions.builder().animation(BurstAnimation.SPARKLES).color(AMBER)
                .scale(0.5 + 0.15 * score).build();
    }

    private static String describe(Double value) {
        if (value == null) {
            return ui("common.tapAStarToRate");
        }
        return ui(RATING_KEYS[(int) Math.ceil(value) - 1]) + "  ·  " + format(value);
    }

    private static Node product() {
        RXImageView photo = new RXImageView(SampleImages.scenery(3));
        photo.setPrefSize(96.0, 72.0);
        photo.setImageRadius(8.0);

        RXRating average = new RXRating(3.7);
        average.setReadOnly(true);
        average.setAccessibleText(ui("RXRating.averageRating"));
        HBox score = new HBox(8.0, average, text(ui("RXRating.37128Reviews"), "hint"));
        score.setAlignment(Pos.CENTER_LEFT);

        VBox details = new VBox(6.0, text(ui("RXRating.lakesideCabin"), "heading"), score, text(ui("RXRating.from129ANight"), "body"));
        HBox card = new HBox(14.0, photo, details);
        card.getStyleClass().add("form-panel");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMaxWidth(Region.USE_PREF_SIZE);
        return card;
    }

    private static Node faces() {
        RXRating rating = new RXRating(4.0);
        rating.getStyleClass().addAll("faces", "large");
        rating.setAccessibleText(ui("RXRating.satisfaction"));

        Label word = text("", "heading");
        word.textProperty().bind(Bindings.createStringBinding(() -> {
            Double shown = rating.getHoverValue() != null ? rating.getHoverValue() : rating.getValue();
            return shown == null ? ui("RXRating.howDoYouFeel") : ui(RATING_KEYS[(int) Math.ceil(shown) - 1]);
        }, rating.hoverValueProperty(), rating.valueProperty()));

        VBox box = new VBox(10.0, rating, word);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node steps() {
        RXRating whole = new RXRating(3.0);
        whole.setAccessibleText(ui("RXRating.wholeStars"));
        RXRating half = new RXRating(3.5);
        half.setStep(RXRating.Step.HALF);
        half.setAccessibleText(ui("RXRating.halfStars"));

        GridPane grid = new GridPane();
        grid.setHgap(14.0);
        grid.setVgap(12.0);
        grid.addRow(0, text(ui("RXRating.whole"), "hint"), whole, valueLabel(whole));
        grid.addRow(1, text(ui("RXRating.half"), "hint"), half, valueLabel(half));
        RXRating any = new RXRating(3.7);
        any.setStep(RXRating.Step.ANY);
        any.setAccessibleText(ui("RXRating.anyFraction"));
        grid.addRow(2, text(ui("common.any"), "hint"), any, valueLabel(any));
        grid.setMaxWidth(Region.USE_PREF_SIZE);
        return grid;
    }

    private static Label valueLabel(RXRating rating) {
        Label label = text("", "value");
        label.textProperty().bind(Bindings.createStringBinding(
                () -> rating.getValue() == null ? ui("RXRating.notRated")
                        : String.format(Locale.ROOT, "%.2f", rating.getValue()),
                rating.valueProperty()));
        return label;
    }

    private static Node library() {
        String[][] tracks = {
                {"Harbor Lights", "John Doe"}, {"Slow Morning", "Jane Doe"},
                {"Northbound", "John Smith"}, {"Afterglow", "Jane Roe"}};
        Double[] ratings = {5.0, 3.0, null, 4.0};
        List<RXRating> all = new ArrayList<>();
        VBox rows = new VBox(10.0);
        for (int i = 0; i < tracks.length; i++) {
            RXImageView cover = new RXImageView(SampleImages.scenery(i + 1));
            cover.setPrefSize(36.0, 36.0);
            cover.setImageRadius(6.0);
            VBox names = new VBox(1.0, text(tracks[i][0], "body"), text(tracks[i][1], "hint"));
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            RXRating rating = new RXRating(ratings[i]);
            rating.setClearable(false);
            rating.setAccessibleText(ui("RXRating.ratingOf") + tracks[i][0]);
            all.add(rating);
            HBox row = new HBox(10.0, cover, names, spacer, rating);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }

        Label summary = text("", "hint");
        Runnable count = () -> {
            long rated = all.stream().filter(rating -> rating.getValue() != null).count();
            summary.setText(rated + ui("common.of") + all.size() + ui("RXRating.rated"));
        };
        all.forEach(rating -> rating.valueProperty().addListener(observable -> count.run()));
        count.run();

        VBox box = new VBox(12.0, rows, summary);
        box.getStyleClass().add("form-panel");
        box.setPrefWidth(340.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node looks() {
        RXRating hearts = new RXRating(4.0);
        hearts.getStyleClass().add(RXRating.STYLE_CLASS_HEART);
        hearts.setAccessibleText(ui("common.hearts"));

        RXRating teal = new RXRating(2.5);
        teal.setStep(RXRating.Step.HALF);
        teal.getStyleClass().add("teal");
        teal.setAccessibleText(ui("RXRating.tealStars"));

        RXRating ten = new RXRating(7.0);
        ten.setMax(10);
        ten.getStyleClass().add("small");
        ten.setAccessibleText(ui("RXRating.tenStars"));

        RXRating big = new RXRating(4.5);
        big.setStep(RXRating.Step.HALF);
        big.getStyleClass().addAll("large", "violet");
        big.setAccessibleText(ui("RXRating.largeStars"));

        RXRating disabled = new RXRating(3.0);
        disabled.setDisable(true);
        disabled.setAccessibleText(ui("RXRating.disabledRating"));

        GridPane grid = new GridPane();
        grid.setHgap(18.0);
        grid.setVgap(12.0);
        grid.addRow(0, text(ui("common.hearts"), "hint"), hearts);
        grid.addRow(1, text(ui("RXRating.customColor"), "hint"), teal);
        grid.addRow(2, text(ui("RXRating.tenSmall"), "hint"), ten);
        grid.addRow(3, text(ui("common.large"), "hint"), big);
        grid.addRow(4, text(ui("RXRating.disabled"), "hint"), disabled);
        grid.setMaxWidth(Region.USE_PREF_SIZE);
        return grid;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
