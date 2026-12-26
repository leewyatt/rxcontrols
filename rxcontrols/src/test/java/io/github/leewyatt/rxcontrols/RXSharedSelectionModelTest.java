package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Cell;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of a selection model that belongs to the application and is given to one
 * {@link RXListView}, {@link RXTileView} or {@link RXMasonryView} after the other.
 */
public class RXSharedSelectionModelTest {

    private enum Kind {
        LIST, TILE, MASONRY;

        private Control create(ObservableList<String> items, MultipleSelectionModel<String> model) {
            switch (this) {
                case LIST -> {
                    RXListView<String> view = new RXListView<>(items);
                    view.setSelectionModel(model);
                    return view;
                }
                case TILE -> {
                    RXTileView<String> view = new RXTileView<>(items);
                    view.setSelectionModel(model);
                    return view;
                }
                case MASONRY -> {
                    RXMasonryView<String> view = new RXMasonryView<>(items);
                    view.setSelectionModel(model);
                    return view;
                }
                default -> throw new AssertionError(this);
            }
        }

        @SuppressWarnings("unchecked")
        private void setModel(Control view, MultipleSelectionModel<String> model) {
            switch (this) {
                case LIST -> ((RXListView<String>) view).setSelectionModel(model);
                case TILE -> ((RXTileView<String>) view).setSelectionModel(model);
                case MASONRY -> ((RXMasonryView<String>) view).setSelectionModel(model);
                default -> throw new AssertionError(this);
            }
        }

        private int focusedIndex(Control view) {
            return switch (this) {
                case LIST -> ((RXListView<?>) view).getFocusedIndex();
                case TILE -> ((RXTileView<?>) view).getFocusedIndex();
                case MASONRY -> ((RXMasonryView<?>) view).getFocusedIndex();
            };
        }
    }

    private final ObservableList<String> items = FXCollections.observableArrayList("A", "B", "C", "D");
    private final ObjectProperty<ObservableList<String>> itemsProperty = new SimpleObjectProperty<>(items);

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static void layout(Control view) {
        if (view.getScene() == null) {
            new Scene(new StackPane(view), 600, 400);
        }
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
    }

    private static List<Object> marked(Control view) {
        layout(view);
        List<Object> marked = new ArrayList<>();
        for (Node node : view.lookupAll("*")) {
            if (node instanceof Cell<?> cell && cell.isVisible() && cell.isSelected()) {
                marked.add(cell.getItem());
            }
        }
        return marked;
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aModelThatLivesOnDoesNotKeepTheView(Kind kind) throws Exception {
        RXIndexedSelectionModel<String> model = onFx(() -> new RXIndexedSelectionModel<>(itemsProperty));
        WeakReference<Control> reference = onFx(() -> {
            Control view = kind.create(items, model);
            layout(view);
            model.select(2);
            assertEquals(List.of("C"), marked(view));
            return new WeakReference<>(view);
        });
        RXTreeViewTest.assertReleased(reference);
        assertEquals(List.of(2), model.getSelectedIndices());
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aViewFollowsOnlyItsCurrentModel(Kind kind) throws Exception {
        RXIndexedSelectionModel<String> first = onFx(() -> new RXIndexedSelectionModel<>(itemsProperty));
        RXIndexedSelectionModel<String> second = onFx(() -> new RXIndexedSelectionModel<>(itemsProperty));
        Control view = onFx(() -> {
            Control created = kind.create(items, first);
            layout(created);
            return created;
        });
        // The listeners stay as long as the view does.
        System.gc();
        runFx(() -> {
            first.select(1);
            assertEquals(List.of("B"), marked(view));
            assertEquals(1, kind.focusedIndex(view));
            kind.setModel(view, second);
            second.select(2);
            assertEquals(List.of("C"), marked(view));
            assertEquals(2, kind.focusedIndex(view));
        });
        System.gc();
        runFx(() -> {
            first.select(3);
            assertEquals(List.of("C"), marked(view));
            assertEquals(2, kind.focusedIndex(view));
            second.select(0);
            assertEquals(List.of("A"), marked(view));
            assertEquals(0, kind.focusedIndex(view));
        });
    }

    @Test
    void aListFollowsTheSelectionModeOfItsCurrentModel() throws Exception {
        PseudoClass multiple = PseudoClass.getPseudoClass("multiple");
        RXIndexedSelectionModel<String> first = onFx(() -> new RXIndexedSelectionModel<>(itemsProperty));
        RXIndexedSelectionModel<String> second = onFx(() -> new RXIndexedSelectionModel<>(itemsProperty));
        Control view = onFx(() -> {
            Control created = Kind.LIST.create(items, first);
            layout(created);
            return created;
        });
        System.gc();
        runFx(() -> {
            assertFalse(view.getPseudoClassStates().contains(multiple));
            first.setSelectionMode(SelectionMode.MULTIPLE);
            assertTrue(view.getPseudoClassStates().contains(multiple));
            Kind.LIST.setModel(view, second);
            assertFalse(view.getPseudoClassStates().contains(multiple));
            second.setSelectionMode(SelectionMode.MULTIPLE);
            assertTrue(view.getPseudoClassStates().contains(multiple));
        });
    }
}
