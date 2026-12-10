package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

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
 * The RXValidator page: a sign-up form with the hint card that follows the focus, a settings
 * panel that shows its messages in field icons and keeps its Apply button in step with the
 * status of the form, and a handle that a pretend server checks as the user types, with a log
 * of the lookups it sends, answers and cancels.
 */
public final class RXValidatorSamples {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern WORKSPACE = Pattern.compile("[a-z0-9-]+");
    private static final Pattern PROXY = Pattern.compile("[^:\\s]+:[0-9]{1,5}");
    private static final Pattern HANDLE = Pattern.compile("[a-z0-9_]+");
    private static final Set<String> PERSONAL_MAIL = Set.of("gmail.com", "outlook.com", "hotmail.com", "yahoo.com");
    private static final List<String> TAKEN_HANDLES = List.of("admin", "bob", "root");
    private static final String FREE_HANDLE = "maya_k";
    private static final String SLOW_HANDLE = "slow";
    private static final long ANSWER_MILLIS = 1500;
    private static final long SLOW_ANSWER_MILLIS = 4000;
    private static final Duration LOOKUP_TIMEOUT = Duration.seconds(2.5);
    private static final PseudoClass BLOCKED = PseudoClass.getPseudoClass("blocked");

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
                        SampleCard.large("Icons and tooltips",
                                "hintCardVisible(false) leaves the icons alone, for dense settings: point at one"
                                        + " to read it. Errors and warnings differ in shape, the proxy is checked"
                                        + " only while it is on, and Apply follows the status of the form.",
                                connection(life)),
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

    // ==================== Icons and tooltips ====================

    private static Node connection(SampleLifecycle life) {
        RXTextField host = new RXTextField("db.acme.local");
        RXTextField port = new RXTextField("5432");
        RXTextField database = new RXTextField("orders");
        RXTextField timeout = new RXTextField("30");
        RXSwitchButton useProxy = new RXSwitchButton();
        RXTextField proxy = new RXTextField();
        proxy.setPromptText("proxy.acme.local:3128");
        proxy.disableProperty().bind(useProxy.selectedProperty().not());

        RXValidator validator = new RXValidator();
        RXCheck hostCheck = validator.check(host.textProperty())
                .errorIf(String::isBlank, "Enter a host name")
                .errorIf(text -> text.strip().contains(" "), "A host name has no spaces");
        RXCheck portCheck = validator.check(port.textProperty())
                .errorIf(text -> parseNumber(text, 65535) == null, "Enter a port from 1 to 65535")
                .warnIf(text -> parseNumber(text, 65535) < 1024, "Ports below 1024 need administrator rights");
        RXCheck databaseCheck = validator.check(database.textProperty())
                .errorIf(String::isBlank, "Enter a database name");
        RXCheck timeoutCheck = validator.check(timeout.textProperty())
                .errorIf(text -> parseNumber(text, 3600) == null, "Enter whole seconds from 1 to 3600")
                .warnIf(text -> parseNumber(text, 3600) > 60, "A lost connection takes over a minute to report");
        // Checked only while the switch is on: off, the field counts for nothing and loses its marks.
        RXCheck proxyCheck = validator.check(proxy.textProperty())
                .errorIf(String::isBlank, "Enter the proxy address")
                .errorIf(text -> !PROXY.matcher(text.strip()).matches(), "Use host:port, such as proxy.acme.local:3128")
                .when(useProxy.selectedProperty());
        RXValidationFeedback feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconPosition(Pos.CENTER_RIGHT)
                .iconOffset(-14.0, 0.0)
                .show(hostCheck, host)
                .show(portCheck, port)
                .show(databaseCheck, database)
                .show(timeoutCheck, timeout)
                .show(proxyCheck, proxy);
        useProxy.selectedProperty().addListener((observable, wasOn, on) -> {
            if (on) {
                proxy.requestFocus();
            }
        });

        Label status = text("", "form-status");
        RXButton apply = solid("Apply");
        // The status covers every check, shown or not: Apply turns off as soon as an input breaks a rule.
        apply.disableProperty().bind(validator.statusProperty().isEqualTo(RXValidationStatus.INVALID));
        apply.setOnAction(event -> {
            if (validator.validate()) {
                RXSnackbars.success(apply, "Connected to " + host.getText().strip() + ". Nothing was changed.");
            }
        });
        Runnable showStatus = () -> showStatus(status, validator.getStatus());
        validator.statusProperty().addListener(observable -> showStatus.run());
        showStatus.run();
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        GridPane grid = new GridPane();
        grid.setHgap(14.0);
        grid.setVgap(12.0);
        ColumnConstraints names = new ColumnConstraints();
        ColumnConstraints values = new ColumnConstraints();
        values.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(names, values);
        grid.addRow(0, text("Host", "field-label"), host);
        grid.addRow(1, text("Port", "field-label"), port);
        grid.addRow(2, text("Database", "field-label"), database);
        grid.addRow(3, text("Timeout (s)", "field-label"), timeout);
        grid.addRow(4, text("Use a proxy", "field-label"), useProxy);
        grid.addRow(5, text("Proxy", "field-label"), proxy);

        HBox footer = new HBox(12.0, status, spacer(), apply);
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(18.0,
                heading("Server connection", "Try port 80, a timeout of 0, or turn the proxy on."),
                grid, footer);
        panel.getStyleClass().addAll("panel", "validation-form");
        panel.setPrefWidth(340.0);
        return panel;
    }

    private static Integer parseNumber(String text, int max) {
        try {
            int value = Integer.parseInt(text.strip());
            return value >= 1 && value <= max ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void showStatus(Label status, RXValidationStatus value) {
        // Warnings do not change the status: a form with only warnings passes.
        boolean blocked = value == RXValidationStatus.INVALID;
        status.setText(blocked ? "A setting is not valid" : "Ready to apply");
        status.pseudoClassStateChanged(BLOCKED, blocked);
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

    private static VBox field(String name, Node control) {
        return new VBox(6.0, text(name, "field-label"), control);
    }

    private static RXButton solid(String value) {
        RXButton button = new RXButton(value);
        button.getStyleClass().add("solid");
        return button;
    }
}
