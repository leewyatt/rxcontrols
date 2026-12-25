package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPagedPane.PaginationSide;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXMasonryPane;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.PagingKit.Order;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.PagingKit.PretendServer;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.picker;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXPagedPane page: a photo wall in a masonry pane whose album picker reloads the first
 * page, a gradient catalog in a tile pane whose loading overlay waits for slow answers, the
 * order table with errors, retry and deleting rows, contacts in an RXListView that switch
 * between two sources and can stop a load, and a time zone search in a ListView with an empty
 * view of its own. Each card's content shows {@code getItems()}; the panes turn each page
 * into their children.
 */
public final class RXPagedPaneSamples {

    private static final String CAROUSEL_PHOTO = "/io/github/leewyatt/rxcontrols/samples/demo/carousel/images/%d.png";
    private static final double[] PHOTO_HEIGHTS = {120.0, 170.0, 100.0, 150.0, 110.0, 160.0, 130.0};
    private static final String[] MOODS = {"Coral", "Misty", "Golden", "Velvet", "Arctic", "Ember", "Lagoon",
        "Dusky", "Citrus", "Orchid", "Sage", "Cobalt"};
    private static final String[] SCENES = {"Dawn", "Harbor", "Meadow", "Canyon", "Lantern", "Glacier",
        "Orchard", "Tide", "Nebula", "Garden", "Dune", "Reef", "Aurora", "Prairie", "Summit", "Bay", "Grove",
        "Delta", "Mesa", "Fjord"};
    private static final String[] FIRST_NAMES = {"Ava", "Ben", "Chloe", "Daniel", "Emma", "Felix", "Grace",
        "Hugo", "Iris", "Jonas", "Kira", "Leo", "Mia", "Noah", "Olivia"};
    private static final String[] LAST_NAMES = {"Adams", "Brooks", "Chen", "Diaz", "Evans", "Fischer", "Garcia",
        "Hayes", "Ito", "Johnson", "Kim", "Lopez"};
    private static final String[] COMPANY_WORDS = {"North", "Blue", "Bright", "Silver", "Green", "Iron",
        "Summit", "Harbor", "Maple"};
    private static final String[] COMPANY_TRADES = {"Supply", "Logistics", "Foods", "Textiles", "Parts"};
    private static final String[] AVATAR_COLORS = {"rose", "orange", "teal", "sky", "violet", "pink"};
    private static final List<String> ZONE_REGIONS = List.of("Africa/", "America/", "Antarctica/", "Asia/",
        "Atlantic/", "Australia/", "Europe/", "Indian/", "Pacific/");

