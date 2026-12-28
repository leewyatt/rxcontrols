package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.Function;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXSpatialView page: the floor plan of a warehouse with a search that goes to a shelf, and a
 * factory floor whose machines report every two seconds while the user writes notes on their cards.
 */
public final class RXSpatialViewSamples {

    private static final double GAP = 12.0;
    private static final double HEIGHT = 380.0;

    private RXSpatialViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page, which the reports of the machines follow
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXSpatialView.description"),
                List.of(
                        SampleCard.canvas(example("RXSpatialView.warehouse.title"),
                                example("RXSpatialView.warehouse.hint"),
                                warehouse()),
                        SampleCard.canvas(example("RXSpatialView.factoryFloor.title"),
                                example("RXSpatialView.factoryFloor.hint"),
                                factoryFloor(life))),
                DataViewKit.STYLESHEET);
    }

    // Selected and in the middle, so that the eye finds it after the jump.
    private static <T> void goTo(RXSpatialView<T> view, int index) {
        view.getSelectionModel().clearAndSelect(index);
        view.scrollTo(index, RXScrollAlignment.CENTER);
    }

    private static <T> Label selected(RXSpatialView<T> view, Function<T, String> toText) {
        MultipleSelectionModel<T> selection = view.getSelectionModel();
        Label label = text("", "hint");
        label.textProperty().bind(Bindings.createStringBinding(() -> selection.getSelectedItem() == null
                ? ui("RXSpatialView.nothingSelected") : toText.apply(selection.getSelectedItem()),
                selection.selectedItemProperty()));
        return label;
    }

    // Without bounds, the world would stop at the edge of the items. The first of them is at zero.
    private static <T> Rectangle2D withMargin(List<T> items, Function<T, Rectangle2D> toBounds) {
        double right = items.stream().mapToDouble(item -> toBounds.apply(item).getMaxX()).max().orElse(0.0);
        double bottom = items.stream().mapToDouble(item -> toBounds.apply(item).getMaxY()).max().orElse(0.0);
        return new Rectangle2D(-24.0, -24.0, right + 48.0, bottom + 48.0);
    }

    private static Node page(RXSpatialView<?> view, Node... bar) {
        Label howToMove = text(ui("RXSpatialView.dragToMoveAround"), "hint");
        howToMove.setGraphic(icon("move-icon"));
        HBox top = new HBox(GAP, bar);
        top.getChildren().addAll(DataViewKit.spacer(), howToMove);
        top.setAlignment(Pos.CENTER_LEFT);
        view.setPrefSize(0.0, HEIGHT);
        view.setMinHeight(HEIGHT);
        return new VBox(GAP, top, view);
    }

    // ==================== Warehouse ====================

    private record Shelf(String code, int boxes, Rectangle2D bounds) {
    }

    private static Node warehouse() {
        Map<String, Shelf> shelves = new LinkedHashMap<>();
        // Two rows stand back to back with an aisle on either side, and every ten shelves there is a way across.
        for (int row = 0; row < 26; row++) {
            for (int column = 0; column < 400; column++) {
                String code = String.format(Locale.ROOT, "%c-%03d", 'A' + row, column + 1);
                shelves.put(code, new Shelf(code, (row * 37 + column * 53) % 97, new Rectangle2D(
                        column * 96.0 + column / 10 * 48.0, row * 62.0 + (row + 1) / 2 * 48.0, 90.0, 56.0)));
            }
        }
        ObservableList<Shelf> items = FXCollections.observableArrayList(shelves.values());
        RXSpatialView<Shelf> plan = new RXSpatialView<>(items);
        plan.setItemBoundsFactory(Shelf::bounds);
        plan.setWorldBounds(withMargin(items, Shelf::bounds));
        plan.setCellFactory(view -> new ShelfCell());

        RXSearchField<String> search = new RXSearchField<>();
        search.setPromptText(ui("RXSpatialView.searchAShelfEGK217"));
        search.setPrefWidth(240.0);
        search.setSuggestionFactory(query -> CompletableFuture.completedFuture(shelves.keySet().stream()
                .filter(code -> code.startsWith(query.strip().toUpperCase(Locale.ROOT))).limit(8).toList()));
        search.setOnSubmitted(event -> {
            Shelf shelf = shelves.get(event.getQuery().strip().toUpperCase(Locale.ROOT));
            if (shelf != null) {
                goTo(plan, items.indexOf(shelf));
            }
        });
        return page(plan, search, selected(plan, shelf -> shelf.code() + "  ·  " + boxes(shelf)));
    }

    private static String boxes(Shelf shelf) {
        return ui("RXSpatialView.boxes").formatted(shelf.boxes());
    }

    private static final class ShelfCell extends RXSpatialCell<Shelf> {

        private static final int LOW_STOCK = 10;
        private static final PseudoClass LOW = PseudoClass.getPseudoClass("low");
        private static final PseudoClass SOLD_OUT = PseudoClass.getPseudoClass("sold-out");

        private ShelfCell() {
            getStyleClass().add("shelf-cell");
            setAlignment(Pos.CENTER);
            setTextAlignment(TextAlignment.CENTER);
        }

        @Override
        protected void updateItem(Shelf shelf, boolean empty) {
            super.updateItem(shelf, empty);
            boolean filled = !empty && shelf != null;
            setText(filled ? shelf.code() + "\n" + boxes(shelf) : null);
            pseudoClassStateChanged(LOW, filled && shelf.boxes() > 0 && shelf.boxes() < LOW_STOCK);
            pseudoClassStateChanged(SOLD_OUT, filled && shelf.boxes() == 0);
        }
    }

    // ==================== Factory floor ====================

    private record Machine(int id, String name, int load, String note, Rectangle2D bounds) {

        boolean isOverloaded() {
            return load >= 90;
        }
    }

    private static Node factoryFloor(SampleLifecycle life) {
        Factory factory = new Factory();
        ObservableList<Machine> machines = FXCollections.observableArrayList(factory.report());
        RXSpatialView<Machine> floor = new RXSpatialView<>(machines);
        floor.setItemBoundsFactory(Machine::bounds);
        floor.setWorldBounds(withMargin(machines, Machine::bounds));
        // The reports are new objects. The number tells the cells and the selection what stays the same.
        floor.setItemKeyFactory(Machine::id);
        floor.setCellFactory(view -> new MachineCell((id, note) -> {
            factory.setNote(id, note);
            machines.set(id, factory.reportOf(id));
        }, id -> {
            factory.restart(id);
            machines.set(id, factory.reportOf(id));
        }));

        Timeline reports = new Timeline(new KeyFrame(Duration.seconds(2.0), event -> {
            factory.work();
            machines.setAll(factory.report());
        }));
        reports.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(reports);

        RXButton next = plain(ui("RXSpatialView.nextOverloaded"));
        next.setMinWidth(Region.USE_PREF_SIZE);
        next.setOnAction(event -> {
            int from = floor.getSelectionModel().getSelectedIndex() + 1;
            IntStream.range(0, machines.size()).map(i -> (from + i) % machines.size())
                    .filter(index -> machines.get(index).isOverloaded())
                    .findFirst().ifPresent(index -> goTo(floor, index));
        });
        return page(floor, next, selected(floor, machine -> machine.name() + "  ·  " + machine.load() + "%"));
    }

    /**
     * Stands in for the server of the factory: each report consists of new objects.
     */
    private static final class Factory {

        private static final int COLUMNS = 40;
        private static final int MACHINES = 600;

        private final Random random = new Random(7);
        private final List<String> kinds = List.of(ui("RXSpatialView.pump"), ui("RXSpatialView.press"),
                ui("RXSpatialView.oven"), ui("RXSpatialView.robotArm"));
        private final int[] loads = random.ints(MACHINES, 20, 98).toArray();
        private final String[] notes = new String[MACHINES];

        private Factory() {
            Arrays.fill(notes, "");
        }

        private void work() {
            for (int id = 0; id < MACHINES; id++) {
                loads[id] = Math.max(20, Math.min(98, loads[id] + random.nextInt(-6, 7)));
            }
        }

        private void setNote(int id, String note) {
            notes[id] = note;
        }

        private void restart(int id) {
            loads[id] = 0;
        }

        private List<Machine> report() {
            return IntStream.range(0, MACHINES).mapToObj(this::reportOf).toList();
        }

        private Machine reportOf(int id) {
            // Laid like bricks: every other row is shifted by half a step.
            int row = id / COLUMNS;
            Rectangle2D bounds = new Rectangle2D(id % COLUMNS * 236.0 + row % 2 * 118.0, row * 156.0, 200.0, 120.0);
            return new Machine(id, kinds.get(id % kinds.size()) + " " + (id + 1), loads[id], notes[id], bounds);
        }
    }

    private static final class MachineCell extends RXSpatialCell<Machine> {

        private static final PseudoClass OVERLOADED = PseudoClass.getPseudoClass("overloaded");

        private final BiConsumer<Integer, String> saver;
        private final Label name = text("", "name");
        private final Label load = text("", "value");
        private final TextField note = new TextField();
        private final VBox card;
        private int shownId = -1;
        private String shownNote = "";

        private MachineCell(BiConsumer<Integer, String> saver, IntConsumer restarter) {
            this.saver = saver;
            getStyleClass().add("machine-cell");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

            Region light = new Region();
            light.getStyleClass().add("light");
            RXSizing.lockToPrefSize(light);
            HBox top = new HBox(8.0, light, name, DataViewKit.spacer(), load);
            top.setAlignment(Pos.CENTER_LEFT);
            load.setMinWidth(Region.USE_PREF_SIZE);

            note.setPromptText(ui("RXSpatialView.note"));
            note.setOnAction(event -> saveNote());
            note.focusedProperty().addListener((obs, was, focused) -> {
                if (!focused) {
                    saveNote();
                    if (getItem() != null) {
                        showNote(getItem());
                    }
                }
            });

            RXButton restart = plain(ui("RXSpatialView.restart"));
            restart.setOnAction(event -> restarter.accept(getItem().id()));
            card = new VBox(8.0, top, note, restart);
        }

        private void saveNote() {
            if (getItem() != null && !note.getText().equals(shownNote)) {
                shownNote = note.getText();
                saver.accept(getItem().id(), shownNote);
            }
        }

        private void showNote(Machine machine) {
            shownNote = machine.note();
            note.setText(shownNote);
        }

        @Override
        protected void updateItem(Machine machine, boolean empty) {
            super.updateItem(machine, empty);
            if (empty || machine == null) {
                shownId = -1;
                setGraphic(null);
                return;
            }
            name.setText(machine.name());
            load.setText(machine.load() + "%");
            pseudoClassStateChanged(OVERLOADED, machine.isOverloaded());
            // A report does not touch the note the user is writing.
            if (machine.id() != shownId || !note.isFocused()) {
                shownId = machine.id();
                showNote(machine);
            }
            setGraphic(card);
        }
    }
}
