package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXSegmentedStepIndicator;
import io.github.leewyatt.rxcontrols.RXSegmentedStepIndicator.TitleSide;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.IntConsumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXSegmentedStepIndicator page: a checkout flow with step names, an onboarding tour,
 * a step that fills as its fields are completed, video chapters with hover and click,
 * and workout sets on thick segments.
 */
public final class RXSegmentedStepIndicatorSamples {

    private static final int SET_COUNT = 5;

    private RXSegmentedStepIndicatorSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSegmentedStepIndicator.description"),
                List.of(example("RXSegmentedStepIndicator.usage1"),
                        example("RXSegmentedStepIndicator.usage2")),
                List.of(
                        SampleCard.wide(example("RXSegmentedStepIndicator.checkout.title"),
                                example("RXSegmentedStepIndicator.checkout.hint"),
                                checkout()),
                        SampleCard.large(example("RXSegmentedStepIndicator.onboarding.title"),
                                example("RXSegmentedStepIndicator.onboarding.hint"),
                                onboarding()),
                        SampleCard.large(example("RXSegmentedStepIndicator.stepInProgress.title"),
                                example("RXSegmentedStepIndicator.stepInProgress.hint"),
                                profileStep()),
                        SampleCard.large(example("RXSegmentedStepIndicator.videoChapters.title"),
                                example("RXSegmentedStepIndicator.videoChapters.hint"),
                                chapters()),
                        SampleCard.large(example("RXSegmentedStepIndicator.workoutSets.title"),
                                example("RXSegmentedStepIndicator.workoutSets.hint"),
                                workout())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Checkout ====================

    private static Node checkout() {
        List<String> checkoutData = List.of(ui("RXSegmentedStepIndicator.cart"), ui("common.shipping"),
                ui("common.payment"), ui("RXSegmentedStepIndicator.review"));
        List<String> checkoutText = List.of(
                ui("RXSegmentedStepIndicator.2Items8600EditQuantities"),
                ui("RXSegmentedStepIndicator.deliverTo12HarborStreetStandard"),
                ui("RXSegmentedStepIndicator.payWithTheCardEndingIn"),
                ui("RXSegmentedStepIndicator.checkTheOrderOnceMoreThen"));
        RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(checkoutData.size());
        steps.setSelectedIndex(1);
        steps.setSegmentHeight(6.0);
        steps.setTitleSide(TitleSide.TOP);
        steps.setTitleFactory(i -> new Label(checkoutData.get(i)));
        steps.setMaxWidth(Double.MAX_VALUE);

        Label title = text("", "headline");
        Label body = text("", "copy");
        RXButton back = plain(ui("RXSegmentedStepIndicator.back"));
        RXButton next = solid(ui("common.continue"), "indigo");
        Runnable update = () -> {
            int index = steps.getSelectedIndex();
            boolean placed = steps.isCompleted();
            title.setText(placed ? ui("common.orderPlaced") : checkoutData.get(index));
            body.setText(placed ? ui("RXSegmentedStepIndicator.weSentTheReceiptTo").formatted(SampleAuthor.EMAIL)
                    : checkoutText.get(index));
            back.setDisable(index == 0 || placed);
            next.setDisable(placed);
            next.setText(index == checkoutData.size() - 1 ? ui("common.placeOrder") : ui("common.continue"));
        };
        RXButton restart = plain(ui("common.startOver"));
        FocusHandOff.onDisable(back, next);
        FocusHandOff.onDisable(next, restart);
        back.setOnAction(event -> {
            steps.setSelectedIndex(steps.getSelectedIndex() - 1);
            update.run();
        });
        // Placing the order fills the last step, which completes the indicator.
        next.setOnAction(event -> {
            if (steps.getSelectedIndex() == checkoutData.size() - 1) {
                steps.setSegmentProgress(1.0);
            } else {
                steps.setSelectedIndex(steps.getSelectedIndex() + 1);
            }
            update.run();
        });
        steps.setOnSegmentClicked(event -> {
            if (event.getSegmentIndex() < steps.getSelectedIndex() && !next.isDisabled()) {
                steps.setSelectedIndex(event.getSegmentIndex());
                update.run();
            }
        });
        restart.setOnAction(event -> {
            steps.setSegmentProgress(0.0);
            steps.setSelectedIndex(0);
            update.run();
        });
        update.run();

        HBox actions = new HBox(10.0, restart, spacer(), back, next);
        VBox box = new VBox(10.0, steps, title, body, actions);
        box.setPrefWidth(540.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        VBox.setMargin(title, new Insets(14.0, 0, 0, 0));
        VBox.setMargin(actions, new Insets(10.0, 0, 0, 0));
        return box;
    }

    // ==================== Onboarding ====================

    private static Node onboarding() {
        String[] titles = {ui("RXSegmentedStepIndicator.welcomeAboard"), ui("common.inviteYourTeam"),
                ui("RXSegmentedStepIndicator.connectACalendar")};
        String[] texts = {ui("RXSegmentedStepIndicator.boardsKeepEveryProjectInOne"),
                ui("RXSegmentedStepIndicator.workGoesFasterTogetherAddPeople"),
                ui("RXSegmentedStepIndicator.seeDueDatesNextToYour")};
        String[] icons = {"star-icon", "person-icon", "calendar-icon"};

        RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(titles.length);
        steps.getStyleClass().add("teal");
        steps.setSegmentProgress(1.0);
        steps.setSegmentHeight(4.0);
        steps.setMaxWidth(Double.MAX_VALUE);

        Region symbol = icon(icons[0]);
        symbol.getStyleClass().addAll("hero", "teal");
        Label title = text(titles[0], "headline");
        Label body = text(texts[0], "muted");
        RXButton skip = plain(ui("RXSegmentedStepIndicator.skip"));
        RXButton next = solid(ui("RXSegmentedStepIndicator.next"), "teal");
        Runnable update = () -> {
            int index = steps.getSelectedIndex();
            symbol.getStyleClass().removeAll(List.of(icons));
            symbol.getStyleClass().add(icons[index]);
            title.setText(titles[index]);
            body.setText(texts[index]);
            boolean last = index == titles.length - 1;
            next.setText(last ? ui("common.startOver") : ui("RXSegmentedStepIndicator.next"));
            skip.setDisable(last);
        };
        next.setOnAction(event -> {
            int index = steps.getSelectedIndex();
            steps.setSelectedIndex(index == titles.length - 1 ? 0 : index + 1);
            update.run();
        });
        FocusHandOff.onDisable(skip, next);
        skip.setOnAction(event -> {
            steps.setSelectedIndex(titles.length - 1);
            update.run();
        });

        HBox actions = new HBox(8.0, skip, spacer(), next);
        VBox box = new VBox(10.0, steps, symbol, title, body, actions);
        box.setAlignment(Pos.TOP_CENTER);
        box.getStyleClass().addAll("sample-panel", "padded");
        box.setPrefWidth(320.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        VBox.setMargin(symbol, new Insets(18.0, 0, 4.0, 0));
        VBox.setMargin(actions, new Insets(12.0, 0, 0, 0));
        return box;
    }

    // ==================== Step in progress ====================

    private static Node profileStep() {
        List<String> profileSteps = List.of(ui("common.account"), ui("common.profile"), ui("RXSegmentedStepIndicator.review"));
        RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(profileSteps.size());
        steps.getStyleClass().add("violet");
        steps.setTitleFactory(i -> new Label(profileSteps.get(i), stepMark()));
        steps.setMaxWidth(Double.MAX_VALUE);

        TextField email = field(SampleAuthor.EMAIL, ui("common.email"));
        PasswordField password = new PasswordField();
        password.setText("lighthouse42");
        password.setPromptText(ui("common.password"));
        TextField name = field(SampleAuthor.NAME, ui("common.fullName"));
        TextField handle = field(SampleAuthor.X_HANDLE, ui("common.handle"));
        TextField city = field("", ui("common.city"));
        Label summary = text("", "copy");
        summary.setWrapText(true);
        // The fields that fill each step's segment; Review has none.
        List<List<TextField>> stepFields = List.of(List.of(email, password), List.of(name, handle, city), List.of());
        List<VBox> pages = List.of(new VBox(10.0, email, password), new VBox(10.0, name, handle, city),
                new VBox(10.0, summary));
        // Every page stays managed, so the stack is as tall as the tallest one and the
        // card keeps its height from step to step.
        StackPane content = new StackPane();
        for (VBox page : pages) {
            page.setAlignment(Pos.TOP_LEFT);
            content.getChildren().add(page);
        }

        Label filled = text("", "muted");
        RXButton back = plain(ui("RXSegmentedStepIndicator.back"));
        RXButton next = solid(ui("RXSegmentedStepIndicator.next"), "violet");
        boolean[] saved = {false};

        Runnable update = () -> {
            int index = steps.getSelectedIndex();
            List<TextField> fields = stepFields.get(index);
            long count = fields.stream().filter(f -> !f.getText().isBlank()).count();
            boolean review = fields.isEmpty();
            // Review has no fields: saving fills it, which completes the indicator.
            steps.setSegmentProgress(review ? (saved[0] ? 1.0 : 0.0) : count / (double) fields.size());
            for (int i = 0; i < pages.size(); i++) {
                pages.get(i).setVisible(i == index);
            }
            summary.setText(saved[0] ? ui("RXSegmentedStepIndicator.profileSavedFor").formatted(name.getText())
                    : email.getText() + "\n" + name.getText() + "  ·  " + handle.getText() + "  ·  " + city.getText());
            filled.setText(review ? "" : count + ui("common.of") + fields.size() + ui("RXSegmentedStepIndicator.fields"));
            back.setVisible(index > 0);
            back.setDisable(saved[0]);
            next.setText(review ? ui("common.save") : ui("RXSegmentedStepIndicator.next"));
            next.setDisable(review ? saved[0] : count < fields.size());
        };
        stepFields.forEach(fields -> fields.forEach(f -> f.textProperty().addListener((obs, o, n) -> update.run())));

        HBox header = new HBox(text(ui("RXSegmentedStepIndicator.newAccount"), "copy"), spacer(), filled);
        HBox actions = new HBox(10.0, back, spacer(), next);
        VBox box = new VBox(10.0, header, steps, content, actions);
        // A button that is disabled or hidden while it holds focus hands the focus on by
        // traversal, and the page's scroll pane scrolls to wherever it lands. So focus
        // moves first, straight to where the user goes on: the step's first empty field.
        IntConsumer goTo = index -> {
            // Progress first: arriving on the last step with the previous step's full
            // progress would complete the indicator until update() resets it.
            steps.setSegmentProgress(0.0);
            steps.setSelectedIndex(index);
            for (int i = 0; i < pages.size(); i++) {
                pages.get(i).setVisible(i == index);
            }
            focusFirstEmpty(stepFields.get(index), next);
            update.run();
        };
        back.setOnAction(event -> goTo.accept(steps.getSelectedIndex() - 1));
        next.setOnAction(event -> {
            if (steps.getSelectedIndex() == profileSteps.size() - 1) {
                box.requestFocus();
                saved[0] = true;
                update.run();
            } else {
                goTo.accept(steps.getSelectedIndex() + 1);
            }
        });
        // The account step is already done, so the card opens on Profile with one field left.
        steps.setSelectedIndex(1);
        update.run();
        box.setPrefWidth(320.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        VBox.setMargin(content, new Insets(6.0, 0, 0, 0));
        VBox.setMargin(actions, new Insets(6.0, 0, 0, 0));
        return box;
    }

    // Focuses the first empty field, or the first field, or the fallback when there is none.
    private static void focusFirstEmpty(List<TextField> fields, Node fallback) {
        fields.stream().filter(f -> f.getText().isBlank()).findFirst()
                .or(() -> fields.stream().findFirst())
                .map(Node.class::cast)
                .orElse(fallback)
                .requestFocus();
    }

    // A title graphic whose shape and color follow the step's state through the title's pseudo-classes.
    private static Region stepMark() {
        Region mark = new Region();
        mark.getStyleClass().add("step-mark");
        RXSizing.lockToPrefSize(mark);
        return mark;
    }

    private static TextField field(String value, String prompt) {
        TextField field = new TextField(value);
        field.setPromptText(prompt);
        return field;
    }

    // ==================== Video chapters ====================

    private static Node chapters() {
        List<String> chaptersData = List.of(ui("common.intro"), ui("RXSegmentedStepIndicator.sceneGraph"),
                ui("RXSegmentedStepIndicator.layoutPanes"),
                ui("RXSegmentedStepIndicator.cssStyling"), ui("RXSegmentedStepIndicator.animations"), ui("common.wrapUp"));
        RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(chaptersData.size());
        steps.getStyleClass().add("rose");
        steps.setSelectedIndex(2);
        steps.setSegmentProgress(0.4);
        steps.setSegmentHeight(6.0);
        steps.setSegmentGap(3.0);
        steps.setMaxWidth(Double.MAX_VALUE);

        Label playing = text("", "headline");
        Label hover = text("", "muted");
        Runnable showPlaying = () -> playing.setText(
                ui("RXSegmentedStepIndicator.chapter") + (steps.getSelectedIndex() + 1) + ": "
                        + chaptersData.get(steps.getSelectedIndex()));
        steps.setOnSegmentEntered(event -> hover.setText(ui("RXSegmentedStepIndicator.jumpTo")
                + chaptersData.get(event.getSegmentIndex())));
        steps.setOnMouseExited(event -> hover.setText(ui("RXSegmentedStepIndicator.pointAtASegment")));
        steps.setOnSegmentClicked(event -> {
            steps.setSelectedIndex(event.getSegmentIndex());
            steps.setSegmentProgress(0.0);
            showPlaying.run();
        });
        showPlaying.run();
        hover.setText(ui("RXSegmentedStepIndicator.pointAtASegment"));

        HBox header = new HBox(10.0, icon("play-icon"), playing);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(10.0, header, steps, hover);
        box.setPrefWidth(340.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // ==================== Workout sets ====================

    private static Node workout() {
        RXSegmentedStepIndicator steps = new RXSegmentedStepIndicator(SET_COUNT);
        steps.getStyleClass().add("lime");
        steps.setSelectedIndex(2);
        steps.setSegmentProgress(0.0);
        steps.setSegmentHeight(14.0);
        steps.setSegmentGap(8.0);
        steps.setMaxWidth(Double.MAX_VALUE);

        Label state = text("", "copy");
        RXButton finish = solid(ui("RXSegmentedStepIndicator.finishSet"), "lime");
        Runnable update = () -> {
            boolean done = steps.isCompleted();
            state.setText(done ? ui("RXSegmentedStepIndicator.workoutDoneWellPlayed") : ui("RXSegmentedStepIndicator.set")
                    + (steps.getSelectedIndex() + 1)
                    + ui("common.of") + SET_COUNT + ui("RXSegmentedStepIndicator.12PushUps"));
            finish.setText(done ? ui("RXSegmentedStepIndicator.again") : ui("RXSegmentedStepIndicator.finishSet"));
        };
        // Finishing the last set fills it, which completes the indicator.
        finish.setOnAction(event -> {
            int index = steps.getSelectedIndex();
            if (steps.isCompleted()) {
                steps.setSelectedIndex(0);
                steps.setSegmentProgress(0.0);
            } else if (index == SET_COUNT - 1) {
                steps.setSegmentProgress(1.0);
            } else {
                steps.setSelectedIndex(index + 1);
            }
            update.run();
        });
        update.run();

        VBox box = new VBox(12.0, state, steps, finish);
        box.setPrefWidth(320.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }
}