    private RXPagedPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXPagedPane.description"),
                List.of(example("RXPagedPane.usage1"),
                        example("RXPagedPane.usage2")),
                List.of(
                        SampleCard.canvas(example("RXPagedPane.photoWall.title"),
                                example("RXPagedPane.photoWall.hint"),
                                photoWall()),
                        SampleCard.canvas(example("RXPagedPane.gradientCatalog.title"),
                                example("RXPagedPane.gradientCatalog.hint"),
                                gradientCatalog()),
                        SampleCard.canvas(example("RXPagedPane.orderTable.title"),
                                example("RXPagedPane.orderTable.hint"),
                                orderTable()),
                        SampleCard.canvas(example("RXPagedPane.contacts.title"),
                                example("RXPagedPane.contacts.hint"),
                                contacts()),
                        SampleCard.canvas(example("RXPagedPane.timeZoneSearch.title"),
                                example("RXPagedPane.timeZoneSearch.hint"),
                                timeZones())),
                NavKit.STYLESHEET);
    }

    // ==================== Photo wall ====================

    private record Photo(int number, String title, String album, int image, double height) {
    }

    private static Node photoWall() {
        String[][] photoTitles = {
            {ui("common.palmBeach"), ui("common.turquoiseBay"), ui("RXPagedPane.lowTide")},
            {ui("common.mapleBridge"), ui("common.oldBridge"), ui("RXPagedPane.redCanopy")},
            {ui("common.riverWalk"), ui("RXPagedPane.autumnBank"), ui("RXPagedPane.quietRiver")},
            {ui("common.cherryLane"), ui("common.blossomPath"), ui("RXPagedPane.pinkMorning")},
            {ui("RXPagedPane.hiddenFalls"), ui("RXPagedPane.mossyStones"), ui("RXPagedPane.forestPool")},
            {ui("RXPagedPane.lotusPond"), ui("RXPagedPane.lilyPads"), ui("RXPagedPane.summerBloom")}};
        String[] photoAlbums = {ui("RXPagedPane.coast"), ui("RXPagedPane.autumn"), ui("RXPagedPane.autumn"),
                ui("RXPagedPane.blossom"), ui("RXPagedPane.forest"), ui("RXPagedPane.blossom")};
        List<Photo> photos = new ArrayList<>();
        for (int i = 0; i < 72; i++) {
            int image = i % photoAlbums.length;
            photos.add(new Photo(i + 1, photoTitles[image][i / photoAlbums.length % 3], photoAlbums[image],
                    image + 1, PHOTO_HEIGHTS[i % PHOTO_HEIGHTS.length]));
        }
        PretendServer<Photo> server = new PretendServer<>(photos, 500);

        RXPagedPane<Photo> paged = new RXPagedPane<>();
        paged.getModel().setPageSize(12);
        paged.setPaginationHalignment(HPos.CENTER);
        paged.setPadding(new Insets(12.0));
        RXPlaceholder empty = new RXPlaceholder(ui("RXPagedPane.noPhotosInThisAlbumYet"), icon("folder-icon", "large"));
        empty.setDescription(ui("RXPagedPane.pickAnotherAlbum"));
        paged.getStatePane().setEmptyContent(empty);

        RXMasonryPane wall = new RXMasonryPane();
        wall.setColumnWidth(150.0);
        wall.setHgap(10.0);
        wall.setVgap(10.0);
        paged.setContent(scrolled(wall, paged.getItems(), RXPagedPaneSamples::photoTile));

        String all = ui("common.all");
        String[] album = {all};
        RXSegmentedControl<String> albums = picker(value -> {
            album[0] = value;
            paged.reloadFirstPage();
        }, all, ui("RXPagedPane.coast"), ui("RXPagedPane.autumn"), ui("RXPagedPane.blossom"),
                ui("RXPagedPane.forest"), ui("RXPagedPane.night"));
        // Set last: it loads the first page. The album is read on the FX thread when a request
        // is made; the filter the server runs holds only its name.
        paged.setPageFactory(request -> {
            String wanted = album[0];
            return server.find(request, photo -> all.equals(wanted) || photo.album().equals(wanted));
        });

        HBox header = new HBox(albums);
        header.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(paged);
        window.setTop(header);
        return wideFrame(560.0, window);
    }

    private static Node photoTile(Photo photo) {
        RXImageView image = new RXImageView(photoImage(photo.image()));
        image.setPrefHeight(photo.height());
        image.setMinHeight(photo.height());
        image.setImageRadius(8.0);
        Label number = text(ui("RXPagedPane.photoNumber").formatted(photo.number()), "muted");
        number.setMinWidth(Region.USE_PREF_SIZE);
        HBox caption = new HBox(6.0, wrapped(photo.title(), "copy"), spacer(), number);
        caption.setAlignment(Pos.BASELINE_LEFT);
        return new VBox(6.0, image, caption);
    }

    private static Image photoImage(int number) {
        // The first four are the shared landscapes; the carousel demo adds two more.
        return number <= 4 ? SampleImages.scenery(number) : SampleImages.image(String.format(CAROUSEL_PHOTO, number));
    }

    // ==================== Gradient catalog ====================

    private record Swatch(int number, String name, Color from, Color to) {
    }

    private static Node gradientCatalog() {
        List<Swatch> swatches = new ArrayList<>();
        for (int i = 0; i < MOODS.length * SCENES.length; i++) {
            double hue = i * 137.508 % 360.0;
            Color from = Color.hsb(hue, 0.5 + i % 3 * 0.1, 0.96);
            Color to = Color.hsb((hue + 35.0 + i % 5 * 12.0) % 360.0, 0.75, 0.78 - i % 4 * 0.05);
            swatches.add(new Swatch(i + 1, MOODS[i % MOODS.length] + " " + SCENES[i / MOODS.length], from, to));
        }
        PretendServer<Swatch> server = new PretendServer<>(swatches, 60, 900);

        RXPagedPane<Swatch> paged = new RXPagedPane<>();
        RXPaginationModel model = paged.getModel();
        RXPagination bar = paged.getPagination();
        bar.getPageSizeOptions().setAll(12, 24, 48);
        model.setPageSize(12);
        bar.setTotalVisible(true);
        bar.setPageSizeSelectorVisible(true);
        paged.setPadding(new Insets(12.0));
        RXStatePane statePane = paged.getStatePane();

        RXTilePane tiles = new RXTilePane();
        tiles.setPrefTileWidth(150.0);
        tiles.setHgap(12.0);
        tiles.setVgap(12.0);
        paged.setContent(scrolled(tiles, paged.getItems(), RXPagedPaneSamples::swatchTile));
        paged.setPageFactory(server);

        RXCheckBox wait = new RXCheckBox(ui("RXPagedPane.wait250MsBeforeCoveringThe"));
        wait.selectedProperty().addListener((observable, was, is) -> {
            // Once shown, the overlay stays a moment, so an answer just after the wait does
            // not make it blink.
            statePane.setLoadingDelay(is ? Duration.millis(250.0) : Duration.ZERO);
            statePane.setLoadingMinDuration(is ? Duration.millis(400.0) : Duration.ZERO);
        });
        wait.setSelected(true);

        HBox header = new HBox(wait);
        header.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(paged);
        window.setTop(header);
        return wideFrame(500.0, window);
    }

    private static Node swatchTile(Swatch swatch) {
        Region sample = new Region();
        sample.setPrefHeight(64.0);
        sample.setMinHeight(64.0);
        LinearGradient gradient = new LinearGradient(0.0, 0.0, 1.0, 1.0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, swatch.from()), new Stop(1.0, swatch.to()));
        sample.setBackground(new Background(new BackgroundFill(gradient, new CornerRadii(8.0), Insets.EMPTY)));
        return new VBox(6.0, sample, text(swatch.name(), "copy-strong"),
                text(hex(swatch.from()) + "  " + hex(swatch.to()), "code", "comment"));
    }

    private static String hex(Color color) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", Math.round(color.getRed() * 255.0),
                Math.round(color.getGreen() * 255.0), Math.round(color.getBlue() * 255.0));
    }

    // ==================== Order table ====================

    private static Node orderTable() {
        PretendServer<Order> server = new PretendServer<>(PagingKit.orders(203), 600);
        RXPagedPane<Order> paged = new RXPagedPane<>();
        RXPaginationModel model = paged.getModel();
        RXPagination bar = paged.getPagination();
        bar.setTotalVisible(true);
        bar.setPageSizeSelectorVisible(true);
        bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);

        TableView<Order> table = PagingKit.orderTable();
        table.setItems(paged.getItems());
        paged.setContent(table);
        paged.setPadding(new Insets(12.0));
        paged.setPageFactory(server);

        RXButton failNext = plain(ui("RXPagedPane.failTheNextRequest"));
        failNext.setOnAction(event -> server.failNext.set(true));
        RXButton delete = plain(ui("RXPagedPane.deleteTheFirstRow"));
        delete.setOnAction(event -> {
            // The rows are the current page's only when no page is loading and the last load
            // did not fail.
            if (paged.getItems().isEmpty() || paged.isLoading() || paged.getError() != null) {
                return;
            }
            int id = paged.getItems().get(0).id();
            server.delete(order -> order.id() == id);
            // Writing the new total first moves the bar off a page that is gone, and that move
            // loads by itself; only when the page stays is a reload needed.
            int pageIndex = model.getCurrentPageIndex();
            model.setTotalItems(model.getTotalItems() - 1);
            if (model.getCurrentPageIndex() == pageIndex) {
                paged.reload();
            }
        });
        RXButton last = plain(ui("RXPagedPane.goToTheLastPage"));
        last.setOnAction(event -> model.setCurrentPageIndex(model.getPageCount() - 1));

        HBox tools = new HBox(8.0, failNext, delete, last);
        tools.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(paged);
        window.setTop(tools);
        return wideFrame(400.0, window);
    }

    // ==================== Contacts ====================

    private record Contact(String name, String detail) {
    }

    private static Node contacts() {
        List<Contact> people = new ArrayList<>();
        for (int i = 0; i < FIRST_NAMES.length * LAST_NAMES.length; i++) {
            String first = FIRST_NAMES[i % FIRST_NAMES.length];
            String last = LAST_NAMES[i / FIRST_NAMES.length];
            people.add(new Contact(first + " " + last,
                    (first + "." + last).toLowerCase(Locale.ROOT) + "@example.com"));
        }
        List<Contact> companies = new ArrayList<>();
        for (String trade : COMPANY_TRADES) {
            for (String word : COMPANY_WORDS) {
                String name = word + " " + trade;
                companies.add(new Contact(name,
                        "orders@" + name.toLowerCase(Locale.ROOT).replace(' ', '-') + ".example"));
            }
        }
        PretendServer<Contact> customerServer = new PretendServer<>(people, 1500);
        PretendServer<Contact> supplierServer = new PretendServer<>(companies, 1500);

        RXPagedPane<Contact> paged = new RXPagedPane<>();
        paged.setPaginationSide(PaginationSide.TOP);
        paged.setPaginationHalignment(HPos.CENTER);
        paged.getPagination().setDisplayMode(DisplayMode.COMPACT);
        paged.getPagination().setTotalVisible(true);
        paged.getModel().setPageSize(5);
        paged.setPadding(new Insets(12.0));
        RXListView<Contact> list = new RXListView<>(paged.getItems());
        // Rows are one line high unless set: the avatar and the two lines need more.
        list.setFixedCellSize(56.0);
        list.setCellFactory(view -> new ContactCell());
        paged.setContent(list);

        // The application keeps the stage it returned, to be able to stop it.
        AtomicReference<CompletableFuture<?>> inFlight = new AtomicReference<>();
        Function<Request, CompletableFuture<Result<Contact>>> customers = request -> {
            CompletableFuture<Result<Contact>> stage = customerServer.apply(request);
            inFlight.set(stage);
            return stage;
        };
        Function<Request, CompletableFuture<Result<Contact>>> suppliers = request -> {
            CompletableFuture<Result<Contact>> stage = supplierServer.apply(request);
            inFlight.set(stage);
            return stage;
        };

        RXPlaceholder failed = new RXPlaceholder();
        RXButton retry = plain(ui("common.retry"));
        retry.setOnAction(event -> paged.reload());
        failed.getActions().add(retry);
        // Written when an error arrives, not cleared with it: the view stays under the overlay
        // while the retry loads.
        paged.errorProperty().addListener((observable, was, is) -> {
            if (is instanceof CancellationException) {
                failed.setTitle(ui("RXPagedPane.loadingStopped"));
                failed.setDescription(ui("RXPagedPane.thePageWasNotLoaded"));
            } else if (is != null) {
                failed.setTitle(ui("RXPagedPane.couldNotLoadTheContacts"));
                failed.setDescription(is.getMessage());
            }
        });
        paged.getStatePane().setErrorContent(failed);

        RXSegmentedControl<String> source = picker(value ->
                paged.setPageFactory(ui("common.customers").equals(value) ? customers : suppliers), ui("common.customers"),
                        ui("RXPagedPane.suppliers"));
        // Set last: it loads the first page.
        paged.setPageFactory(customers);
        RXButton stop = plain(ui("RXPagedPane.stopLoading"));
        stop.setOnAction(event -> inFlight.get().cancel(true));
        stop.disableProperty().bind(paged.loadingProperty().not());
        FocusHandOff.onDisable(stop, source);

        paged.setPaginationLeading(source);
        paged.setPaginationTrailing(stop);
        return wideFrame(440.0, paged);
    }

    private static final class ContactCell extends RXListCell<Contact> {

        private final Label avatar = text("", "avatar");
        private final Label name = text("", "copy-strong");
        private final Label detail = text("", "muted");
        private final HBox row;

        private ContactCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            avatar.setAlignment(Pos.CENTER);
            avatar.setMinSize(32.0, 32.0);
            avatar.setPrefSize(32.0, 32.0);
            avatar.setMaxSize(32.0, 32.0);
            VBox lines = new VBox(2.0, name, detail);
            lines.setAlignment(Pos.CENTER_LEFT);
            row = new HBox(12.0, avatar, lines);
            row.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Contact contact, boolean empty) {
            super.updateItem(contact, empty);
            if (empty || contact == null) {
                setText(null);
                setGraphic(null);
            } else {
                avatar.setText(DataViewKit.initials(contact.name()));
                String color = AVATAR_COLORS[Math.floorMod(contact.name().hashCode(), AVATAR_COLORS.length)];
                DataViewKit.paint(avatar, color);
                name.setText(contact.name());
                detail.setText(contact.detail());
                setGraphic(row);
            }
        }
    }

    // ==================== Time zone search ====================

    private record Zone(String id, String offset) {
    }

    private static Node timeZones() {
        Instant now = Instant.now();
        List<Zone> zones = ZoneId.getAvailableZoneIds().stream()
                .filter(id -> ZONE_REGIONS.stream().anyMatch(id::startsWith))
                .sorted()
                .map(id -> new Zone(id, utcOffset(ZoneId.of(id).getRules().getOffset(now))))
                .toList();
        PretendServer<Zone> server = new PretendServer<>(zones, 350);

        RXPagedPane<Zone> paged = new RXPagedPane<>();
        RXPagination bar = paged.getPagination();
        bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
        bar.setTotalVisible(true);
        paged.setPaginationHalignment(HPos.LEFT);
        paged.setPadding(new Insets(12.0));
        RXPlaceholder empty = new RXPlaceholder(ui("RXPagedPane.noTimeZonesMatch"), icon("search-icon", "large"));
        empty.setDescription(ui("RXPagedPane.tryCity").formatted("Paris", "Lima"));
        paged.getStatePane().setEmptyContent(empty);

        ListView<Zone> list = new ListView<>(paged.getItems());
        list.setCellFactory(view -> new ZoneCell());
        paged.setContent(list);

        RXTextField search = new RXTextField();
        search.setPromptText(ui("RXPagedPane.zoneSearch").formatted("Paris", "New York"));
        HBox.setHgrow(search, Priority.ALWAYS);
        search.textProperty().addListener((observable, was, is) -> paged.reloadFirstPage());
        paged.setPageFactory(request -> {
            String query = search.getText().trim().toLowerCase(Locale.ROOT);
            return server.find(request, zone -> zone.id().replace('_', ' ').toLowerCase(Locale.ROOT).contains(query));
        });

        HBox header = new HBox(search);
        header.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(paged);
        window.setTop(header);
        return wideFrame(420.0, window);
    }

    private static String utcOffset(ZoneOffset offset) {
        return offset.equals(ZoneOffset.UTC) ? "UTC" : "UTC" + offset.getId();
    }

    private static final class ZoneCell extends ListCell<Zone> {

        private final Label name = text("", "copy");
        private final Label offset = text("", "muted");
        private final HBox row = new HBox(8.0, name, spacer(), offset);

        private ZoneCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            row.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Zone zone, boolean empty) {
            super.updateItem(zone, empty);
            if (empty || zone == null) {
                setText(null);
                setGraphic(null);
            } else {
                name.setText(zone.id().replace('_', ' '));
                offset.setText(zone.offset());
                setGraphic(row);
            }
        }
    }

    // ==================== Panes ====================

    /**
     * Puts a pane in a scroll pane and gives it a child per row of each page that arrives; a
     * page arrives as one change of the list. The scroll pane goes back to the top for each
     * page.
     */
    private static <T> ScrollPane scrolled(Pane pane, ObservableList<T> rows, Function<T, Node> child) {
        pane.setPadding(new Insets(2.0));
        ScrollPane scroll = new ScrollPane(pane);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("plain");
        rows.addListener((ListChangeListener<T>) change -> {
            pane.getChildren().setAll(rows.stream().map(child).toList());
            scroll.setVvalue(0.0);
        });
        return scroll;
    }
}
