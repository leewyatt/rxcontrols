package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXRangeSlider;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * A product search driven by four filters at once. {@code combineLatest} turns the keyword, the category, the
 * price range (itself a {@code combineLatest} of the two slider thumbs) and the minimum rating into one search
 * request; {@code switchMapAsync} drops the answer to any request that a newer one has replaced. The keyword and
 * the price are debounced, the category and the rating apply at once.
 */
public class ProductFilterDemo extends Application {

    private static final String ALL_CATEGORIES = "All";
    private static final String ELECTRONICS = "Electronics";
    private static final String BOOKS = "Books";
    private static final String CLOTHING = "Clothing";
    private static final int MAX_PRICE = 2000;
    private static final double FAILURE_RATE = 0.1;

    private static final List<Product> PRODUCTS = List.of(
            new Product("Pro Laptop 16", ELECTRONICS, 1999, 4.8),
            new Product("Ultralight Laptop 13", ELECTRONICS, 1299, 4.2),
            new Product("Smartphone 6.1\"", ELECTRONICS, 899, 4.6),
            new Product("Tablet Air 11\"", ELECTRONICS, 599, 4.1),
            new Product("Wireless Earbuds", ELECTRONICS, 249, 4.7),
            new Product("Noise-cancelling Headphones", ELECTRONICS, 349, 4.5),
            new Product("Fitness Band", ELECTRONICS, 49, 3.4),
            new Product("Java Concurrency Handbook", BOOKS, 59, 4.9),
            new Product("Inside the JVM", BOOKS, 45, 4.3),
            new Product("Clean Java", BOOKS, 39, 4.8),
            new Product("Design Patterns Explained", BOOKS, 35, 3.9),
            new Product("Running Shoes", CLOTHING, 129, 4.4),
            new Product("Rain Jacket", CLOTHING, 99, 4.0),
            new Product("Cotton T-shirt", CLOTHING, 19, 3.6),
            new Product("Slim-fit Jeans", CLOTHING, 69, 4.2));

    private record Product(String name, String category, int price, double rating) {
    }

    private record PriceRange(int min, int max) {
    }

    private record SearchCriteria(String keyword, String category, PriceRange price, Double minRating) {
    }

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        RXTextField keywordField = new RXTextField();
        keywordField.setPromptText("Search products");

        RXSegmentedControl<String> categoryControl = new RXSegmentedControl<>(
                RXSegmentedItem.of(ALL_CATEGORIES, "All"),
                RXSegmentedItem.of(ELECTRONICS, "Electronics"),
                RXSegmentedItem.of(BOOKS, "Books"),
                RXSegmentedItem.of(CLOTHING, "Clothing"));

