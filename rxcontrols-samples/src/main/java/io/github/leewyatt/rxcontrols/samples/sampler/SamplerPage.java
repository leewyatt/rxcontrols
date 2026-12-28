package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXPopupMenu;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleCard;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleContent;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleGallery;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleLifecycle;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * One component page: a header with the name, the badges, a one-line description and the
 * launchers, then the body.
 *
 * <p>A page with sample content shows example cards and a "when to use" note; its demo
 * and showcase open in their own windows. A page without it still hosts each variant's
 * showcase, with a switch between the variants. A variant's playground is built the first
 * time it is shown and then kept for the life of the page.
 *
 * <p>The page is shown while it is in a scene: the sampler adds it when the transition
 * to it starts and removes it when the transition away from it ends. The sampler
 * disposes the page when it drops the page from its cache or closes.</p>
 */
final class SamplerPage extends BorderPane {

    private static final Logger LOG = Logger.getLogger(SamplerPage.class.getName());
    // On wide screens the cards would stretch around controls of a fixed size; past this
    // width the page content stays centered instead of growing.
    private static final double CONTENT_MAX_WIDTH = 1440.0;

    private final Map<SamplerVariant, Node> playgrounds = new HashMap<>();
    private final Map<SamplerVariant, String> descriptions = new HashMap<>();

    private final SamplerEntry entry;
    private final SampleLifecycle lifecycle = new SampleLifecycle();
    private final SampleContent samples;
    // Selectable, so a page name can be copied as easily as it is read.
    private final RXTextView title = new RXTextView();
    private final Label description = new Label();
    private final Button demoButton = launcherButton(msg("page.demo"));
    // Takes the place of the demo button when the variant has several demos.
    private final RXMenuButton demoMenu = launcherMenu(msg("page.demo"));
    private final Button showcaseButton = launcherButton(msg("page.showcase"));
    private final StackPane body = new StackPane();

    private ScrollPane examples;
    private SamplerVariant variant;

    /**
     * Creates the page of one entry.
     *
     * @param entry   the entry
     * @param entries all entries, where the related components are looked up
     * @param open    opens the page of a related component
     */
    SamplerPage(SamplerEntry entry, List<SamplerEntry> entries, Consumer<SamplerEntry> open) {
        this.entry = entry;
        this.samples = loadSamples(entry, lifecycle);
        getStyleClass().add("sampler-page");
        title.getStyleClass().add("page-title");
        title.setMinWidth(Region.USE_PREF_SIZE);
        description.getStyleClass().add("page-description");
        description.setWrapText(true);
        body.getStyleClass().add("page-body");

        demoButton.setOnAction(event -> launch(variant.demos().get(0)));
        showcaseButton.setOnAction(event -> launch(variant.showcase(), variant.typeName() + " showcase"));

        // On a narrow page the badges wrap before the title or the launchers lose room.
        FlowPane badges = new FlowPane(6.0, 5.0);
        badges.setAlignment(Pos.CENTER_LEFT);
        badges.setPrefWrapLength(0.0);
        badges.setMinWidth(0.0);
        for (SamplerBadge badge : entry.badges()) {
            badges.getChildren().add(badge.createLabel());
        }
        HBox.setHgrow(badges, Priority.ALWAYS);
        HBox titleRow = new HBox(10.0, title, badges, showcaseButton, demoButton, demoMenu);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        HBox.setHgrow(description, Priority.ALWAYS);
        description.setMaxWidth(Double.MAX_VALUE);
        HBox descriptionRow = new HBox(24.0, description);
        if (!SamplerRelations.of(entry.key()).isEmpty()) {
            descriptionRow.getChildren().add(relatedLink(entry, entries, open));
        }

        VBox header = new VBox(6.0, titleRow, descriptionRow);
        if (samples != null) {
            if (samples.stylesheet() != null) {
                getStylesheets().add(samples.stylesheet());
            }
            title.setText(entry.name());
            description.setText(samples.description());
            if (!samples.whenToUse().isEmpty()) {
                Node when = whenToUse(samples.whenToUse());
                header.getChildren().add(when);
                VBox.setMargin(when, new Insets(8.0, 0.0, 0.0, 0.0));
            }
            examples = buildExamples();
        }
        // The examples show every variant at once; only a showcase page switches between them.
        if (samples == null && entry.variants().size() > 1) {
            Node variantSwitch = buildVariantSwitch(entry);
            header.getChildren().add(variantSwitch);
            VBox.setMargin(variantSwitch, new Insets(10.0, 0.0, 0.0, 0.0));
        }
        header.setMaxWidth(CONTENT_MAX_WIDTH);
        // The header rule spans the page; its content lines up with the examples below.
        VBox headerBand = new VBox(header);
        headerBand.setAlignment(Pos.TOP_CENTER);
        headerBand.getStyleClass().add("page-header");

        setTop(headerBand);
        setCenter(body);
        showVariant(entry.variants().get(0));

        sceneProperty().addListener((obs, old, scene) -> {
            if (scene == null) {
                lifecycle.hide();
            } else {
                lifecycle.show();
            }
        });
    }

