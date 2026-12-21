package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.beans.Observable;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code RXStreams.snapshots}: the contents of an observable list after each change.
 */
class RXStreamsListSnapshotsTest extends RXStreamsTestBase {

    private final ObservableList<String> list = FXCollections.observableArrayList("b", "a");
    private final Recorder<List<String>> recorder = new Recorder<>();

    @Test
    void everyKindOfChangeEmitsTheNewContents() {
        onFx(() -> {
            RXStreams.<String>snapshots(list).subscribe(recorder::onNext);
            list.add("c");
            list.remove("a");
            list.set(0, "x");
            FXCollections.sort(list);
            list.setAll("p", "q");
            list.clear();
        });

        assertEquals(List.of(
                List.of("b", "a", "c"),
                List.of("b", "c"),
                List.of("x", "c"),
                List.of("c", "x"),
                List.of("p", "q"),
                List.of()), recorder.values);
    }

    @Test
    void aNotificationWithSeveralChangesEmitsOnce() {
        List<Integer> changesPerNotification = new ArrayList<>();
        onFx(() -> {
            list.setAll("a", "b", "c");
            list.addListener((ListChangeListener<String>) change -> {
                int count = 0;
                while (change.next()) {
                    count++;
                }
                changesPerNotification.add(count);
            });
            RXStreams.<String>snapshots(list).subscribe(recorder::onNext);
            list.removeAll("a", "c");
        });

        assertEquals(List.of(2), changesPerNotification);
        assertEquals(List.of(List.of("b")), recorder.values);
    }

    @Test
    void aSnapshotIsUnmodifiableAndDoesNotFollowTheList() {
        onFx(() -> {
            RXStreams.<String>snapshots(list).subscribe(recorder::onNext);
            list.add("c");
            list.clear();
        });

        List<String> first = recorder.values.get(0);
        assertEquals(List.of("b", "a", "c"), first);
        assertThrows(UnsupportedOperationException.class, () -> first.add("d"));
    }

    @Test
    void nullElementsAreAllowed() {
        onFx(() -> {
            list.setAll("a", null);
            RXStreams.<String>snapshots(list, true).subscribe(recorder::onNext);
            list.add(null);
        });

        assertEquals(List.of(Arrays.asList("a", null), Arrays.asList("a", null, null)), recorder.values);
    }

    @Test
    void theCurrentContentsAreEmittedOnlyOnRequest() {
        Recorder<List<String>> withCurrent = new Recorder<>();
        onFx(() -> {
            RXStreams.<String>snapshots(list).subscribe(recorder::onNext);
            RXStreams.<String>snapshots(list, true).subscribe(withCurrent::onNext);
        });

        assertTrue(recorder.values.isEmpty());
        assertEquals(List.of(List.of("b", "a")), withCurrent.values);
    }

    @Test
    void anUpdateReportedThroughAnExtractorEmitsASnapshotOfTheSameElements() {
        StringProperty element = new SimpleStringProperty("before");
        ObservableList<StringProperty> properties =
                FXCollections.observableArrayList(item -> new Observable[] {item});
        Recorder<List<StringProperty>> snapshots = new Recorder<>();
        onFx(() -> {
            properties.add(element);
            RXStreams.<StringProperty>snapshots(properties).subscribe(snapshots::onNext);
            element.set("after");
        });

        assertEquals(1, snapshots.values.size());
        // A shallow copy: the snapshot holds the element itself, not a copy of it.
        assertSame(element, snapshots.values.get(0).get(0));
    }

    @Test
    void subscriptionsAreIndependent() {
        Recorder<List<String>> other = new Recorder<>();
        onFx(() -> {
            RXObservableStream<List<String>> stream = RXStreams.snapshots(list);
            RXSubscription first = stream.subscribe(recorder::onNext);
            stream.subscribe(other::onNext);
            list.add("c");
            first.unsubscribe();
            list.add("d");
        });

        assertEquals(1, recorder.values.size());
        assertEquals(2, other.values.size());
    }

    @Test
    void unsubscribeRemovesTheListenerItAdded() {
        List<Object> added = new ArrayList<>();
        List<Object> removed = new ArrayList<>();
        ObservableList<String> tracked = trackListeners(list, added, removed);
        onFx(() -> {
            RXSubscription subscription = RXStreams.snapshots(tracked).subscribe(recorder::onNext);
            assertEquals(1, added.size());
            assertTrue(removed.isEmpty());
            subscription.unsubscribe();
        });

        assertEquals(added, removed);
    }

    /**
     * Wraps a list so that the listeners passed to {@code addListener} and {@code removeListener} are recorded.
     * The methods are final in the list base classes, hence a proxy.
     */
    @SuppressWarnings("unchecked")
    private static ObservableList<String> trackListeners(ObservableList<String> target, List<Object> added,
                                                         List<Object> removed) {
        return (ObservableList<String>) Proxy.newProxyInstance(
                RXStreamsListSnapshotsTest.class.getClassLoader(),
                new Class<?>[] {ObservableList.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("addListener")) {
                        added.add(args[0]);
                    } else if (method.getName().equals("removeListener")) {
                        removed.add(args[0]);
                    }
                    return method.invoke(target, args);
                });
    }

    @Test
    void aChangeMadeOffTheFxThreadIsReportedAndNotEmitted() {
        List<Throwable> uncaught = new ArrayList<>();
        onFx(() -> RXStreams.<String>snapshots(list).subscribe(recorder::onNext));

        runInBackground(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            list.add("c");
        });
        flushFx();

        assertTrue(recorder.values.isEmpty());
        assertEquals(1, uncaught.size());
        assertInstanceOf(IllegalStateException.class, uncaught.get(0));
    }

    @Test
    void aNullListIsRejected() {
        assertThrows(NullPointerException.class, () -> RXStreams.snapshots(null));
    }

    @Test
    void subscribingOffTheFxThreadIsRejected() {
        assertThrows(IllegalStateException.class, () -> RXStreams.<String>snapshots(list).subscribe(recorder::onNext));
    }
}
