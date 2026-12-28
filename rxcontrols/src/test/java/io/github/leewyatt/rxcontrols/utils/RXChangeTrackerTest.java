package io.github.leewyatt.rxcontrols.utils;

import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.Snapshot;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.TrackedValue;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXChangeTracker} on plain properties and lists, without a JavaFX toolkit:
 * what counts as an edit, resets, and saves whose answer comes while the user goes on
 * editing, after another record was loaded, or out of order.
 */
public class RXChangeTrackerTest {

    private final RXChangeTracker changes = new RXChangeTracker();
    private final StringProperty name = new SimpleStringProperty("Lee");
    private final IntegerProperty age = new SimpleIntegerProperty(28);
    private final ObservableList<String> tags = FXCollections.observableArrayList("A", "B");

    // ==================== Edits ====================

    @Test
    public void aValueThatIsChangedBackIsNoEdit() {
        TrackedValue<String> trackedName = changes.track(name);
        TrackedValue<Number> trackedAge = changes.track(age);
        assertFalse(changes.isDirty());

        name.set("Lin");
        assertTrue(changes.isDirty());
        assertTrue(trackedName.isDirty());
        assertFalse(trackedAge.isDirty());
        assertEquals("Lee", trackedName.getBaseline());

        name.set("Lee");
        assertFalse(changes.isDirty());
        assertFalse(trackedName.isDirty());

        age.set(29);
        assertTrue(changes.isDirty());
        changes.reset();
        assertEquals(28, age.get());
        assertFalse(changes.isDirty());
    }

    @Test
    public void anEmptiedTextIsTheSameAsNone() {
        name.set(null);
        changes.track(name);
        name.set("x");
        assertTrue(changes.isDirty());
        name.set("");
        assertFalse(changes.isDirty());

        changes.reset();
        assertNull(name.get(), "a reset brings the very value back");

        StringProperty strict = new SimpleStringProperty(null);
        TrackedValue<String> tracked = changes.track(strict, (first, second) -> first == second);
        strict.set("");
        assertTrue(tracked.isDirty());
    }

    @Test
    public void aComparisonOfItsOwn() {
        changes.track(name, (first, second) -> first.trim().equalsIgnoreCase(second.trim()));
        name.set(" LEE ");
        assertFalse(changes.isDirty());
        name.set("Lin");
        assertTrue(changes.isDirty());
    }

    @Test
    public void listsAreComparedItemByItem() {
        TrackedValue<List<String>> tracked = changes.trackList(tags);
        tags.add("C");
        assertTrue(changes.isDirty());
        tags.remove("C");
        assertFalse(changes.isDirty());
        tags.setAll("B", "A");
        assertTrue(changes.isDirty(), "another order");
        assertEquals(List.of("A", "B"), tracked.getBaseline());
        assertThrows(UnsupportedOperationException.class, () -> tracked.getBaseline().clear());

        changes.reset();
        assertEquals(List.of("A", "B"), tags);
        assertFalse(changes.isDirty());

        tags.add(null);
        changes.accept();
        assertFalse(changes.isDirty());
        tags.clear();
        changes.reset();
        assertEquals(3, tags.size());
    }

    @Test
    public void aValueWithoutAProperty() {
        AtomicReference<String> held = new AtomicReference<>("one");
        // Reports changes, but its own value is never read by the reader.
        IntegerProperty version = new SimpleIntegerProperty();
        TrackedValue<String> tracked = changes.track(held::get, held::set, version);
        List<Boolean> seen = new ArrayList<>();
        tracked.dirtyProperty().addListener((observable, oldValue, newValue) -> seen.add(newValue));

        for (String value : List.of("two", "one", "three")) {
            held.set(value);
            version.set(version.get() + 1);
        }
        assertEquals(List.of(true, false, true), seen);

        tracked.reset();
        assertEquals("one", held.get());
        assertEquals(List.of(true, false, true, false), seen);
    }

    @Test
    public void aDependencyThatIsNeverReadGoesOnReporting() {
        AtomicReference<String> held = new AtomicReference<>("one");
        ObjectProperty<Object> signal = new SimpleObjectProperty<>();
        changes.track(held::get, held::set, signal);
        List<Boolean> seen = new ArrayList<>();
        changes.dirtyProperty().addListener((observable, oldValue, newValue) -> seen.add(newValue));

        held.set("two");
        signal.set(new Object());
        held.set("one");
        signal.set(new Object());

        assertEquals(List.of(true, false), seen);
    }

    // ==================== Notifications ====================

    @Test
    public void onlyChangesAreReported() {
        changes.track(name);
        changes.track(age);
        List<Boolean> seen = new ArrayList<>();
        changes.dirtyProperty().addListener((observable, oldValue, newValue) -> seen.add(newValue));
        BooleanProperty saveDisabled = new SimpleBooleanProperty();
        saveDisabled.bind(changes.dirtyProperty().not());
        assertTrue(saveDisabled.get());

        name.set("L");
        name.set("Li");
        age.set(30);
        assertEquals(List.of(true), seen);
        assertFalse(saveDisabled.get());

        changes.reset();
        assertEquals(List.of(true, false), seen);
        assertTrue(saveDisabled.get());
    }

