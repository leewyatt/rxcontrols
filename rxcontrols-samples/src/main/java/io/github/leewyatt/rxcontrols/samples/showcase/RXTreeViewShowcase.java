package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.RXTreeView.LoadRequest;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import io.github.leewyatt.rxcontrols.event.RXTreeViewMoveEvent;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXTreeView}: a category tree to edit, the same tree loaded page by page,
 * and one with {@value #MANY_ROWS} rows. Categories are dragged, or moved with
 * {@code Alt+Shift} and the arrow keys; a rule limits the depth, each move can wait for a
 * confirmation, and the last one can be undone. The panel covers filtering, loading and failing
 * with the graphic and the texts for it, selection, scrolling, the animation of the branches and
 * the cells.
 */
public class RXTreeViewShowcase extends RXShowcaseApplication {

    private static final int MANY_ROWS = 50_000;
    private static final int PAGE_SIZE = 25;
    private static final int REMOTE_CHILDREN = 60;
    private static final int MAX_LEVELS = 3;

    private enum Source {
        LOCAL("Categories"), REMOTE("Loaded in pages"), LARGE("50,000 rows"), NONE("No root");

        private final String label;

        Source(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum LoadingGraphic {
        CIRCLE("Circle (default)", null),
        DOTS("Jumping dots", LoadingGraphic::smallDots),
        NOTE("Jumping note", JumpingNote::new);

        private final String label;
        private final Supplier<Node> factory;

        LoadingGraphic(String label, Supplier<Node> factory) {
            this.label = label;
            this.factory = factory;
        }

        private static Node smallDots() {
            RXDotPulse dots = new RXDotPulse();
            dots.getStyleClass().add("small-dots");
            return dots;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * A note that jumps while it is in view.
     */
    private static final class JumpingNote extends Region {

        JumpingNote() {
            getStyleClass().add("jumping-note");
            TranslateTransition jump = new TranslateTransition(Duration.millis(300.0), this);
            jump.setFromY(2.0);
            jump.setToY(-2.0);
            jump.setAutoReverse(true);
            jump.setCycleCount(Animation.INDEFINITE);
            // A row hides the note until it loads again.
            RXTreeShowingProperty.of(this).addListener((obs, old, showing) -> {
                if (showing) {
                    jump.play();
                } else {
                    jump.pause();
                }
            });
        }
    }

    /**
     * A category. Two of them can have the same name; the id tells them apart.
     */
    private record Category(String id, String name, boolean remoteBranch) {
        @Override
        public String toString() {
            return name;
        }
    }

    private int lastId;
    private RXTreeView<Category> view;
    private final Label status = new Label("Double-click a category, or drag one");
    private final Button undo = new Button("Undo move");
    private final CheckBox failing = new CheckBox("Requests fail");
    private final CheckBox counts = new CheckBox("Show the number of children");
    private final Slider indent = createSlider(6.0, 48.0, RXTreeCell.DEFAULT_INDENT);
    private ItemMove<Category> lastMove;

    @Override
    protected String title() {
        return "RXTreeView";
    }

    @Override
    protected String subtitle() {
        return "Drag, filter and page through a tree of categories";
    }

    @Override
    protected double sceneWidth() {
        return 1040.0;
    }

    @Override
    protected double sceneHeight() {
        return 780.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-tree-view-showcase.css").toExternalForm();
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        view = new RXTreeView<>(localTree());
        view.setCellFactory(tree -> new CategoryCell());
        view.setPlaceholder(new Label("No categories"));
        view.setItemKeyFactory(Category::id);
        view.setItemDragEnabled(true);
        view.setOnAction(event -> status.setText("Activated: " + event.getTreeItem().getValue()));
        view.setOnItemMoved(event -> showMove(event.getMove()));
        view.setChildrenLoadErrorHandler((item, error) ->
                status.setText("Not loaded: " + item.getValue() + " (" + error.getMessage() + ")"));
        undo.setDisable(true);
        undo.setOnAction(event -> undoLastMove());

        HBox.setHgrow(status, Priority.ALWAYS);
        status.setMaxWidth(Double.MAX_VALUE);
        status.setMinWidth(0.0);
        HBox footer = new HBox(12.0, status, undo);
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox preview = new VBox(12.0, view, footer);
        preview.getStyleClass().add("tree-view-preview");
        VBox.setVgrow(view, Priority.ALWAYS);
        return preview;
    }

    private void showMove(ItemMove<Category> move) {
        String place = switch (move.getPosition()) {
            case BEFORE -> "before";
            case AFTER -> "after";
            case INSIDE -> "into";
        };
        status.setText("Moved " + move.getItem().getValue() + " " + place + " " + move.getTarget().getValue());
        setLastMove(move);
    }

    private void undoLastMove() {
        status.setText(lastMove.undo() ? "Moved " + lastMove.getItem().getValue() + " back"
                : "Its old place is gone");
        setLastMove(null);
    }

    private void setLastMove(ItemMove<Category> move) {
        lastMove = move;
        undo.setDisable(move == null);
    }

    private final class CategoryCell extends RXTreeCell<Category> {

        CategoryCell() {
            indentProperty().bind(indent.valueProperty());
        }

        @Override
        protected void updateItem(Category category, boolean empty) {
            super.updateItem(category, empty);
            if (empty || category == null) {
                setText(null);
                return;
            }
            int children = counts.isSelected() ? getTreeItem().getChildren().size() : 0;
            setText(children == 0 ? primaryText(category) : primaryText(category) + "  ·  " + children);
        }
    }

    // ==================== Sections ====================

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Tree", treeGrid()),
                section("Filter", filterGrid()),
                section("Moving", movingGrid()),
                section("Loading", loadingGrid()),
                section("Rows", rowsGrid()),
                section("Opening and closing", animationGrid()),
                section("Scrolling", scrollingGrid()));
    }

    private Node treeGrid() {
        ChoiceBox<Source> source = new ChoiceBox<>();
        source.getItems().setAll(Source.values());
        source.setValue(Source.LOCAL);
        source.valueProperty().addListener((obs, old, value) -> show(value));

        Button add = new Button("Add");
        add.setOnAction(event -> addCategory());
        add.disableProperty().bind(view.rootProperty().isNull());
        Button remove = new Button("Remove");
        remove.setOnAction(event -> removeSelected());
        remove.disableProperty().bind(nothingToRemove());

        CheckBox showRoot = new CheckBox("Show the root");
        showRoot.selectedProperty().bindBidirectional(view.showRootProperty());
        CheckBox multiple = new CheckBox("Select several");
        multiple.selectedProperty().addListener((obs, old, checked) -> view.getSelectionModel()
                .setSelectionMode(checked ? SelectionMode.MULTIPLE : SelectionMode.SINGLE));
        CheckBox disabled = new CheckBox("Disabled");
        view.disableProperty().bind(disabled.selectedProperty());
        return createGrid(
                row("Data", source),
                row("Category", controls(add, remove)),
                row(controls(showRoot, multiple, disabled)));
    }

    private BooleanBinding nothingToRemove() {
        ObservableList<TreeItem<Category>> selected = view.getSelectionModel().getSelectedItems();
        return Bindings.createBooleanBinding(() -> selected.stream().noneMatch(this::isRemovable),
                selected, view.filterProperty());
    }

    // What the filter hides can stay selected; the button leaves it alone.
    private boolean isRemovable(TreeItem<Category> item) {
        return item.getParent() != null && view.isItemVisible(item);
    }

    private Node filterGrid() {
        TextField text = new TextField();
        text.setPromptText("Name");
        text.textProperty().addListener((obs, old, value) -> {
            String wanted = value.strip().toLowerCase(Locale.ROOT);
            view.setFilter(wanted.isEmpty() ? null
                    : item -> item.getValue().name().toLowerCase(Locale.ROOT).contains(wanted));
        });
        return createGrid(
                row("Show", text),
                row(hint("Only what is loaded is searched. Clear the field to get back to the same place.")));
    }

    private Node movingGrid() {
        CheckBox drag = new CheckBox("Drag categories");
        drag.selectedProperty().bindBidirectional(view.itemDragEnabledProperty());
        CheckBox limit = new CheckBox("At most " + MAX_LEVELS + " levels below the root");
        limit.selectedProperty().addListener((obs, old, checked) ->
                view.setDropValidator(checked ? RXTreeViewShowcase::staysShallow : null));
        CheckBox confirm = new CheckBox("Move only after a confirmation (one second)");
        confirm.selectedProperty().addListener((obs, old, checked) ->
                view.setOnItemMoveRequest(checked ? this::confirmFirst : null));
        return createGrid(row(drag), row(limit), row(confirm),
                row(hint("Alt+Shift with the arrow keys moves the focused category.")));
    }

    private static boolean staysShallow(ItemMove<Category> move) {
        int above = 0;
        for (TreeItem<Category> parent = move.getNewParent(); parent != null; parent = parent.getParent()) {
            above++;
        }
        return above - 1 + levels(move.getItem()) <= MAX_LEVELS;
    }

    private static int levels(TreeItem<Category> item) {
        return 1 + item.getChildren().stream().mapToInt(RXTreeViewShowcase::levels).max().orElse(0);
    }

    // Stands in for a server that has to agree: the category stays until the answer is there.
    private void confirmFirst(RXTreeViewMoveEvent<Category> event) {
        event.consume();
        ItemMove<Category> move = event.getMove();
        status.setText("Asking to move " + move.getItem().getValue() + " …");
        PauseTransition answer = new PauseTransition(Duration.seconds(1.0));
        answer.setOnFinished(finished -> {
            if (!move.apply()) {
                status.setText(move.getItem().getValue() + " cannot be moved there any more");
            }
        });
        answer.play();
    }

    private Node loadingGrid() {
        CheckBox auto = new CheckBox("Load more while scrolling");
        auto.selectedProperty().bindBidirectional(view.autoLoadMoreProperty());
        BooleanBinding noBranch = view.getSelectionModel().selectedItemProperty().isNull()
                .or(view.childrenLoaderProperty().isNull());
        Button more = new Button("Load more");
        more.setOnAction(event -> view.loadMore(view.getSelectionModel().getSelectedItem()));
        more.disableProperty().bind(noBranch);
        Button reload = new Button("Reload");
        reload.setOnAction(event -> view.reload(view.getSelectionModel().getSelectedItem()));
        reload.disableProperty().bind(noBranch);
        ChoiceBox<LoadingGraphic> graphic = new ChoiceBox<>();
        graphic.getItems().setAll(LoadingGraphic.values());
        graphic.setValue(LoadingGraphic.CIRCLE);
        graphic.valueProperty().addListener((obs, old, value) -> view.setLoadingGraphicFactory(value.factory));
        return createGrid(row(auto), row(failing), row("Selected", controls(more, reload)),
                row(hint("For \"" + Source.REMOTE + "\". A branch that failed keeps what it has and offers to retry.")),
                row("Graphic", graphic),
                row("Loading", textField(view.loadingTextProperty())),
                row("Failed", textField(view.loadFailedTextProperty())),
                row("Retry", textField(view.retryButtonTextProperty())),
                row("Load more", textField(view.loadMoreButtonTextProperty())),
                row(hint("Without a text for \"Retry\" or \"Load more\" the default is used.")));
    }

    private static TextField textField(StringProperty text) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(text);
        return field;
    }

    private Node rowsGrid() {
        Slider height = createSlider(20.0, 56.0, view.getFixedCellSize());
        view.fixedCellSizeProperty().bind(height.valueProperty());
        counts.selectedProperty().addListener((obs, old, checked) ->
                view.setCellFactory(tree -> new CategoryCell()));
        return createGrid(
                row("Row height", height, createValueLabel(height, "%.0f px")),
                row("Indent", indent, createValueLabel(indent, "%.0f px")),
                row(counts));
    }

    private Node animationGrid() {
        CheckBox animated = new CheckBox("Animated");
        animated.selectedProperty().bindBidirectional(view.animatedProperty());
        Slider duration = createSlider(0.0, 1500.0, view.getAnimationDuration().toMillis());
        view.animationDurationProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(duration.getValue()), duration.valueProperty()));
        return createGrid(row(animated),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")));
    }

    private Node scrollingGrid() {
        CheckBox smooth = new CheckBox("Smooth");
        smooth.selectedProperty().bindBidirectional(view.smoothScrollingProperty());
        ChoiceBox<RXSmoothScrollMode> mode = new ChoiceBox<>();
        mode.getItems().setAll(RXSmoothScrollMode.values());
        mode.valueProperty().bindBidirectional(view.smoothScrollModeProperty());
        Slider wheel = createSlider(0.25, 4.0, view.getWheelMultiplier());
        view.wheelMultiplierProperty().bind(wheel.valueProperty());

        ChoiceBox<RXScrollAlignment> alignment = new ChoiceBox<>();
        alignment.getItems().setAll(RXScrollAlignment.values());
        alignment.setValue(RXScrollAlignment.CENTER);
        Button go = new Button("Scroll to selected");
        go.setOnAction(event -> view.scrollTo(view.getSelectionModel().getSelectedItem(), alignment.getValue()));
        go.disableProperty().bind(view.getSelectionModel().selectedItemProperty().isNull());
        return createGrid(
                row(smooth),
                row("Mode", mode),
                row("Wheel", wheel, createValueLabel(wheel, "%.2f ×")),
                row("Position", controls(alignment, go)));
    }

    private static HBox controls(Node... nodes) {
        HBox box = new HBox(10.0, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    // ==================== Data ====================

    private void show(Source source) {
        setLastMove(null);
        view.setChildrenLoader(source == Source.REMOTE ? this::load : null);
        view.setBranchFilter(source == Source.REMOTE ? item -> item.getValue().remoteBranch() : null);
        view.setRoot(switch (source) {
            case LOCAL -> localTree();
            case REMOTE -> open(new TreeItem<>(new Category("server", "Server", true)));
            case LARGE -> largeTree();
            case NONE -> null;
        });
    }

    private void addCategory() {
        TreeItem<Category> parent = view.getSelectionModel().getSelectedItem();
        if (parent == null) {
            parent = view.getRoot();
        }
        TreeItem<Category> added = category("New category " + (lastId + 1));
        parent.getChildren().add(added);
        parent.setExpanded(true);
        view.getSelectionModel().clearSelection();
        view.getSelectionModel().select(added);
        view.scrollTo(added);
    }

    private void removeSelected() {
        List<TreeItem<Category>> removed = view.getSelectionModel().getSelectedItems().stream()
                .filter(this::isRemovable).toList();
        removed.forEach(item -> item.getParent().getChildren().remove(item));
    }

    private CompletionStage<Page<Category>> load(LoadRequest<Category> request) {
        String parent = request.getParent().getValue().name();
        boolean topLevel = request.getParent() == view.getRoot();
        int start = request.getCursor() == null ? 0 : (Integer) request.getCursor();
        boolean fail = failing.isSelected();
        return CompletableFuture.supplyAsync(() -> {
            if (fail) {
                throw new CompletionException(new IllegalStateException("no connection"));
            }
            return start;
        }, CompletableFuture.delayedExecutor(700L, TimeUnit.MILLISECONDS)).thenApply(from -> {
            int end = Math.min(REMOTE_CHILDREN, from + PAGE_SIZE);
            // The same row has the same id in every answer, so that a reload finds it again.
            List<TreeItem<Category>> items = IntStream.range(from, end).mapToObj(i -> {
                String name = topLevel ? "Group " + (i + 1) : parent + "." + (i + 1);
                return new TreeItem<>(new Category(name, name, topLevel || i % 5 == 0));
            }).toList();
            return new Page<>(items, end < REMOTE_CHILDREN ? end : null);
        });
    }

    private TreeItem<Category> localTree() {
        return branch("All categories",
                branch("Clothing",
                        branch("Women", category("Dresses"), category("Shoes")),
                        branch("Men", category("Shirts"), category("Shoes")),
                        category("Children")),
                branch("Home",
                        branch("Kitchen", category("Cookware"), category("Tableware")),
                        category("Bedroom"), category("Lighting")),
                branch("Books", category("Novels"), category("Travel"), category("Cooking")),
                category("Garden"));
    }

    private TreeItem<Category> largeTree() {
        TreeItem<Category> root = new TreeItem<>(new Category(nextId(), "All categories", false));
        int perGroup = 99;
        root.getChildren().setAll(IntStream.rangeClosed(1, MANY_ROWS / (perGroup + 1)).mapToObj(group -> {
            TreeItem<Category> item = category("Group " + group);
            item.getChildren().setAll(IntStream.rangeClosed(1, perGroup)
                    .mapToObj(i -> category("Category " + group + "." + i)).toList());
            return open(item);
        }).toList());
        return open(root);
    }

    @SafeVarargs
    private TreeItem<Category> branch(String name, TreeItem<Category>... children) {
        TreeItem<Category> item = category(name);
        item.getChildren().setAll(children);
        return open(item);
    }

    private TreeItem<Category> category(String name) {
        return new TreeItem<>(new Category(nextId(), name, false));
    }

    private String nextId() {
        lastId++;
        return "category-" + lastId;
    }

    private static TreeItem<Category> open(TreeItem<Category> item) {
        item.setExpanded(true);
        return item;
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
