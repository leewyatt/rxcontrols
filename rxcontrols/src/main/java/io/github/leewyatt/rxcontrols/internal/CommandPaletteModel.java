package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXCommand;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The commands of a palette, what a query finds among them, which one is active, the
 * level being shown and the commands run recently. It knows no nodes and no window: the
 * palette opens and closes a session on it, the skin shows its {@link Snapshot}s and
 * passes on what the user does.
 *
 * <p>A command is always identified by its instance, together with its parent and its
 * handler. A change that replaces any of these clears the active row instead of passing
 * it on to whatever is now in its place.</p>
 */
public final class CommandPaletteModel {

    // ==================== Types ====================

    /**
     * What led to a snapshot.
     */
    public enum Kind {
        /** A session started at the root, with an empty query. */
        OPEN,
        /** The user changed the query. */
        QUERY,
        /** The user went into a command with children. */
        ENTER,
        /** The root is shown again, as it was before {@link #ENTER}. */
        BACK,
        /** The user moved to another row with the keys. */
        MOVE,
        /** The user moved to another row with the pointer. */
        POINT,
        /** The commands changed. */
        DATA,
        /** Nothing changed; the query field is to take the focus. */
        FOCUS,
        /** The session ended. There are no rows. */
        CLOSE
    }

    /**
     * The sections that have no name of their own; their headings are translated.
     */
    public enum DefaultSection {
        /** The commands run recently. */
        RECENT,
        /** Commands without a section, beside others that have one. */
        COMMANDS
    }

    /**
     * One command as shown.
     *
     * @param command   the command
     * @param parent    the command it is a child of, or {@code null}
     * @param branch    whether choosing it opens its children
     * @param handler   the handler that choosing it runs, or {@code null}; also
     *                  {@code null} for a branch
     * @param available whether it can be chosen
     * @param titleHit  whether the query occurs in its text
     * @param section   the section name or a {@link DefaultSection}, or {@code null}
     *                  while the rows have no headings
     */
    public record Row(RXCommand command, RXCommand parent, boolean branch, EventHandler<ActionEvent> handler,
                      boolean available, boolean titleHit, Object section) {

        /**
         * Returns whether choosing either row does the same.
         *
         * @param other the other row
         * @return whether both stand for the same command in the same place, with the
         *         same handler
         */
        public boolean sameTarget(Row other) {
            return command == other.command && parent == other.parent
                    && branch == other.branch && handler == other.handler;
        }
    }

    /**
     * Everything the skin shows, at one moment.
     *
     * @param kind     what led to it
     * @param level    the command whose children are shown, or {@code null} at the root
     * @param query    the query as typed
     * @param rows     the rows in order
     * @param active   the index of the active row, or {@code -1}
     * @param first    the index of the row to scroll to the top, or {@code -1}
     * @param revision a number no other snapshot of this model has
     */
    public record Snapshot(Kind kind, RXCommand level, String query, List<Row> rows,
                           int active, int first, long revision) {

        /**
         * Returns the active row.
         *
         * @return the active row, or {@code null}
         */
        public Row activeRow() {
            return active < 0 ? null : rows.get(active);
        }
    }

    // A command in its place. Only the root and one level below it have places.
    private record Place(RXCommand command, RXCommand parent, List<Place> children) {
    }

    // The root as it was when the user went into one of its commands.
    private record Root(String query, Row active, RXCommand first) {
    }

    // ==================== State ====================

    private static final int TIERS = 4;
    private static final int NO_TIER = -1;

    private final ObservableList<RXCommand> commands = FXCollections.observableArrayList();
    private final ObservableList<RXCommand> recents = FXCollections.observableArrayList();
    private final ObservableList<RXCommand> recentsView = FXCollections.unmodifiableObservableList(recents);
    // The handler each recent command ran: with another handler it is another action.
    private final Map<RXCommand, EventHandler<ActionEvent>> recentHandlers = new IdentityHashMap<>();
    private final ReadOnlyObjectWrapper<Snapshot> snapshot = new ReadOnlyObjectWrapper<>(
            this, "snapshot", new Snapshot(Kind.CLOSE, null, "", List.of(), -1, -1, 0L));

