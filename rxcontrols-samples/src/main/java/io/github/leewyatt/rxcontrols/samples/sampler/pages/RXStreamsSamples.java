package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXWaveProgressIndicator;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.animation.FadeTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;
import java.util.function.Supplier;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ReactiveKit.text;

/**
 * The RXStreams page shows component communication, search as you type, a sign-up form with a server check,
 * timing and async operators on moving lanes, autosave, polling and progress posted from a worker thread.
 * Timers simulate all server calls.
 */
public final class RXStreamsSamples {

    private static final PseudoClass SAVING = PseudoClass.getPseudoClass("saving");
    private static final PseudoClass UNSAVED = PseudoClass.getPseudoClass("unsaved");
    private static final PseudoClass DONE = PseudoClass.getPseudoClass("done");
    private static final PseudoClass CANCELLED = PseudoClass.getPseudoClass("cancelled");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final Duration TIMING_WINDOW = Duration.millis(400.0);
    private static final int MIN_USERNAME_LENGTH = 3;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final Set<String> TAKEN_USERNAMES = Set.of("admin", "alice", "bob", "root");
    private static final int IMPORT_ROWS = 200_000;
    private static final int ROWS_PER_PAUSE = 100;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final List<Language> LANGUAGES = List.of(
            new Language("Ada", 1980), new Language("APL", 1966), new Language("Bash", 1989),
            new Language("C", 1972), new Language("C#", 2000), new Language("C++", 1985),
            new Language("Clojure", 2007), new Language("COBOL", 1959), new Language("Crystal", 2014),
            new Language("D", 2001), new Language("Dart", 2011), new Language("Elixir", 2012),
            new Language("Elm", 2012), new Language("Erlang", 1986), new Language("F#", 2005),
            new Language("Fortran", 1957), new Language("Go", 2009), new Language("Groovy", 2003),
            new Language("Haskell", 1990), new Language("Java", 1995), new Language("JavaScript", 1995),
            new Language("Julia", 2012), new Language("Kotlin", 2011), new Language("Lisp", 1958),
            new Language("Lua", 1993), new Language("MATLAB", 1984), new Language("Nim", 2008),
            new Language("OCaml", 1996), new Language("Pascal", 1970), new Language("Perl", 1987),
            new Language("PHP", 1995), new Language("Prolog", 1972), new Language("Python", 1991),
            new Language("R", 1993), new Language("Racket", 1995), new Language("Ruby", 1995),
            new Language("Rust", 2010), new Language("Scala", 2004), new Language("Scheme", 1975),
            new Language("Smalltalk", 1972), new Language("SQL", 1974), new Language("Swift", 2014),
            new Language("TypeScript", 2012), new Language("Zig", 2016));

