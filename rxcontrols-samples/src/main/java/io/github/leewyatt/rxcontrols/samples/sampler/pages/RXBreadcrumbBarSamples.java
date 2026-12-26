package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.event.RXBreadcrumbEvent;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;

/**
 * The RXBreadcrumbBar page: a custom separator with a home icon, shop categories with
 * menus of the next level, a path that refuses to change while there are unsaved edits,
 * a path capped at three visible items, and a file browser whose long path folds into
 * an overflow menu in a narrow window.
 */
public final class RXBreadcrumbBarSamples {

    private static final double FRAME_WIDTH = 440.0;
    private static final double FRAME_HEIGHT = 210.0;

    private static final List<String> DRIVES = List.of("Macintosh HD", "Backup drive");
    private static final Map<String, List<String>> FOLDERS = new LinkedHashMap<>();

    static {
        FOLDERS.put("Macintosh HD", List.of("Applications", "Library", "Users"));
        FOLDERS.put("Backup drive", List.of("2025", "2026"));
        FOLDERS.put("Users", List.of("lee", "Shared"));
        FOLDERS.put("lee", List.of("Documents", "Pictures", "Projects"));
        FOLDERS.put("Projects", List.of("notes-app", "rxcontrols", "website"));
        FOLDERS.put("rxcontrols", List.of("build", "docs", "src"));
        FOLDERS.put("src", List.of("main", "test"));
        FOLDERS.put("main", List.of("java", "resources"));
        FOLDERS.put("java", List.of("Catalog.java", "Sampler.java", "Theme.java"));
        FOLDERS.put("website", List.of("assets", "index.html", "styles.css"));
        FOLDERS.put("Documents", List.of("budget.xlsx", "letter.docx"));
        FOLDERS.put("Pictures", List.of("beach.png", "city.png"));
    }