    // The commands belong to the application and may outlive this model: they only get the
    // weak listeners, and these fields keep the listeners behind them.
    private final InvalidationListener structureListener = observable -> updatePlaces();
    private final InvalidationListener stateListener = observable -> refresh();
    private final WeakInvalidationListener weakStructureListener = new WeakInvalidationListener(structureListener);
    private final WeakInvalidationListener weakStateListener = new WeakInvalidationListener(stateListener);
    private final Map<RXCommand, Entry> entries = new IdentityHashMap<>();

    private List<Place> root = List.of();
    private int recentCapacity;
    private long revision;

    private boolean open;
    private RXCommand level;
    private String query = "";
    // Set while a level is shown.
    private Root beforeLevel;

    /**
     * Creates a model without commands.
     *
     * @param recentCapacity how many commands run recently to keep
     */
    public CommandPaletteModel(int recentCapacity) {
        this.recentCapacity = Math.max(0, recentCapacity);
        commands.addListener(structureListener);
    }

    // ==================== Reading ====================

    /**
     * Returns the commands of the root.
     *
     * @return the mutable list
     */
    public ObservableList<RXCommand> getCommands() {
        return commands;
    }

    /**
     * Returns the commands run recently, the last one first.
     *
     * @return the read-only list
     */
    public ObservableList<RXCommand> getRecentCommands() {
        return recentsView;
    }

    /**
     * What to show.
     *
     * @return the snapshot property
     */
    public ReadOnlyObjectProperty<Snapshot> snapshotProperty() {
        return snapshot.getReadOnlyProperty();
    }

    /**
     * Returns what to show.
     *
     * @return the snapshot
     */
    public Snapshot getSnapshot() {
        return snapshot.get();
    }

    // ==================== Session ====================

    /**
     * Starts a session at the root, with an empty query.
     */
    public void open() {
        open = true;
        level = null;
        query = "";
        beforeLevel = null;
        showFirst(Kind.OPEN);
    }

    /**
     * Ends the session and drops its rows.
     */
    public void close() {
        open = false;
        level = null;
        query = "";
        beforeLevel = null;
        publish(Kind.CLOSE, List.of(), null, null);
    }

    /**
     * Asks for the focus in the query field, with nothing else changed.
     */
    public void requestFocus() {
        Snapshot current = getSnapshot();
        publish(Kind.FOCUS, current.rows(), current.activeRow(), null);
    }

    // ==================== User actions ====================

    /**
     * Takes the query the user typed and activates the first row that can be chosen. Does
     * nothing if the query is already this text, so showing the query in a field may
     * report it back here.
     *
     * @param value the query as typed
     */
    public void setQuery(String value) {
        String text = value == null ? "" : value;
        if (!open || text.equals(query)) {
            return;
        }
        query = text;
        showFirst(Kind.QUERY);
    }

    /**
     * Activates the next row that can be chosen in a direction, and stays at the last one.
     * Without an active row it starts from that end of the rows.
     *
     * @param forward whether to go down
     */
    public void move(boolean forward) {
        Snapshot current = getSnapshot();
        List<Row> rows = current.rows();
        int step = forward ? 1 : -1;
        int start = current.active() >= 0 ? current.active() + step : forward ? 0 : rows.size() - 1;
        for (int i = start; i >= 0 && i < rows.size(); i += step) {
            if (rows.get(i).available()) {
                publish(Kind.MOVE, rows, rows.get(i), null);
                return;
            }
        }
    }

    /**
     * Activates the row of a command the pointer is on. Does nothing if it is not shown,
     * cannot be chosen or is active already.
     *
     * @param command the command
     */
    public void point(RXCommand command) {
        Snapshot current = getSnapshot();
        int index = indexOf(current.rows(), command);
        if (index >= 0 && index != current.active() && current.rows().get(index).available()) {
            publish(Kind.POINT, current.rows(), current.rows().get(index), null);
        }
    }

