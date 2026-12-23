package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTransitionPane;
import io.github.leewyatt.rxcontrols.animation.page.AnimCube;
import io.github.leewyatt.rxcontrols.animation.page.AnimDissolve;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimShatter;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.AnimSwap;
import io.github.leewyatt.rxcontrols.animation.page.AnimWipe;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.scenery;

/**
 * The RXTransitionPane page: a notification bar whose notices each carry their own
 * controls, a sign-up wizard that slides forward and back, a weather panel that fades
 * from loading to the result, quotes that change with an animation picked from a
 * segmented control, and a photo viewer driven by thumbnails.
 */
public final class RXTransitionPaneSamples {

    private static final double FRAME_WIDTH = 440.0;
    private static final double FRAME_HEIGHT = 300.0;
    private static final double NOTICE_WIDTH = 560.0;
    private static final double NOTICE_HEIGHT = 30.0;

    private RXTransitionPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXTransitionPane.description"),
                List.of(example("RXTransitionPane.usage1"),
                        example("RXTransitionPane.usage2")),
                List.of(
                        SampleCard.wide(example("RXTransitionPane.notificationBar.title"),
                                example("RXTransitionPane.notificationBar.hint"),
                                notifications(life)),
                        SampleCard.large(example("RXTransitionPane.signUpWizard.title"),
                                example("RXTransitionPane.signUpWizard.hint"),
                                wizard()),
                        SampleCard.large(example("RXTransitionPane.loadingThenTheResult.title"),
                                example("RXTransitionPane.loadingThenTheResult.hint"),
                                weather()),
                        SampleCard.large(example("RXTransitionPane.pickAnAnimation.title"),
                                example("RXTransitionPane.pickAnAnimation.hint"),
                                quotes()),
                        SampleCard.large(example("RXTransitionPane.photoViewer.title"),
                                example("RXTransitionPane.photoViewer.hint"),
                                viewer())),
                NavKit.STYLESHEET);
    }

    // ==================== Notification bar ====================

    private static Node notifications(SampleLifecycle life) {
        List<Node> notices = List.of(
                notice("truck-icon", ui("RXTransitionPane.yourOrder1042HasShipped"), track()),
                notice("person-icon", ui("RXTransitionPane.miaChenStartedFollowingYou"), followBack()),
                notice("drive-icon", ui("RXTransitionPane.yourStorageIsAlmostFull"), storage()),
                notice("star-icon", ui("RXTransitionPane.howWasYourStayInLisbon"), stars()),
                notice("palette-icon", ui("RXTransitionPane.darkModeIsHere"), darkMode()),
                notice("calendar-icon", ui("RXTransitionPane.designReviewStartsIn5Minutes"), meeting()));
        RXTransitionPane pane = new RXTransitionPane(notices.get(0));
        pane.setAnimation(new AnimSlide(Orientation.VERTICAL));
        pane.setAnimationDuration(Duration.millis(400.0));
        // A fixed size keeps the bar steady whatever the notice holds.
        pane.setPrefSize(NOTICE_WIDTH, NOTICE_HEIGHT);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        Label count = text("1 / " + notices.size(), "notice-count");
        count.setMinWidth(Region.USE_PREF_SIZE);
        int[] index = {0};
        Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(4.0), event -> {
            index[0] = (index[0] + 1) % notices.size();
            pane.transitionTo(notices.get(index[0]), TransitionDirection.FORWARD);
            count.setText((index[0] + 1) + " / " + notices.size());
        }));
        timeline.setCycleCount(Animation.INDEFINITE);

        HBox bar = new HBox(16.0, pane, count);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("notice-bar");
        bar.setMaxWidth(Region.USE_PREF_SIZE);
        // The controls in a notice are live, so the bar holds still while the pointer is on
        // it, and rests while the page is not shown.
        Runnable rotate = () -> {
            if (life.isShown() && !bar.isHover()) {
                timeline.play();
            } else {
                timeline.pause();
            }
        };
        life.whenShown(rotate);
        life.whenHidden(rotate);
        bar.hoverProperty().addListener(obs -> rotate.run());
        return bar;
    }

    private static Node notice(String iconClass, String message, Node trailing) {
        HBox row = new HBox(10.0, icon(iconClass), text(message, "notice-text"), spacer(), trailing);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node track() {
        RXButton track = noticeButton(ui("RXTransitionPane.track"), true);
        track.setOnAction(event -> track.setText(ui("RXTransitionPane.opening")));
        return track;
    }

    private static Node followBack() {
        RXAvatar avatar = new RXAvatar();
        avatar.setText("MC");
        avatar.setPrefSize(24.0, 24.0);
        RXButton follow = noticeButton(ui("RXTransitionPane.followBack"), true);
        follow.setOnAction(event -> follow.setText(ui("common.following").equals(follow.getText())
                ? ui("RXTransitionPane.followBack") : ui("common.following")));
        HBox box = new HBox(8.0, avatar, follow);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Node storage() {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(0.92);
        ring.setPrefSize(22.0, 22.0);
        ring.setTrackStrokeWidth(3.0);
        ring.setProgressStrokeWidth(3.0);
        ring.setTextFactory(value -> "");
        HBox box = new HBox(8.0, ring, text("92%", "notice-count"), noticeButton(ui("common.upgrade"), true));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Node stars() {
        return new RXRating();
    }

    private static Node darkMode() {
        RXSwitchButton toggle = new RXSwitchButton(ui("RXTransitionPane.tryIt"));
        toggle.getStyleClass().add("notice-switch");
        return toggle;
    }

    private static Node meeting() {
        RXButton snooze = noticeButton(ui("RXTransitionPane.snooze"), false);
        snooze.setOnAction(event -> snooze.setText(ui("RXTransitionPane.snoozed")));
        HBox box = new HBox(8.0, snooze, noticeButton(ui("RXTransitionPane.join"), true));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    // A pill button for the bar: white for the main action, a light tint for the other.
    private static RXButton noticeButton(String value, boolean main) {
        RXButton button = new RXButton(value);
        button.getStyleClass().addAll("notice-action", main ? "main" : "other");
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    // ==================== Sign-up wizard ====================

    private static Node wizard() {
        List<Node> steps = List.of(
                step(ui("RXTransitionPane.yourAccount"), field(ui("common.email"), SampleAuthor.EMAIL),
                        field(ui("common.username"), SampleAuthor.X_USERNAME)),
                step(ui("RXTransitionPane.aboutYou"), field(ui("common.fullName"), SampleAuthor.NAME), field(ui("common.city"), "")),
                done());
        RXTransitionPane pane = new RXTransitionPane(steps.get(0));
        pane.setAnimation(new AnimSlide());
        pane.setAnimationDuration(Duration.millis(400.0));

        int[] index = {0};
        Label progress = text(ui("RXTransitionPane.step1Of3"), "muted");
        RXButton back = plain(ui("common.back"));
        RXButton next = solid(ui("common.next"), "indigo");
        Runnable update = () -> {
            progress.setText(ui("common.step") + (index[0] + 1) + ui("common.of") + steps.size());
            back.setDisable(index[0] == 0);
            next.setText(index[0] == steps.size() - 1 ? ui("common.startOver") : ui("common.next"));
        };
        back.setOnAction(event -> {
            index[0]--;
            pane.transitionTo(steps.get(index[0]), TransitionDirection.BACKWARD);
            update.run();
        });
        next.setOnAction(event -> {
            boolean restart = index[0] == steps.size() - 1;
            index[0] = restart ? 0 : index[0] + 1;
            pane.transitionTo(steps.get(index[0]),
                    restart ? TransitionDirection.BACKWARD : TransitionDirection.FORWARD);
            update.run();
        });
        update.run();

        HBox bar = new HBox(10.0, progress, spacer(), back, next);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(pane);
        window.setBottom(bar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, window);
    }

    private static Node step(String title, Node... fields) {
        VBox box = new VBox(8.0);
        box.getChildren().add(text(title, "page-title"));
        box.getChildren().addAll(fields);
        box.setPadding(new Insets(18.0, 40.0, 18.0, 40.0));
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("face");
        return box;
    }

    private static Node field(String label, String value) {
        RXTextField field = new RXTextField(value);
        field.setPromptText(label);
        return new VBox(4.0, text(label, "muted"), field);
    }

    private static Node done() {
        StackPane badge = new StackPane(icon("check-icon", "on-color", "large"));
        badge.getStyleClass().addAll("round-tile", "big", "lime");
        badge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox box = new VBox(10.0, badge, text(ui("RXTransitionPane.youReAllSet"), "page-title"),
                text(ui("RXTransitionPane.confirmationSentTo").formatted(SampleAuthor.EMAIL), "muted"));
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("face");
        return box;
    }

    // ==================== Pick an animation ====================

    private static Node quotes() {
        String[][] quotesData = {
                {ui("RXTransitionPane.simplicityIsAGreatVirtueBut"), "amber"},
                {ui("RXTransitionPane.makeItWorkMakeItRight"), "teal"},
                {ui("RXTransitionPane.theBestWayToGetA"), "violet"},
                {ui("RXTransitionPane.weeksOfCodingCanSaveYou"), "rose"}};
        Map<String, PageAnimation> animations = Map.of(
                "fade", new AnimFade(), "swap", new AnimSwap(), "wipe", new AnimWipe(),
                "cube", new AnimCube(), "shatter", new AnimShatter());
        RXSegmentedControl<String> picker = new RXSegmentedControl<>(
                RXSegmentedItem.of("fade", ui("common.fade")), RXSegmentedItem.of("swap", ui("RXTransitionPane.swap")),
                RXSegmentedItem.of("wipe", ui("common.wipe")), RXSegmentedItem.of("cube", ui("common.cube")),
                RXSegmentedItem.of("shatter", ui("RXTransitionPane.shatter")));

        List<Node> cards = new ArrayList<>();
        for (String[] quote : quotesData) {
            cards.add(quote(quote[0], quote[1]));
        }
        RXTransitionPane pane = new RXTransitionPane(cards.get(0));
        pane.setAnimationDuration(Duration.millis(700.0));
        picker.valueProperty().addListener((obs, old, key) ->
                pane.setAnimation(key == null ? null : animations.get(key)));
        picker.setValue("fade");

        int[] index = {0};
        RXButton next = solid(ui("RXTransitionPane.nextQuote"), "amber");
        next.setOnAction(event -> {
            index[0] = (index[0] + 1) % cards.size();
            pane.setContent(cards.get(index[0]));
        });
        pane.setPrefSize(380.0, 170.0);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox box = new VBox(14.0, picker, pane, next);
        box.setAlignment(Pos.CENTER);
        StackPane holder = new StackPane(box);
        holder.setPrefSize(FRAME_WIDTH, FRAME_HEIGHT);
        return holder;
    }

    private static Node quote(String words, String color) {
        Label mark = text("“", "quote-mark");
        Label body = wrapped(words, "quote-text");
        VBox card = new VBox(4.0, mark, body);
        card.setPadding(new Insets(14.0, 22.0, 18.0, 22.0));
        card.getStyleClass().addAll("quote-card", color);
        return card;
    }

    // ==================== Loading, then the result ====================

    private static Node weather() {
        RXTransitionPane pane = new RXTransitionPane(forecast(0));
        pane.setAnimation(new AnimFade());
        pane.setAnimationDuration(Duration.millis(350.0));

        int[] round = {0};
        RXButton refresh = plain(ui("common.refresh"));
        refresh.setGraphic(icon("refresh-icon"));
        PauseTransition wait = new PauseTransition(Duration.seconds(1.2));
        wait.setOnFinished(event -> {
            pane.setContent(forecast(round[0]));
            refresh.setDisable(false);
        });
        refresh.setOnAction(event -> {
            refresh.setDisable(true);
            round[0]++;
            pane.setContent(loading());
            wait.playFromStart();
        });
        HBox bar = new HBox(10.0, text("Bristol", "headline"), spacer(), refresh);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(pane);
        FocusHandOff.onDisable(refresh, window);
        window.setTop(bar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, window);
    }

    private static Node loading() {
        VBox box = new VBox(12.0, new RXDotPulse(), text(ui("RXTransitionPane.fetchingTheForecast"), "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node forecast(int round) {
        String[][] states = {{ui("RXTransitionPane.sunny"), "21°", "sun-icon", "amber"}, {ui("RXTransitionPane.cloudy"),
                "17°", "cloud-icon", "sky"},
                {ui("RXTransitionPane.rain"), "14°", "drop-icon", "indigo"}};
        String[] state = states[round % states.length];
        HBox now = new HBox(14.0, icon(state[2], state[3], "huge"),
                new VBox(2.0, text(state[1], "temperature"), text(state[0], "copy")));
        now.setAlignment(Pos.CENTER);
        HBox days = new HBox(18.0);
        days.setAlignment(Pos.CENTER);
        String[] names = {ui("common.tue"), ui("common.wed"), ui("common.thu"), ui("common.fri")};
        for (int i = 0; i < names.length; i++) {
            String[] day = states[(round + i + 1) % states.length];
            VBox column = new VBox(4.0, text(names[i], "muted"), icon(day[2], day[3]), text(day[1], "copy"));
            column.setAlignment(Pos.CENTER);
            days.getChildren().add(column);
        }
        VBox box = new VBox(18.0, now, days);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Photo viewer ====================

    private static Node viewer() {
        List<Image> images = scenery();
        RXTransitionPane pane = new RXTransitionPane(new RXImageView(images.get(0)));
        pane.setAnimation(new AnimDissolve());
        pane.setAnimationDuration(Duration.millis(700.0));
        VBox.setVgrow(pane, Priority.ALWAYS);

        HBox thumbs = new HBox(8.0);
        thumbs.setAlignment(Pos.CENTER);
        thumbs.setPadding(new Insets(10.0));
        int[] current = {0};
        for (int i = 0; i < images.size(); i++) {
            int index = i;
            RXImageView thumb = new RXImageView(images.get(i));
            thumb.setPrefSize(72.0, 46.0);
            thumb.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            thumb.getStyleClass().addAll("thumb", "clickable");
            thumb.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                if (index == current[0]) {
                    return;
                }
                TransitionDirection direction = index > current[0]
                        ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD;
                current[0] = index;
                pane.transitionTo(new RXImageView(images.get(index)), direction);
            });
            thumbs.getChildren().add(thumb);
        }
        VBox box = new VBox(pane, thumbs);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, box);
    }
}
