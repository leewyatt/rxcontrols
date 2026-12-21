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
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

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
                "Splits a long task into steps: headers that show where the user is, which steps are done"
                        + " and which one has a problem, and the content of the current step.",
                List.of("Multi-page forms and wizards: checkout, sign-up, setting up an account or a project.",
                        "For progress through a flow without content, such as chapters or sets, use"
                                + " RXSegmentedStepIndicator; for events that already happened use RXTimelineView."),
                List.of(
                        SampleCard.wide("Checkout",
                                "The stepper has no buttons of its own: Back and Next below it call previous()"
                                        + " and next(). Shipping needs a delivery option: until one is chosen,"
                                        + " Next says what is missing and the steps ahead take no click. On the"
                                        + " last step next() finishes, and reset() starts over.",
                                checkout(life)),
                        SampleCard.large("Titles under the icons",
                                "labelPlacement BOTTOM centers each title and description under its icon,"
                                        + " which fits more steps in a narrow row.",
                                labelsBelow()),
                        SampleCard.large("Vertical",
                                "orientation VERTICAL puts each step's content under its header. The buttons"
                                        + " sit in the content, and the next step unfolds as this one folds.",
                                vertical()),
                        SampleCard.wide("Validated steps",
                                "Each step has its own RXValidator, joined with RXStep.Validation.of(...). Next"
                                        + " checks the current step and stays on it with the focus on the first"
                                        + " problem. The workspace address is checked by a simulated server; try"
                                        + " \"design\". While it waits, validating is true.",
                                validated(life)),
                        SampleCard.large("In a dialog",
                                "preserveContent keeps every step's content in place, so the dialog does not"
                                        + " change size between steps. Back and Next sit in the content, so the"
                                        + " dialog has no button bar: its close button or Esc cancels.",
                                inDialog()),
                        SampleCard.large("Headers only",
                                "Steps without content show only the headers; the application shows the content"
                                        + " elsewhere. linear false lets the user click any step.",
                                headersOnly())),
                NavKit.STYLESHEET);
    }

    // ==================== Checkout ====================

    private static Node checkout(SampleLifecycle life) {
        ToggleGroup deliveries = new ToggleGroup();
        RXRadioButton standard = new RXRadioButton("Standard, 3-5 days  ·  free");
        standard.setToggleGroup(deliveries);
        RXRadioButton express = new RXRadioButton("Express, next day  ·  $12");
        express.setToggleGroup(deliveries);
        VBox options = new VBox(6.0, standard, express);
        Label missing = new Label();
        RXValidator validator = new RXValidator();
        RXCheck deliveryCheck = validator.check(deliveries.selectedToggleProperty())
                .errorIf(Objects::isNull, "Choose a delivery option");
        // On the box, so moving between the two options does not reveal the check.
        RXValidationFeedback feedback = new RXValidationFeedback().show(deliveryCheck, options, missing);

        VBox shipping = page("Ship to Ann Lee", "12 Harbor Road, Portland");
        shipping.getChildren().addAll(options, missing);
        RXStep shippingStep = new RXStep("Shipping", shipping);
        shippingStep.setValidation(RXStep.Validation.of(validator, feedback));

        BooleanBinding fast = deliveries.selectedToggleProperty().isEqualTo(express);
        Label total = text("", "headline");
        total.textProperty().bind(Bindings.when(fast).then("Total $84").otherwise("Total $72"));
        Label delivery = text("", "copy");
        delivery.textProperty().bind(Bindings.when(fast).then("Express delivery, next day")
                .otherwise("Standard delivery, 3-5 days"));
        VBox review = new VBox(6.0, total, text("Linen shirt and canvas tote", "copy"), delivery,
                text("Paid with Visa 4242", "copy"));
        review.setPadding(new Insets(4.0, 0.0, 0.0, 0.0));

        RXStepper stepper = new RXStepper(
                shippingStep,
                new RXStep("Payment", page("Pay with", "Visa ending in 4242", "Billing address same as shipping")),
                new RXStep("Review", review));

        Label placed = text("Order placed. Thank you!", "headline");
        placed.visibleProperty().bind(stepper.finishedProperty());
        RXButton back = plain("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid("Next");
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(stepper.finishedProperty()).then("Start over")
                .otherwise(Bindings.when(last).then("Place order").otherwise("Next")));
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
        RXStep template = new RXStep("Template", page("Start from", "Blank project", "Kanban board", "Roadmap"));
        template.setDescription("Pick a layout");
        RXStep details = new RXStep("Details", page("Name it", "Spring launch", "Owned by the design team"));
        details.setDescription("Name and owner");
        RXStep sharing = new RXStep("Sharing", page("Who can see it", "Everyone in the workspace"));
        sharing.setDescription("Who can see it");
        sharing.setOptional(true);
        RXStepper stepper = new RXStepper(template, details, sharing);
        stepper.setLabelPlacement(LabelPlacement.BOTTOM);

        RXButton back = plain("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid("Next");
        next.disableProperty().bind(stepper.finishedProperty());
        next.setOnAction(event -> stepper.next());
        Label done = text("Project created", "muted");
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
        for (String name : List.of("Starter, free", "Team, $8 per seat", "Business, $16 per seat")) {
            RXRadioButton plan = new RXRadioButton(name);
            plan.setToggleGroup(plans);
            plan.setSelected(planChoices.getChildren().isEmpty());
            planChoices.getChildren().add(plan);
        }
        RXTextField domain = new RXTextField();
        domain.setPromptText("example.com");
        RXTextField invite = new RXTextField();
        invite.setPromptText("Emails, separated by commas");

        RXStep domainStep = new RXStep("Connect a domain", stepBody(stepper, domain, "Continue", true));
        domainStep.setOptional(true);
        Label ready = text("Your account is ready.", "muted");
        ready.visibleProperty().bind(stepper.finishedProperty());
        stepper.getSteps().setAll(
                new RXStep("Choose a plan", stepBody(stepper, planChoices, "Continue", false)),
                domainStep,
                new RXStep("Invite your team", stepBody(stepper, invite, "Finish", true)));
        return area(FRAME_WIDTH, 460.0, new VBox(8.0, stepper, ready));
    }

    private static Node stepBody(RXStepper stepper, Node field, String nextText, boolean canGoBack) {
        RXButton next = solid(nextText);
        next.setOnAction(event -> stepper.next());
        HBox buttons = new HBox(8.0, next);
        if (canGoBack) {
            RXButton back = plain("Back");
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
        name.setPromptText("Workspace name");
        RXTextField address = new RXTextField();
        address.setPromptText("Address, as in acme.example.com");
        RXValidator workspace = new RXValidator();
        RXCheck nameCheck = workspace.check(name.textProperty())
                .errorIf(String::isBlank, "Enter a name for the workspace");
        RXCheck addressCheck = workspace.check(address.textProperty())
                .errorIf(String::isBlank, "Choose an address")
                .errorIf(text -> !text.strip().matches("[a-z0-9-]{3,}"),
                        "Use at least 3 lowercase letters, digits or dashes")
                .asyncRule(text -> isFree(text.strip()),
                        free -> free ? null : RXValidationMessage.error("This address is taken"))
                .asyncOnDemand();
        RXValidationFeedback workspaceFeedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(addressCheck, address);

        RXTextField email = new RXTextField();
        email.setPromptText("Owner's email");
        ComboBox<String> region = new ComboBox<>(FXCollections.observableArrayList("Europe", "North America", "Asia"));
        region.setPromptText("Data region");
        region.setMaxWidth(Double.MAX_VALUE);
        RXValidator owner = new RXValidator();
        RXCheck emailCheck = owner.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        RXCheck regionCheck = owner.check(region.valueProperty())
                .errorIf(Objects::isNull, "Choose where the data is kept");
        RXValidationFeedback ownerFeedback = new RXValidationFeedback()
                .show(emailCheck, email)
                .show(regionCheck, region);

        Label summary = wrapped("", "copy");
        summary.textProperty().bind(Bindings.format("%s at %s.example.com, owned by %s, data kept in %s.",
                name.textProperty(), address.textProperty(), email.textProperty(),
                Bindings.when(region.valueProperty().isNull()).then("-").otherwise(region.valueProperty().asString())));

        RXStep workspaceStep = new RXStep("Workspace", form(name, address));
        workspaceStep.setValidation(RXStep.Validation.of(workspace, workspaceFeedback));
        RXStep ownerStep = new RXStep("Owner", form(email, region));
        ownerStep.setValidation(RXStep.Validation.of(owner, ownerFeedback));
        RXStepper stepper = new RXStepper(workspaceStep, ownerStep, new RXStep("Review", form(summary)));

        Label status = text("", "muted");
        status.textProperty().bind(Bindings.when(stepper.validatingProperty()).then("Checking the address...")
                .otherwise(Bindings.when(stepper.finishedProperty()).then("Workspace created. (Nothing was sent.)")
                        .otherwise("")));
        RXButton back = plain("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid("Next");
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(last).then("Create workspace").otherwise("Next"));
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
        Label status = text("No one invited yet.", "muted");
        RXButton open = solid("Invite a teammate");
        VBox screen = new VBox(12.0, open, status);
        screen.setAlignment(Pos.CENTER);
        open.setOnAction(event -> showInviteDialog(open, status));
        return frame(FRAME_WIDTH, 380.0, new RXOverlayPane(screen));
    }

    private static void showInviteDialog(Node owner, Label status) {
        RXTextField email = new RXTextField();
        email.setPromptText("Email");
        ComboBox<String> role = new ComboBox<>(FXCollections.observableArrayList("Viewer", "Editor", "Admin"));
        role.setPromptText("Role");
        role.setMaxWidth(Double.MAX_VALUE);
        TextArea note = new TextArea();
        note.setPromptText("A note with the invitation");
        note.setPrefRowCount(3);
        note.setWrapText(true);

        RXValidator validator = new RXValidator();
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        RXValidationFeedback feedback = new RXValidationFeedback().show(emailCheck, email);
        RXValidator roleValidator = new RXValidator();
        RXCheck roleCheck = roleValidator.check(role.valueProperty())
                .errorIf(Objects::isNull, "Choose what they can do");
        RXValidationFeedback roleFeedback = new RXValidationFeedback().show(roleCheck, role);

        RXStep emailStep = new RXStep("Email", form(email));
        emailStep.setValidation(RXStep.Validation.of(validator, feedback));
        RXStep roleStep = new RXStep("Role", form(role));
        roleStep.setValidation(RXStep.Validation.of(roleValidator, roleFeedback));
        RXStep noteStep = new RXStep("Note", form(note));
        noteStep.setOptional(true);
        RXStepper stepper = new RXStepper(emailStep, roleStep, noteStep);
        stepper.setPreserveContent(true);

        RXButton back = plain("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid("Next");
        BooleanBinding last = stepper.currentIndexProperty().isEqualTo(stepper.getSteps().size() - 1);
        next.textProperty().bind(Bindings.when(last).then("Send invitation").otherwise("Next"));
        next.setOnAction(event -> stepper.next());
        HBox buttons = new HBox(8.0, spacer(), back, next);

        RXDialogContent content = new RXDialogContent();
        content.setHeaderText("Invite a teammate");
        content.setContent(new VBox(12.0, stepper, buttons));
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.setCloseButtonVisible(true);
        // The note's text area would widen the card to the whole frame.
        dialog.setPrefCardWidth(400.0);
        stepper.setOnFinished(event -> {
            status.setText("Invitation sent to " + email.getText().strip() + " as " + role.getValue() + ".");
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
                {"Profile", "Your photo, name and the way others see you."},
                {"Notifications", "Which updates arrive by email and which only in the app."},
                {"Privacy", "Who can find you, message you and see your activity."},
                {"Done", "Everything is set. You can change these settings at any time."}};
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

        RXButton back = plain("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0));
        back.setOnAction(event -> stepper.previous());
        RXButton next = solid("Next");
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
        HBox bar = new HBox(8.0, status, spacer(), back, next);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(main);
        BorderPane.setMargin(main, new Insets(16.0));
        window.setBottom(bar);
        return window;
    }
}
