package io.github.leewyatt.rxcontrols.utils;

import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.Property;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanPropertyBase;
import javafx.beans.value.ObservableValue;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Tells whether values have been edited, and takes the edits back. It
 * remembers what the tracked values were, their baseline, and compares:
 * a value that is changed and changed back is not edited.
 *
 * <pre>{@code
 * RXChangeTracker changes = new RXChangeTracker();
 * changes.track(name.textProperty());
 * changes.track(country.valueProperty());
 * changes.trackList(tags);
 *
 * save.disableProperty().bind(changes.dirtyProperty().not());
 * revert.setOnAction(event -> changes.reset());
 * }</pre>
 *
 * <p>The values stay where they are, in controls or in a model; the tracker
 * only reads them, and writes them on a reset. It needs no particular layout
 * and does not validate anything.</p>
 *
 * <p><b>Records.</b> {@link #accept()} makes the values of the moment the new
 * baseline. Call it after the form has been filled with another record.</p>
 *
 * <p><b>Saving.</b> While a save runs, the user may go on editing. Take a
 * {@link #snapshot()} of what is sent, and {@linkplain #accept(Snapshot)
 * accept it} when the save has succeeded: what was sent becomes the baseline,
 * and an edit made since then stays an edit.</p>
 *
 * <pre>{@code
 * RXChangeTracker.Snapshot sent = changes.snapshot();
 * service.save(record).thenRunAsync(() -> changes.accept(sent), Platform::runLater);
 * }</pre>
 *
 * <p>If another record has been loaded in the meantime, or a later save has
 * been accepted, the snapshot is out of date and accepting it does
 * nothing.</p>
 *
 * <p><b>Inputs that commit.</b> A spinner, a date picker or an editable combo
 * box takes over what is typed only on Enter or when it loses the focus. Its
 * value alone does not tell about the typing before that, and a save button
 * that waits for an edit stays disabled. Its text alone does not bring the
 * value back on a reset. Track both:</p>
 *
 * <pre>{@code
 * changes.track(amount.getValueFactory().valueProperty());
 * changes.track(amount.getEditor().textProperty());
 * }</pre>
 *
 * <p>A save that starts from the keyboard finds the focus still in the field
 * and the old value in it. Move the focus to the button before reading the
 * values.</p>
 *
 * <p>The tracker observes the values with strong listeners: call
 * {@link #dispose()} when the form goes away before its values do. It needs no
 * running JavaFX toolkit; use it on the thread that changes the values.</p>
 */
public final class RXChangeTracker {

    /**
     * One tracked value.
     *
     * @param <T> the type of the value
     */
    public static final class TrackedValue<T> {

        private final RXChangeTracker tracker;
        private final Supplier<? extends T> reader;
        private final Consumer<? super T> writer;
        private final UnaryOperator<T> copier;
        private final BiPredicate<? super T, ? super T> same;
        private final Observable[] dependencies;
        private final InvalidationListener listener = this::changed;
        private final Flag dirty = new Flag(this, this::differs);
        private T baseline;

        private TrackedValue(RXChangeTracker tracker, Supplier<? extends T> reader, Consumer<? super T> writer,
                             UnaryOperator<T> copier, BiPredicate<? super T, ? super T> same,
                             Observable... dependencies) {
            this.tracker = tracker;
            this.reader = reader;
            this.writer = writer;
            this.copier = copier;
            this.same = same;
            this.dependencies = dependencies;
            this.baseline = copy();
            for (Observable dependency : dependencies) {
                dependency.addListener(listener);
            }
        }

        /**
         * Whether the value differs from its baseline.
         *
         * @return the read-only dirty property
         */
        public ReadOnlyBooleanProperty dirtyProperty() {
            return dirty;
        }

        /**
         * Returns whether the value differs from its baseline.
         *
         * @return {@code true} if it does
         */
        public boolean isDirty() {
            return dirty.get();
        }

        /**
         * Returns what the value is compared with and what a reset brings
         * back.
         *
         * @return the baseline, which may be {@code null}
         */
        public T getBaseline() {
            return baseline;
        }

        /**
         * Brings the baseline back. A property that is bound keeps its value.
         */
        public void reset() {
            tracker.reset(List.of(this));
        }

        /**
         * Takes over a value from outside, such as the name the server has
         * stored in capitals. It becomes the baseline in any case. A value
         * that has no edits follows it; one that the user has edited since
         * keeps the edit. For the answer to a save, accept its snapshot
         * first: what was sent is then no longer an edit.
         *
         * @param value the new baseline
         */
        public void adopt(T value) {
            boolean edited = differs();
            baseline = value;
            if (edited) {
                tracker.update();
            } else {
                reset();
            }
        }

        private boolean differs() {
            return !same.test(reader.get(), baseline);
        }

        private T copy() {
            return copier.apply(reader.get());
        }

        private void changed(Observable dependency) {
            // It reports again only after it has been read, which the reader may not do.
            if (dependency instanceof ObservableValue<?> value) {
                value.getValue();
            }
            tracker.update();
        }

        private void acceptValue(Object value) {
            @SuppressWarnings("unchecked")
            T accepted = (T) value;
            baseline = accepted;
        }

        private void stop() {
            for (Observable dependency : dependencies) {
                dependency.removeListener(listener);
            }
        }
    }

    /**
     * The values of a tracker at one moment, taken with
     * {@link RXChangeTracker#snapshot()}.
     */
    public static final class Snapshot {

        private final RXChangeTracker tracker;
        private final long order;
        private final Map<TrackedValue<?>, Object> values = new IdentityHashMap<>();

        private Snapshot(RXChangeTracker tracker, long order) {
            this.tracker = tracker;
            this.order = order;
        }
    }

    // ==================== Internal State ====================

    private final List<TrackedValue<?>> tracked = new ArrayList<>();
    private final Flag dirty = new Flag(this, this::anyDiffers);

    // Counts snapshots; one is out of date when a later one, or the values of a later
    // moment, have become the baseline.
    private long snapshots;
    private long accepted;

    // While several values are written, the flags wait for the last one.
    private int writing;

    // ==================== Constructors ====================

    /**
     * Creates a tracker without values.
     */
    public RXChangeTracker() {
    }

    // ==================== Tracking ====================

    /**
     * Tracks a property. Its value now is the baseline. {@code null} and an
     * empty string count as the same, because a text field that is emptied
     * has an empty string where a record may have had {@code null}; other
     * values are compared with {@code equals}. A reset skips the property
     * while it is bound.
     *
     * @param property the property
     * @param <T>      the type of the value
     * @return the tracked value
     * @throws NullPointerException if {@code property} is {@code null}
     */
    public <T> TrackedValue<T> track(Property<T> property) {
        return track(property, RXChangeTracker::sameValue);
    }

    /**
     * Tracks a property with a comparison of its own, such as one that
     * ignores spaces around a text. Its value now is the baseline.
     *
     * @param property the property
     * @param same     tells whether two values, either of which may be
     *                 {@code null}, count as the same
     * @param <T>      the type of the value
     * @return the tracked value
     * @throws NullPointerException if an argument is {@code null}
     */
    public <T> TrackedValue<T> track(Property<T> property, BiPredicate<? super T, ? super T> same) {
        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(same, "same");
        return add(new TrackedValue<>(this, property::getValue, value -> {
            if (!property.isBound()) {
                property.setValue(value);
            }
        }, UnaryOperator.identity(), same, property));
    }

    /**
     * Tracks the items of a list: which there are, and in which order. The
     * items there are now are the baseline. An item that changes inside is
     * not an edit of the list; track its properties for that.
     *
     * @param list the list
     * @param <E>  the type of the items
     * @return the tracked value; its baseline is a copy that cannot be changed
     * @throws NullPointerException if {@code list} is {@code null}
     */
    public <E> TrackedValue<List<E>> trackList(ObservableList<E> list) {
        Objects.requireNonNull(list, "list");
        return add(new TrackedValue<>(this, () -> list, list::setAll,
                items -> Collections.unmodifiableList(new ArrayList<>(items)), List::equals, list));
    }

    /**
     * Tracks a value that is not a property, such as one of a control of
     * another library that is read and written with methods. What it is now is
     * the baseline. Values are compared as in {@link #track(Property)}, and
     * the reader has to return a new object for a value that has changed, not
     * the same one with other contents.
     *
     * @param reader       reads the value
     * @param writer       writes a value back on a reset
     * @param dependencies what reports a change of the value
     * @param <T>          the type of the value
     * @return the tracked value
     * @throws NullPointerException if an argument or a dependency is
     *                              {@code null}
     */
    public <T> TrackedValue<T> track(Supplier<T> reader, Consumer<? super T> writer, Observable... dependencies) {
        Objects.requireNonNull(reader, "reader");
        Objects.requireNonNull(writer, "writer");
        Observable[] observed = dependencies.clone();
        for (Observable dependency : observed) {
            Objects.requireNonNull(dependency, "dependency");
        }
        return add(new TrackedValue<>(this, reader, writer, UnaryOperator.identity(),
                RXChangeTracker::sameValue, observed));
    }

    /**
     * Stops tracking a value, such as one of a field that leaves the form.
     * The value itself stays as it is, and no longer counts as an edit.
     * Nothing happens if the tracker does not have it.
     *
     * @param value the tracked value
     */
    public void untrack(TrackedValue<?> value) {
        if (tracked.remove(value)) {
            value.stop();
            update();
        }
    }

    private <T> TrackedValue<T> add(TrackedValue<T> value) {
        tracked.add(value);
        return value;
    }

    private static boolean sameValue(Object first, Object second) {
        return Objects.equals(first, second) || isEmptyText(first) && isEmptyText(second);
    }

    private static boolean isEmptyText(Object value) {
        return value == null || "".equals(value);
    }

    // ==================== Dirty ====================

    /**
     * Whether any tracked value differs from its baseline. After a reset it
     * changes once, when all values are back.
     *
     * @return the read-only dirty property
     */
    public ReadOnlyBooleanProperty dirtyProperty() {
        return dirty;
    }

    /**
     * Returns whether any tracked value differs from its baseline.
     *
     * @return {@code true} if one does
     */
    public boolean isDirty() {
        return dirty.get();
    }

    private boolean anyDiffers() {
        for (TrackedValue<?> value : tracked) {
            if (value.differs()) {
                return true;
            }
        }
        return false;
    }

    private void update() {
        if (writing > 0) {
            return;
        }
        for (TrackedValue<?> value : List.copyOf(tracked)) {
            value.dirty.update();
        }
        dirty.update();
    }

    // ==================== Baseline ====================

    /**
     * Makes the values of this moment the baseline, for a record that has
     * just been loaded, or a save that has finished while nothing could be
     * edited. Snapshots taken before are out of date from now on.
     */
    public void accept() {
        accept(snapshot());
    }

    /**
     * Remembers the values of this moment, for a save that is about to be
     * sent.
     *
     * @return the snapshot
     */
    public Snapshot snapshot() {
        Snapshot snapshot = new Snapshot(this, ++snapshots);
        for (TrackedValue<?> value : tracked) {
            snapshot.values.put(value, value.copy());
        }
        return snapshot;
    }

    /**
     * Makes the values of a snapshot the baseline, for the save they were
     * sent with. Edits made since stay edits. Values tracked since keep their
     * baseline.
     *
     * @param snapshot the snapshot
     * @return {@code false} if the snapshot is out of date and nothing was
     *         changed: after {@link #accept()}, or after a later snapshot has
     *         been accepted
     * @throws NullPointerException     if {@code snapshot} is {@code null}
     * @throws IllegalArgumentException if the snapshot is of another tracker
     */
    public boolean accept(Snapshot snapshot) {
        if (snapshot.tracker != this) {
            throw new IllegalArgumentException("The snapshot is of another tracker");
        }
        if (snapshot.order < accepted) {
            return false;
        }
        accepted = snapshot.order;
        for (TrackedValue<?> value : tracked) {
            if (snapshot.values.containsKey(value)) {
                value.acceptValue(snapshot.values.get(value));
            }
        }
        update();
        return true;
    }

    /**
     * Brings all baselines back. Properties that are bound keep their values.
     *
     * <p>The values are written in the order they were tracked. When writing
     * one of them makes a listener change another, as a new country may clear
     * the city, the changed ones are written a second time.</p>
     */
    public void reset() {
        reset(List.copyOf(tracked));
    }

    private void reset(List<TrackedValue<?>> values) {
        writing++;
        try {
            for (int pass = 0; pass < 2; pass++) {
                for (TrackedValue<?> value : values) {
                    write(value);
                }
            }
        } finally {
            writing--;
            update();
        }
    }

    // Written when it is not the very baseline, which an empty string is not when the
    // baseline is null.
    private static <T> void write(TrackedValue<T> value) {
        if (!Objects.equals(value.reader.get(), value.baseline)) {
            value.writer.accept(value.baseline);
        }
    }

    // ==================== Disposal ====================

    /**
     * Stops tracking all values. They stay as they are, and the tracker is
     * not dirty any more.
     */
    public void dispose() {
        for (TrackedValue<?> value : tracked) {
            value.stop();
        }
        tracked.clear();
        update();
    }

    // ==================== Flag ====================

    /**
     * A read-only property that computes its value on each read and reports only changes.
     */
    private static final class Flag extends ReadOnlyBooleanPropertyBase {

        private final Object bean;
        private final BooleanSupplier source;
        private boolean reported;

        private Flag(Object bean, BooleanSupplier source) {
            this.bean = bean;
            this.source = source;
        }

        private void update() {
            boolean value = source.getAsBoolean();
            if (reported != value) {
                reported = value;
                fireValueChangedEvent();
            }
        }

        @Override
        public boolean get() {
            return source.getAsBoolean();
        }

        @Override
        public Object getBean() {
            return bean;
        }

        @Override
        public String getName() {
            return "dirty";
        }
    }
}