    /**
     * Shows the children of the active command, with an empty query. Does nothing without
     * an active command that has children.
     *
     * @param first the command in the first visible row, to scroll back to later, or
     *              {@code null}
     */
    public void enter(RXCommand first) {
        Row row = getSnapshot().activeRow();
        if (row == null || !row.branch()) {
            return;
        }
        beforeLevel = new Root(query, row, first);
        level = row.command();
        query = "";
        showFirst(Kind.ENTER);
    }

    /**
     * Goes back from a level to the root as it was before, as far as its commands still
     * exist.
     *
     * @return {@code false} at the root
     */
    public boolean back() {
        if (level == null) {
            return false;
        }
        Root before = beforeLevel;
        level = null;
        beforeLevel = null;
        query = before.query();
        publish(Kind.BACK, findRows(), before.active(), before.first());
        return true;
    }

    // ==================== Running a command ====================

    /**
     * Returns whether a row shown earlier still stands for the same action and can be
     * chosen now.
     *
     * @param row the row
     * @return whether it may run
     */
    public boolean canRun(Row row) {
        Place place = placeOf(row.command());
        return place != null && isShown(place) && isAvailable(place)
                && row(place, "", null).sameTarget(row);
    }

    /**
     * Puts a command whose handler has returned in front of the recent commands. Does
     * nothing if the command is gone or has another handler by now.
     *
     * @param row the row that ran
     */
    public void addRecent(Row row) {
        if (recentCapacity == 0 || !isAction(row.command(), row.handler())) {
            return;
        }
        List<RXCommand> next = new ArrayList<>(recents);
        next.removeIf(command -> command == row.command());
        next.add(0, row.command());
        recentHandlers.put(row.command(), row.handler());
        setRecents(next);
        if (open && level == null && query.isEmpty()) {
            // The handler has shown the palette again: start with this command, like the
            // next time the palette opens.
            showFirst(Kind.OPEN);
        } else {
            refresh();
        }
    }

    /**
     * Forgets the commands run recently.
     */
    public void clearRecents() {
        setRecents(List.of());
        refresh();
    }

    /**
     * Sets how many commands run recently to keep.
     *
     * @param value the capacity; below zero counts as zero
     */
    public void setRecentCapacity(int value) {
        recentCapacity = Math.max(0, value);
        setRecents(recents);
        refresh();
    }

    private void setRecents(List<RXCommand> next) {
        List<RXCommand> kept = List.copyOf(next.subList(0, Math.min(next.size(), recentCapacity)));
        recentHandlers.keySet().removeIf(command -> !containsSame(kept, command));
        if (!sameElements(recents, kept)) {
            recents.setAll(kept);
        }
    }

    // A disabled or untitled command stays and is only left out of the rows.
    private void pruneRecents() {
        List<RXCommand> next = new ArrayList<>(recents);
        next.removeIf(command -> !isAction(command, recentHandlers.get(command)));
        setRecents(next);
    }

    private boolean isAction(RXCommand command, EventHandler<ActionEvent> handler) {
        Place place = placeOf(command);
        return place != null && !isBranch(place) && handler != null && command.getOnAction() == handler;
    }

    // ==================== Changes of the commands ====================

    private void updatePlaces() {
        Set<RXCommand> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<RXCommand> observed = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Place> places = new ArrayList<>();
        for (RXCommand command : commands) {
            if (command == null || !placed.add(command)) {
                continue;
            }
            observed.add(command);
            List<Place> children = new ArrayList<>();
            for (RXCommand child : command.getChildren()) {
                if (child == null || placed.contains(child)) {
                    continue;
                }
                // Observed without a place too: it gets one once its own children are gone.
                observed.add(child);
                if (child.getChildren().isEmpty()) {
                    placed.add(child);
                    children.add(new Place(child, command, List.of()));
                }
            }
            places.add(new Place(command, null, children));
        }
        root = places;
        entries.values().removeIf(entry -> {
            boolean gone = !observed.contains(entry.command);
            if (gone) {
                entry.unobserve();
            }
            return gone;
        });
        for (RXCommand command : observed) {
            entries.computeIfAbsent(command, Entry::new);
        }
        refresh();
    }

