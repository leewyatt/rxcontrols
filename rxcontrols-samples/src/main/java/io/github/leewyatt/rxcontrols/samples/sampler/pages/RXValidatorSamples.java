package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback.HintCardTrigger;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.text;

/**
 * The RXValidator page: a sign-up form with the default hint card, a contact
 * whose hints follow focus or hover, a transfer
 * form whose messages take over the help line under each field while there is something to
 * say, and a handle that a pretend server checks as the user types, with a log of the lookups
 * it sends, answers and cancels.
 */
public final class RXValidatorSamples {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern WORKSPACE = Pattern.compile("[a-z0-9-]+");
    private static final Pattern IBAN = Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}");
    // A point for the cents and commas only between groups of three digits: 25.50 and 1,100 pass, 2,50 does not.
    private static final Pattern AMOUNT = Pattern.compile("([0-9]{1,3}(,[0-9]{3})+|[0-9]+)(\\.[0-9]{1,2})?");
    private static final Pattern HANDLE = Pattern.compile("[a-z0-9_]+");
    private static final Set<String> PERSONAL_MAIL = Set.of("gmail.com", "outlook.com", "hotmail.com", "yahoo.com");
    private static final List<String> TAKEN_HANDLES = List.of("admin", "bob", "root");
    private static final String FREE_HANDLE = "maya_k";
    private static final String SLOW_HANDLE = "slow";
    private static final long ANSWER_MILLIS = 1500;
    private static final long SLOW_ANSWER_MILLIS = 4000;
    private static final Duration LOOKUP_TIMEOUT = Duration.seconds(2.5);
    private static final String EXAMPLE_AMOUNT = "25.50";
    private static final String WARNING_AMOUNT = "1100";
    private static final BigDecimal BALANCE = new BigDecimal("1240.00");
    private static final BigDecimal CONFIRMED_ABOVE = new BigDecimal("1000.00");
    private static final int REFERENCE_LIMIT = 35;

    private RXValidatorSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXValidator.description"),
                List.of(example("RXValidator.usage1"),
                        example("RXValidator.usage2")),
                List.of(
                        SampleCard.large(example("RXValidator.hintCard.title"),
                                example("RXValidator.hintCard.hint"),
                                workspace(life)),
                        SampleCard.large(example("RXValidator.labelsUnderTheFields.title"),
                                example("RXValidator.labelsUnderTheFields.hint"),
                                transfer(life)),
                        SampleCard.wide(example("RXValidator.focusAndHover.title"),
                                example("RXValidator.focusAndHover.hint"),
                                hintTriggers(life)),
                        SampleCard.wide(example("RXValidator.serverChecks.title"),
                                example("RXValidator.serverChecks.hint"),
                                handle(life))),
                ReactiveKit.STYLESHEET);
    }

    // ==================== Hint card ====================

    private static Node workspace(SampleLifecycle life) {
        RXTextField name = new RXTextField();
        name.setPromptText("acme-design");
        RXTextField email = new RXTextField();
        email.setPromptText("ann@acme.com");
        RXPasswordField password = new RXPasswordField();
        password.setPromptText(ui("RXValidator.atLeast8Characters"));
        RXPasswordField confirm = new RXPasswordField();
        CheckBox terms = new CheckBox(ui("RXValidator.iAcceptTheTermsOfService"));

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.enterAWorkspaceName"))
                .errorIf(text -> text.strip().length() < 3, ui("RXValidator.useAtLeast3Characters"))
                .errorIf(text -> !WORKSPACE.matcher(text.strip()).matches(),
                        ui("RXValidator.useLowercaseLettersDigitsAndHyphens"));
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.enterYourWorkEmail"))
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), ui("RXValidator.enterAnAddressSuchAsAnn"))
                .warnIf(RXValidatorSamples::isPersonalMail, ui("RXValidator.teammatesFindYouByYourWork"));
        RXCheck passwordCheck = validator.check(password.textProperty())
                .errorIf(String::isEmpty, ui("common.chooseAPassword"))
                .errorIf(text -> text.length() < 8, ui("RXValidator.useAtLeast8Characters"));
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> confirm.getText().isEmpty(), ui("RXValidator.repeatThePassword"))
                .errorIf(() -> !confirm.getText().equals(password.getText()), ui("RXValidator.thePasswordsDoNotMatch"));
        RXCheck termsCheck = validator.check(terms.selectedProperty())
                .errorIf(accepted -> !accepted, ui("RXValidator.acceptTheTermsToContinue"));
        RXValidationFeedback feedback = new RXValidationFeedback()
                .hintCardPlacement(RXPlacement.BOTTOM_END)
                .show(nameCheck, name)
                .show(emailCheck, email)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(termsCheck, terms);

        RXButton create = solid(ui("common.createWorkspace"));
        create.setMaxWidth(Double.MAX_VALUE);
        create.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(create, ui("RXValidator.workspaceReady").formatted(name.getText().strip()));
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        VBox panel = new VBox(16.0,
                heading(ui("RXValidator.createYourWorkspace"), ui("RXValidator.messagesAppearOnceYouPauseOr")),
                field(ui("common.workspaceName"), name), field(ui("RXValidator.workEmail"), email),
                field(ui("common.password"), password), field(ui("common.confirmPassword"), confirm), terms, create);
        panel.getStyleClass().addAll("panel", "validation-form");
        panel.setPrefWidth(320.0);
        return panel;
    }

    private static boolean isPersonalMail(String address) {
        int at = address.lastIndexOf('@');
        return at >= 0 && PERSONAL_MAIL.contains(address.substring(at + 1).strip().toLowerCase(Locale.ROOT));
    }

    // ==================== Focus and hover ====================

    private static Node hintTriggers(SampleLifecycle life) {
        RXTextField email = new RXTextField("ann@");
        RXTextField handle = new RXTextField("Ann Lee");
        RXValidator validator = new RXValidator();
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(value -> !EMAIL.matcher(value.strip()).matches(), ui("RXValidator.enterACompleteEmailAddress"));
        RXCheck handleCheck = validator.check(handle.textProperty())
                .errorIf(value -> !HANDLE.matcher(value).matches(), ui("RXValidator.useLowercaseLettersDigitsOr"));

        RXSegmentedControl<HintCardTrigger> trigger = new RXSegmentedControl<>(
                RXSegmentedItem.of(HintCardTrigger.FOCUS, ui("RXValidator.focus")),
                RXSegmentedItem.of(HintCardTrigger.HOVER, ui("RXValidator.hover")),
                RXSegmentedItem.of(HintCardTrigger.FOCUS_OR_HOVER, ui("RXValidator.both")));
        trigger.setValue(HintCardTrigger.FOCUS_OR_HOVER);
        RXValidationFeedback feedback = new RXValidationFeedback()
                .hintCardTrigger(trigger.getValue())
                .show(emailCheck, email)
                .show(handleCheck, handle);
        trigger.valueProperty().addListener((obs, old, value) -> feedback.hintCardTrigger(value));
        // The imported values have already been checked before the user starts editing.
        validator.validate();
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        HBox header = new HBox(12.0, text(ui("RXValidator.importedContact"), "headline"), spacer(), trigger);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox address = field(ui("RXValidator.workEmail"), email);
        VBox account = field(ui("RXValidator.username"), handle);
        HBox.setHgrow(address, Priority.ALWAYS);
        HBox.setHgrow(account, Priority.ALWAYS);
        HBox fields = new HBox(24.0, address, account);
        // Reserve space for the card below either field.
        VBox.setMargin(fields, new Insets(0.0, 0.0, 36.0, 0.0));
        VBox panel = new VBox(16.0, header, fields);
        panel.getStyleClass().addAll("panel", "validation-form");
        panel.setPrefWidth(644.0);
        return new RXOverlayPane(panel);
    }

    // ==================== Labels under the fields ====================

    private static Node transfer(SampleLifecycle life) {
        RXTextField recipient = new RXTextField("Ann Lee");
        RXTextField iban = new RXTextField("DE89 3704 0044 0532 0130 00");
        RXTextField amount = new RXTextField(EXAMPLE_AMOUNT);
        amount.setTrailing(text("EUR", "prefix"));
        RXTextField reference = new RXTextField(ui("RXValidator.rentForMay"));
        recipient.setPromptText(ui("RXValidator.nameOfTheAccountHolder"));
        iban.setPromptText("DE89 3704 0044 0532 0130 00");
        amount.setPromptText("0.00");
        reference.setPromptText(ui("RXValidator.whatItIsFor"));

        // The lines under the fields, with their help in them, as the form has them before any
        // validation comes along.
        Label recipientLine = helpLine(ui("RXValidator.asItAppearsOnTheirAccount"));
        Label ibanLine = helpLine(ui("RXValidator.spacesAreOptional"));
        Label amountLine = helpLine(ui("RXValidator.balance").formatted(euros(BALANCE)));
        Label referenceLine = helpLine(ui("RXValidator.referenceHint").formatted(REFERENCE_LIMIT));

        RXValidator validator = new RXValidator();
        RXCheck recipientCheck = validator.check(recipient.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.enterTheNameOfTheAccount"));
        RXCheck ibanCheck = validator.check(iban.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.enterTheIbanOfTheRecipient"))
                .errorIf(text -> !IBAN.matcher(compact(text)).matches(), ui("RXValidator.anIbanStartsWithACountry"))
                .errorIf(text -> !hasValidCheckDigits(compact(text)), ui("RXValidator.aDigitIsWrongTheCheck"));
        RXCheck amountCheck = validator.check(amount.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.enterAnAmount"))
                .errorIf(text -> parseAmount(text) == null,
                        ui("RXValidator.amountFormat").formatted(EXAMPLE_AMOUNT, WARNING_AMOUNT))
                .errorIf(text -> parseAmount(text).signum() <= 0, ui("RXValidator.enterAnAmountAboveZero"))
                .errorIf(text -> parseAmount(text).compareTo(BALANCE) > 0,
                        ui("RXValidator.insufficientFunds").formatted(euros(BALANCE)))
                .warnIf(text -> parseAmount(text).compareTo(CONFIRMED_ABOVE) > 0,
                        ui("RXValidator.confirmAbove").formatted(euros(CONFIRMED_ABOVE)));
        // rule(...) returns the message itself, for a text that depends on the value.
        RXCheck referenceCheck = validator.check(reference.textProperty())
                .rule(text -> text.length() > REFERENCE_LIMIT
                        ? RXValidationMessage.error(ui("RXValidator.referenceTooLong")
                                .formatted(text.length(), REFERENCE_LIMIT))
                        : null)
                .warnIf(String::isBlank, ui("RXValidator.withoutAReferenceTheyMayNot"));
        // The text a line has when it is shown here is its own: it shows whenever the field has
        // nothing to say, also after a reset, and the messages take its place in between.
        RXValidationFeedback feedback = new RXValidationFeedback()
                .show(recipientCheck, recipient, recipientLine)
                .show(ibanCheck, iban, ibanLine)
                .show(amountCheck, amount, amountLine)
                .show(referenceCheck, reference, referenceLine);

        RXButton clear = new RXButton(ui("RXValidator.clear"));
        clear.setMaxHeight(Double.MAX_VALUE);
        clear.setOnAction(event -> {
            // Clear the inputs first, then reset, then move the focus: the cleared fields stay quiet.
            for (RXTextField field : List.of(recipient, iban, amount, reference)) {
                field.clear();
            }
            validator.reset();
            recipient.requestFocus();
        });
        RXButton review = solid(ui("RXValidator.reviewTransfer"));
        review.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(review, Priority.ALWAYS);
        review.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(review, ui("RXValidator.transferReady").formatted(
                        euros(parseAmount(amount.getText())), recipient.getText().strip()));
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        VBox panel = new VBox(14.0,
                heading(ui("RXValidator.sendMoney"), ui("RXValidator.tryAmounts").formatted(WARNING_AMOUNT, "2000")),
                field(ui("RXValidator.recipient"), recipient, recipientLine), field("IBAN", iban, ibanLine),
                field(ui("RXValidator.amount"), amount, amountLine), field(ui("RXValidator.reference"), reference, referenceLine),
                new HBox(10.0, clear, review));
        panel.getStyleClass().addAll("panel", "validation-form");
        panel.setPrefWidth(320.0);
        return panel;
    }

    private static Label helpLine(String help) {
        Label line = text(help, "help");
        line.setWrapText(true);
        return line;
    }

    private static String compact(String iban) {
        return iban.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    // The ISO 13616 check: the first four characters move to the end, letters count as 10 to 35,
    // and the number that makes must leave 1 when divided by 97.
    private static boolean hasValidCheckDigits(String iban) {
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        int remainder = 0;
        for (char c : rearranged.toCharArray()) {
            int value = Character.digit(c, 36);
            remainder = (remainder * (value < 10 ? 10 : 100) + value) % 97;
        }
        return remainder == 1;
    }

    private static BigDecimal parseAmount(String text) {
        String value = text.strip();
        return AMOUNT.matcher(value).matches() ? new BigDecimal(value.replace(",", "")) : null;
    }

    private static String euros(BigDecimal value) {
        return String.format(Locale.ROOT, "%,.2f EUR", value);
    }

    // ==================== Server checks ====================

    private static Node handle(SampleLifecycle life) {
        LookupLog log = new LookupLog();

        RXTextField handle = new RXTextField();
        handle.setPromptText("your_name");
        handle.setLeading(text("@", "prefix"));

        RXValidator validator = new RXValidator();
        // The lookup runs only once the synchronous rules pass, and only for the input as it is
        // when the typing pauses (asyncDelay, 300 ms by default).
        RXCheck handleCheck = validator.check(handle.textProperty())
                .errorIf(String::isBlank, ui("RXValidator.chooseAHandle"))
                .errorIf(text -> text.strip().length() < 3, ui("RXValidator.useAtLeast3Characters"))
                .errorIf(text -> !HANDLE.matcher(text.strip()).matches(), ui("RXValidator.useLowercaseLettersDigitsAndUnderscores"))
                .asyncRule(log::lookUp, free -> free ? null : RXValidationMessage.error(ui("RXValidator.thisHandleIsTaken")))
                .asyncTimeout(LOOKUP_TIMEOUT)
                .describeFailure(error -> RXValidationMessage.error(ui("RXValidator.noAnswerInTimePressClaim")));
        // The default feedback: the hint card says what the server is doing, and the icon turns
        // while it waits. A check mark is worth it here, where "free" is not obvious from the value.
        RXValidationFeedback feedback = new RXValidationFeedback()
                .pendingText(ui("RXValidator.askingTheServer"))
                .hintCardPlacement(RXPlacement.TOP_START)
                .show(handleCheck, handle)
                .validIconVisible(handle, true);

        Label result = text("", "muted");
        result.setWrapText(true);
        handle.textProperty().addListener(observable -> result.setText(""));
        RXTaskButton claim = new RXTaskButton(ui("RXValidator.claimHandle"));
        claim.getStyleClass().add("solid");
        claim.setMaxWidth(Double.MAX_VALUE);
        claim.setPendingText(ui("common.checking"));
        claim.setSucceededText(ui("RXValidator.claimed"));
        claim.setFailedText(ui("RXValidator.notClaimed"));
        claim.setOnAction(event -> {
            result.setText("");
            RXTaskButton.Run run = claim.start();
            validator.validate(outcome -> {
                switch (outcome) {
                    case PASSED -> {
                        result.setText(ui("RXValidator.handleClaimed").formatted(handle.getText().strip()));
                        run.succeed();
                    }
                    case REJECTED, FAILED -> {
                        run.fail();
                        feedback.focusFirstBlocking(validator);
                    }
                    case SUPERSEDED -> run.cancel();
                }
            });
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        HBox tries = new HBox(10.0, text(ui("RXValidator.try"), "muted"), tryLink(handle, TAKEN_HANDLES.get(0)),
                tryLink(handle, FREE_HANDLE), tryLink(handle, SLOW_HANDLE));
        tries.setAlignment(Pos.CENTER_LEFT);
        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);
        VBox form = new VBox(16.0,
                heading(ui("RXValidator.claimYourHandle"),
                        ui("RXValidator.areTaken").formatted(String.join(", ", TAKEN_HANDLES))),
                field(ui("RXValidator.username"), handle), claim, result, push, tries);
        form.getStyleClass().addAll("panel", "validation-form");
        form.setPrefWidth(300.0);

        VBox server = new VBox(14.0,
                heading(ui("RXValidator.server"), ui("RXValidator.answersInSTakesSPast").formatted(
                        ANSWER_MILLIS / 1000.0, SLOW_HANDLE, SLOW_ANSWER_MILLIS / 1000.0, LOOKUP_TIMEOUT.toSeconds())),
                log);
        server.getStyleClass().addAll("panel", "lookup-server");
        server.setPrefWidth(320.0);

        HBox row = new HBox(24.0, form, server);
        row.setAlignment(Pos.TOP_CENTER);
        return row;
    }

    private static Hyperlink tryLink(RXTextField handle, String value) {
        Hyperlink link = new Hyperlink(value);
        link.setOnAction(event -> {
            link.setVisited(false);
            handle.setText(value);
            handle.requestFocus();
            handle.end();
        });
        return link;
    }

    /**
     * The pretend server: answers whether a handle is free after a short wait, and lists the
     * lookups it was sent, newest first, with how each one ended.
     */
    private static final class LookupLog extends VBox {

        private static final int ROWS = 5;

        private final ReactiveKit.Counter sent = new ReactiveKit.Counter(ui("RXValidator.sent"));
        private final ReactiveKit.Counter answered = new ReactiveKit.Counter(ui("common.answered"));
        private final ReactiveKit.Counter cancelled = new ReactiveKit.Counter(ui("common.cancelled"));
        private final VBox rows = new VBox(2.0);
        private final Label empty = text(ui("RXValidator.noLookupsYetTypeAHandle"), "muted");

        LookupLog() {
            super(12.0);
            getStyleClass().add("lookup-log");
            cancelled.getStyleClass().add("accent");
            rows.getStyleClass().add("rows");
            empty.setWrapText(true);
            rows.getChildren().add(empty);
            getChildren().addAll(new HBox(28.0, sent, answered, cancelled), rows);
        }

        CompletableFuture<Boolean> lookUp(String value) {
            String handle = value.strip();
            LookupRow row = new LookupRow(handle);
            rows.getChildren().remove(empty);
            rows.getChildren().add(0, row);
            if (rows.getChildren().size() > ROWS) {
                rows.getChildren().remove(ROWS);
            }
            sent.set(sent.get() + 1);

            long started = System.nanoTime();
            long delay = handle.equals(SLOW_HANDLE) ? SLOW_ANSWER_MILLIS : ANSWER_MILLIS;
            CompletableFuture<Boolean> answer = CompletableFuture.supplyAsync(() -> !TAKEN_HANDLES.contains(handle),
                    CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
            // The check cancels the lookup when newer input replaces it or the time limit passes;
            // an answer arrives on a background thread.
            answer.whenComplete((free, error) -> {
                double seconds = (System.nanoTime() - started) / 1e9;
                Platform.runLater(() -> {
                    if (error instanceof CancellationException) {
                        cancelled.set(cancelled.get() + 1);
                        row.end(LookupRow.CANCELLED, ui("common.cancelled"), seconds);
                    } else {
                        answered.set(answered.get() + 1);
                        row.end(free ? LookupRow.FREE : LookupRow.TAKEN, free ? ui("RXValidator.free")
                                : ui("RXValidator.taken"), seconds);
                    }
                });
            });
            return answer;
        }
    }

    /**
     * One lookup in the log: the handle and how the lookup ended.
     */
    private static final class LookupRow extends HBox {

        static final PseudoClass WAITING = PseudoClass.getPseudoClass("waiting");
        static final PseudoClass FREE = PseudoClass.getPseudoClass("free");
        static final PseudoClass TAKEN = PseudoClass.getPseudoClass("taken");
        static final PseudoClass CANCELLED = PseudoClass.getPseudoClass("cancelled");

        private final Label outcome = text(ui("RXValidator.waiting"), "outcome");

        LookupRow(String handle) {
            super(8.0);
            getStyleClass().add("lookup");
            setAlignment(Pos.CENTER_LEFT);
            pseudoClassStateChanged(WAITING, true);
            Region dot = new Region();
            dot.getStyleClass().add("dot");
            RXSizing.lockToPrefSize(dot);
            getChildren().addAll(dot, text("@" + handle, "handle"), spacer(), outcome);
        }

        void end(PseudoClass state, String word, double seconds) {
            pseudoClassStateChanged(WAITING, false);
            pseudoClassStateChanged(state, true);
            outcome.setText(ui("RXValidator.lookupTime").formatted(word, seconds));
        }
    }

    // ==================== Shared ====================

    private static VBox heading(String title, String subtitle) {
        Label caption = text(subtitle, "muted");
        caption.setWrapText(true);
        return new VBox(2.0, text(title, "headline"), caption);
    }

    private static VBox field(String name, Node control, Node... below) {
        VBox field = new VBox(6.0, text(name, "field-label"), control);
        field.getChildren().addAll(below);
        return field;
    }

    private static RXButton solid(String value) {
        RXButton button = new RXButton(value);
        button.getStyleClass().add("solid");
        return button;
    }
}
