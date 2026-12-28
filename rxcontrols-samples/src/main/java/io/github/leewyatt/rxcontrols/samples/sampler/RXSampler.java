package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTransitionPane;
import io.github.leewyatt.rxcontrols.animation.page.AnimBlend;
import io.github.leewyatt.rxcontrols.animation.page.AnimCards;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimFlip;
import io.github.leewyatt.rxcontrols.animation.page.AnimFold;
import io.github.leewyatt.rxcontrols.animation.page.AnimZoom;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes.ThemeChoice;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Transform;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * Browse components by category or search the sidebar. Each page offers examples
 * or a playground, with links to available demos and showcases. The sampler keeps
 * only the current page and a few recently visited pages in memory.
 */
public class RXSampler extends Application {

    private static final Logger LOG = Logger.getLogger(RXSampler.class.getName());
    private static final int PAGE_CACHE_SIZE = 4;
    private static final PseudoClass CURRENT = PseudoClass.getPseudoClass("current");
    private static final Duration LANGUAGE_FADE_DURATION = Duration.millis(240.0);
    // A quick fade keeps navigation snappy. The other effects need more time to read.
    private static final Duration FADE_DURATION = Duration.millis(180.0);
    private static final Duration EFFECT_DURATION = Duration.millis(520.0);
    private static final KeyCombination SEARCH_KEYS =
            new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination COMMAND_KEYS =
            new KeyCodeCombination(KeyCode.P, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);

    private static final String FADE = "transition.fade";

