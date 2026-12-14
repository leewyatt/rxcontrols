package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPagedPane.PaginationSide;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import io.github.leewyatt.rxcontrols.samples.demo.RXPagedPaneDemo;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ListChangeListener;
import javafx.geometry.HPos;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Showcase application for {@link RXPagedPane}.
 *
 * <p>A pretend source answers each page after an adjustable delay; it can fail every request
 * or the next one, hold any number of rows (none shows the empty view), and the request in
 * flight can be stopped, which the pane shows as a failure. The page factory can be removed,
 * set again and replaced by another source, which goes back to the first page. The content
 * switches between a table, a list and a tile pane that all show the pane's items. The other
 * sections set where the bar sits and which parts it shows, how the state pane shows loading
 * and whether its error view offers a retry. Under the pane a readout shows the pane's
 * {@code loading}, {@code error} and {@code loadedRequest} and the model. For a minimal
 * example see {@link RXPagedPaneDemo}.</p>
 */
public class RXPagedPaneShowcase extends RXShowcaseApplication {

    private static final String TABLE = "TableView";
    private static final String LIST = "ListView";
    private static final String TILES = "RXTilePane";
    private static final String[] GROUPS = {"Alpha", "Beta", "Gamma", "Delta"};

    private record Row(int number, String title, String group) {
    }

    private final RXPagedPane<Row> paged = new RXPagedPane<>();
    private final VBox preview = new VBox(12.0);
    private final TableView<Row> table = table();
    private final ListView<Row> list = list();
    private final ScrollPane tiles = tiles();