    private RXStreamsSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                "Use streams on the JavaFX Application Thread to share events between components, combine values,"
                        + " debounce input and discard stale results from background work.",
                List.of("Use RXStreams.subject() when several views need to react to the same event independently.",
                        "For search, validation or autosave, use a stream to control when work starts."
                                + " A binding is enough when one value simply follows another."),
                List.of(
                        communication(life),
                        SampleCard.canvas("Debounce and throttle",
                                "Move the pointer over the pad. debounce waits for 400 ms of quiet, throttle lets the"
                                        + " first move of each 400 ms through, and throttleLatest also delivers the"
                                        + " last one.",
                                timing(life)),
                        SampleCard.canvas("Overlapping requests",
                                "Click Send request a few times in a row: each lane runs the same requests through a"
                                        + " different operator.",
                                requests(life)),
                        SampleCard.large("Search as you type",
                                "debounce waits for a pause in typing, and switchMapAsync cancels the lookup a newer"
                                        + " query replaces, so a slow answer never lands over a newer one.",
                                search(life)),
                        SampleCard.large("Sign-up form",
                                "combineLatest joins a server check of the username with local checks of the other"
                                        + " fields; the button turns on once all of them pass.",
                                signUp(life)),
                        SampleCard.small("Autosave",
                                "snapshots copies the list on every change; after a pause, exhaustMapLatestAsync"
                                        + " saves one copy at a time and always saves the last.",
                                autosave(life)),
                        SampleCard.small("Polling",
                                "switchMap swaps the interval when the rate changes and stops it while this page is"
                                        + " hidden; exhaustMapAsync skips a tick while a request is out.",
                                polling(life)),
                        SampleCard.small("Progress from a worker thread",
                                "A background thread posts 200,000 updates. RXSubject.post hands only the latest"
                                        + " one to the FX thread, which redraws for a small share of them.",
                                progress(life))),
                ReactiveKit.STYLESHEET);
    }

    // ==================== Component communication ====================

    private static final PseudoClass PAUSED = PseudoClass.getPseudoClass("paused");
    private static final int HISTORY_LIMIT = 3;
    private static final double CONNECTOR_OPACITY = 0.45;

    private record FileOpened(String name, String preview) {
    }

    private static SampleCard communication(SampleLifecycle life) {
        RXSubject<FileOpened> opened = RXStreams.subject();
        HBox publisher = new HBox(12.0, new VBox(2.0, text("Publisher", "headline"), text("RXSubject", "muted")));
        publisher.getStyleClass().addAll("panel", "publisher");
        publisher.setAlignment(Pos.CENTER);
        publisher.setMaxWidth(Region.USE_PREF_SIZE);
        int[] sequence = {0};
        for (FileOpened file : List.of(new FileOpened("Route.txt", "Follow the blue trail"),
                new FileOpened("Kit.txt", "Bring a rain jacket"))) {
            RXButton button = solid("Open " + file.name());
            button.setOnAction(event -> {
                // emit is synchronous, so both views can read the display number without changing the payload.
                sequence[0]++;
                opened.emit(file);
            });
            publisher.getChildren().add(button);
        }

        DeliveryBranch previewBranch = new DeliveryBranch("preview", life);
        DeliveryBranch historyBranch = new DeliveryBranch("history", life);
        HBox fork = new HBox(spacer(), previewBranch, historyBranch, spacer());
        Region stem = RXSizing.lockToPrefSize(new Region());
        stem.getStyleClass().add("stem");
        stem.setOpacity(CONNECTOR_OPACITY);

        Label updates = text("0 updates", "muted");
        int[] previewCount = {0};
        FileEntry current = new FileEntry();
        Label content = text("Open a file to see its contents.", "muted");
        RXSubscription preview = opened.subscribe(file -> {
            current.display(sequence[0], file);
            content.setText(file.preview());
            updates.setText(count(++previewCount[0], "update"));
            previewBranch.flash();
        });

        RXSwitchButton recordHistory = new RXSwitchButton();
        recordHistory.getStyleClass().add("small");
        recordHistory.setAccessibleText("Record history");
        recordHistory.setSelected(true);
        VBox entries = new VBox(4.0);
        for (int i = 0; i < HISTORY_LIMIT; i++) {
            entries.getChildren().add(new FileEntry());
        }
        Label empty = text("The last " + HISTORY_LIMIT + " events appear here.", "muted");
        StackPane recent = new StackPane(entries, empty);
        recent.setAlignment(Pos.CENTER_LEFT);
        RXSubscription history = RXStreams.values(recordHistory.selectedProperty(), true)
                .doOnNext(enabled -> {
                    recordHistory.setText(enabled ? "Listening" : "Paused");
                    historyBranch.pseudoClassStateChanged(PAUSED, !enabled);
                })
                .switchMap(enabled -> enabled ? opened : RXStreams.<FileOpened>empty())
                .subscribe(file -> {
                    empty.setVisible(false);
                    FileEntry oldest = (FileEntry) entries.getChildren().remove(HISTORY_LIMIT - 1);
                    oldest.display(sequence[0], file);
                    entries.getChildren().add(0, oldest);
                    historyBranch.flash();
                });
        life.whenDisposed(preview.and(history)::unsubscribe);

        VBox reader = subscriber("Preview", updates, new VBox(6.0, current, content));
        VBox log = subscriber("History", recordHistory, recent);
        HBox subscribers = new HBox(20.0, reader, log);
        subscribers.getStyleClass().add("subscribers");
        VBox communication = new VBox(publisher, stem, fork, subscribers);
        communication.getStyleClass().add("communication");
        communication.setAlignment(Pos.TOP_CENTER);
        return SampleCard.wide("Component communication",
                "Both views subscribe to one RXSubject. Open a file twice, pause History for one click,"
                        + " then resume and open it again to see the gap.",
                communication);
    }

    private static VBox subscriber(String title, Node status, Node body) {
        HBox header = new HBox(8.0, text(title, "headline"), spacer(), status);
        header.getStyleClass().add("header");
        header.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(10.0, header, body);
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(300.0);
        return panel;
    }

    /** One numbered opening, reused when it falls out of the visible history. */
    private static final class FileEntry extends HBox {

        private final Label number = text("", "number");
        private final Label name = new Label();

        FileEntry() {
            super(10.0);
            getStyleClass().add("file-entry");
            setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(number, name);
            setVisible(false);
        }

        void display(int sequence, FileOpened file) {
            number.setText("#" + sequence);
            name.setText(file.name());
            setVisible(true);
        }
    }

    /** A short flash marks a delivery after the subscriber has updated its view. */
    private static final class DeliveryBranch extends Region {

        private final FadeTransition highlight = new FadeTransition(Duration.millis(380), this);

        DeliveryBranch(String side, SampleLifecycle life) {
            getStyleClass().addAll("delivery-branch", side);
            HBox.setHgrow(this, Priority.ALWAYS);
            setOpacity(CONNECTOR_OPACITY);
            highlight.setFromValue(1.0);
            highlight.setToValue(CONNECTOR_OPACITY);
            life.whenDisposed(highlight::stop);
        }

        void flash() {
            highlight.playFromStart();
        }
    }

    // ==================== Search as you type ====================

    private record Language(String name, int year) {
    }

    private record Answer(String query, List<Language> languages) {
    }

    private static Node search(SampleLifecycle life) {
        RXTextField field = new RXTextField("sc");
        field.setPromptText("Search languages");
        field.setLeading(icon("search-icon"));
        RXCircularProgressIndicator spinner = spinner();
        field.setTrailing(spinner);

        // The query the shown results answer, which the cells highlight.
        StringProperty answered = new SimpleStringProperty("");
        RXListView<Language> results = new RXListView<>();
        results.setCellFactory(view -> new LanguageCell(answered));
        results.setPlaceholder(text("No language matches", "muted"));
        results.setPrefHeight(196.0);

        ReactiveKit.Counter sent = new ReactiveKit.Counter("lookups sent");
        ReactiveKit.Counter shown = new ReactiveKit.Counter("answers shown");
        ReactiveKit.Counter cancelled = new ReactiveKit.Counter("cancelled");
        cancelled.getStyleClass().add("accent");
        BooleanProperty running = new SimpleBooleanProperty();
        // switchMapAsync runs one lookup at a time: every other lookup sent was cancelled.
        Runnable tally = () -> cancelled.set(sent.get() - shown.get() - (running.get() ? 1 : 0));

        RXSubscription subscription = RXStreams.values(field.textProperty(), true)
                .debounce(Duration.millis(250.0))
                .map(String::trim)
                .distinctUntilChanged()
                .switchMapAsync(query -> {
                    sent.set(sent.get() + 1);
                    tally.run();
                    return lookup(query);
                }, busy -> {
                    running.set(busy);
                    spinner.setVisible(busy);
                    tally.run();
                })
                .subscribe(answer -> {
                    answered.set(answer.query());
                    results.getItems().setAll(answer.languages());
                    results.scrollTo(0);
                    shown.set(shown.get() + 1);
                    tally.run();
                });
        life.whenDisposed(subscription::unsubscribe);

        HBox counters = new HBox(24.0, sent, shown, cancelled);
        VBox panel = new VBox(12.0, field, results, counters);
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(360.0);
        return panel;
    }

    private static CompletableFuture<Answer> lookup(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        List<Language> matches = LANGUAGES.stream()
                .filter(language -> language.name().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
        return later(300L, 1200L, () -> new Answer(query, matches));
    }

    /**
     * A language with the query highlighted in its name and the year it appeared at the end of the row.
     */
    private static final class LanguageCell extends RXListCell<Language> {

        private final StringProperty query;
        private final RXHighlightTextView name = new RXHighlightTextView();
        private final Label year = new Label();
        private final HBox row;

        LanguageCell(StringProperty query) {
            this.query = query;
            year.getStyleClass().add("year");
            row = new HBox(8.0, name, spacer(), year);
            row.setAlignment(Pos.BASELINE_LEFT);
            // The cell fills the row to its height; kept at its own height, the row is centered instead.
            row.setMaxHeight(Region.USE_PREF_SIZE);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(Language item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                name.setText(item.name());
                String keyword = query.get();
                ObservableList<String> keywords = name.getKeywords();
                if (keyword.isEmpty()) {
                    if (!keywords.isEmpty()) {
                        keywords.clear();
                    }
                } else if (keywords.size() != 1 || !keyword.equals(keywords.get(0))) {
                    keywords.setAll(keyword);
                }
                year.setText(String.valueOf(item.year()));
                setGraphic(row);
            }
        }
    }

    // ==================== Sign-up form ====================

    private enum Verdict {
        EMPTY, TOO_SHORT, AVAILABLE, TAKEN
    }

    private enum Check {
        EMPTY, INVALID, VALID
    }

    private record FormState(boolean checking, Verdict username, Check email, Check password) {

        boolean ready() {
            return !checking && username == Verdict.AVAILABLE && email == Check.VALID && password == Check.VALID;
        }
    }

    private static Node signUp(SampleLifecycle life) {
        BooleanProperty checking = new SimpleBooleanProperty();
        RXCircularProgressIndicator spinner = spinner();
        spinner.visibleProperty().bind(checking);

        RXMaterialTextField username = new RXMaterialTextField();
        username.setLabelText("Username");
        username.setTrailing(spinner);
        Label usernameStatus = text("", "status");
        RXMaterialTextField email = new RXMaterialTextField();
        email.setLabelText("Email");
        Label emailStatus = text("", "status");
        RXMaterialPasswordField password = new RXMaterialPasswordField();
        password.setLabelText("Password");
        Label passwordStatus = text("At least " + MIN_PASSWORD_LENGTH + " characters", "status");
        RXButton create = solid("Create account");
        create.setMaxWidth(Double.MAX_VALUE);
        create.setOnAction(event -> RXSnackbars.success(create,
                "Welcome, " + username.getText().trim() + "! Nothing was sent."));

        RXObservableStream<Verdict> verdicts = RXStreams.values(username.textProperty())
                .map(String::trim)
                .distinctUntilChanged()
                .switchMapAsync(Duration.millis(300.0), RXStreamsSamples::checkUsername, checking::set)
                .startWith(Verdict.EMPTY);
        RXSubscription subscription = RXStreams.combineLatest(
                        RXStreams.values(checking, true),
                        verdicts,
                        RXStreams.values(email.textProperty(), true).map(RXStreamsSamples::checkEmail),
                        RXStreams.values(password.textProperty(), true).map(RXStreamsSamples::checkPassword),
                        FormState::new)
                .subscribe(state -> {
                    showUsername(usernameStatus, state);
                    boolean badEmail = state.email() == Check.INVALID;
                    showStatus(emailStatus, badEmail ? "Enter an address such as ann@example.com" : "", badEmail);
                    // The rule stays in place; it turns the error color while it is not met.
                    passwordStatus.pseudoClassStateChanged(ERROR, state.password() == Check.INVALID);
                    create.setDisable(!state.ready());
                });
        life.whenDisposed(subscription::unsubscribe);

        VBox heading = new VBox(2.0, text("Create an account", "headline"),
                text("Taken names: " + String.join(", ", TAKEN_USERNAMES.stream().sorted().toList()), "muted"));
        VBox panel = new VBox(14.0, heading, new VBox(4.0, username, usernameStatus),
                new VBox(4.0, email, emailStatus), new VBox(4.0, password, passwordStatus), create);
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(320.0);
        return panel;
    }

    private static CompletableFuture<Verdict> checkUsername(String name) {
        if (name.isEmpty()) {
            return CompletableFuture.completedFuture(Verdict.EMPTY);
        }
        if (name.length() < MIN_USERNAME_LENGTH) {
            return CompletableFuture.completedFuture(Verdict.TOO_SHORT);
        }
        boolean taken = TAKEN_USERNAMES.contains(name.toLowerCase(Locale.ROOT));
        return later(500L, 1000L, () -> taken ? Verdict.TAKEN : Verdict.AVAILABLE);
    }

    private static Check checkEmail(String text) {
        String email = text.trim();
        if (email.isEmpty()) {
            return Check.EMPTY;
        }
        int at = email.indexOf('@');
        boolean valid = at > 0 && at == email.lastIndexOf('@') && email.indexOf('.', at) > at + 1
                && !email.endsWith(".");
        return valid ? Check.VALID : Check.INVALID;
    }

    private static Check checkPassword(String text) {
        if (text.isEmpty()) {
            return Check.EMPTY;
        }
        return text.length() >= MIN_PASSWORD_LENGTH ? Check.VALID : Check.INVALID;
    }

    private static void showUsername(Label status, FormState state) {
        if (state.checking()) {
            showStatus(status, "Checking...", false);
            return;
        }
        switch (state.username()) {
            case EMPTY -> showStatus(status, "At least " + MIN_USERNAME_LENGTH + " characters", false);
            case TOO_SHORT -> showStatus(status, "At least " + MIN_USERNAME_LENGTH + " characters", true);
            case AVAILABLE -> showStatus(status, "Available", false);
            case TAKEN -> showStatus(status, "This name is taken", true);
        }
    }

    private static void showStatus(Label status, String text, boolean error) {
        status.setText(text);
        status.pseudoClassStateChanged(ERROR, error);
    }

    // ==================== Debounce and throttle ====================

    private static Node timing(SampleLifecycle life) {
        StreamLanes lanes = new StreamLanes(Duration.seconds(6.0));
        StreamLanes.Lane moves = lanes.addLane("pointer moves", "every event", "input", StreamLanes.Kind.TICK);
        StreamLanes.Lane debounced = lanes.addLane("debounce", "after 400 ms of quiet", "violet",
                StreamLanes.Kind.DOT);
        StreamLanes.Lane throttled = lanes.addLane("throttle", "first of each 400 ms", "sky", StreamLanes.Kind.DOT);
        StreamLanes.Lane latest = lanes.addLane("throttleLatest", "every 400 ms, and the last", "teal",
                StreamLanes.Kind.DOT);
        HBox.setHgrow(lanes, Priority.ALWAYS);

        VBox hint = new VBox(10.0, icon("pointer-icon"), text("Move the pointer here", "muted"));
        hint.setAlignment(Pos.CENTER);
        hint.setMouseTransparent(true);
        StackPane pad = new StackPane(hint);
        pad.getStyleClass().add("pad");

        RXObservableStream<MouseEvent> pointer = RXStreams.merge(
                RXStreams.events(pad, MouseEvent.MOUSE_MOVED),
                RXStreams.events(pad, MouseEvent.MOUSE_DRAGGED));
        RXSubscription subscription = RXSubscription.combine(
                pointer.subscribe(event -> moves.event()),
                pointer.debounce(TIMING_WINDOW).subscribe(event -> debounced.event()),
                pointer.throttle(TIMING_WINDOW).subscribe(event -> throttled.event()),
                pointer.throttleLatest(TIMING_WINDOW).subscribe(event -> latest.event()));
        playWhileShown(life, lanes, subscription);

        HBox row = new HBox(24.0, pad, lanes);
        row.getStyleClass().add("lanes-row");
        return row;
    }

    // ==================== Overlapping requests ====================

    private record Request(int number, long millis) {
    }

    private static Node requests(SampleLifecycle life) {
        StreamLanes lanes = new StreamLanes(Duration.seconds(6.0));
        StreamLanes.Lane clicks = lanes.addLane("clicks", "one request each", "input", StreamLanes.Kind.MARBLE);
        StreamLanes.Lane switching = lanes.addLane("switchMapAsync", "the newest cancels the rest", "violet",
                StreamLanes.Kind.SPAN);
        StreamLanes.Lane exhausting = lanes.addLane("exhaustMapAsync", "ignores clicks while busy", "sky",
                StreamLanes.Kind.SPAN);
        StreamLanes.Lane exhaustingLatest = lanes.addLane("exhaustMapLatestAsync", "then runs the last click",
                "teal", StreamLanes.Kind.SPAN);
        StreamLanes.Lane flattening = lanes.addLane("flatMapAsync", "runs all, in any order", "amber",
                StreamLanes.Kind.SPAN);
        HBox.setHgrow(lanes, Priority.ALWAYS);

        // One subject feeds every lane, so all four see the same requests with the same durations.
        RXSubject<Request> requests = RXStreams.subject();
        RXButton send = solid("Send request");
        int[] number = {0};
        send.setOnAction(event -> {
            number[0]++;
            clicks.event(String.valueOf(number[0]));
            requests.emit(new Request(number[0], ThreadLocalRandom.current().nextLong(700L, 1801L)));
        });

        RXSubscription subscription = RXSubscription.combine(
                plot(switching, mapper -> requests.switchMapAsync(mapper)),
                plot(exhausting, mapper -> requests.exhaustMapAsync(mapper)),
                plot(exhaustingLatest, mapper -> requests.exhaustMapLatestAsync(mapper)),
                plot(flattening, mapper -> requests.flatMapAsync(mapper)));
        playWhileShown(life, lanes, subscription);

        VBox legend = new VBox(6.0, legendEntry("span", null, "running"), legendEntry("marble", DONE, "answered"),
                legendEntry("marble", CANCELLED, "cancelled"));
        legend.getStyleClass().addAll("legend", "violet");
        VBox controls = new VBox(12.0, send, text("Each request takes 0.7 to 1.8 s.", "muted"), legend);
        controls.getStyleClass().add("controls");
        controls.setAlignment(Pos.CENTER_LEFT);

        HBox row = new HBox(24.0, controls, lanes);
        row.getStyleClass().add("lanes-row");
        return row;
    }

    // Draws a span for each request the operator starts, and ends it when the answer arrives or is cancelled.
    private static RXSubscription plot(StreamLanes.Lane lane,
                                       Function<Function<Request, CompletableFuture<Integer>>,
                                               RXObservableStream<Integer>> operator) {
        Map<Integer, StreamLanes.Mark> spans = new HashMap<>();
        return operator.apply(request -> {
                    spans.put(request.number(), lane.begin(String.valueOf(request.number())));
                    CompletableFuture<Integer> answer = respond(request);
                    // Only the operator cancels an answer, and it does so on the FX thread.
                    answer.whenComplete((value, error) -> {
                        if (error instanceof CancellationException) {
                            lane.finish(spans.remove(request.number()), StreamLanes.Outcome.CANCELLED);
                        }
                    });
                    return answer;
                })
                .subscribe(answered -> lane.finish(spans.remove(answered), StreamLanes.Outcome.DONE));
    }

    private static CompletableFuture<Integer> respond(Request request) {
        return CompletableFuture.supplyAsync(request::number,
                CompletableFuture.delayedExecutor(request.millis(), TimeUnit.MILLISECONDS));
    }

    private static Node legendEntry(String mark, PseudoClass outcome, String name) {
        Region swatch = new Region();
        swatch.getStyleClass().add(mark);
        if (outcome != null) {
            swatch.pseudoClassStateChanged(outcome, true);
        }
        RXSizing.lockToPrefSize(swatch);
        StackPane slot = new StackPane(swatch);
        slot.getStyleClass().add("swatch");
        HBox entry = new HBox(8.0, slot, text(name, "muted"));
        entry.setAlignment(Pos.CENTER_LEFT);
        return entry;
    }

    private static void playWhileShown(SampleLifecycle life, StreamLanes lanes, RXSubscription subscription) {
        life.whenShown(() -> lanes.setPlaying(true));
        life.whenHidden(() -> lanes.setPlaying(false));
        life.whenDisposed(subscription::unsubscribe);
    }

    // ==================== Autosave ====================

    private record PackingItem(String name, boolean packed) {
    }

    private static Node autosave(SampleLifecycle life) {
        ObservableList<PackingItem> items = FXCollections.observableArrayList(
                new PackingItem("Passport", true), new PackingItem("Phone charger", true),
                new PackingItem("Sunglasses", false), new PackingItem("Rain jacket", false));
        VBox boxes = new VBox();
        for (int i = 0; i < items.size(); i++) {
            int index = i;
            String name = items.get(i).name();
            RXCheckBox box = new RXCheckBox(name);
            box.getStyleClass().add("task");
            box.setSelected(items.get(i).packed());
            box.selectedProperty().addListener((obs, was, packed) -> items.set(index, new PackingItem(name, packed)));
            boxes.getChildren().add(box);
        }

        Region dot = new Region();
        dot.getStyleClass().add("status-dot");
        RXSizing.lockToPrefSize(dot);
        Label tally = text("", "muted");
        SaveStatus status = new SaveStatus(dot, tally);

        RXSubscription subscription = RXStreams.snapshots(items)
                .doOnNext(snapshot -> status.changed())
                .debounce(Duration.millis(600.0))
                .exhaustMapLatestAsync(RXStreamsSamples::save, status::setSaving)
                .subscribe(saved -> status.saved(saved.equals(items)));
        life.whenDisposed(subscription::unsubscribe);

        HBox header = new HBox(8.0, text("Packing list", "headline"), spacer(), status);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(14.0, header, boxes, tally);
        panel.getStyleClass().add("panel");
        panel.setPrefWidth(280.0);
        return panel;
    }

    private static CompletableFuture<List<PackingItem>> save(List<PackingItem> snapshot) {
        return later(700L, 1400L, () -> snapshot);
    }

    /**
     * The save state of the list: saved, changed and waiting for a pause, or saving. It also keeps the tally of
     * changes and saves.
     */
    private static final class SaveStatus extends Label {

        private final Label tally;
        private int changes;
        private int saves;
        private boolean dirty;
        private boolean saving;

        SaveStatus(Node dot, Label tally) {
            super(null, dot);
            this.tally = tally;
            getStyleClass().add("save-status");
            setMinWidth(Region.USE_PREF_SIZE);
            render();
        }

        void changed() {
            changes++;
            dirty = true;
            render();
        }

        void setSaving(boolean value) {
            saving = value;
            render();
        }

        // A save of an older copy leaves the list unsaved; the save of the latest copy follows.
        void saved(boolean latest) {
            saves++;
            dirty = dirty && !latest;
            render();
        }

        private void render() {
            pseudoClassStateChanged(SAVING, saving);
            pseudoClassStateChanged(UNSAVED, dirty && !saving);
            setText(saving ? "Saving" : dirty ? "Unsaved changes" : "All changes saved");
            tally.setText(count(changes, "change") + " · " + count(saves, "save"));
        }
    }

    // ==================== Polling ====================

    private enum Rate {
        OFF("Off", null),
        FAST("1 s", Duration.seconds(1.0)),
        SLOW("3 s", Duration.seconds(3.0));

        private final String label;
        private final Duration period;

        Rate(String label, Duration period) {
            this.label = label;
            this.period = period;
        }
    }

    private static Node polling(SampleLifecycle life) {
        RXSegmentedControl<Rate> rates = new RXSegmentedControl<>();
        for (Rate rate : Rate.values()) {
            rates.getItems().add(new RXSegmentedItem<>(rate, rate.label));
        }
        rates.setValue(Rate.FAST);

        RXWaveProgressIndicator gauge = new RXWaveProgressIndicator(0.0);
        gauge.setPrefSize(112.0, 112.0);
        RXDotPulse busy = new RXDotPulse();
        busy.setVisible(false);
        Label updated = text("Not checked yet", "muted");
        Label tally = text("0 ticks · 0 requests", "muted");

        BooleanProperty pageShown = new SimpleBooleanProperty();
        life.whenShown(() -> pageShown.set(true));
        life.whenHidden(() -> pageShown.set(false));

        int[] ticks = {0};
        int[] requests = {0};
        Runnable count = () -> tally.setText(count(ticks[0], "tick") + " · " + count(requests[0], "request"));
        RXSubscription subscription = RXStreams.combineLatest(
                        RXStreams.values(rates.valueProperty(), true),
                        RXStreams.values(pageShown, true),
                        (rate, shown) -> shown && rate != null ? rate : Rate.OFF)
                .distinctUntilChanged()
                .switchMap(RXStreamsSamples::ticks)
                .doOnNext(tick -> {
                    ticks[0]++;
                    count.run();
                })
                .exhaustMapAsync(tick -> {
                    requests[0]++;
                    count.run();
                    return serverLoad();
                }, busy::setVisible)
                .subscribe(load -> {
                    gauge.setProgress(load);
                    updated.setText("Updated at " + LocalTime.now().format(CLOCK));
                });
        life.whenDisposed(subscription::unsubscribe);

        HBox header = new HBox(8.0, text("Server load", "headline"), busy, spacer(), rates);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox readout = new VBox(4.0, updated, tally);
        readout.setAlignment(Pos.CENTER);
        VBox meter = new VBox(14.0, header, gauge, readout);
        meter.setAlignment(Pos.TOP_CENTER);
        meter.setPrefWidth(260.0);
        return meter;
    }

    private static RXObservableStream<Long> ticks(Rate rate) {
        if (rate == Rate.OFF) {
            return RXStreams.empty();
        }
        return RXStreams.interval(rate.period).startWith(0L);
    }

    private static CompletableFuture<Double> serverLoad() {
        return later(200L, 1500L, () -> 0.25 + ThreadLocalRandom.current().nextDouble(0.55));
    }

    // ==================== Progress from a worker thread ====================

    private static Node progress(SampleLifecycle life) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(0.0);
        ring.getStyleClass().add("import-ring");
        ring.setPrefSize(104.0, 104.0);
        ring.setProgressTransitionDuration(Duration.ZERO);
        RXButton start = solid(String.format(Locale.ROOT, "Import %,d rows", IMPORT_ROWS));
        Label tally = text("Posted from a background thread", "muted");

        RXSubject<Double> progress = RXStreams.subject();
        AtomicBoolean stopped = new AtomicBoolean();
        int[] redraws = {0};
        RXSubscription drawing = progress.subscribe(value -> {
            redraws[0]++;
            ring.setProgress(value);
            tally.setText(String.format(Locale.ROOT, "%,d posted · %,d redraws", Math.round(value * IMPORT_ROWS),
                    redraws[0]));
        });
        RXSubscription imports = RXStreams.events(start, ActionEvent.ACTION)
                .exhaustMapAsync(event -> {
                    redraws[0] = 0;
                    ring.setProgress(0.0);
                    return CompletableFuture.supplyAsync(() -> importRows(progress, stopped));
                }, start::setDisable)
                .subscribe(rows -> tally.setText(
                        String.format(Locale.ROOT, "%,d posted · %,d redraws", rows, redraws[0])));
        life.whenDisposed(() -> {
            stopped.set(true);
            drawing.unsubscribe();
            imports.unsubscribe();
        });

        VBox importer = new VBox(16.0, ring, start, tally);
        importer.setAlignment(Pos.TOP_CENTER);
        return importer;
    }

    // Runs on a background thread; a short pause now and then keeps the import going for a few seconds.
    private static int importRows(RXSubject<Double> progress, AtomicBoolean stopped) {
        for (int row = 1; row <= IMPORT_ROWS; row++) {
            if (row % ROWS_PER_PAUSE == 0) {
                if (stopped.get()) {
                    return row;
                }
                LockSupport.parkNanos(1_000_000L);
            }
            progress.post((double) row / IMPORT_ROWS);
        }
        return IMPORT_ROWS;
    }

    // ==================== Helpers ====================

    // A server that answers after a random delay; no thread waits meanwhile.
    private static <T> CompletableFuture<T> later(long minMillis, long maxMillis, Supplier<T> answer) {
        long millis = ThreadLocalRandom.current().nextLong(minMillis, maxMillis + 1L);
        return CompletableFuture.supplyAsync(answer, CompletableFuture.delayedExecutor(millis, TimeUnit.MILLISECONDS));
    }

    private static String count(int value, String noun) {
        return value + " " + noun + (value == 1 ? "" : "s");
    }

    private static RXCircularProgressIndicator spinner() {
        RXCircularProgressIndicator spinner = new RXCircularProgressIndicator(-1.0);
        spinner.getStyleClass().add("busy-indicator");
        RXSizing.lockToPrefSize(spinner);
        spinner.setVisible(false);
        return spinner;
    }

    private static RXButton solid(String value) {
        RXButton button = new RXButton(value);
        button.getStyleClass().add("solid");
        return button;
    }
}
