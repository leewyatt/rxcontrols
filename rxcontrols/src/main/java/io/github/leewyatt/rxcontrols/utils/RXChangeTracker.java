package io.github.leewyatt.rxcontrols.utils;

import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.Property;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanPropertyBase;
import javafx.beans.value.ObservableValue;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.event.WeakEventHandler;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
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
 * changes.track(country);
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
 * baseline. Call it after the form has been filled with another record, and
 * {@link #reset()} before: a text that is still being typed would stay in its
 * input if the values are the same.</p>
 *
 * <p><b>Saving.</b> While a save runs, the user may go on editing. Take a
 * {@link #snapshot()} of what is sent, and {@linkplain #accept(Snapshot)
 * accept it} when the save has succeeded: what was sent becomes the baseline,
 * and an edit made since then stays an edit.</p>
 *
 * <pre>{@code
 * RXChangeTracker.Snapshot sent = changes.snapshot();
 * service.save(record).thenAcceptAsync(stored -> {
 *     if (changes.accept(sent)) {
 *         trackedName.adopt(stored.name());
 *     }
 * }, Platform::runLater);
 * }</pre>
 *
 * <p>If another record has been loaded in the meantime, or a later save has
 * been accepted, the snapshot is out of date and accepting it does nothing.
 * The rest of the answer belongs to the values before, too, so leave it
 * out.</p>
 *
 * <p><b>Inputs that commit.</b> A spinner, a date picker or an editable combo
 * box takes over what is typed only on Enter or when it loses the focus. Its
 * value property does not tell about the typing before that, and a save button
 * that waits for an edit would stay disabled. Track the control itself, and a
 * number field of this library with its value and the field: the text counts as
 * an edit while it is typed, and a reset takes it back. A text the input
 * cannot take over stays an edit, also when it has been accepted. So does one
 * in a date picker of JavaFX 17, which takes a typed date over on Enter
 * only. A number spinner of this library keeps its text to itself: track its
 * value, which counts as an edit once it has been taken over.</p>
 *
 * <p>A save that starts from the keyboard finds the focus still in the field
 * and the old value in it. Move the focus to the button before reading the
 * values, or call {@code commitValue()} of the field.</p>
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
        private final InputText text;
        private final Observable[] dependencies;
        private final InvalidationListener listener = this::changed;
        private final Flag dirty = new Flag(this, this::differs);
        private T baseline;

        private TrackedValue(RXChangeTracker tracker, Supplier<? extends T> reader, Consumer<? super T> writer,
                             UnaryOperator<T> copier, BiPredicate<? super T, ? super T> same,
                             InputText text, Observable... dependencies) {
            this.tracker = tracker;
            this.reader = reader;
            this.writer = writer;
            this.copier = copier;
            this.same = same;
            this.text = text;
            this.dependencies = dependencies;
            this.baseline = copy();
            for (Observable dependency : dependencies) {
                dependency.addListener(listener);
            }
        }

        /**
         * Whether the value differs from its baseline, or a text is being
         * typed that the tracked input has not taken over yet.
         *
         * @return the read-only dirty property
         */
        public ReadOnlyBooleanProperty dirtyProperty() {
            return dirty;
        }

        /**
         * Returns whether the value differs from its baseline or is being typed.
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
         * first: what was sent is then no longer an edit. When that returns
         * {@code false}, the answer is late and must not be adopted: it
         * belongs to another record or an earlier save.
         *
         * @param value the new baseline
         */
        public void adopt(T value) {
            boolean edited = differs();
            baseline = copier.apply(value);
            // Without another value to show, the text stays: it may be half typed.
            if (edited || Objects.equals(reader.get(), baseline)) {
                tracker.update();
            } else {
                reset();
            }
        }

        private boolean differs() {
            return !same.test(reader.get(), baseline) || text.typed().getAsBoolean();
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
     * has an empty string where a record may have had {@code null}. A
     * {@link BigDecimal} is compared by its number, without regard to trailing
     * zeros, and so are two numbers of different classes; other values are
     * compared with {@code equals}. A reset skips the property while it is
     * bound.
     *
     * <p>Only another object counts as an edit, not one with other contents:
     * track a list with {@link #trackList(ObservableList) trackList}, also when
     * it is in a list property. A spinner, a combo box and a date picker are
     * better tracked themselves.</p>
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
        }, UnaryOperator.identity(), same, InputText.NONE, property));
    }

    /**
     * Tracks the value of a spinner, and the text that is typed into it before
     * the spinner takes it over. The value now is the baseline.
     *
     * @param spinner the spinner
     * @param <T>     the type of the value
     * @return the tracked value
     * @throws NullPointerException if {@code spinner} is {@code null}
     */
    public <T> TrackedValue<T> track(Spinner<T> spinner) {
        TakenText taken = new TakenText(spinner);
        return trackInput(spinner.valueProperty(), value -> {
            SpinnerValueFactory<T> factory = spinner.getValueFactory();
            if (factory != null && !factory.valueProperty().isBound()) {
                factory.setValue(value);
            }
        }, spinner.getEditor(), () -> true,
                () -> spinner.isEditable() && !taken.get(), value -> {
            SpinnerValueFactory<T> factory = spinner.getValueFactory();
            return textOf(value, factory == null ? null : factory.getConverter());
        }, taken, spinner.valueProperty(), spinner.getEditor().textProperty(), spinner.editableProperty());
    }

    private static <T> boolean showsValue(Spinner<T> spinner) {
        SpinnerValueFactory<T> factory = spinner.getValueFactory();
        StringConverter<T> converter = factory == null ? null : factory.getConverter();
        if (converter == null) {
            return false;
        }
        try {
            return sameValue(converter.fromString(spinner.getEditor().getText()), spinner.getValue());
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * Tracks the value of a combo box, and the text that is typed into an
     * editable one before the combo box takes it over. The value now is the
     * baseline.
     *
     * @param comboBox the combo box
     * @param <T>      the type of the value
     * @return the tracked value
     * @throws NullPointerException if {@code comboBox} is {@code null}
     */
    public <T> TrackedValue<T> track(ComboBox<T> comboBox) {
        return trackInput(comboBox.valueProperty(), value -> {
            if (!comboBox.valueProperty().isBound()) {
                comboBox.setValue(value);
            }
        }, comboBox.getEditor(), () -> comboBox.getSkin() != null, comboBox::isEditable,
                value -> value == null ? "" : textOf(value, comboBox.getConverter()),
                comboBox.valueProperty(), comboBox.getEditor().textProperty(), comboBox.editableProperty());
    }

    /**
     * Tracks the value of a date picker, and the text that is typed into it
     * before the date picker takes it over. The value now is the baseline.
     *
     * @param datePicker the date picker
     * @return the tracked value
     * @throws NullPointerException if {@code datePicker} is {@code null}
     */
    public TrackedValue<LocalDate> track(DatePicker datePicker) {
        return trackInput(datePicker.valueProperty(), value -> {
            if (!datePicker.valueProperty().isBound()) {
                datePicker.setValue(value);
            }
        }, datePicker.getEditor(), () -> datePicker.getSkin() != null, () -> true,
                value -> value == null ? "" : textOf(value, datePicker.getConverter()),
                datePicker.valueProperty(), datePicker.getEditor().textProperty());
    }

    /**
     * Tracks a value that a field takes from its text with a text formatter, and
     * the text that is typed before the field takes it over. The number fields
     * of this library are such fields:
     *
     * <pre>{@code
     * changes.track(age.valueProperty(), age);
     * }</pre>
     *
     * <p>For a field with a formatter of its own, pass the value property of the
     * formatter. The value now is the baseline.</p>
     *
     * @param value the value property
     * @param field the field that shows the value
     * @param <T>   the type of the value
     * @return the tracked value
     * @throws NullPointerException if an argument is {@code null}
     */
    public <T> TrackedValue<T> track(Property<T> value, TextField field) {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(field, "field");
        return trackInput(value, baseline -> {
            if (!value.isBound()) {
                value.setValue(baseline);
            }
        }, field, () -> converterOf(field) != null, () -> true, current -> textOf(current, converterOf(field)),
                value, field.textProperty());
    }

    @SuppressWarnings("unchecked")
    private static <T> StringConverter<T> converterOf(TextField field) {
        TextFormatter<T> formatter = (TextFormatter<T>) field.getTextFormatter();
        return formatter == null ? null : formatter.getValueConverter();
    }

    // The skins of a combo box and a date picker write the text of the value into the
    // editor, so before there is a skin the text says nothing. A combo box that is not
    // editable shows its value in place of the text.
    private <T> TrackedValue<T> trackInput(ObservableValue<T> value, Consumer<T> writer, TextField editor,
                                           BooleanSupplier hasText, BooleanSupplier typed,
                                           Function<T, String> text, Observable... dependencies) {
        BooleanSupplier stale = () -> hasText.getAsBoolean()
                && !Objects.requireNonNullElse(editor.getText(), "").equals(text.apply(value.getValue()));
        return add(new TrackedValue<>(this, value::getValue, baseline -> {
            writer.accept(baseline);
            if (stale.getAsBoolean()) {
                editor.setText(text.apply(value.getValue()));
            }
        }, UnaryOperator.identity(), RXChangeTracker::sameValue,
                new InputText(() -> stale.getAsBoolean() && typed.getAsBoolean(), stale), dependencies));
    }

    private static <T> String textOf(T value, StringConverter<T> converter) {
        return Objects.requireNonNullElse(
                converter == null ? Objects.toString(value, "") : converter.toString(value), "");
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
                items -> Collections.unmodifiableList(new ArrayList<>(items)), List::equals, InputText.NONE, list));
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
                RXChangeTracker::sameValue, InputText.NONE, observed));
    }

    /**
     * Stops tracking a value, such as one of a field that leaves the form.
     * The value itself stays as it is, and no longer counts as an edit.
     * Nothing happens if the tracker does not have it.
     *
     * <p>Tracking it again starts with a new baseline, so an edit made before
     * is no edit any more. Keep tracking a field that may come back.</p>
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
        // A text may have been typed into the input before.
        if (value.differs()) {
            update();
        }
        return value;
    }

    private static boolean sameValue(Object first, Object second) {
        if (Objects.equals(first, second)) {
            return true;
        }
        if (first instanceof Number number && second instanceof Number other) {
            // A double cannot tell long integers apart that differ in their last digits.
            BigDecimal decimal = decimalOf(number);
            BigDecimal otherDecimal = decimalOf(other);
            if (decimal != null && otherDecimal != null) {
                return decimal.compareTo(otherDecimal) == 0;
            }
            // A converter may read 12.0 as a Double and "12" as a Long.
            return number.getClass() != other.getClass() && number.doubleValue() == other.doubleValue();
        }
        return isEmptyText(first) && isEmptyText(second);
    }

    // The exact value of an integer or a decimal number, or null for any other number.
    private static BigDecimal decimalOf(Number number) {
        if (number instanceof BigDecimal decimal) {
            return decimal;
        }
        if (number instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        return number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte
                ? BigDecimal.valueOf(number.longValue()) : null;
    }

    private static boolean isEmptyText(Object value) {
        return value == null || "".equals(value);
    }

    // ==================== Dirty ====================

    /**
     * Whether any tracked value {@linkplain TrackedValue#dirtyProperty() is
     * edited}. After a reset it changes once, when all values are back.
     *
     * @return the read-only dirty property
     */
    public ReadOnlyBooleanProperty dirtyProperty() {
        return dirty;
    }

    /**
     * Returns whether any tracked value is edited.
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
     * the city, the changed ones are written again.</p>
     */
    public void reset() {
        reset(List.copyOf(tracked));
    }

    private void reset(List<TrackedValue<?>> values) {
        writing++;
        try {
            // Each pass settles at least the value the others depend on. A value that
            // never becomes its baseline, such as one a listener corrects, ends the
            // loop with the last pass.
            boolean written = true;
            for (int pass = 0; written && pass <= values.size(); pass++) {
                written = false;
                for (TrackedValue<?> value : values) {
                    written |= write(value);
                }
            }
        } finally {
            writing--;
            update();
        }
    }

    // Written when it is not the very baseline, which an empty string is not when the
    // baseline is null.
    private static <T> boolean write(TrackedValue<T> value) {
        if (Objects.equals(value.reader.get(), value.baseline) && !value.text.stale().getAsBoolean()) {
            return false;
        }
        value.writer.accept(value.baseline);
        return true;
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

    // ==================== Input Text ====================

    /**
     * What the text of an input that commits says beside its value.
     *
     * @param typed whether it is an edit that is not in the value yet
     * @param stale whether it is not the text of the value, so that a reset writes it again
     */
    private record InputText(BooleanSupplier typed, BooleanSupplier stale) {

        private static final InputText NONE = new InputText(() -> false, () -> false);
    }

    /**
     * Whether a spinner has taken over the text it shows. It does so on Enter and when
     * the focus leaves, and when the value stays the same it keeps the text, as 12.50 for
     * 12.5. Any other text that reads as the value may be half typed, as 10. for 10.5.
     */
    private static final class TakenText extends BooleanBinding {

        private final Spinner<?> spinner;
        private final EventHandler<ActionEvent> enterHandler = event -> take();
        private String text;

        private TakenText(Spinner<?> spinner) {
            this.spinner = spinner;
            spinner.getEditor().addEventHandler(ActionEvent.ACTION, new WeakEventHandler<>(enterHandler));
            bind(spinner.focusedProperty(), spinner.getEditor().textProperty(), spinner.valueProperty());
        }

        private void take() {
            text = spinner.getEditor().getText();
            invalidate();
        }

        @Override
        protected boolean computeValue() {
            String current = spinner.getEditor().getText();
            if (!spinner.isFocused()) {
                text = current;
            } else if (!Objects.equals(text, current)) {
                text = null;
            }
            return text != null && showsValue(spinner);
        }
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