        RXRangeSlider priceSlider = new RXRangeSlider(0.0, MAX_PRICE, 0.0, MAX_PRICE);
        priceSlider.setMajorTickUnit(500.0);
        priceSlider.setMinorTickCount(4);
        priceSlider.setSnapToTicks(true);
        priceSlider.setShowTickMarks(true);
        priceSlider.setShowTickLabels(true);
        priceSlider.setLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number value) {
                return "$" + value.intValue();
            }

            @Override
            public Number fromString(String text) {
                return Double.valueOf(text.substring(1));
            }
        });
        GridPane.setHgrow(priceSlider, Priority.ALWAYS);

        RXRating minRatingControl = new RXRating();
        minRatingControl.setStep(RXRating.Step.HALF);
        Label minRatingLabel = new Label();
        minRatingLabel.textProperty().bind(Bindings.createStringBinding(() -> {
            Double value = minRatingControl.getValue();
            return value == null ? "Any rating" : String.format(Locale.ROOT, "%.1f and up", value);
        }, minRatingControl.valueProperty()));
        HBox ratingRow = new HBox(10.0, minRatingControl, minRatingLabel);
        ratingRow.setAlignment(Pos.CENTER_LEFT);

        GridPane filters = new GridPane();
        filters.setHgap(12.0);
        filters.setVgap(10.0);
        filters.addRow(0, new Label("Keyword"), keywordField);
        filters.addRow(1, new Label("Category"), categoryControl);
        filters.addRow(2, new Label("Price"), priceSlider);
        filters.addRow(3, new Label("Rating"), ratingRow);

        RXListView<Product> resultList = new RXListView<>();
        resultList.setFixedCellSize(52.0);
        resultList.setCellFactory(view -> new ProductCell());
        RXPlaceholder emptyView = new RXPlaceholder("No product matches these filters");
        RXButton retryButton = new RXButton("Retry");
        RXPlaceholder errorView = new RXPlaceholder("Search failed");
        errorView.getActions().add(retryButton);

        RXStatePane results = new RXStatePane();
        results.setContent(resultList);
        results.setEmptyContent(emptyView);
        results.setErrorContent(errorView);
        results.setLoadingText("Searching...");
        VBox.setVgrow(results, Priority.ALWAYS);

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("hint");

        RXObservableStream<String> keyword = RXStreams.values(keywordField.textProperty(), true)
                .debounce(Duration.millis(300))
                .map(String::trim)
                .distinctUntilChanged();
        RXObservableStream<PriceRange> price = RXStreams.combineLatest(
                        RXStreams.values(priceSlider.lowValueProperty(), true),
                        RXStreams.values(priceSlider.highValueProperty(), true),
                        (low, high) -> new PriceRange(low.intValue(), high.intValue()))
                .debounce(Duration.millis(200))
                .distinctUntilChanged();
        // Every click on Retry passes the current criteria through once more.
        RXObservableStream<Boolean> retries = RXStreams.events(retryButton, ActionEvent.ACTION)
                .map(event -> Boolean.TRUE)
                .startWith(Boolean.TRUE);

        subscription = RXStreams.combineLatest(
                        keyword,
                        RXStreams.values(categoryControl.valueProperty(), true),
                        price,
                        RXStreams.values(minRatingControl.valueProperty(), true),
                        retries,
                        (text, category, range, minRating, retry) ->
                                new SearchCriteria(text, category, range, minRating))
                .switchMapAsync(ProductFilterDemo::searchProducts, results::setLoading)
                .subscribe(
                        products -> {
                            resultList.getItems().setAll(products);
                            if (products.isEmpty()) {
                                results.showEmpty();
                            } else {
                                results.showContent();
                            }
                            statusLabel.setText(products.size() + " of " + PRODUCTS.size() + " products");
                        },
                        error -> {
                            errorView.setDescription(error.getMessage());
                            results.showError();
                            statusLabel.setText("");
                        });

        VBox root = new VBox(DemoSupport.header("Product search with filters",
                "Change several filters quickly: only the answer to the last combination is shown. "
                        + "About one search in ten fails on purpose."),
                filters, results, statusLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 560.0, 680.0));
        primaryStage.setTitle("RXStreams - Product Filters");
        primaryStage.show();
    }

    private static CompletableFuture<List<Product>> searchProducts(SearchCriteria criteria) {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(300, 800);
            if (DemoSupport.fails(FAILURE_RATE)) {
                throw new IllegalStateException("The catalog service did not answer. (Simulated failure)");
            }
            String needle = criteria.keyword().toLowerCase(Locale.ROOT);
            return PRODUCTS.stream()
                    .filter(product -> product.name().toLowerCase(Locale.ROOT).contains(needle))
                    .filter(product -> ALL_CATEGORIES.equals(criteria.category())
                            || product.category().equals(criteria.category()))
                    .filter(product -> product.price() >= criteria.price().min()
                            && product.price() <= criteria.price().max())
                    .filter(product -> criteria.minRating() == null || product.rating() >= criteria.minRating())
                    .toList();
        });
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
    }

    /**
     * Launches the demo.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }

    // Row nodes are created once per cell; updateItem runs on every re-bind.
    private static final class ProductCell extends RXListCell<Product> {

        private final Label name = new Label();
        private final Label details = new Label();
        private final RXRating rating = new RXRating();
        private final Label ratingValue = new Label();
        private final HBox row;

        private ProductCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            name.getStyleClass().add("title");
            details.getStyleClass().add("hint");
            rating.setReadOnly(true);
            VBox text = new VBox(2.0, name, details);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            row = new HBox(8.0, text, spacer, rating, ratingValue);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("product-row");
        }

        @Override
        protected void updateItem(Product product, boolean empty) {
            super.updateItem(product, empty);
            if (empty || product == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            name.setText(product.name());
            details.setText(product.category() + " · $" + product.price());
            rating.setValue(product.rating());
            ratingValue.setText(String.format(Locale.ROOT, "%.1f", product.rating()));
            setGraphic(row);
        }
    }
}