    @Test
    public void aListenerThatRunsFirstReadsTheCurrentAnswer() {
        List<Boolean> seen = new ArrayList<>();
        name.addListener(observable -> seen.add(changes.isDirty()));
        TrackedValue<String> tracked = changes.track(name);
        name.addListener((observable, oldValue, newValue) -> seen.add(tracked.isDirty()));

        name.set("Lin");
        assertEquals(List.of(true, true), seen);
    }

    // ==================== Resets ====================

    @Test
    public void aResetBringsBackValuesThatDependOnEachOther() {
        for (boolean cityFirst : new boolean[] {true, false}) {
            StringProperty country = new SimpleStringProperty("France");
            StringProperty city = new SimpleStringProperty("Paris");
            country.addListener(observable -> city.set(null));
            RXChangeTracker address = new RXChangeTracker();
            address.track(cityFirst ? city : country);
            address.track(cityFirst ? country : city);

            country.set("Italy");
            city.set("Rome");
            address.reset();

            assertEquals("France", country.get());
            assertEquals("Paris", city.get(), "city first: " + cityFirst);
            assertFalse(address.isDirty());
        }
    }

    @Test
    public void aResetBringsBackAChainOfDependentValues() {
        StringProperty country = new SimpleStringProperty("US");
        StringProperty state = new SimpleStringProperty("Ohio");
        StringProperty city = new SimpleStringProperty("Dayton");
        country.addListener(observable -> state.set(null));
        state.addListener(observable -> city.set(null));
        // The order on the screen, and the worst one: each value comes before the one that clears it.
        changes.track(city);
        changes.track(state);
        changes.track(country);
        country.set("CA");
        state.set("Quebec");
        city.set("Laval");

        changes.reset();
        assertEquals("US", country.get());
        assertEquals("Ohio", state.get());
        assertEquals("Dayton", city.get());
        assertFalse(changes.isDirty());
    }

    @Test
    public void aValueThatNeverComesBackEndsTheReset() {
        TrackedValue<String> tracked = changes.track(name);
        name.addListener((observable, oldValue, newValue) -> name.set(newValue.toUpperCase(Locale.ROOT)));
        name.set("Lin");
        changes.reset();
        assertEquals("LEE", name.get());
        assertTrue(tracked.isDirty());
    }

    @Test
    public void amountsAreComparedByTheirNumber() {
        ObjectProperty<BigDecimal> amount = new SimpleObjectProperty<>(new BigDecimal("12.5000"));
        changes.track(amount);
        amount.set(new BigDecimal("13"));
        assertTrue(changes.isDirty());
        amount.set(new BigDecimal("12.50"));
        assertFalse(changes.isDirty());
        amount.set(null);
        assertTrue(changes.isDirty());
    }

    @Test
    public void aResetReportsOnceWhenAllValuesAreBack() {
        StringProperty country = new SimpleStringProperty("France");
        StringProperty city = new SimpleStringProperty("Paris");
        changes.track(city);
        changes.track(country);
        // Runs after the tracker has heard of the country.
        country.addListener(observable -> city.set(null));
        country.set("Italy");
        List<Boolean> seen = new ArrayList<>();
        changes.dirtyProperty().addListener((observable, oldValue, newValue) -> seen.add(newValue));

        changes.reset();
        assertEquals("Paris", city.get());
        assertEquals(List.of(false), seen);
    }

    @Test
    public void aBoundPropertyKeepsItsValue() {
        changes.track(name);
        changes.track(age);
        name.bind(new SimpleStringProperty("Bound"));
        age.set(1);

        changes.reset();
        assertEquals("Bound", name.get());
        assertEquals(28, age.get());
        assertTrue(changes.isDirty());
    }

    @Test
    public void oneValueIsReset() {
        TrackedValue<String> tracked = changes.track(name);
        changes.track(age);
        name.set("Lin");
        age.set(30);
        tracked.reset();
        assertEquals("Lee", name.get());
        assertEquals(30, age.get());
        assertTrue(changes.isDirty());
    }

    // ==================== Saves ====================

    @Test
    public void anEditDuringASaveStaysAnEdit() {
        TrackedValue<String> trackedName = changes.track(name);
        TrackedValue<Number> trackedAge = changes.track(age);
        name.set("Lin");
        age.set(29);
        Snapshot sent = changes.snapshot();
        age.set(30);

        assertTrue(changes.accept(sent));
        assertFalse(trackedName.isDirty());
        assertTrue(trackedAge.isDirty());
        assertEquals(29, trackedAge.getBaseline());

        changes.reset();
        assertEquals("Lin", name.get());
        assertEquals(29, age.get());
    }