    private final SamplerPreferences preferences;
    private List<SamplerEntry> entries;
    // In access order the eldest page is never the one on display or the one fading out,
    // which was shown just before it, so a dropped page is out of view when disposed.
    private final Map<SamplerEntry, Node> pages = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SamplerEntry, Node> eldest) {
            if (size() <= PAGE_CACHE_SIZE) {
                return false;
            }
            dispose(eldest.getValue());
            return true;
        }
    };

    private RXTransitionPane languageHost;
    private RXTransitionPane host;
    // The path is the category followed by the entry, so the item type is their common one.
    private RXBreadcrumbBar<Object> crumbs;
    private Button previous;
    private Button next;
    private Label position;
    private RXCommandPalette palette;
    private Button commandsButton;
    private RXMenuButton languageButton;
    private Label commandKeys;
    private final Map<String, Runnable> transitions = new LinkedHashMap<>();

    private SamplerNav nav;
    private SamplerEntry current;
    private Button currentTransition;
    private String transitionKey;
    private final Runnable showPalette = () -> palette.show(commandsButton);

    /** Creates a sampler that remembers this user's language, theme and page transition. */
    public RXSampler() {
        this(SamplerPreferences.forUser());
    }

    RXSampler(SamplerPreferences preferences) {
        this.preferences = preferences;
    }

    /** {@inheritDoc} */
    @Override
    public void init() {
        SamplerLanguage language = preferences.language();
        Locale format = Locale.getDefault(Locale.Category.FORMAT);
        Locale.setDefault(language.locale);
        // FORMAT also supplies month and weekday names. An unsupported language
        // maps to English in the menu but would still supply its own calendar text.
        if (format.getLanguage().equals(language.locale.getLanguage()) && SamplerLanguage.from(format) == language) {
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void start(Stage stage) {
        ShowcaseThemes.apply(preferences.theme());
        transitionKey = preferences.transitionKey();
        stage.setMinWidth(960.0);
        stage.setMinHeight(600.0);
        languageHost = new RXTransitionPane();
        // A unit zoom fades only the front layer, keeping shared colors constant.
        languageHost.setAnimation(new AnimZoom(1.0));
        languageHost.setAnimationDuration(LANGUAGE_FADE_DURATION);
        Scene scene = new Scene(languageHost, 1360, 860);
        scene.getStylesheets().addAll(RXShowcaseApplication.shellStylesheet(),
                RXSampler.class.getResource("rx-sampler.css").toExternalForm());
        // Some page animations of the carousel showcase rotate in 3D.
        scene.setCamera(new PerspectiveCamera());
        // Scene accelerators also run while the palette is open, over the page.
        scene.getAccelerators().put(SEARCH_KEYS, () -> {
            if (!palette.isShowing()) {
                nav.focusSearch();
            }
        });
        scene.getAccelerators().putIfAbsent(COMMAND_KEYS, showPalette);
        stage.setOnHidden(event -> {
            scene.getAccelerators().remove(COMMAND_KEYS, showPalette);
            disposePages();
            languageHost.setContent(null);
        });
        stage.setScene(scene);
        languageHost.setContent(buildView(stage, 0));
        stage.show();

        // The first view is laid out by show(). For later views, finish the costly
        // first layout while the old view still covers it, before the fade clock starts.
        languageHost.setOnContentOpening(event -> {
            languageHost.applyCss();
            languageHost.layout();
        });
    }

    private RXOverlayPane buildView(Stage stage, int index) {
        entries = SamplerCatalog.entries();
        host = new RXTransitionPane();
        crumbs = new RXBreadcrumbBar<>();
        previous = new Button();
        next = new Button();
        position = new Label();
        commandsButton = new Button();
        commandKeys = new Label(COMMAND_KEYS.getDisplayText());
        palette = new RXCommandPalette();
        nav = new SamplerNav(entries);
        nav.currentProperty().addListener((obs, old, entry) -> show(entry));

        host.getStyleClass().add("page-host");

        BorderPane main = new BorderPane(host);
        main.getStyleClass().add("sampler-main");
        main.setTop(buildTopBar(stage));
        main.setBottom(buildPager());

        BorderPane root = new BorderPane(main);
        root.getStyleClass().add("sampler");
        root.setLeft(nav);

        palette.getStyleClass().add("sampler-commands");
        palette.getCommands().setAll(SamplerCommands.create(entries, this::reveal, this::chooseTheme, transitions));
        // Taken keys stay with what took them, and the button does not name them.
        boolean keysFree = stage.getScene().getAccelerators().get(COMMAND_KEYS) == showPalette;
        commandKeys.setVisible(keysFree);
        commandKeys.setManaged(keysFree);

        show(entries.get(index));
        stage.setTitle(msg("app.title"));
        RXOverlayPane view = new RXOverlayPane(root);
        // Fill the viewport like a scene root, even below the content minimum.
        view.setMinSize(0, 0);
        return view;
    }

    private void disposePages() {
        palette.close();
        palette.getCommands().clear();
        pages.values().forEach(RXSampler::dispose);
        pages.clear();
    }

    // ==================== Language ====================

    private RXMenuButton buildLanguageButton(Stage stage) {
        SamplerLanguage currentLanguage = SamplerLanguage.current();
        languageButton = new RXMenuButton(currentLanguage.caption, glyph("language-glyph"));
        languageButton.getStyleClass().add("language-button");
        languageButton.setMinWidth(Region.USE_PREF_SIZE);
        String description = msg("app.language") + " · " + currentLanguage.label;
        languageButton.setAccessibleText(description);
        languageButton.setTooltip(new Tooltip(description));

        ToggleGroup group = new ToggleGroup();
        for (SamplerLanguage language : SamplerLanguage.ALL) {
            RXMenuItem item = RXMenuItem.radio(language.label, group);
            item.setKeepOpen(false);
            item.setSelected(language == currentLanguage);
            item.setOnAction(event -> switchLanguage(stage, language));
            languageButton.getItems().add(item);
        }
        return languageButton;
    }

    private void switchLanguage(Stage stage, SamplerLanguage language) {
        preferences.saveLanguage(language);
        if (language == SamplerLanguage.current()) {
            return;
        }
        int index = entries.indexOf(current);
        SamplerNav.Mode mode = nav.getMode();
        String query = nav.query();
        boolean restoreFocus = stage.getScene().getFocusOwner() == languageButton;
        languageHost.getContent().setMouseTransparent(true);
        disposePages();
        current = null;
        currentTransition = null;
        transitions.clear();

        // Controls read their default captions at construction. Rebuild the view
        // inside the same scene so the window never loses its rendering surface.
        Locale.setDefault(language.locale);
        RXOverlayPane view = buildView(stage, index);
        nav.setMode(mode);
        nav.restoreQuery(query);
        languageHost.setContent(view);
        if (restoreFocus) {
            languageButton.requestFocus();
        }
    }

    // ==================== Chrome ====================

    private void chooseTheme(ThemeChoice choice) {
        ShowcaseThemes.apply(choice);
        preferences.saveTheme(choice);
    }

    private HBox buildTopBar(Stage stage) {
        crumbs.setConverter(new StringConverter<>() {
            @Override
            public String toString(Object item) {
                if (item instanceof SamplerCategory category) {
                    return category.title();
                }
                return item instanceof SamplerEntry entry ? entry.name() : "";
            }

            @Override
            public Object fromString(String text) {
                throw new UnsupportedOperationException();
            }
        });
        crumbs.setChildrenFactory(this::crumbChildren);
        crumbs.setOnNavigate(event -> show(entryAt(event.getItem())));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // In a narrow window only the path gives way: it folds into a menu.
        SamplerThemeSwitcher themes = new SamplerThemeSwitcher(this::chooseTheme);
        themes.setMinWidth(Region.USE_PREF_SIZE);
        HBox bar = new HBox(10.0, crumbs, spacer, buildCommandsButton(), buildTransitionButton(),
                // buildSnapshotButton(),
                themes, buildLanguageButton(stage));
        bar.getStyleClass().add("top-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private Button buildCommandsButton() {
        commandKeys.getStyleClass().add("keys");
        HBox content = new HBox(glyph("search-glyph"), new Label(msg("app.commands")), commandKeys);
        content.getStyleClass().add("container");
        commandsButton.getStyleClass().add("commands-button");
        commandsButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        commandsButton.setGraphic(content);
        commandsButton.setMinWidth(Region.USE_PREF_SIZE);
        commandsButton.setAccessibleText(msg("app.commands"));
        commandsButton.setOnAction(event -> palette.show(commandsButton));
        return commandsButton;
    }

    private Button buildTransitionButton() {
        Button button = new Button(null, glyph("motion-glyph"));
        button.getStyleClass().add("transition-button");
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        RXSizing.lockToPrefSize(button);
        button.setTooltip(new Tooltip());

        Label title = new Label(msg("transition.title"));
        title.getStyleClass().add("title");
        Label description = new Label(msg("transition.description"));
        description.getStyleClass().add("description");
        VBox header = new VBox(3.0, title, description);
        header.getStyleClass().add("header");
        TilePane options = new TilePane(6.0, 6.0);
        options.setPrefColumns(3);
        options.setAlignment(Pos.TOP_CENTER);
        VBox panel = new VBox(10.0, header, options);
        panel.getStyleClass().add("transition-panel");
        RXPopover popover = new RXPopover(panel);
        popover.setPlacement(RXPlacement.BOTTOM);
        popover.setOnShown(event -> currentTransition.requestFocus());
        button.setOnAction(event -> popover.toggle(button));

        for (Transition transition : List.of(
                new Transition("transition.cards", "cards-glyph", new AnimCards()),
                new Transition("transition.blend", "blend-glyph", new AnimBlend()),
                new Transition("transition.flip", "flip-glyph", new AnimFlip(Orientation.HORIZONTAL)),
                new Transition("transition.fold", "fold-glyph", new AnimFold(Orientation.VERTICAL)),
                new Transition(FADE, "fade-glyph", new AnimFade()),
                new Transition("transition.none", "none-glyph", null))) {
            Button option = new Button(transition.name(), glyph(transition.glyphClass()));
            option.getStyleClass().add("transition-option");
            option.setContentDisplay(ContentDisplay.TOP);
            option.setOnAction(event -> {
                selectTransition(button, option, transition);
                popover.hide();
            });
            options.getChildren().add(option);
            transitions.put(transition.key(), () -> selectTransition(button, option, transition));
        }
        transitions.getOrDefault(transitionKey, transitions.get(FADE)).run();
        return button;
    }

    private void selectTransition(Button button, Button option, Transition transition) {
        // Initial selection and language rebuilds have no previous button.
        if (currentTransition != null) {
            preferences.saveTransition(transition.key());
            currentTransition.pseudoClassStateChanged(CURRENT, false);
            currentTransition.setAccessibleText(null);
        }
        currentTransition = option;
        transitionKey = transition.key();
        option.pseudoClassStateChanged(CURRENT, true);
        option.setAccessibleText(msg("transition.current", transition.name()));
        String description = msg("transition.tooltip", transition.name());
        button.setAccessibleText(description);
        button.getTooltip().setText(description);
        languageHost.setAnimated(transition.animation() != null);
        host.setAnimation(transition.animation());
        host.setAnimationDuration(transition.animation() instanceof AnimFade ? FADE_DURATION : EFFECT_DURATION);
    }

    /** A camera button that copies the page on display to the clipboard as an image. */
    private RXTaskButton buildSnapshotButton() {
        RXTaskButton button = new RXTaskButton(null, glyph("camera-glyph"));
        button.getStyleClass().add("snapshot-button");
        button.setMinWidth(Region.USE_PREF_SIZE);
        // A click leaves the focus in the page, so a focused control is captured as it was.
        button.setFocusTraversable(false);
        button.setAccessibleText(msg("app.snapshot"));
        button.setTooltip(new Tooltip(msg("app.snapshot")));
        button.setOnAction(event -> {
            RXTaskButton.Run run = button.start();
            if (copySnapshot()) {
                run.succeed();
            } else {
                run.fail();
            }
        });
        return button;
    }

    // Snapshots the scroll content of the page rather than the page itself: a scroll pane
    // draws only its visible part. The window's pixel density keeps the image sharp on a
    // HiDPI display.
    private boolean copySnapshot() {
        Node area = snapshotArea(host.getContent());
        Window window = host.getScene().getWindow();
        SnapshotParameters params = new SnapshotParameters();
        params.setTransform(Transform.scale(window.getOutputScaleX(), window.getOutputScaleY()));
        try {
            WritableImage image = area.snapshot(params, null);
            ClipboardContent content = new ClipboardContent();
            content.putImage(image);
            return Clipboard.getSystemClipboard().setContent(content);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not copy a snapshot of the page", e);
            return false;
        }
    }

    private BorderPane buildPager() {
        previous.getStyleClass().addAll("pager-button", "previous");
        previous.setGraphic(glyph("chevron-left-glyph"));
        previous.setOnAction(event -> step(-1));
        next.getStyleClass().addAll("pager-button", "next");
        next.setGraphic(glyph("chevron-right-glyph"));
        next.setContentDisplay(ContentDisplay.RIGHT);
        next.setOnAction(event -> step(1));
        position.getStyleClass().add("pager-position");

        BorderPane pager = new BorderPane(position);
        pager.getStyleClass().add("pager");
        pager.setLeft(previous);
        pager.setRight(next);
        BorderPane.setAlignment(previous, Pos.CENTER_LEFT);
        BorderPane.setAlignment(next, Pos.CENTER_RIGHT);
        return pager;
    }

    private static Region glyph(String styleClass) {
        Region glyph = new Region();
        glyph.getStyleClass().addAll("glyph", styleClass);
        RXSizing.lockToPrefSize(glyph);
        glyph.setMouseTransparent(true);
        return glyph;
    }

    // ==================== Navigation ====================

    private void show(SamplerEntry entry) {
        if (entry == null || entry == current) {
            return;
        }
        int from = current == null ? -1 : entries.indexOf(current);
        int to = entries.indexOf(entry);
        current = entry;
        nav.currentProperty().set(entry);

        Node page = pages.computeIfAbsent(entry, this::createPage);
        host.transitionTo(page, to >= from ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD);

        crumbs.getItems().setAll(entry.category(), entry);
        SamplerEntry before = entries.get((to - 1 + entries.size()) % entries.size());
        SamplerEntry after = entries.get((to + 1) % entries.size());
        previous.setText(before.name());
        next.setText(after.name());
        position.setText((to + 1) + " / " + entries.size());
    }

    // Also expands the group of the entry in the sidebar.
    private void reveal(SamplerEntry entry) {
        nav.reveal(entry);
        show(entry);
    }

    private List<Object> crumbChildren(List<Object> path) {
        if (path.isEmpty()) {
            return List.of((Object[]) SamplerCategory.values());
        }
        Object parent = path.get(path.size() - 1);
        List<Object> children = new ArrayList<>();
        for (SamplerEntry entry : entries) {
            if (entry.category() == parent) {
                children.add(entry);
            }
        }
        return children;
    }

    // A category has no page of its own: another category stands for its first page,
    // and the category of the page on display leads nowhere.
    private SamplerEntry entryAt(Object crumb) {
        if (crumb instanceof SamplerEntry entry) {
            return entry;
        }
        if (current != null && current.category() == crumb) {
            return null;
        }
        for (SamplerEntry entry : entries) {
            if (entry.category() == crumb) {
                return entry;
            }
        }
        return null;
    }

    private void step(int delta) {
        int index = entries.indexOf(current);
        show(entries.get((index + delta + entries.size()) % entries.size()));
    }

    private Node createPage(SamplerEntry entry) {
        if (entry.isHome()) {
            return new SamplerHome(entries, this::show, getHostServices()::showDocument);
        }
        return new SamplerPage(entry, entries, this::reveal);
    }

    private static void dispose(Node page) {
        if (page instanceof SamplerPage samplerPage) {
            samplerPage.dispose();
        } else if (page instanceof SamplerHome home) {
            home.dispose();
        }
    }

    private static Node snapshotArea(Node page) {
        if (page instanceof SamplerPage samplerPage) {
            return samplerPage.snapshotArea();
        }
        if (page instanceof SamplerHome home) {
            return home.snapshotArea();
        }
        return page;
    }

    private record Transition(String key, String glyphClass, PageAnimation animation) {
        String name() {
            return msg(key);
        }
    }

    /**
     * Launches the sampler.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