    /**
     * Ends the life of the page; its examples stop for good.
     */
    void dispose() {
        lifecycle.dispose();
    }

    /**
     * Returns the node a snapshot of the page renders: all examples, including those
     * scrolled out of view, or the variant on display on a page without examples.
     *
     * @return the node to snapshot
     */
    Node snapshotArea() {
        return examples != null ? examples.getContent() : body;
    }

    private static Hyperlink relatedLink(SamplerEntry entry, List<SamplerEntry> entries,
                                         Consumer<SamplerEntry> open) {
        Region arrow = new Region();
        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        Hyperlink link = new Hyperlink(msg("page.related"), arrow);
        link.setContentDisplay(ContentDisplay.RIGHT);
        link.getStyleClass().add("related-link");
        link.setMinWidth(Region.USE_PREF_SIZE);

        RXPopover popover = new RXPopover();
        popover.setPlacement(RXPlacement.BOTTOM_END);
        link.setOnAction(event -> {
            if (popover.getContent() == null) {
                popover.setContent(new SamplerRelatedCard(entry, entries, related -> {
                    popover.hide();
                    open.accept(related);
                }));
            }
            popover.toggle(link);
        });
        return link;
    }

    private Node buildVariantSwitch(SamplerEntry entry) {
        RXSegmentedControl<SamplerVariant> variants = new RXSegmentedControl<>();
        variants.getStyleClass().add("variant-switch");
        for (SamplerVariant v : entry.variants()) {
            variants.getItems().add(new RXSegmentedItem<>(v, v.label()));
        }
        variants.setValue(entry.variants().get(0));
        variants.valueProperty().addListener((obs, old, picked) -> {
            if (picked != null) {
                showVariant(picked);
            }
        });
        return variants;
    }

    // ==================== Examples ====================

    private static SampleContent loadSamples(SamplerEntry entry, SampleLifecycle life) {
        if (entry.samples() == null) {
            return null;
        }
        try {
            return entry.samples().apply(life);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not build the examples of " + entry.name(), e);
            // Nothing the failed build registered may run behind the fallback page.
            life.dispose();
            return null;
        }
    }

    private ScrollPane buildExamples() {
        boolean single = entry.variants().size() == 1;
        for (SampleCard card : samples.cards()) {
            if (!single && card.getType() != null) {
                card.setLinks(cardLinks(card.getType()));
            }
        }
        SampleCard filler = samples.cards().stream().filter(SampleCard::isFillPageHeight).findFirst().orElse(null);
        List<SampleCard> grid = samples.cards().stream().filter(card -> card != filler).toList();
        VBox content = new VBox(SampleGallery.GAP);
        if (!grid.isEmpty()) {
            RXRow gallery = SampleGallery.create(grid);
            gallery.setMaxWidth(CONTENT_MAX_WIDTH);
            content.getChildren().add(gallery);
        }
        content.setAlignment(Pos.TOP_CENTER);
        content.getStyleClass().add("examples");
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("examples-scroll");
        if (filler != null) {
            // The content is stretched to the viewport, but never below its own height, so
            // the spare height goes to the last card and a short page still scrolls.
            Region cell = SampleGallery.cell(filler);
            cell.setMaxWidth(CONTENT_MAX_WIDTH);
            VBox.setVgrow(cell, Priority.ALWAYS);
            content.getChildren().add(cell);
            content.setMinHeight(Region.USE_PREF_SIZE);
            scroll.setFitToHeight(true);
        }
        return scroll;
    }

    private Node[] cardLinks(Class<?> type) {
        for (SamplerVariant v : entry.variants()) {
            if (v.type() != type) {
                continue;
            }
            Hyperlink demo = new Hyperlink(msg("page.demoLink"));
            if (v.demos().size() > 1) {
                RXPopupMenu menu = new RXPopupMenu();
                menu.getItems().setAll(demoItems(v));
                demo.setOnAction(event -> menu.toggle(demo));
            } else if (v.demos().size() == 1) {
                demo.setOnAction(event -> launch(v.demos().get(0)));
            }
            show(demo, !v.demos().isEmpty());
            Hyperlink showcase = new Hyperlink(msg("page.showcaseLink"));
            showcase.setOnAction(event -> launch(v.showcase(), v.typeName() + " showcase"));
            showcase.setVisible(v.showcase() != null);
            showcase.setManaged(v.showcase() != null);
            return new Node[]{demo, showcase};
        }
        return new Node[0];
    }