    @Test
    public void whatTheServerStoredIsAdopted() {
        TrackedValue<String> tracked = changes.track(name);
        name.set("Lin");
        changes.accept(changes.snapshot());
        tracked.adopt("LIN");
        assertEquals("LIN", name.get());
        assertFalse(changes.isDirty());

        name.set("Lina");
        Snapshot sent = changes.snapshot();
        name.set("Linda");
        changes.accept(sent);
        tracked.adopt("LINA");
        assertEquals("Linda", name.get(), "the edit is kept");
        assertEquals("LINA", tracked.getBaseline());
        assertTrue(changes.isDirty());
    }

    @Test
    public void anAdoptedListIsCopied() {
        TrackedValue<List<String>> tracked = changes.trackList(tags);
        List<String> stored = new ArrayList<>(List.of("X"));
        tracked.adopt(stored);
        assertEquals(List.of("X"), tags);
        stored.add("Y");
        assertEquals(List.of("X"), tracked.getBaseline());
        assertFalse(changes.isDirty());
    }

    @Test
    public void anAnswerForAnotherRecordChangesNothing() {
        changes.track(name);
        changes.trackList(tags);
        name.set("Lin");
        tags.add("C");
        Snapshot sent = changes.snapshot();

        name.set("Smith");
        tags.setAll("X");
        changes.accept();
        assertFalse(changes.isDirty());

        assertFalse(changes.accept(sent));
        assertFalse(changes.isDirty());
        changes.reset();
        assertEquals("Smith", name.get());
        assertEquals(List.of("X"), tags);
    }

    @Test
    public void answersOutOfOrder() {
        changes.track(name);
        name.set("first");
        Snapshot first = changes.snapshot();
        name.set("second");
        Snapshot second = changes.snapshot();

        assertTrue(changes.accept(second));
        assertFalse(changes.accept(first));
        assertFalse(changes.isDirty());

        name.set("third");
        Snapshot third = changes.snapshot();
        name.set("fourth");
        Snapshot fourth = changes.snapshot();
        assertTrue(changes.accept(third));
        assertTrue(changes.isDirty());
        assertTrue(changes.accept(fourth));
        assertFalse(changes.isDirty());
    }

    @Test
    public void aResetDoesNotOutdateASave() {
        TrackedValue<String> tracked = changes.track(name);
        name.set("Lin");
        Snapshot sent = changes.snapshot();
        changes.reset();
        assertEquals("Lee", name.get());

        assertTrue(changes.accept(sent));
        assertEquals("Lin", tracked.getBaseline());
        assertTrue(changes.isDirty(), "the server has Lin, the form Lee");
    }

    @Test
    public void aSnapshotOfAnotherTracker() {
        Snapshot other = new RXChangeTracker().snapshot();
        assertThrows(IllegalArgumentException.class, () -> changes.accept(other));
        assertThrows(NullPointerException.class, () -> changes.accept(null));
    }

    // ==================== Fields That Come and Go ====================

    @Test
    public void aValueThatIsNoLongerTrackedCountsNoMore() {
        changes.track(name);
        StringProperty company = new SimpleStringProperty("");
        TrackedValue<String> tracked = changes.track(company);
        company.set("Acme");
        Snapshot sent = changes.snapshot();
        assertTrue(changes.isDirty());

        changes.untrack(tracked);
        assertFalse(changes.isDirty());
        company.set("Other");
        assertFalse(changes.isDirty());

        assertTrue(changes.accept(sent));
        changes.reset();
        assertEquals("Other", company.get());

        changes.untrack(tracked);
        assertFalse(changes.isDirty());
    }

    @Test
    public void aValueTrackedAfterASnapshotKeepsItsBaseline() {
        changes.track(name);
        Snapshot sent = changes.snapshot();
        TrackedValue<Number> tracked = changes.track(age);
        age.set(30);
        assertTrue(changes.accept(sent));
        assertEquals(28, tracked.getBaseline());
        assertTrue(changes.isDirty());
    }

    @Test
    public void disposeStopsTracking() {
        TrackedValue<String> tracked = changes.track(name);
        name.set("Lin");
        List<Boolean> seen = new ArrayList<>();
        changes.dirtyProperty().addListener((observable, oldValue, newValue) -> seen.add(newValue));

        changes.dispose();
        assertFalse(changes.isDirty());
        assertEquals("Lin", name.get());
        assertEquals(List.of(false), seen);
        List<Boolean> later = new ArrayList<>();
        tracked.dirtyProperty().addListener((observable, oldValue, newValue) -> later.add(newValue));
        name.set("Lee");
        assertEquals(List.of(false), seen);
        assertEquals(List.of(), later);
    }

    @Test
    public void nullArguments() {
        assertThrows(NullPointerException.class, () -> changes.track((Property<String>) null));
        assertThrows(NullPointerException.class,
                () -> changes.track(name, (BiPredicate<String, String>) null));
        assertThrows(NullPointerException.class, () -> changes.track(name, (TextField) null));
        assertThrows(NullPointerException.class, () -> changes.trackList(null));
        assertThrows(NullPointerException.class, () -> changes.track(null, value -> { }, name));
        assertThrows(NullPointerException.class, () -> changes.track(name::get, null, name));
        assertThrows(NullPointerException.class, () -> changes.track(name::get, name::set, name, null));
        assertFalse(changes.isDirty());
    }
}
