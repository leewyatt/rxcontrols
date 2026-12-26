package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXCheckBoxTableCell;
import io.github.leewyatt.rxcontrols.RXComboBoxTableCell;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTextFieldTableCell;
import io.github.leewyatt.rxcontrols.event.RXTableCellEditEvent;
import io.github.leewyatt.rxcontrols.event.RXTableFilterActionEvent;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Showcase for {@link RXTableView}. Renders {@value #ORDER_COUNT} generated orders in
 * sixteen columns under a two-level header, with the order number frozen at the start and
 * the amount frozen at the end, and exposes the column settings (frozen sides, a column
 * group, a bound width, filter buttons that open a popover over a filtered list, auto fit,
 * reordering by dragging headers, right-to-left), a larger data set, the built-in row
 * number and check-box columns, selection and copy, cell editing in a text field, a combo
 * box and a check box over rows that are records, pinned rows and the summary row, the
 * row height, smooth scrolling and scrolling to a row or a column, with a live readout of
 * the cursor row and cell, the selection, the sort order, the cell being edited and the
 * last activated or filtered column.
 */
public class RXTableViewShowcase extends RXShowcaseApplication {

    private static final int ORDER_COUNT = 10_000;
    private static final int LARGE_ORDER_COUNT = 100_000;
    private static final int MAX_PINNED = 20;

    private static final String[] CUSTOMERS = {"Northwind", "Contoso", "Fabrikam", "Tailspin", "Wingtip",
        "Adventure Works", "Litware", "Proseware", "Woodgrove", "Alpine Ski House", "Coho Winery", "Lucerne"};
    private static final String[] REGIONS = {"North", "South", "East", "West", "Central"};
    private static final String[] PRODUCTS = {"Laptop", "Monitor", "Keyboard", "Mouse", "Dock", "Headset",
        "Webcam", "Chair", "Desk", "Lamp"};
    private static final String[] STATUSES = {"New", "Paid", "Packed", "Shipped", "Delivered", "Returned"};
    private static final String[] CARRIERS = {"UPS", "FedEx", "DHL", "USPS"};
    private static final String[] CITIES = {"Berlin", "Lisbon", "Osaka", "Denver", "Toronto", "Sydney", "Lyon"};
    private static final String[] PAYMENTS = {"Card", "Invoice", "Transfer", "Wallet"};

    private record Order(int number, String customer, String region, String product, int quantity,
                         double price, LocalDate date, String status, String carrier, String city, int days,
                         String payment, boolean paid) {

        double amount() {
            return quantity * price;
        }

        Order withCustomer(String value) {
            return new Order(number, value, region, product, quantity, price, date, status, carrier, city, days,
                    payment, paid);
        }

        Order withQuantity(int value) {
            return new Order(number, customer, region, product, value, price, date, status, carrier, city, days,
                    payment, paid);
        }

        Order withStatus(String value) {
            return new Order(number, customer, region, product, quantity, price, date, value, carrier, city, days,
                    payment, paid);
        }

        Order withPaid(boolean value) {
            return new Order(number, customer, region, product, quantity, price, date, status, carrier, city, days,
                    payment, value);
        }
    }

    // Text that is not a whole number from 1 is rejected and stays in the editor.
    private static final StringConverter<Integer> QUANTITY_CONVERTER = new StringConverter<>() {
        @Override
        public String toString(Integer value) {
            return value == null ? "" : value.toString();
        }

        @Override
        public Integer fromString(String text) {
            int value = Integer.parseInt(text.trim());
            if (value < 1) {
                throw new IllegalArgumentException(text);
            }
            return value;
        }
    };

    private RXTableView<Order> table;
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private final FilteredList<Order> filtered = new FilteredList<>(orders);
    // The values each filtered column hides; a row shows when no column hides its value.
    private final Map<RXTableColumn<Order, ?>, Set<String>> hidden = new HashMap<>();
    private final Map<RXTableColumn<Order, ?>, Function<Order, String>> filterKeys = new HashMap<>();
    private final VBox filterChoices = new VBox(6.0);
    private final RXPopover filterPopover = new RXPopover(filterChoices);
    private final Label actionStatus = new Label("Double-click or Enter activates a row");

    private RXTableColumn<Order, Integer> numberColumn;
    private RXTableColumn<Order, Double> amountColumn;
    private RXTableColumn<Order, String> customerColumn;
    private RXTableColumn<Order, String> statusColumn;
    private RXTableColumn<Order, String> regionColumn;
    private RXTableColumn<Order, Object> shippingGroup;

    @Override
    protected String title() {
        return "RXTableView";
    }

    @Override
    protected String subtitle() {
        return ORDER_COUNT + " orders × 15 columns — virtualized rows and columns, frozen edges, pinned rows "
                + "and a summary row";
    }

    @Override
    protected Node createPreview() {
        orders.setAll(generate(ORDER_COUNT));
        SortedList<Order> sorted = new SortedList<>(filtered);
        table = new RXTableView<>(sorted);
        // The table builds the comparator from its sort order; the sorted list applies it.
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.getColumns().addAll(createColumns());
        table.setPlaceholder(new Label("No orders"));
        table.setOnAction(event -> actionStatus.setText("Activated: order " + number(event.getItem())));
        table.setOnFilterAction(this::showFilter);
        return table;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Items", itemsGrid()),
                section("Columns", columnsGrid()),
                section("Built-in columns", builtInGrid()),
                section("Selection", selectionGrid()),
                section("Editing", editingGrid()),
                section("Fixed rows", fixedRowsGrid()),
                section("Row height", rowHeightGrid()),
                section("Smooth scroll", smoothScrollGrid()),
                section("Scroll", scrollGrid()),
                section("Metrics", metricsGrid()));
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-table-view-showcase.css").toExternalForm();
    }

    // ==================== Columns ====================

    private List<RXTableColumn<Order, ?>> createColumns() {
        numberColumn = column("Order", 80.0, Order::number);
        numberColumn.setConverter(converter(value -> String.format("#%05d", value)));
        numberColumn.setFrozenSide(RXTableColumn.FrozenSide.START);
        numberColumn.setSummaryFactory(rows -> rows.size() + " orders");

        // Orders are records: each commit handler puts a changed copy into the list.
        customerColumn = column("Customer", 130.0, Order::customer);
        customerColumn.setCellFactory(RXTextFieldTableCell.forTableColumn());
        customerColumn.setOnEditCommit(event -> store(event, event.getRowValue().withCustomer(event.getNewValue())));
        regionColumn = column("Region", 90.0, Order::region);
        RXTableColumn<Order, String> product = column("Product", 100.0, Order::product);
        RXTableColumn<Order, Integer> quantity = numeric(column("Qty", 60.0, Order::quantity));
        quantity.setSummaryFactory(rows -> Integer.toString(rows.stream().mapToInt(Order::quantity).sum()));
        quantity.setConverter(QUANTITY_CONVERTER);
        quantity.setCellFactory(RXTextFieldTableCell.forTableColumn());
        quantity.setOnEditCommit(event -> store(event, event.getRowValue().withQuantity(event.getNewValue())));
        RXTableColumn<Order, Double> price = numeric(column("Unit price", 90.0, Order::price));
        price.setConverter(converter(value -> String.format("%,.2f", value)));
        RXTableColumn<Order, LocalDate> date = column("Date", 100.0, Order::date);
        statusColumn = column("Status", 90.0, Order::status);
        statusColumn.setCellFactory(RXComboBoxTableCell.forTableColumn(STATUSES));
        statusColumn.setOnEditCommit(event -> store(event, event.getRowValue().withStatus(event.getNewValue())));

        RXTableColumn<Order, String> carrier = column("Carrier", 80.0, Order::carrier);
        RXTableColumn<Order, String> city = column("City", 90.0, Order::city);
        RXTableColumn<Order, Integer> days = numeric(column("Days", 60.0, Order::days));
        days.setSummaryFactory(rows -> String.format("avg %.1f",
                rows.stream().mapToInt(Order::days).average().orElse(0.0)));
        shippingGroup = new RXTableColumn<>("Shipping");
        shippingGroup.getColumns().addAll(List.of(carrier, city, days));

        RXTableColumn<Order, String> method = column("Method", 90.0, Order::payment);
        RXTableColumn<Order, Boolean> paid = column("Paid", 60.0, Order::paid);
        paid.setConverter(converter(value -> value ? "Yes" : "No"));
        paid.setCellFactory(RXCheckBoxTableCell.forTableColumn());
        paid.setOnEditCommit(event -> store(event, event.getRowValue().withPaid(event.getNewValue())));
        RXTableColumn<Order, Object> payment = new RXTableColumn<>("Payment");
        payment.getColumns().addAll(List.of(method, paid));

        RXTableColumn<Order, String> notes = column("Notes", 160.0, order -> "Order for " + order.customer());
        notes.setFlexGrow(1.0);

        amountColumn = numeric(column("Amount", 100.0, Order::amount));
        amountColumn.setConverter(converter(value -> String.format("%,.2f", value)));
        amountColumn.setFrozenSide(RXTableColumn.FrozenSide.END);
        amountColumn.setSummaryFactory(rows -> String.format("%,.2f", rows.stream().mapToDouble(Order::amount).sum()));

        filterKeys.put(regionColumn, Order::region);
        filterKeys.put(statusColumn, Order::status);
        return List.of(numberColumn, customerColumn, regionColumn, product, quantity, price, date, statusColumn,
                shippingGroup, payment, notes, amountColumn);
    }

    private void store(RXTableCellEditEvent<Order, ?> event, Order changed) {
        boolean selected = table.getSelectionModel().isSelected(event.getIndex());
        orders.set(orders.indexOf(event.getRowValue()), changed);
        // Under a sort or a filter the changed order may show at another row, or at none.
        int index = table.getItems().indexOf(changed);
        if (selected && index >= 0) {
            table.getSelectionModel().select(index);
        }
    }

    private static <T> RXTableColumn<Order, T> column(String text, double width, Function<Order, T> value) {
        RXTableColumn<Order, T> column = new RXTableColumn<>(text);
        column.setPrefWidth(width);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        return column;
    }

    // The style class aligns the cells and the summary cell to the right (showcase CSS).
    private static <T> RXTableColumn<Order, T> numeric(RXTableColumn<Order, T> column) {
        column.getStyleClass().add("numeric");
        return column;
    }

    private static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : toText.apply(value);
            }

            @Override
            public T fromString(String string) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static String number(Order order) {
        return order == null ? "" : String.format("#%05d", order.number());
    }

    // The pinned orders are among the generated ones again.
    private void load(int count) {
        table.getPinnedTopItems().clear();
        table.getPinnedBottomItems().clear();
        orders.setAll(generate(count));
    }

    private static List<Order> generate(int count) {
        Random random = new Random(7);
        LocalDate start = LocalDate.of(2026, 1, 1);
        List<Order> list = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            list.add(new Order(i, pick(random, CUSTOMERS), pick(random, REGIONS), pick(random, PRODUCTS),
                    1 + random.nextInt(20), 5.0 + random.nextInt(9500) / 10.0, start.plusDays(random.nextInt(330)),
                    pick(random, STATUSES), pick(random, CARRIERS), pick(random, CITIES), 1 + random.nextInt(9),
                    pick(random, PAYMENTS), random.nextBoolean()));
        }
        return list;
    }

    private static String pick(Random random, String[] values) {
        return values[random.nextInt(values.length)];
    }

    // ==================== Filter ====================

    // The filter button opens a popover of the column's values; unchecking one hides its rows.
    private void showFilter(RXTableFilterActionEvent<Order> event) {
        RXTableColumn<Order, ?> column = event.getColumn();
        Function<Order, String> key = filterKeys.get(column);
        if (key == null) {
            return;
        }
        Set<String> values = new TreeSet<>();
        for (Order order : orders) {
            values.add(key.apply(order));
        }
        Set<String> hiddenValues = hidden.computeIfAbsent(column, c -> new HashSet<>());
        filterChoices.getChildren().clear();
        for (String value : values) {
            CheckBox item = new CheckBox(value);
            item.setSelected(!hiddenValues.contains(value));
            item.selectedProperty().addListener((obs, was, shown) -> {
                if (shown) {
                    hiddenValues.remove(value);
                } else {
                    hiddenValues.add(value);
                }
                column.setFiltered(!hiddenValues.isEmpty());
                applyFilter();
            });
            filterChoices.getChildren().add(item);
        }
        filterPopover.show(event.getAnchor());
        actionStatus.setText("Filter: " + column.getText());
    }

    private void applyFilter() {
        filtered.setPredicate(order -> {
            for (Map.Entry<RXTableColumn<Order, ?>, Set<String>> entry : hidden.entrySet()) {
                if (entry.getValue().contains(filterKeys.get(entry.getKey()).apply(order))) {
                    return false;
                }
            }
            return true;
        });
    }

    // ==================== Sections ====================

    private Node itemsGrid() {
        Button clear = new Button("Clear items");
        clear.setOnAction(e -> orders.clear());
        Button restore = new Button("Restore items");
        restore.setOnAction(e -> load(ORDER_COUNT));
        Button large = new Button("100,000 items");
        large.setOnAction(e -> load(LARGE_ORDER_COUNT));
        HBox box = new HBox(8.0, clear, restore, large);
        box.setAlignment(Pos.CENTER_LEFT);
        Label count = new Label();
        count.textProperty().bind(Bindings.size(table.getItems()).asString("%,d rows shown"));
        return createGrid(
                row(box),
                row("Rows", count),
                row(hint("The items are a SortedList over a FilteredList: the table builds the comparator, the "
                        + "sorted list applies it, and the filter buttons set the predicate. Clearing shows "
                        + "the placeholder.")));
    }

    private Node columnsGrid() {
        CheckBox freezeStart = new CheckBox("Freeze Order at the start");
        freezeStart.setSelected(true);
        freezeStart.selectedProperty().addListener((obs, was, on) ->
                numberColumn.setFrozenSide(on ? RXTableColumn.FrozenSide.START : RXTableColumn.FrozenSide.NONE));
        CheckBox freezeEnd = new CheckBox("Freeze Amount at the end");
        freezeEnd.setSelected(true);
        freezeEnd.selectedProperty().addListener((obs, was, on) ->
                amountColumn.setFrozenSide(on ? RXTableColumn.FrozenSide.END : RXTableColumn.FrozenSide.NONE));
        CheckBox shipping = new CheckBox("Shipping group");
        shipping.selectedProperty().bindBidirectional(shippingGroup.visibleProperty());
        CheckBox freezeShipping = new CheckBox("Freeze the Shipping group at the start");
        freezeShipping.selectedProperty().addListener((obs, was, on) ->
                shippingGroup.setFrozenSide(on ? RXTableColumn.FrozenSide.START : RXTableColumn.FrozenSide.NONE));
        CheckBox boundWidth = new CheckBox("Bind the Customer width to 30% of the table");
        boundWidth.selectedProperty().addListener((obs, was, on) -> {
            if (on) {
                customerColumn.prefWidthProperty().bind(table.widthProperty().multiply(0.3));
            } else {
                customerColumn.prefWidthProperty().unbind();
            }
        });
        CheckBox reorder = new CheckBox("Reorder columns by dragging their headers");
        reorder.setSelected(true);
        reorder.selectedProperty().addListener((obs, was, on) -> setReorderable(table.getColumns(), on));
        CheckBox rtl = new CheckBox("Right-to-left");
        rtl.selectedProperty().addListener((obs, was, on) -> table.setNodeOrientation(
                on ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));
        CheckBox filters = new CheckBox("Filter buttons on Region and Status");
        filters.selectedProperty().addListener((obs, was, on) -> {
            regionColumn.setFilterButtonVisible(on);
            statusColumn.setFilterButtonVisible(on);
            if (!on) {
                // Without the buttons nothing could bring the hidden rows back.
                hidden.clear();
                regionColumn.setFiltered(false);
                statusColumn.setFiltered(false);
                applyFilter();
            }
        });
        Button fit = new Button("Auto fit Customer");
        fit.setOnAction(e -> table.autoFitColumn(customerColumn));
        // A bound width is not the table's to set.
        fit.disableProperty().bind(boundWidth.selectedProperty());
        Button toStatus = new Button("Scroll to Status");
        toStatus.setOnAction(e -> table.scrollToColumn(statusColumn));
        HBox buttons = new HBox(8.0, fit, toStatus);
        buttons.setAlignment(Pos.CENTER_LEFT);
        Button clearSort = new Button("Clear sort");
        clearSort.setOnAction(e -> table.getSortOrder().clear());
        Label sortOrder = new Label();
        // The comparator is rebuilt on every sort, also when a click only flips a direction.
        sortOrder.textProperty().bind(Bindings.createStringBinding(this::describeSortOrder,
                table.comparatorProperty()));
        return createGrid(
                row(freezeStart),
                row(freezeEnd),
                row(shipping),
                row(freezeShipping),
                row(boundWidth),
                row(filters),
                row(reorder),
                row(rtl),
                row(buttons),
                row(clearSort),
                row("Sort order", sortOrder),
                row(hint("Click a header to sort, Shift-click to add a column to the sort order. Drag a header "
                        + "edge to resize, double-click it to fit the column to the rows in view. Notes takes "
                        + "the spare width (flexGrow); a bound width has no resize handle. Drag a header "
                        + "anywhere else to move its column: within its group, or among the columns frozen "
                        + "at the same side.")));
    }

    private static void setReorderable(List<RXTableColumn<Order, ?>> columns, boolean value) {
        for (RXTableColumn<Order, ?> column : columns) {
            column.setReorderable(value);
            setReorderable(column.getColumns(), value);
        }
    }

    private String describeSortOrder() {
        if (table.getSortOrder().isEmpty()) {
            return "none";
        }
        StringBuilder text = new StringBuilder();
        for (RXTableColumn<Order, ?> column : table.getSortOrder()) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(column.getText()).append(column.getSortType() == RXTableColumn.SortType.DESCENDING
                    ? " ↓" : " ↑");
        }
        return text.toString();
    }

    private Node builtInGrid() {
        CheckBox rowNumbers = new CheckBox("Row numbers");
        rowNumbers.selectedProperty().bindBidirectional(table.rowNumberColumnVisibleProperty());
        CheckBox checkBoxes = new CheckBox("Check-box selection");
        checkBoxes.selectedProperty().bindBidirectional(table.selectionColumnVisibleProperty());
        return createGrid(
                row(rowNumbers),
                row(checkBoxes),
                row(hint("Both are frozen at the start, before the application's columns. With the check-box "
                        + "column and multiple selection, a plain click checks or unchecks a row, as Space does, "
                        + "and the header box selects all.")));
    }

    private Node selectionGrid() {
        ChoiceBox<SelectionMode> mode = new ChoiceBox<>(
                FXCollections.observableArrayList(SelectionMode.SINGLE, SelectionMode.MULTIPLE));
        mode.setValue(table.getSelectionModel().getSelectionMode());
        mode.valueProperty().addListener((obs, old, value) -> table.getSelectionModel().setSelectionMode(value));
        Button copy = new Button("Copy selection");
        copy.setOnAction(e -> table.copy());
        return createGrid(
                row("Mode", mode),
                row(copy),
                row(actionStatus),
                row(hint("Up and down move the cursor row; left and right move the cursor from cell to cell "
                        + "in that row, scrolling the cell into view, and a click puts it on the clicked cell. "
                        + "Selection stays by row.")),
                row(hint("Copy (also Ctrl/Cmd+C) puts the selected rows on the clipboard as tab-separated "
                        + "text in the columns' display text, ready to paste into a spreadsheet.")));
    }

    private Node editingGrid() {
        CheckBox editable = new CheckBox("Editable");
        editable.selectedProperty().bindBidirectional(table.editableProperty());
        Label editing = new Label();
        editing.textProperty().bind(Bindings.createStringBinding(() -> {
            RXTableView.EditingCell<Order> cell = table.getEditingCell();
            return cell == null ? "Editing: nothing"
                    : "Editing: row " + cell.index() + ", " + cell.column().getText();
        }, table.editingCellProperty()));
        return createGrid(
                row(editable),
                row(editing),
                row(hint("Customer and Qty edit in a text field, Status in a combo box, and Paid is a check "
                        + "box that toggles at once. A double-click, F2, Enter or a click on a cell of a "
                        + "selected row starts the edit. Enter commits, Esc cancels, and a click elsewhere "
                        + "commits.")),
                row(hint("Qty accepts whole numbers from 1: Enter on anything else keeps the editor open with "
                        + "a red ring. The pinned rows are not edited.")));
    }

    private Node fixedRowsGrid() {
        Button pinTop = new Button("Pin selected to top");
        pinTop.setOnAction(e -> pin(table.getPinnedTopItems()));
        Button pinBottom = new Button("Pin selected to bottom");
        pinBottom.setOnAction(e -> pin(table.getPinnedBottomItems()));
        Button unpin = new Button("Unpin all");
        unpin.setOnAction(e -> {
            orders.addAll(table.getPinnedTopItems());
            orders.addAll(table.getPinnedBottomItems());
            table.getPinnedTopItems().clear();
            table.getPinnedBottomItems().clear();
        });
        HBox pins = new HBox(8.0, pinTop, pinBottom);
        pins.setAlignment(Pos.CENTER_LEFT);
        CheckBox summary = new CheckBox("Summary row");
        summary.selectedProperty().bindBidirectional(table.summaryRowVisibleProperty());
        return createGrid(
                row(pins),
                row(unpin),
                row(summary),
                row(hint("Pinning moves the items out of the list into pinnedTopItems / pinnedBottomItems: "
                        + "they stay put while the body sorts, filters and scrolls, and are never selected. "
                        + "The summary counts the rows shown, without the pinned ones. Every pinned row has "
                        + "its nodes, so the buttons pin the first " + MAX_PINNED + " of a larger selection.")));
    }

    private void pin(ObservableList<Order> target) {
        List<Order> picked = new ArrayList<>(table.getSelectionModel().getSelectedItems());
        if (picked.size() > MAX_PINNED) {
            picked = new ArrayList<>(picked.subList(0, MAX_PINNED));
        }
        table.getSelectionModel().clearSelection();
        orders.removeAll(picked);
        target.addAll(picked);
    }

    private Node rowHeightGrid() {
        Slider rowHeight = createSlider(20, 48, table.getFixedCellSize());
        rowHeight.valueProperty().addListener((obs, old, value) -> table.setFixedCellSize(value.doubleValue()));
        return createGrid(row("Row height", rowHeight, createValueLabel(rowHeight, "%.0f px")));
    }

    private Node smoothScrollGrid() {
        CheckBox enabled = new CheckBox("Smooth wheel scrolling");
        enabled.selectedProperty().bindBidirectional(table.smoothScrollingProperty());
        ChoiceBox<RXSmoothScrollMode> mode = new ChoiceBox<>(
                FXCollections.observableArrayList(RXSmoothScrollMode.values()));
        mode.setValue(table.getSmoothScrollMode());
        mode.valueProperty().addListener((obs, old, value) -> table.setSmoothScrollMode(value));
        Slider multiplier = createSlider(0.25, 4.0, table.getWheelMultiplier());
        multiplier.valueProperty().addListener((obs, old, value) -> table.setWheelMultiplier(value.doubleValue()));
        return createGrid(
                row(enabled),
                row("Mode", mode),
                row("Wheel multiplier", multiplier, createValueLabel(multiplier, "%.2fx")));
    }

    private Node scrollGrid() {
        TextField index = new TextField("5000");
        index.setPrefColumnCount(6);
        ChoiceBox<RXScrollAlignment> alignment = new ChoiceBox<>(
                FXCollections.observableArrayList(RXScrollAlignment.values()));
        alignment.setValue(RXScrollAlignment.START);
        Button go = new Button("Scroll to row");
        go.setOnAction(e -> {
            try {
                table.scrollTo(Integer.parseInt(index.getText().trim()), alignment.getValue());
            } catch (NumberFormatException ignored) {
                // Leave an unparseable index alone rather than disrupting the view.
            }
        });
        HBox box = new HBox(8.0, index, alignment, go);
        box.setAlignment(Pos.CENTER_LEFT);
        return createGrid(row(box));
    }

    private Node metricsGrid() {
        Label cursor = new Label();
        cursor.textProperty().bind(table.focusedIndexProperty().asString("Cursor row: %d"));
        Label cursorColumn = new Label();
        cursorColumn.textProperty().bind(Bindings.createStringBinding(() -> "Cursor column: "
                + (table.getFocusedColumn() == null ? "none (the whole row)" : table.getFocusedColumn().getText()),
                table.focusedColumnProperty()));
        Label selected = new Label();
        selected.textProperty().bind(Bindings.size(table.getSelectionModel().getSelectedIndices())
                .asString("%d selected"));
        return createGrid(row(cursor), row(cursorColumn), row(selected));
    }

    private Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        return label;
    }
}