    private void refresh() {
        pruneRecents();
        if (!open) {
            return;
        }
        if (level != null) {
            Place place = placeOf(level);
            if (place == null || !isShown(place) || !isBranch(place) || !isAvailable(place)) {
                back();
                return;
            }
        }
        publish(Kind.DATA, findRows(), getSnapshot().activeRow(), null);
    }

    // ==================== Publishing ====================

    private void showFirst(Kind kind) {
        List<Row> rows = findRows();
        Row first = null;
        for (Row row : rows) {
            if (row.available()) {
                first = row;
                break;
            }
        }
        publish(kind, rows, first, null);
    }

    // The active row is the one that stands for the same action as the wanted row. If it
    // is gone or cannot be chosen, no row is active: none takes its place by itself.
    private void publish(Kind kind, List<Row> rows, Row wanted, RXCommand first) {
        int active = wanted == null ? -1 : indexOf(rows, wanted.command());
        if (active >= 0 && !(rows.get(active).available() && rows.get(active).sameTarget(wanted))) {
            active = -1;
        }
        snapshot.set(new Snapshot(kind, level, query, List.copyOf(rows), active, indexOf(rows, first), ++revision));
    }

    private static int indexOf(List<Row> rows, RXCommand command) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).command() == command) {
                return i;
            }
        }
        return -1;
    }

    // ==================== Finding ====================

    private List<Row> findRows() {
        String text = normalize(query);
        if (!text.isEmpty()) {
            return search(text);
        }
        return level == null ? listRoot() : listLevel();
    }

    private List<Row> listLevel() {
        List<Row> rows = new ArrayList<>();
        for (Place place : scope()) {
            rows.add(row(place, "", null));
        }
        return rows;
    }

    private List<Row> listRoot() {
        List<Row> recentRows = new ArrayList<>();
        Set<RXCommand> listed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (RXCommand command : recents) {
            Place place = placeOf(command);
            if (place != null && isShown(place) && isAvailable(place)) {
                listed.add(command);
                recentRows.add(row(place, "", DefaultSection.RECENT));
            }
        }
        boolean sectioned = !recentRows.isEmpty();
        List<Place> others = new ArrayList<>();
        for (Place place : root) {
            if (isShown(place) && !listed.contains(place.command())) {
                others.add(place);
                sectioned |= sectionOf(place.command()) != DefaultSection.COMMANDS;
            }
        }
        List<Row> rows = new ArrayList<>(recentRows);
        for (Place place : others) {
            rows.add(row(place, "", sectioned ? sectionOf(place.command()) : null));
        }
        return rows;
    }

    private static Object sectionOf(RXCommand command) {
        String section = command.getSection();
        return section == null || section.isBlank() ? DefaultSection.COMMANDS : section;
    }

    private List<Row> search(String text) {
        List<Place> scope = scope();
        List<List<Row>> tiers = new ArrayList<>();
        for (int i = 0; i < TIERS; i++) {
            tiers.add(new ArrayList<>());
        }
        boolean found = false;
        for (Place place : scope) {
            int tier = entries.get(place.command()).tier(text);
            if (tier != NO_TIER) {
                found = true;
                tiers.get(tier).add(row(place, text, null));
            }
        }
        List<Row> rows = new ArrayList<>();
        if (found) {
            tiers.forEach(rows::addAll);
            return rows;
        }
        for (Place place : scope) {
            if (isSubsequence(text, entries.get(place.command()).title())) {
                rows.add(row(place, text, null));
            }
        }
        return rows;
    }

    // What the query is looked for in, in the order the commands were added.
    private List<Place> scope() {
        List<Place> scope = new ArrayList<>();
        for (Place place : root) {
            if (!isShown(place)) {
                continue;
            }
            if (level == null) {
                scope.add(place);
            }
            if (level == null || level == place.command()) {
                for (Place child : place.children()) {
                    if (isShown(child)) {
                        scope.add(child);
                    }
                }
            }
        }
        return scope;
    }

    private Row row(Place place, String text, Object section) {
        boolean branch = isBranch(place);
        return new Row(place.command(), place.parent(), branch, branch ? null : place.command().getOnAction(),
                isAvailable(place), !text.isEmpty() && entries.get(place.command()).title().contains(text), section);
    }

    // ==================== State of one command ====================

    private Place placeOf(RXCommand command) {
        for (Place place : root) {
            if (place.command() == command) {
                return place;
            }
            for (Place child : place.children()) {
                if (child.command() == command) {
                    return child;
                }
            }
        }
        return null;
    }

    private boolean isShown(Place place) {
        return !entries.get(place.command()).title().isEmpty()
                && (place.parent() == null || !entries.get(place.parent()).title().isEmpty());
    }

    // Decided by the list alone: a command whose children cannot be shown does not fall
    // back to its own handler.
    private static boolean isBranch(Place place) {
        return !place.command().getChildren().isEmpty();
    }

    private boolean isAvailable(Place place) {
        if (place.command().isDisable() || (place.parent() != null && place.parent().isDisable())) {
            return false;
        }
        return isBranch(place) ? place.children().stream().anyMatch(this::isShown)
                : place.command().getOnAction() != null;
    }

    // ==================== Text ====================

    private static String normalize(String text) {
        return text == null ? ""
                : Normalizer.normalize(text, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
    }

    private static boolean isSubsequence(String part, String text) {
        int matched = 0;
        for (int i = 0; i < text.length() && matched < part.length(); ) {
            int codePoint = text.codePointAt(i);
            if (codePoint == part.codePointAt(matched)) {
                matched += Character.charCount(codePoint);
            }
            i += Character.charCount(codePoint);
        }
        return matched == part.length();
    }

    // ==================== Identity ====================

    private static boolean containsSame(List<RXCommand> list, RXCommand command) {
        for (RXCommand element : list) {
            if (element == command) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameElements(List<RXCommand> first, List<RXCommand> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int i = 0; i < first.size(); i++) {
            if (first.get(i) != second.get(i)) {
                return false;
            }
        }
        return true;
    }

    // ==================== Entry ====================

    // The listeners on one command, and its texts in the form they are compared in.
    private final class Entry {

        private final RXCommand command;
        private final InvalidationListener textListener = observable -> {
            title = null;
            keywords = null;
            refresh();
        };
        private final WeakInvalidationListener weakTextListener = new WeakInvalidationListener(textListener);
        private String title;
        private List<String> keywords;

        private Entry(RXCommand command) {
            this.command = command;
            command.textProperty().addListener(weakTextListener);
            command.getKeywords().addListener(weakTextListener);
            command.sectionProperty().addListener(weakStateListener);
            command.graphicProperty().addListener(weakStateListener);
            command.acceleratorProperty().addListener(weakStateListener);
            command.disableProperty().addListener(weakStateListener);
            command.onActionProperty().addListener(weakStateListener);
            command.getChildren().addListener(weakStructureListener);
        }

        private void unobserve() {
            command.textProperty().removeListener(weakTextListener);
            command.getKeywords().removeListener(weakTextListener);
            command.sectionProperty().removeListener(weakStateListener);
            command.graphicProperty().removeListener(weakStateListener);
            command.acceleratorProperty().removeListener(weakStateListener);
            command.disableProperty().removeListener(weakStateListener);
            command.onActionProperty().removeListener(weakStateListener);
            command.getChildren().removeListener(weakStructureListener);
        }

        private String title() {
            if (title == null) {
                title = normalize(command.getText());
            }
            return title;
        }

        private List<String> keywords() {
            if (keywords == null) {
                List<String> texts = new ArrayList<>();
                for (String keyword : command.getKeywords()) {
                    String text = normalize(keyword);
                    if (!text.isEmpty()) {
                        texts.add(text);
                    }
                }
                keywords = texts;
            }
            return keywords;
        }

        // Equal text, equal keyword, text containing the query, keyword containing it.
        private int tier(String text) {
            if (title().equals(text)) {
                return 0;
            }
            if (keywords().contains(text)) {
                return 1;
            }
            if (title().contains(text)) {
                return 2;
            }
            return keywords().stream().anyMatch(keyword -> keyword.contains(text)) ? 3 : NO_TIER;
        }
    }
}
