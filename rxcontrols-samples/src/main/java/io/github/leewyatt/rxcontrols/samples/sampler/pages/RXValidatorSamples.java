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
                "Checks for a form: rules on one input or several, warnings that do not hold the form up,"
                        + " answers from a server, and feedback on the fields once the user stops typing or leaves them.",
                List.of("Forms that check what the user typed before it is submitted: sign-up, settings,"
                                + " dialogs, wizards.",
                        "RXValidator holds the checks and tells whether the form passes; RXValidationFeedback"
                                + " marks the fields and writes the messages. Put the form in an RXOverlayPane for"
                                + " the hint card, the icons and the frames on JavaFX controls."),
                List.of(
                        SampleCard.large("Hint card",
                                "The default feedback: a card follows the focus and says what the focused field"
                                        + " needs, and every other field with a problem carries an icon. Messages"
                                        + " appear once you pause or leave a field; Create checks every field and"
                                        + " moves to the first problem.",
                                workspace(life)),
                        SampleCard.large("Labels under the fields",
                                "A form that already has a line under each field, with help in it:"
                                        + " show(check, field, line) writes the messages there and the theme colors"
                                        + " them. The help comes back once the field is right and after Clear resets"
                                        + " the form; no card, no icons.",
                                transfer(life)),
                        SampleCard.wide("Focus and hover",
                                "Click one field and hover over the other. With Both selected, the card previews"
                                        + " the other message after 300 ms. Move away or type to return to the focused"
                                        + " field. Switch to Focus or Hover to try each trigger on its own.",
                                hintTriggers(life)),
                        SampleCard.wide("Server checks",
                                "An asynchronous rule asks the server once the typing pauses and cancels a lookup"
                                        + " that newer input replaces, so a late answer never lands on a newer"
                                        + " handle. The icon turns while the server thinks and becomes a check mark"
                                        + " once the handle is free; Claim waits for the answer with validate(onDone).",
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
        password.setPromptText("At least 8 characters");
        RXPasswordField confirm = new RXPasswordField();
        CheckBox terms = new CheckBox("I accept the terms of service");

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter a workspace name")
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                .errorIf(text -> !WORKSPACE.matcher(text.strip()).matches(),
                        "Use lowercase letters, digits and hyphens");
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter your work email")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@acme.com")
                .warnIf(RXValidatorSamples::isPersonalMail, "Teammates find you by your work address");
        RXCheck passwordCheck = validator.check(password.textProperty())
                .errorIf(String::isEmpty, "Choose a password")
                .errorIf(text -> text.length() < 8, "Use at least 8 characters");
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> confirm.getText().isEmpty(), "Repeat the password")
                .errorIf(() -> !confirm.getText().equals(password.getText()), "The passwords do not match");
        RXCheck termsCheck = validator.check(terms.selectedProperty())
                .errorIf(accepted -> !accepted, "Accept the terms to continue");
        RXValidationFeedback feedback = new RXValidationFeedback()
                .hintCardPlacement(RXPlacement.BOTTOM_END)
                .show(nameCheck, name)
                .show(emailCheck, email)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(termsCheck, terms);

        RXButton create = solid("Create workspace");
        create.setMaxWidth(Double.MAX_VALUE);
        create.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(create, "Workspace " + name.getText().strip() + " is ready. Nothing was sent.");
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        VBox panel = new VBox(16.0,
                heading("Create your workspace", "Messages appear once you pause or leave a field."),
                field("Workspace name", name), field("Work email", email),
                field("Password", password), field("Confirm password", confirm), terms, create);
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
                .errorIf(value -> !EMAIL.matcher(value.strip()).matches(), "Enter a complete email address");
        RXCheck handleCheck = validator.check(handle.textProperty())
                .errorIf(value -> !HANDLE.matcher(value).matches(), "Use lowercase letters, digits or _");

        RXSegmentedControl<HintCardTrigger> trigger = new RXSegmentedControl<>(
                RXSegmentedItem.of(HintCardTrigger.FOCUS, "Focus"),
                RXSegmentedItem.of(HintCardTrigger.HOVER, "Hover"),
                RXSegmentedItem.of(HintCardTrigger.FOCUS_OR_HOVER, "Both"));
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

        HBox header = new HBox(12.0, text("Imported contact", "headline"), spacer(), trigger);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox address = field("Work email", email);
        VBox account = field("Handle", handle);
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
        RXTextField amount = new RXTextField("25.50");
        amount.setTrailing(text("EUR", "prefix"));
        RXTextField reference = new RXTextField("Rent for May");
        recipient.setPromptText("Name of the account holder");
        iban.setPromptText("DE89 3704 0044 0532 0130 00");
        amount.setPromptText("0.00");
        reference.setPromptText("What it is for");

        // The lines under the fields, with their help in them, as the form has them before any
        // validation comes along.
        Label recipientLine = helpLine("As it appears on their account");
        Label ibanLine = helpLine("Spaces are optional");
        Label amountLine = helpLine("Available: " + euros(BALANCE));
        Label referenceLine = helpLine("Shown to the recipient, up to " + REFERENCE_LIMIT + " characters");

        RXValidator validator = new RXValidator();
        RXCheck recipientCheck = validator.check(recipient.textProperty())
                .errorIf(String::isBlank, "Enter the name of the account holder");
        RXCheck ibanCheck = validator.check(iban.textProperty())
                .errorIf(String::isBlank, "Enter the IBAN of the recipient")
                .errorIf(text -> !IBAN.matcher(compact(text)).matches(), "An IBAN starts with a country code, such as DE")
                .errorIf(text -> !hasValidCheckDigits(compact(text)), "A digit is wrong: the check digits do not match");
        RXCheck amountCheck = validator.check(amount.textProperty())
                .errorIf(String::isBlank, "Enter an amount")
                .errorIf(text -> parseAmount(text) == null, "Enter an amount such as 25.50 or 1,100")
                .errorIf(text -> parseAmount(text).signum() <= 0, "Enter an amount above zero")
                .errorIf(text -> parseAmount(text).compareTo(BALANCE) > 0, "More than the " + euros(BALANCE) + " available")
                .warnIf(text -> parseAmount(text).compareTo(CONFIRMED_ABOVE) > 0,
                        "Over " + euros(CONFIRMED_ABOVE) + " needs a second confirmation");
        // rule(...) returns the message itself, for a text that depends on the value.
        RXCheck referenceCheck = validator.check(reference.textProperty())
                .rule(text -> text.length() > REFERENCE_LIMIT
                        ? RXValidationMessage.error(text.length() + " characters: shorten it to " + REFERENCE_LIMIT)
                        : null)
                .warnIf(String::isBlank, "Without a reference they may not know what it is for");
        // The text a line has when it is shown here is its own: it shows whenever the field has
        // nothing to say, also after a reset, and the messages take its place in between.
        RXValidationFeedback feedback = new RXValidationFeedback()
                .show(recipientCheck, recipient, recipientLine)
                .show(ibanCheck, iban, ibanLine)
                .show(amountCheck, amount, amountLine)
                .show(referenceCheck, reference, referenceLine);

        RXButton clear = new RXButton("Clear");
        clear.setMaxHeight(Double.MAX_VALUE);
        clear.setOnAction(event -> {
            // Clear the inputs first, then reset, then move the focus: the cleared fields stay quiet.
            for (RXTextField field : List.of(recipient, iban, amount, reference)) {
                field.clear();
            }
            validator.reset();
            recipient.requestFocus();
        });
        RXButton review = solid("Review transfer");
        review.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(review, Priority.ALWAYS);
        review.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(review, euros(parseAmount(amount.getText())) + " to "
                        + recipient.getText().strip() + " is ready to send. Nothing was sent.");
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        VBox panel = new VBox(14.0,
                heading("Send money", "Try 1,100 or 2,000, or change one digit of the IBAN."),
                field("Recipient", recipient, recipientLine), field("IBAN", iban, ibanLine),
                field("Amount", amount, amountLine), field("Reference", reference, referenceLine),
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
                .errorIf(String::isBlank, "Choose a handle")
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                .errorIf(text -> !HANDLE.matcher(text.strip()).matches(), "Use lowercase letters, digits and underscores")
                .asyncRule(log::lookUp, free -> free ? null : RXValidationMessage.error("This handle is taken"))
                .asyncTimeout(LOOKUP_TIMEOUT)
                .describeFailure(error -> RXValidationMessage.error("No answer in time. Press Claim to retry."));
        // The default feedback: the hint card says what the server is doing, and the icon turns
        // while it waits. A check mark is worth it here, where "free" is not obvious from the value.
        RXValidationFeedback feedback = new RXValidationFeedback()
                .pendingText("Asking the server...")
                .hintCardPlacement(RXPlacement.TOP_START)
                .show(handleCheck, handle)
                .validIconVisible(handle, true);

        Label result = text("", "muted");
        handle.textProperty().addListener(observable -> result.setText(""));
        RXTaskButton claim = new RXTaskButton("Claim handle");
        claim.getStyleClass().add("solid");
        claim.setMaxWidth(Double.MAX_VALUE);
        claim.setPendingText("Checking...");
        claim.setSucceededText("Claimed");
        claim.setFailedText("Not claimed");
        claim.setOnAction(event -> {
            result.setText("");
            RXTaskButton.Run run = claim.start();
            validator.validate(outcome -> {
                switch (outcome) {
                    case PASSED -> {
                        result.setText("@" + handle.getText().strip() + " is yours. Nothing was sent.");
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

        HBox tries = new HBox(10.0, text("Try", "muted"), tryLink(handle, TAKEN_HANDLES.get(0)),
                tryLink(handle, FREE_HANDLE), tryLink(handle, SLOW_HANDLE));
        tries.setAlignment(Pos.CENTER_LEFT);
        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);
        VBox form = new VBox(16.0,
                heading("Claim your handle", String.join(", ", TAKEN_HANDLES) + " are taken."),
                field("Handle", handle), claim, result, push, tries);
        form.getStyleClass().addAll("panel", "validation-form");
        form.setPrefWidth(300.0);

        VBox server = new VBox(14.0,
                heading("Server", String.format(Locale.ROOT, "Answers in %.1f s; %s takes %.0f s, past the %.1f s limit.",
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

        private final ReactiveKit.Counter sent = new ReactiveKit.Counter("sent");
        private final ReactiveKit.Counter answered = new ReactiveKit.Counter("answered");
        private final ReactiveKit.Counter cancelled = new ReactiveKit.Counter("cancelled");
        private final VBox rows = new VBox(2.0);
        private final Label empty = text("No lookups yet. Type a handle and pause.", "muted");

        LookupLog() {
            super(12.0);
            getStyleClass().add("lookup-log");
            cancelled.getStyleClass().add("accent");
            rows.getStyleClass().add("rows");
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
                        row.end(LookupRow.CANCELLED, "cancelled", seconds);
                    } else {
                        answered.set(answered.get() + 1);
                        row.end(free ? LookupRow.FREE : LookupRow.TAKEN, free ? "free" : "taken", seconds);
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

        private final Label outcome = text("waiting", "outcome");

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
            outcome.setText(String.format(Locale.ROOT, "%s · %.1f s", word, seconds));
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
