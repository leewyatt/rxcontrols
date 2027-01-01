package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.RXToggleButton;
import io.github.leewyatt.rxcontrols.RXTransitionLabel;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.samples.support.TrendBadge;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;

/**
 * The RXNumberFlow page: the counters under an episode, a countdown, a trend badge next to
 * its bare number, a price that follows a slider, one value in several formats and the
 * same change as rolling digits and as sliding text.
 */
public final class RXNumberFlowSamples {

    private static final String STYLESHEET =
            RXNumberFlowSamples.class.getResource("rx-number-samples.css").toExternalForm();

    private static final List<Double> CHANGES = List.of(0.056, -0.391, 0.003, 0.0, 1.248, -0.05);
    private static final List<Double> AMOUNTS = List.of(998.5, 1002.25, -1002.25, 35.0, 1_250_000.0);
    private static final List<Integer> STEPS = List.of(1284, 1291, 1309, 998, 1002);
    // The countdown runs across the full hour, where all three numbers change, and starts again.
    private static final int SALE_SECONDS = 2 * 3600 + 5;
    private static final int LAST_SECONDS = 2 * 3600 - 5;
    private static final int PRICE_PER_SEAT = 12;

    private RXNumberFlowSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXNumberFlow.description"),
                List.of(
                        SampleCard.medium(example("RXNumberFlow.activity.title"),
                                example("RXNumberFlow.activity.hint"),
                                activity(life)),
                        SampleCard.medium(example("RXNumberFlow.countdown.title"),
                                example("RXNumberFlow.countdown.hint"),
                                countdown(life)),
                        SampleCard.wide(example("RXNumberFlow.trend.title"),
                                example("RXNumberFlow.trend.hint"),
                                trend()),
                        SampleCard.medium(example("RXNumberFlow.price.title"),
                                example("RXNumberFlow.price.hint"),
                                price()),
                        SampleCard.medium(example("RXNumberFlow.formats.title"),
                                example("RXNumberFlow.formats.hint"),
                                formats()),
                        SampleCard.wide(example("RXNumberFlow.compare.title"),
                                example("RXNumberFlow.compare.hint"),
                                compare())),
                STYLESHEET);
    }

    // ==================== Activity ====================

    private static Node activity(SampleLifecycle life) {
        RXNumberFlow plays = count(98_640);
        RXNumberFlow likes = count(999);
        RXNumberFlow comments = count(99);

        RXToggleButton like = new RXToggleButton();
        like.getStyleClass().add("like-button");
        like.setGraphic(counter("heart-icon", likes));
        like.accessibleTextProperty().bind(Bindings.concat(ui("RXNumberFlow.like"), " ", likes.textProperty()));
        like.selectedProperty().addListener((observable, was, liked) ->
                likes.setValue(likes.getValue().intValue() + (liked ? 1 : -1)));
        RXButton comment = new RXButton();
        comment.getStyleClass().add("activity-button");
        comment.setGraphic(counter("comment-icon", comments));
        comment.accessibleTextProperty().bind(
                Bindings.concat(ui("RXNumberFlow.comments"), " ", comments.textProperty()));
        comment.setOnAction(event -> comments.setValue(comments.getValue().intValue() + 1));

        // An episode people are listening to right now.
        Random random = new Random(7L);
        Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(1.8), event -> {
            plays.setValue(plays.getValue().intValue() + 40 + random.nextInt(400));
            comments.setValue(comments.getValue().intValue() + random.nextInt(3));
        }));
        timeline.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(timeline);

        HBox counters = new HBox(4.0, counter("play-icon", plays), like, comment);
        counters.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(10.0,
                text(ui("RXNumberFlow.episode"), "headline"),
                text(ui("RXNumberFlow.show"), "muted"), counters);
        box.getStyleClass().add("panel");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        // Room for the numbers to grow, so that the panel keeps its size.
        box.setPrefWidth(300.0);
        return box;
    }

    private static RXNumberFlow count(int value) {
        RXNumberFlow flow = new RXNumberFlow(value);
        flow.setNumberFormat(NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT));
        return flow;
    }

    private static HBox counter(String iconClass, RXNumberFlow flow) {
        HBox box = new HBox(6.0, icon(iconClass), flow);
        box.getStyleClass().add("activity-counter");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    // ==================== Countdown ====================

    private static Node countdown(SampleLifecycle life) {
        RXNumberFlow hours = timePart(0);
        RXNumberFlow minutes = timePart(60);
        RXNumberFlow seconds = timePart(60);
        int[] left = {SALE_SECONDS};
        Runnable show = () -> {
            hours.setValue(left[0] / 3600);
            minutes.setValue(left[0] / 60 % 60);
            seconds.setValue(left[0] % 60);
        };
        show.run();
        Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> {
            left[0] = left[0] == LAST_SECONDS ? SALE_SECONDS : left[0] - 1;
            show.run();
        }));
        timeline.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(timeline);

        HBox row = new HBox(8.0,
                timeUnit(hours, ui("RXNumberFlow.hours")), text(":", "time-separator"),
                timeUnit(minutes, ui("RXNumberFlow.minutes")), text(":", "time-separator"),
                timeUnit(seconds, ui("RXNumberFlow.seconds")));
        row.setAlignment(Pos.TOP_CENTER);
        VBox box = new VBox(10.0, text(ui("RXNumberFlow.saleEndsIn"), "muted"), row);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static RXNumberFlow timePart(int wrapAt) {
        RXNumberFlow flow = new RXNumberFlow();
        flow.setNumberFormat(new DecimalFormat("00"));
        flow.setWrapAt(wrapAt);
        flow.getStyleClass().add("time-part");
        return flow;
    }

    private static Node timeUnit(RXNumberFlow flow, String name) {
        VBox box = new VBox(2.0, flow, text(name, "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Trend ====================

    private static Node trend() {
        TrendBadge badge = new TrendBadge(CHANGES.get(0));
        RXNumberFlow bare = new RXNumberFlow(CHANGES.get(0));
        bare.numberFormatProperty().bind(badge.getNumber().numberFormatProperty());
        bare.getStyleClass().add("trend-number");

        int[] index = {0};
        RXButton next = new RXButton(ui("RXNumberFlow.nextValue"));
        next.setOnAction(event -> {
            index[0] = (index[0] + 1) % CHANGES.size();
            bare.setValue(CHANGES.get(index[0]));
            badge.setChange(CHANGES.get(index[0]));
        });

        HBox row = new HBox(56.0, next,
                captioned(bare, ui("RXNumberFlow.numberOnly")),
                captioned(badge, ui("RXNumberFlow.wholeBadge")));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static VBox captioned(Node node, String caption) {
        return captioned(node, text(caption, "muted"));
    }

    private static VBox captioned(Node node, Label caption) {
        HBox holder = new HBox(node);
        holder.setAlignment(Pos.CENTER);
        holder.setMinHeight(44.0);
        VBox box = new VBox(6.0, holder, caption);
        box.setAlignment(Pos.CENTER);
        box.setMinWidth(150.0);
        return box;
    }

    // ==================== Price ====================

    private static Node price() {
        RXSlider seats = new RXSlider(1.0, 120.0, 8.0);
        seats.setPrefWidth(220.0);
        RXNumberFlow total = new RXNumberFlow();
        NumberFormat dollars = NumberFormat.getCurrencyInstance(Locale.US);
        dollars.setMaximumFractionDigits(0);
        total.setNumberFormat(dollars);
        total.valueProperty().bind(Bindings.createObjectBinding(
                () -> (int) Math.round(seats.getValue()) * PRICE_PER_SEAT, seats.valueProperty()));
        total.getStyleClass().add("price");
        RXNumberFlow count = new RXNumberFlow();
        count.valueProperty().bind(Bindings.createObjectBinding(
                () -> (int) Math.round(seats.getValue()), seats.valueProperty()));

        HBox amount = new HBox(6.0, total, text(ui("common.perMonth"), "muted"));
        amount.setAlignment(Pos.BASELINE_LEFT);
        HBox seatRow = new HBox(6.0, text(ui("RXNumberFlow.seats"), "muted"), count);
        seatRow.setAlignment(Pos.BASELINE_LEFT);
        VBox box = new VBox(10.0, amount, seats, seatRow);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // ==================== Formats ====================

    private static Node formats() {
        GridPane grid = new GridPane();
        grid.setHgap(18.0);
        grid.setVgap(6.0);
        List<RXNumberFlow> flows = List.of(
                formatRow(grid, 0, "getCurrencyInstance(US)", NumberFormat.getCurrencyInstance(Locale.US)),
                formatRow(grid, 1, "getInstance(GERMANY)", NumberFormat.getInstance(Locale.GERMANY)),
                formatRow(grid, 2, "getCompactNumberInstance", NumberFormat.getCompactNumberInstance(
                        Locale.US, NumberFormat.Style.SHORT)),
                formatRow(grid, 3, "null", null));
        int[] index = {0};
        RXButton next = new RXButton(ui("RXNumberFlow.nextValue"));
        next.setOnAction(event -> {
            index[0] = (index[0] + 1) % AMOUNTS.size();
            flows.forEach(flow -> flow.setValue(AMOUNTS.get(index[0])));
        });
        VBox box = new VBox(12.0, grid, next);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXNumberFlow formatRow(GridPane grid, int row, String name, NumberFormat format) {
        RXNumberFlow flow = new RXNumberFlow(AMOUNTS.get(0));
        flow.setNumberFormat(format);
        flow.getStyleClass().add("format-number");
        grid.addRow(row, text(name, "code"), flow);
        return flow;
    }

    // ==================== Compare ====================

    private static Node compare() {
        RXNumberFlow digits = new RXNumberFlow(STEPS.get(0));
        digits.getStyleClass().add("compare-number");
        NumberFormat format = digits.getNumberFormat();

        RXTransitionLabel whole = new RXTransitionLabel(format.format(STEPS.get(0)));
        whole.setAnimation(new AnimSlide(Orientation.VERTICAL));
        whole.setPrefSize(110.0, 38.0);
        whole.getStyleClass().add("compare-text");

        int[] index = {0};
        RXButton next = new RXButton(ui("RXNumberFlow.nextValue"));
        next.setOnAction(event -> {
            int before = STEPS.get(index[0]);
            index[0] = (index[0] + 1) % STEPS.size();
            int now = STEPS.get(index[0]);
            digits.setValue(now);
            whole.setDirection(now > before ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD);
            whole.setText(format.format(now));
        });
        HBox row = new HBox(56.0, next,
                captioned(digits, text("RXNumberFlow", "code")),
                captioned(whole, text("RXTransitionLabel", "code")));
        row.setAlignment(Pos.CENTER);
        return row;
    }
}