    private static Node whenToUse(List<String> lines) {
        Label heading = new Label(msg("page.usage"));
        heading.getStyleClass().add("heading");
        VBox box = new VBox(4.0, heading);
        for (String line : lines) {
            Region bullet = new Region();
            bullet.getStyleClass().add("bullet");
            RXSizing.lockToPrefSize(bullet);
            Label text = new Label(line);
            text.setWrapText(true);
            text.setMinHeight(Region.USE_PREF_SIZE);
            HBox row = new HBox(8.0, bullet, text);
            row.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().add(row);
        }
        box.getStyleClass().add("when-to-use");
        return box;
    }

    // ==================== Content ====================

    private void showVariant(SamplerVariant picked) {
        variant = picked;
        boolean launchers = samples == null || entry.variants().size() == 1;
        if (samples == null) {
            playgrounds.computeIfAbsent(picked, this::buildPlayground);
            title.setText(picked.typeName());
            description.setText(descriptions.get(picked));
        }
        show(demoButton, launchers && picked.demos().size() == 1);
        show(demoMenu, launchers && picked.demos().size() > 1);
        if (demoMenu.isVisible()) {
            demoMenu.getItems().setAll(demoItems(picked));
        }
        // A page without examples already hosts the showcase.
        show(showcaseButton, samples != null && launchers && picked.showcase() != null);
        body.getChildren().setAll(samples != null ? examples : playgrounds.get(variant));
    }

    private Node buildPlayground(SamplerVariant v) {
        if (v.showcase() == null) {
            descriptions.put(v, msg("page.defaults"));
            return defaultPreview(v);
        }
        try {
            RXShowcaseApplication showcase = v.showcase().get();
            Node content = showcase.createEmbeddedContent();
            descriptions.put(v, showcase.getShowcaseSubtitle());
            return content;
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not build the showcase of " + v.typeName(), e);
            descriptions.put(v, "");
            return message(msg("page.failed", v.typeName(), e));
        }
    }

    private static Node defaultPreview(SamplerVariant v) {
        Node instance = SamplerInstances.create(v.type());
        if (instance == null) {
            return message(msg("page.noInstance", v.typeName()));
        }
        if (instance instanceof Region region) {
            region.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        }
        StackPane preview = new StackPane(instance);
        preview.getStyleClass().add("preview-pane");
        return preview;
    }

    private static Node message(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("page-message");
        StackPane box = new StackPane(label);
        box.getStyleClass().add("preview-pane");
        return box;
    }

    // ==================== Launchers ====================

    private static Button launcherButton(String text) {
        Region glyph = new Region();
        glyph.getStyleClass().add("open-glyph");
        RXSizing.lockToPrefSize(glyph);
        Button button = new Button(text, glyph);
        button.getStyleClass().add("demo-button");
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    private static RXMenuButton launcherMenu(String text) {
        Region glyph = new Region();
        glyph.getStyleClass().add("open-glyph");
        RXSizing.lockToPrefSize(glyph);
        RXMenuButton button = new RXMenuButton(text, glyph);
        button.getStyleClass().add("demo-button");
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    private static List<RXMenuItem> demoItems(SamplerVariant v) {
        List<RXMenuItem> items = new ArrayList<>();
        for (SamplerVariant.Demo demo : v.demos()) {
            RXMenuItem item = new RXMenuItem(demo.label());
            item.setOnAction(event -> launch(demo));
            items.add(item);
        }
        return items;
    }

    private static void show(Node node, boolean value) {
        node.setVisible(value);
        node.setManaged(value);
    }

    private static Application newInstance(Class<? extends Application> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void launch(SamplerVariant.Demo demo) {
        launch(() -> newInstance(demo.type()), demo.type().getSimpleName());
    }

    private static void launch(Supplier<? extends Application> factory, String name) {
        if (factory == null) {
            return;
        }
        try {
            Application app = factory.get();
            Stage stage = new Stage();
            // The app builds its own scene; it joins the theme the sampler windows share.
            stage.sceneProperty().addListener((obs, old, scene) -> ShowcaseThemes.register(scene));
            app.start(stage);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not start the " + name, e);
            new Alert(Alert.AlertType.ERROR, msg("page.launchFailed", name, e)).show();
        }
    }
}