    // The source's settings; read on the FX thread when a request is made.
    private int rowCount = 137;
    private long latencyMillis = 600;
    private boolean failEveryRequest;
    private boolean failNext;
    private CompletableFuture<?> inFlight;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXPagedPane";
    }

    @Override
    protected String subtitle() {
        return "Load one page at a time with a pagination row above or below the content";
    }

    @Override
    protected String windowTitle() {
        return "RXPagedPane Showcase";
    }

    @Override
    protected double sceneWidth() {
        return 1180.0;
    }

    @Override
    protected double sceneHeight() {
        return 720.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-paged-pane-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        paged.setContent(table);
        paged.setPrefSize(640.0, 420.0);
        VBox.setVgrow(paged, Priority.ALWAYS);

        Label readout = new Label();
        readout.getStyleClass().add("preview-readout");
        RXPaginationModel model = paged.getModel();
        readout.textProperty().bind(Bindings.createStringBinding(() -> {
            Request loaded = paged.getLoadedRequest();
            Throwable error = paged.getError();
            RXPaginationModel.Snapshot state = model.getSnapshot();
            return String.format(Locale.ROOT,
                    "loading %s · error %s · loadedRequest %s · items %d%n"
                            + "model: totalItems %d · pageSize %d · page %d of %d",
                    paged.isLoading(),
                    error == null ? "—" : error.getClass().getSimpleName(),
                    loaded == null ? "—" : "page " + (loaded.pageIndex() + 1) + ", size " + loaded.pageSize(),
                    paged.getItems().size(),
                    state.totalItems(), state.pageSize(), state.currentPageIndex() + 1, state.pageCount());
        }, paged.loadingProperty(), paged.errorProperty(), paged.loadedRequestProperty(), paged.getItems(),
                model.snapshotProperty()));

        preview.getStyleClass().add("preview-content");
        preview.getChildren().setAll(paged, readout);
        // Set last: it loads the page the model is on.
        paged.setPageFactory(newSource());
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Source", buildSourceGrid()),
                section("Content", buildContentGrid()),
                section("Bar", buildBarGrid()),
                section("State pane", buildStatePaneGrid()),
                section("Appearance", buildAppearanceGrid()));
    }

    // ==================== Source ====================

    // Each call gives another page factory, which the pane takes for another source.
    private Function<Request, CompletableFuture<Result<Row>>> newSource() {
        return request -> {
            int total = rowCount;
            boolean fail = failEveryRequest || failNext;
            failNext = false;
            CompletableFuture<Result<Row>> stage = CompletableFuture.supplyAsync(() -> {
                if (fail) {
                    throw new IllegalStateException("The server could not be reached");
                }
                int from = (int) Math.min(total, request.offset());
                int to = Math.min(total, from + request.pageSize());
                List<Row> rows = IntStream.range(from, to)
                        .mapToObj(i -> new Row(i + 1, "Item " + (i + 1), GROUPS[i % GROUPS.length]))
                        .toList();
                return new Result<>(rows, total);
            }, CompletableFuture.delayedExecutor(latencyMillis, TimeUnit.MILLISECONDS));
            inFlight = stage;
            return stage;
        };
    }

    private Node buildSourceGrid() {
        ComboBox<Integer> rows = new ComboBox<>();
        rows.getItems().setAll(0, 7, 137, 1000);
        rows.setValue(rowCount);
        rows.setMaxWidth(Double.MAX_VALUE);
        rows.valueProperty().addListener((observable, was, is) -> {
            rowCount = is;
            paged.reload();
        });

        Slider latency = createSlider(0.0, 2000.0, latencyMillis);
        latency.valueProperty().addListener((observable, was, is) -> latencyMillis = is.longValue());

        CheckBox failAll = new CheckBox("Every request fails");
        failAll.selectedProperty().addListener((observable, was, is) -> failEveryRequest = is);
        Button failOnce = new Button("Fail the next request");
        failOnce.setOnAction(event -> failNext = true);
        Button stop = new Button("Stop loading");
        stop.setOnAction(event -> inFlight.cancel(true));
        stop.disableProperty().bind(paged.loadingProperty().not());

        CheckBox factorySet = new CheckBox("Page factory set");
        factorySet.setSelected(true);
        factorySet.selectedProperty().addListener((observable, was, is) ->
                paged.setPageFactory(is ? newSource() : null));
        Button another = new Button("Another source");
        another.setOnAction(event -> paged.setPageFactory(newSource()));
        another.disableProperty().bind(factorySet.selectedProperty().not());

        Button reload = new Button("reload()");
        reload.setOnAction(event -> paged.reload());
        Button reloadFirstPage = new Button("reloadFirstPage()");
        reloadFirstPage.setOnAction(event -> paged.reloadFirstPage());

        return createGrid(
                row("Rows", rows),
                row("Answer delay", latency, createValueLabel(latency, "%.0f ms")),
                row(failAll),
                row("Failures", failOnce, stop),
                row(factorySet),
                row("Source", another),
                row("Load", reload, reloadFirstPage));
    }

    // ==================== Content ====================

    private Node buildContentGrid() {
        ComboBox<String> kind = new ComboBox<>();
        kind.getItems().setAll(TABLE, LIST, TILES);
        kind.setValue(TABLE);
        kind.setMaxWidth(Double.MAX_VALUE);
        kind.valueProperty().addListener((observable, was, is) -> paged.setContent(switch (is) {
            case LIST -> list;
            case TILES -> tiles;
            default -> table;
        }));
        return createGrid(row("Content", kind));
    }

    private TableView<Row> table() {
        TableView<Row> table = new TableView<>(paged.getItems());
        table.getColumns().add(column("No.", row -> String.valueOf(row.number())));
        table.getColumns().add(column("Title", Row::title));
        table.getColumns().add(column("Group", Row::group));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private static TableColumn<Row, String> column(String title, Function<Row, String> text) {
        TableColumn<Row, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        // Sorting would only reorder the rows of the page that is loaded.
        column.setSortable(false);
        return column;
    }

    private ListView<Row> list() {
        ListView<Row> list = new ListView<>(paged.getItems());
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Row item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.title() + "  ·  " + item.group());
            }
        });
        return list;
    }

    // A pane has no items; it gets a child per row of each page that arrives.
    private ScrollPane tiles() {
        RXTilePane pane = new RXTilePane();
        pane.setPrefTileWidth(120.0);
        pane.setHgap(10.0);
        pane.setVgap(10.0);
        paged.getItems().addListener((ListChangeListener<Row>) change ->
                pane.getChildren().setAll(paged.getItems().stream().map(RXPagedPaneShowcase::tile).toList()));
        ScrollPane scroll = new ScrollPane(pane);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private static Node tile(Row row) {
        Label number = new Label(String.valueOf(row.number()));
        number.getStyleClass().add("number");
        Label group = new Label(row.group());
        group.getStyleClass().add("caption");
        VBox tile = new VBox(4.0, number, group);
        tile.getStyleClass().add("tile");
        return tile;
    }

    // ==================== Bar ====================

    private Node buildBarGrid() {
        RXPagination bar = paged.getPagination();
        ComboBox<PaginationSide> side = new ComboBox<>();
        side.getItems().setAll(PaginationSide.values());
        side.setValue(paged.getPaginationSide());
        side.setMaxWidth(Double.MAX_VALUE);
        paged.paginationSideProperty().bind(side.valueProperty());

        ComboBox<HPos> halignment = new ComboBox<>();
        halignment.getItems().setAll(HPos.values());
        halignment.setValue(paged.getPaginationHalignment());
        halignment.setMaxWidth(Double.MAX_VALUE);
        paged.paginationHalignmentProperty().bind(halignment.valueProperty());

        Button refresh = new Button("Refresh");
        refresh.setOnAction(event -> paged.reload());
        refresh.disableProperty().bind(paged.loadingProperty().or(paged.pageFactoryProperty().isNull()));
        CheckBox leading = new CheckBox("Refresh");
        leading.setSelected(true);
        paged.paginationLeadingProperty().bind(Bindings.createObjectBinding(
                () -> leading.isSelected() ? refresh : null, leading.selectedProperty()));

        RXCopyButton copy = new RXCopyButton("Copy page");
        copy.setContentFactory(() -> RXCopyButton.textContent(paged.getItems().stream()
                .map(item -> item.number() + "\t" + item.title() + "\t" + item.group())
                .collect(Collectors.joining("\n"))));
        copy.disableProperty().bind(paged.loadingProperty().or(paged.errorProperty().isNotNull())
                .or(paged.pageFactoryProperty().isNull()).or(Bindings.isEmpty(paged.getItems())));
        paged.getItems().addListener((ListChangeListener<Row>) change -> copy.resetFeedback());
        CheckBox trailing = new CheckBox("Copy page");
        trailing.setSelected(true);
        paged.paginationTrailingProperty().bind(Bindings.createObjectBinding(
                () -> trailing.isSelected() ? copy : null, trailing.selectedProperty()));

        ComboBox<DisplayMode> mode = new ComboBox<>();
        mode.getItems().setAll(DisplayMode.values());
        mode.setValue(bar.getDisplayMode());
        mode.setMaxWidth(Double.MAX_VALUE);
        bar.displayModeProperty().bind(mode.valueProperty());

        CheckBox total = new CheckBox("Total");
        bar.totalVisibleProperty().bind(total.selectedProperty());
        total.setSelected(true);
        CheckBox selector = new CheckBox("Page size selector");
        bar.pageSizeSelectorVisibleProperty().bind(selector.selectedProperty());
        CheckBox jumper = new CheckBox("Page jumper");
        bar.pageJumperVisibleProperty().bind(jumper.selectedProperty());

        return createGrid(
                row("paginationSide", side),
                row("paginationHalignment", halignment),
                row("paginationLeading", leading),
                row("paginationTrailing", trailing),
                row("Display mode", mode),
                row(total),
                row(selector),
                row(jumper));
    }

    // ==================== State pane ====================

    private Node buildStatePaneGrid() {
        RXStatePane statePane = paged.getStatePane();
        Slider delay = createSlider(0.0, 1000.0, 0.0);
        delay.valueProperty().addListener((observable, was, is) ->
                statePane.setLoadingDelay(Duration.millis(is.doubleValue())));
        Slider minimum = createSlider(0.0, 1000.0, 0.0);
        minimum.valueProperty().addListener((observable, was, is) ->
                statePane.setLoadingMinDuration(Duration.millis(is.doubleValue())));

        CheckBox dimmed = new CheckBox("Dimmed");
        dimmed.setSelected(statePane.isDimmed());
        statePane.dimmedProperty().bind(dimmed.selectedProperty());
        CheckBox blocking = new CheckBox("Blocking");
        blocking.setSelected(statePane.isBlocking());
        statePane.blockingProperty().bind(blocking.selectedProperty());
        CheckBox animated = new CheckBox("Animated");
        animated.setSelected(statePane.isAnimated());
        statePane.animatedProperty().bind(animated.selectedProperty());
        // The pane presets onRetry to reload(); without it the error view shows no button.
        CheckBox retry = new CheckBox("Retry button");
        retry.setSelected(true);
        retry.selectedProperty().addListener((observable, was, is) ->
                statePane.setOnRetry(is ? event -> paged.reload() : null));

        return createGrid(
                row("Loading delay", delay, createValueLabel(delay, "%.0f ms")),
                row("Minimum shown", minimum, createValueLabel(minimum, "%.0f ms")),
                row(dimmed),
                row(blocking),
                row(animated),
                row(retry));
    }

    // ==================== Appearance ====================

    private Node buildAppearanceGrid() {
        ComboBox<Integer> fontSize = new ComboBox<>();
        fontSize.getItems().setAll(12, 13, 14, 16, 20);
        fontSize.setValue(12);
        fontSize.setMaxWidth(Double.MAX_VALUE);
        fontSize.valueProperty().addListener((observable, was, is) ->
                preview.setStyle("-fx-font-size: " + is + "px;"));

        CheckBox rightToLeft = new CheckBox("Right-to-left");
        rightToLeft.selectedProperty().addListener((observable, was, is) -> paged.setNodeOrientation(
                is ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT));
        CheckBox disabled = new CheckBox("Disabled");
        paged.disableProperty().bind(disabled.selectedProperty());

        return createGrid(
                row("Font size", fontSize),
                row(rightToLeft),
                row(disabled));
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
