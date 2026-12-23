package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.RXStepper.LabelPlacement;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.area;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXStepper page: a checkout whose shipping step needs a delivery option,
 * with the application's own Back and Next, titles under the icons, a vertical
 * setup whose buttons sit in each step, a wizard whose steps are validated (one
 * check asks a simulated server), a wizard in a dialog, and a header-only
 * stepper whose content the application switches itself.
 */
public final class RXStepperSamples {

    private static final double FRAME_WIDTH = 440.0;
    // A wide card centers its frame: a frame of its own width keeps the connectors long.
    private static final double WIDE_FRAME_WIDTH = 560.0;
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Set<String> TAKEN_ADDRESSES = Set.of("design", "marketing", "team");

    private RXStepperSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXStepper.description"),
                List.of(example("RXStepper.usage1"),
                        example("RXStepper.usage2")),
                List.of(
                        SampleCard.wide(example("RXStepper.checkout.title"),
                                example("RXStepper.checkout.hint"),
                                checkout(life)),
                        SampleCard.large(example("RXStepper.titlesUnderTheIcons.title"),
                                example("RXStepper.titlesUnderTheIcons.hint"),
                                labelsBelow()),
                        SampleCard.large(example("RXStepper.vertical.title"),
                                example("RXStepper.vertical.hint"),
                                vertical()),
                        SampleCard.wide(example("RXStepper.validatedSteps.title"),
                                example("RXStepper.validatedSteps.hint"),
                                validated(life)),
                        SampleCard.large(example("RXStepper.inADialog.title"),
                                example("RXStepper.inADialog.hint"),
                                inDialog()),
                        SampleCard.large(example("RXStepper.headersOnly.title"),
                                example("RXStepper.headersOnly.hint"),
                                headersOnly())),
                NavKit.STYLESHEET);
    }

    // ==================== Checkout ====================

    private static Node checkout(SampleLifecycle life) {
        ToggleGroup deliveries = new ToggleGroup();
        RXRadioButton standard = new RXRadioButton(ui("RXStepper.standard35DaysFree"));
        standard.setToggleGroup(deliveries);
        RXRadioButton express = new RXRadioButton(ui("RXStepper.expressNextDay12"));
        express.setToggleGroup(deliveries);
        VBox options = new VBox(6.0, standard, express);
        Label missing = new Label();
        RXValidator validator = new RXValidator();
        RXCheck deliveryCheck = validator.check(deliveries.selectedToggleProperty())
                .errorIf(Objects::isNull, ui("RXStepper.chooseADeliveryOption"));
        // On the box, so moving between the two options does not reveal the check.
        RXValidationFeedback feedback = new RXValidationFeedback().show(deliveryCheck, options, missing);

        VBox shipping = page(ui("RXStepper.shipToAnnLee"), "12 Harbor Road, Portland");
        shipping.getChildren().addAll(options, missing);
        RXStep shippingStep = new RXStep(ui("common.shipping"), shipping);
        shippingStep.setValidation(RXStep.Validation.of(validator, feedback));

        BooleanBinding fast = deliveries.selectedToggleProperty().isEqualTo(express);
        Label total = text("", "headline");
        total.textProperty().bind(Bindings.when(fast).then(ui("RXStepper.total84")).otherwise(ui("RXStepper.total72")));
        Label delivery = text("", "copy");
        delivery.textProperty().bind(Bindings.when(fast).then(ui("RXStepper.expressDeliveryNextDay"))
                .otherwise(ui("RXStepper.standardDelivery35Days")));
        VBox review = new VBox(6.0, total, text(ui("RXStepper.linenShirtAndCanvasTote"), "copy"), delivery,
                text(ui("RXStepper.paidWithVisa4242"), "copy"));
        review.setPadding(new Insets(4.0, 0.0, 0.0, 0.0));

        RXStepper stepper = new RXStepper(
                shippingStep,
                new RXStep(ui("common.payment"), page(ui("RXStepper.payWith"), ui("RXStepper.visaEndingIn4242"),
                        ui("RXStepper.billingAddressSameAsShipping"))),
                new RXStep(ui("RXStepper.review"), review));

        Label placed = text(ui("RXStepper.orderPlacedThankYou"), "headline");
        placed.visibleProperty().bind(stepper.finishedProperty());
        RXButton back = plain(ui("RXStepper.back"));
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid(ui("RXStepper.next"));
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(stepper.finishedProperty()).then(ui("common.startOver"))
                .otherwise(Bindings.when(last).then(ui("common.placeOrder")).otherwise(ui("RXStepper.next"))));
        next.setOnAction(event -> {
            if (stepper.isFinished()) {
                // A new order: clear the choice first, so that reset() also hides
                // the message the empty choice brings back.
                deliveries.selectToggle(null);
                stepper.reset();
            } else {
                stepper.next();
            }
        });

        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return frame(WIDE_FRAME_WIDTH, 300.0, withBar(stepper, placed, back, next));
    }

    // ==================== Titles under the icons ====================

    private static Node labelsBelow() {
        RXStep template = new RXStep(ui("RXStepper.template"), page(ui("RXStepper.startFrom"),
                ui("RXStepper.blankProject"), ui("RXStepper.kanbanBoard"), ui("RXStepper.roadmap")));
        template.setDescription(ui("RXStepper.pickALayout"));
        RXStep details = new RXStep(ui("common.details"), page(ui("RXStepper.nameIt"), ui("RXStepper.springLaunch"),
                ui("RXStepper.ownedByTheDesignTeam")));
        details.setDescription(ui("RXStepper.nameAndOwner"));
        RXStep sharing = new RXStep(ui("RXStepper.sharing"), page(ui("RXStepper.whoCanSeeIt"), ui("RXStepper.everyoneInTheWorkspace")));
        sharing.setDescription(ui("RXStepper.whoCanSeeIt"));
        sharing.setOptional(true);
        RXStepper stepper = new RXStepper(template, details, sharing);
        stepper.setLabelPlacement(LabelPlacement.BOTTOM);

        RXButton back = plain(ui("RXStepper.back"));
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid(ui("RXStepper.next"));
        next.disableProperty().bind(stepper.finishedProperty());
        next.setOnAction(event -> stepper.next());
        Label done = text(ui("RXStepper.projectCreated"), "muted");
        done.visibleProperty().bind(stepper.finishedProperty());
        return frame(FRAME_WIDTH, 320.0, withBar(stepper, done, back, next));
    }

    // ==================== Vertical ====================

    private static Node vertical() {
        RXStepper stepper = new RXStepper();
        stepper.setOrientation(Orientation.VERTICAL);
        stepper.setPadding(new Insets(16.0));

        ToggleGroup plans = new ToggleGroup();
        VBox planChoices = new VBox(6.0);
        for (String name : List.of(ui("RXStepper.starterFree"), ui("RXStepper.team8PerSeat"), ui("RXStepper.business16PerSeat"))) {
            RXRadioButton plan = new RXRadioButton(name);
            plan.setToggleGroup(plans);
            plan.setSelected(planChoices.getChildren().isEmpty());
            planChoices.getChildren().add(plan);
        }
        RXTextField domain = new RXTextField();
        domain.setPromptText("example.com");
        RXTextField invite = new RXTextField();
        invite.setPromptText(ui("RXStepper.emailsSeparatedByCommas"));

        RXStep domainStep = new RXStep(ui("RXStepper.connectADomain"), stepBody(stepper, domain, ui("common.continue"), true));
        domainStep.setOptional(true);
        Label ready = text(ui("RXStepper.yourAccountIsReady"), "muted");
        ready.visibleProperty().bind(stepper.finishedProperty());
        stepper.getSteps().setAll(
                new RXStep(ui("common.chooseAPlan"), stepBody(stepper, planChoices, ui("common.continue"), false)),
                domainStep,
                new RXStep(ui("common.inviteYourTeam"), stepBody(stepper, invite, ui("RXStepper.finish"), true)));
        return area(FRAME_WIDTH, 460.0, new VBox(8.0, stepper, ready));
    }

    private static Node stepBody(RXStepper stepper, Node field, String nextText, boolean canGoBack) {
        RXButton next = solid(nextText);
        next.setOnAction(event -> stepper.next());
        HBox buttons = new HBox(8.0, next);
        if (canGoBack) {
            RXButton back = plain(ui("RXStepper.back"));
            back.setOnAction(event -> stepper.previous());
            buttons.getChildren().add(back);
        }
        VBox body = new VBox(12.0, field, buttons);
        body.setPadding(new Insets(4.0, 0.0, 0.0, 0.0));
        return body;
    }

    // ==================== Validated steps ====================

    private static Node validated(SampleLifecycle life) {
        RXTextField name = new RXTextField();
        name.setPromptText(ui("common.workspaceName"));
        RXTextField address = new RXTextField();
        address.setPromptText(ui("RXStepper.addressAsInAcmeExampleCom"));
        RXValidator workspace = new RXValidator();
        RXCheck nameCheck = workspace.check(name.textProperty())
                .errorIf(String::isBlank, ui("RXStepper.enterANameForTheWorkspace"));
        RXCheck addressCheck = workspace.check(address.textProperty())
                .errorIf(String::isBlank, ui("RXStepper.chooseAnAddress"))
                .errorIf(text -> !text.strip().matches("[a-z0-9-]{3,}"),
                        ui("RXStepper.useAtLeast3LowercaseLetters"))
                .asyncRule(text -> isFree(text.strip()),
                        free -> free ? null : RXValidationMessage.error(ui("RXStepper.thisAddressIsTaken")))
                .asyncOnDemand();
        RXValidationFeedback workspaceFeedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(addressCheck, address);

        RXTextField email = new RXTextField();
        email.setPromptText(ui("RXStepper.ownerSEmail"));
        ComboBox<String> region = new ComboBox<>(FXCollections.observableArrayList(ui("common.europe"),
                ui("RXStepper.northAmerica"), ui("common.asia")));
        region.setPromptText(ui("RXStepper.dataRegion"));
        region.setMaxWidth(Double.MAX_VALUE);
        RXValidator owner = new RXValidator();
        RXCheck emailCheck = owner.check(email.textProperty())
                .errorIf(String::isBlank, ui("RXStepper.enterAnEmailAddress"))
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), ui("common.enterAnAddressSuchAsAnn"));
        RXCheck regionCheck = owner.check(region.valueProperty())
                .errorIf(Objects::isNull, ui("RXStepper.chooseWhereTheDataIsKept"));
        RXValidationFeedback ownerFeedback = new RXValidationFeedback()
                .show(emailCheck, email)
                .show(regionCheck, region);

        Label summary = wrapped("", "copy");
        summary.textProperty().bind(Bindings.format(ui("RXStepper.atExampleComOwnedByData"),
                name.textProperty(), address.textProperty(), email.textProperty(),
                Bindings.when(region.valueProperty().isNull()).then("-").otherwise(region.valueProperty().asString())));

        RXStep workspaceStep = new RXStep(ui("common.workspace"), form(name, address));
        workspaceStep.setValidation(RXStep.Validation.of(workspace, workspaceFeedback));
        RXStep ownerStep = new RXStep(ui("common.owner"), form(email, region));
        ownerStep.setValidation(RXStep.Validation.of(owner, ownerFeedback));
        RXStepper stepper = new RXStepper(workspaceStep, ownerStep, new RXStep(ui("RXStepper.review"), form(summary)));

        Label status = wrapped("", "muted");
        status.textProperty().bind(Bindings.when(stepper.validatingProperty()).then(ui("RXStepper.checkingTheAddress"))
                .otherwise(Bindings.when(stepper.finishedProperty()).then(ui("RXStepper.workspaceCreatedNothingWasSent"))
                        .otherwise("")));
        RXButton back = plain(ui("RXStepper.back"));
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid(ui("RXStepper.next"));
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(last).then(ui("common.createWorkspace")).otherwise(ui("RXStepper.next")));
        next.disableProperty().bind(stepper.finishedProperty());
        next.setOnAction(event -> stepper.next());

        life.whenDisposed(() -> {
            stepper.cancelValidation();
            workspaceFeedback.dispose();
            workspace.dispose();
            ownerFeedback.dispose();
            owner.dispose();
        });
        // Keep the feedback inside the page so perspective transitions also transform it.
        return frame(WIDE_FRAME_WIDTH, 300.0, new RXOverlayPane(withBar(stepper, status, back, next)));
    }

    private static CompletableFuture<Boolean> isFree(String address) {
        return CompletableFuture.supplyAsync(
                () -> !TAKEN_ADDRESSES.contains(address.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(800, TimeUnit.MILLISECONDS));
    }

    // ==================== In a dialog ====================

    private static Node inDialog() {
        Label status = wrapped(ui("RXStepper.noOneInvitedYet"), "muted");
        RXButton open = solid(ui("RXStepper.inviteATeammate"));
        VBox screen = new VBox(12.0, open, status);
        screen.setAlignment(Pos.CENTER);
        open.setOnAction(event -> showInviteDialog(open, status));
        return frame(FRAME_WIDTH, 380.0, new RXOverlayPane(screen));
    }

    private static void showInviteDialog(Node owner, Label status) {
        RXTextField email = new RXTextField();
        email.setPromptText(ui("common.email"));
        ComboBox<String> role = new ComboBox<>(FXCollections.observableArrayList(ui("common.viewer"), ui("common.editor"),
                ui("RXStepper.admin")));
        role.setPromptText(ui("common.role"));
        role.setMaxWidth(Double.MAX_VALUE);
        TextArea note = new TextArea();
        note.setPromptText(ui("RXStepper.aNoteWithTheInvitation"));
        note.setPrefRowCount(3);
        note.setWrapText(true);

        RXValidator validator = new RXValidator();
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, ui("RXStepper.enterAnEmailAddress"))
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), ui("common.enterAnAddressSuchAsAnn"));
        RXValidationFeedback feedback = new RXValidationFeedback().show(emailCheck, email);
        RXValidator roleValidator = new RXValidator();
        RXCheck roleCheck = roleValidator.check(role.valueProperty())
                .errorIf(Objects::isNull, ui("RXStepper.chooseWhatTheyCanDo"));
        RXValidationFeedback roleFeedback = new RXValidationFeedback().show(roleCheck, role);

        RXStep emailStep = new RXStep(ui("common.email"), form(email));
        emailStep.setValidation(RXStep.Validation.of(validator, feedback));
        RXStep roleStep = new RXStep(ui("common.role"), form(role));
        roleStep.setValidation(RXStep.Validation.of(roleValidator, roleFeedback));
        RXStep noteStep = new RXStep(ui("RXStepper.note"), form(note));
        noteStep.setOptional(true);
        RXStepper stepper = new RXStepper(emailStep, roleStep, noteStep);
        stepper.setPreserveContent(true);

        RXButton back = plain(ui("RXStepper.back"));
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid(ui("RXStepper.next"));
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(last).then(ui("RXStepper.sendInvitation")).otherwise(ui("RXStepper.next")));
        next.setOnAction(event -> stepper.next());
        HBox buttons = new HBox(8.0, spacer(), back, next);

        RXDialogContent content = new RXDialogContent();
        content.setHeaderText(ui("RXStepper.inviteATeammate"));
        content.setContent(new VBox(12.0, stepper, buttons));
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.setCloseButtonVisible(true);
        // The note's text area would widen the card to the whole frame.
        dialog.setPrefCardWidth(400.0);
        stepper.setOnFinished(event -> {
            status.setText(ui("RXStepper.invitationSentTo").formatted(email.getText().strip(), role.getValue()));
            dialog.close();
        });
        // A check still waiting must not finish the stepper after the dialog closed.
        dialog.setOnHiding(event -> stepper.cancelValidation());
        dialog.setOnHidden(event -> {
            feedback.dispose();
            validator.dispose();
            roleFeedback.dispose();
            roleValidator.dispose();
        });
        dialog.show(owner);
        email.requestFocus();
    }

    // ==================== Headers only ====================

    private static Node headersOnly() {
        String[][] sections = {
                {ui("RXStepper.profile"), ui("RXStepper.yourPhotoNameAndTheWay")},
                {ui("RXStepper.notifications"), ui("RXStepper.whichUpdatesArriveByEmailAnd")},
                {ui("RXStepper.privacy"), ui("RXStepper.whoCanFindYouMessageYou")},
                {ui("RXStepper.done"), ui("RXStepper.everythingIsSetYouCanChange")}};
        RXStepper stepper = new RXStepper();
        stepper.setLinear(false);
        stepper.setLabelPlacement(LabelPlacement.BOTTOM);
        for (String[] section : sections) {
            stepper.getSteps().add(new RXStep(section[0]));
        }
        Label headline = text("", "page-title");
        Label copy = wrapped("", "copy");
        Runnable show = () -> {
            String[] section = sections[stepper.getCurrentIndex()];
            headline.setText(section[0]);
            copy.setText(section[1]);
        };
        stepper.currentIndexProperty().addListener((observable, oldIndex, newIndex) -> show.run());
        show.run();
        VBox outside = new VBox(6.0, headline, copy);
        outside.setPadding(new Insets(20.0, 24.0, 0.0, 24.0));

        RXButton back = plain(ui("RXStepper.back"));
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid(ui("RXStepper.next"));
        next.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(sections.length - 1));
        next.setOnAction(event -> stepper.next());
        return frame(FRAME_WIDTH, 280.0, withBar(new VBox(stepper, outside), new Label(), back, next));
    }

    // ==================== Helpers ====================

    private static VBox page(String headline, String... lines) {
        VBox page = new VBox(6.0, text(headline, "headline"));
        for (String line : lines) {
            page.getChildren().add(text(line, "copy"));
        }
        page.setPadding(new Insets(4.0, 0.0, 0.0, 0.0));
        return page;
    }

    private static VBox form(Node... fields) {
        VBox form = new VBox(28.0, fields);
        // The stepper clips its content, and validation icons straddle the field corners.
        form.setPadding(new Insets(8.0, 12.0, 0.0, 12.0));
        return form;
    }

    private static BorderPane withBar(Node main, Label status, RXButton back, RXButton next) {
        back.setMinWidth(Region.USE_PREF_SIZE);
        next.setMinWidth(Region.USE_PREF_SIZE);
        HBox bar = new HBox(8.0, status, spacer(), back, next);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(main);
        BorderPane.setMargin(main, new Insets(16.0));
        window.setBottom(bar);
        return window;
    }
}