    private RXBreadcrumbBarSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXBreadcrumbBar.description"),
                List.of(example("RXBreadcrumbBar.usage1"),
                        example("RXBreadcrumbBar.usage2")),
                List.of(
                        SampleCard.large(example("RXBreadcrumbBar.separatorAndIcons.title"),
                                example("RXBreadcrumbBar.separatorAndIcons.hint"),
                                settings()),
                        SampleCard.large(example("RXBreadcrumbBar.shopCategories.title"),
                                example("RXBreadcrumbBar.shopCategories.hint"),
                                shop()),
                        SampleCard.large(example("RXBreadcrumbBar.unsavedChanges.title"),
                                example("RXBreadcrumbBar.unsavedChanges.hint"),
                                guarded()),
                        SampleCard.large(example("RXBreadcrumbBar.atMostThree.title"),
                                example("RXBreadcrumbBar.atMostThree.hint"),
                                capped()),
                        SampleCard.canvas(example("RXBreadcrumbBar.fileBrowser.title"),
                                example("RXBreadcrumbBar.fileBrowser.hint"),
                                files())),
                NavKit.STYLESHEET);
    }

    // ==================== File browser ====================

    private static Node files() {
        ObservableList<String> path = FXCollections.observableArrayList(
                "Macintosh HD", "Users", "lee", "Projects", "rxcontrols", "src", "main", "java");
        RXBreadcrumbBar<String> wide = fileBar(path);
        RXBreadcrumbBar<String> narrow = fileBar(path);
        narrow.setMaxWidth(300.0);

        VBox list = new VBox(2.0);
        list.setPadding(new Insets(8.0, 12.0, 12.0, 12.0));
        Runnable fill = () -> {
            list.getChildren().clear();
            String current = path.get(path.size() - 1);
            List<String> children = FOLDERS.getOrDefault(current, List.of());
            if (children.isEmpty()) {
                list.getChildren().add(text(ui("RXBreadcrumbBar.thisFolderIsEmpty"), "muted"));
            }
            for (String child : children) {
                list.getChildren().add(fileRow(child, path));
            }
        };
        path.addListener((ListChangeListener<String>) change -> fill.run());
        fill.run();

        VBox bars = new VBox(6.0, text(ui("RXBreadcrumbBar.fullWidth"), "muted"), wide,
                text(ui("RXBreadcrumbBar.inA300PxPanel"), "muted"), narrow);
        VBox.setMargin(narrow, new Insets(0.0, 0.0, 2.0, 0.0));
        bars.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(list);
        window.setTop(bars);
        return wideFrame(300.0, window);
    }

    private static RXBreadcrumbBar<String> fileBar(ObservableList<String> path) {
        RXBreadcrumbBar<String> bar = new RXBreadcrumbBar<>();
        bar.setItems(path);
        bar.setAutoNavigate(true);
        bar.setGraphicFactory(name -> DRIVES.contains(name) ? icon("drive-icon") : icon("folder-icon", "amber"));
        bar.setChildrenFactory(p -> p.isEmpty() ? DRIVES : folderChildren(p.get(p.size() - 1)));
        return bar;
    }

    private static List<String> folderChildren(String folder) {
        List<String> result = new ArrayList<>();
        for (String child : FOLDERS.getOrDefault(folder, List.of())) {
            if (!child.contains(".")) {
                result.add(child);
            }
        }
        return result;
    }

    private static Node fileRow(String name, ObservableList<String> path) {
        boolean file = name.contains(".");
        HBox row = new HBox(10.0, file ? icon("file-icon", "sky") : icon("folder-icon", "amber"),
                text(name, "copy"), spacer(), text(file ? ui("RXBreadcrumbBar.fileSize") : ui("RXBreadcrumbBar.folder"), "muted"));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("list-row");
        if (!file) {
            row.getStyleClass().add("clickable");
            row.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> path.add(name));
        }
        return row;
    }

    // ==================== Shop categories ====================

    private static Node shop() {
        Map<String, List<String>> categories = new LinkedHashMap<>();
        categories.put(ui("RXBreadcrumbBar.shop"), List.of(ui("common.electronics"), ui("RXBreadcrumbBar.homeGarden"),
                ui("common.sports")));
        categories.put(ui("common.electronics"), List.of(ui("common.laptops"), ui("common.phones"),
                ui("RXBreadcrumbBar.cameras"), ui("common.audio")));
        categories.put(ui("common.laptops"), List.of(ui("RXBreadcrumbBar.ultrabooks"), ui("RXBreadcrumbBar.gaming"),
                ui("RXBreadcrumbBar.workstations")));
        categories.put(ui("common.phones"), List.of("Android", "iPhone"));
        categories.put(ui("common.audio"), List.of(ui("common.headphones"), ui("common.speakers")));
        categories.put(ui("RXBreadcrumbBar.homeGarden"), List.of(ui("common.kitchen"), ui("RXBreadcrumbBar.lighting"),
                ui("RXBreadcrumbBar.plants")));
        categories.put(ui("common.sports"), List.of(ui("common.running"), ui("common.cycling"), ui("RXBreadcrumbBar.camping")));
        RXBreadcrumbBar<String> bar = new RXBreadcrumbBar<>(ui("RXBreadcrumbBar.shop"), ui("common.electronics"), ui("common.laptops"));
        bar.setBranchMode(RXBreadcrumbBar.BranchMode.CHILDREN);
        bar.setAutoNavigate(true);
        bar.setChildrenFactory(p -> p.isEmpty() ? List.of() : categories.getOrDefault(p.get(p.size() - 1), List.of()));

        Label title = text("", "page-title");
        Label count = text("", "muted");
        Runnable update = () -> {
            String current = bar.getItems().get(bar.getItems().size() - 1);
            title.setText(current);
            count.setText(ui("common.products").formatted(current.length() * 37 % 300 + 24));
        };
        bar.getItems().addListener((ListChangeListener<String>) change -> update.run());
        update.run();
        HBox products = new HBox(10.0, product(ui("RXBreadcrumbBar.bestSeller"), "amber"), product(ui("RXBreadcrumbBar.newIn"), "sky"),
                product(ui("common.onSale"), "pink"));
        VBox body = new VBox(6.0, title, count, products);
        VBox.setMargin(products, new Insets(8.0, 0.0, 0.0, 0.0));
        body.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        return window(bar, body);
    }

    private static Node product(String name, String color) {
        VBox card = new VBox(6.0, icon("photo-icon", color, "large"), text(name, "copy"));
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("product");
        return card;
    }

    // ==================== Unsaved changes ====================

    private static Node guarded() {
        RXBreadcrumbBar<String> bar = new RXBreadcrumbBar<>(ui("common.projects"), ui("RXBreadcrumbBar.website"),
                ui("RXBreadcrumbBar.pages"), ui("common.pricing"));
        RXCheckBox unsaved = new RXCheckBox(ui("RXBreadcrumbBar.unsavedChangesOnThisPage"));
        unsaved.setSelected(true);
        Label message = text(ui("RXBreadcrumbBar.clickWebsiteOrProjectsInThe"), "muted");
        bar.setOnNavigate((RXBreadcrumbEvent<String> event) -> {
            if (unsaved.isSelected()) {
                message.setText(ui("RXBreadcrumbBar.unsavedPage").formatted(
                        bar.getItems().get(bar.getItems().size() - 1)));
                message.getStyleClass().setAll("label", "error-text");
            } else {
                bar.getItems().setAll(event.getPath());
                message.setText(ui("RXBreadcrumbBar.opened").formatted(event.getItem()));
                message.getStyleClass().setAll("label", "muted");
            }
        });
        message.setWrapText(true);
        Label title = text("", "headline");
        title.textProperty().bind(Bindings.format(ui("RXBreadcrumbBar.editingPage"), lastItem(bar)));
        VBox body = new VBox(12.0, title, unsaved, message);
        body.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        return window(bar, body);
    }

    // ==================== Separator and icons ====================

    private static Node settings() {
        RXBreadcrumbBar<String> bar = new RXBreadcrumbBar<>(ui("common.home"), ui("common.settings"), ui("common.account"),
                ui("common.security"));
        bar.setAutoNavigate(true);
        bar.setSeparatorFactory(() -> icon("chevron-icon", "separator-glyph"));
        bar.setGraphicFactory(name -> ui("common.home").equals(name) ? icon("home-icon") : null);
        bar.getStyleClass().add("chevrons");

        Label title = text("", "page-title");
        title.textProperty().bind(lastItem(bar));
        VBox body = new VBox(8.0, title, text(ui("RXBreadcrumbBar.clickAnEarlierItemToGo"), "muted"));
        body.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        return window(bar, body);
    }

    private static StringBinding lastItem(RXBreadcrumbBar<String> bar) {
        return Bindings.createStringBinding(
                () -> bar.getItems().isEmpty() ? "" : bar.getItems().get(bar.getItems().size() - 1), bar.getItems());
    }

    // ==================== At most three ====================

    private static Node capped() {
        RXBreadcrumbBar<String> bar = new RXBreadcrumbBar<>(
                ui("common.company"), ui("common.engineering"), ui("common.platform"), ui("common.payments"),
                        ui("RXBreadcrumbBar.apiTeam"));
        bar.setMaxVisibleItems(3);
        bar.setAutoNavigate(true);
        HBox people = new HBox(6.0);
        String[] colors = {"teal", "orange", "violet", "sky"};
        String[] initials = {"LW", "AK", "MR", "JS"};
        for (int i = 0; i < colors.length; i++) {
            Label avatar = text(initials[i], "avatar", colors[i]);
            avatar.setAlignment(Pos.CENTER);
            avatar.setMinSize(32.0, 32.0);
            avatar.setMaxSize(32.0, 32.0);
            people.getChildren().add(avatar);
        }
        Label title = text("", "page-title");
        title.textProperty().bind(lastItem(bar));
        VBox body = new VBox(10.0, title, text(ui("RXBreadcrumbBar.4Members"), "muted"), people);
        body.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        return window(bar, body);
    }

    // ==================== Shared ====================

    private static Node window(RXBreadcrumbBar<String> bar, Node body) {
        HBox top = new HBox(bar);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("frame-bar");
        BorderPane window = new BorderPane(body);
        window.setTop(top);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, window);
    }
}
