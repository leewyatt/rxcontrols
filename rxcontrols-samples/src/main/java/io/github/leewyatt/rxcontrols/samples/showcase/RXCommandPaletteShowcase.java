package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Showcase for {@link RXCommandPalette}. The preview is a page in an overlay pane of its
 * own: the palette covers only the page, and the panel can be used while it is open. The
 * panel sets the prompt, the other texts of the palette and the number of recent commands,
 * turns headings, icons, keywords and key hints on and off, and adds, removes, replaces,
 * renames or disables commands. A check box keeps changing commands as long as the palette
 * is open, to try how typing and moving go on meanwhile.
 */
public class RXCommandPaletteShowcase extends RXShowcaseApplication {

    /** What the panel can turn off and on again for a command. */
    private record Details(String section, String icon, String keys, List<String> keywords) {
    }

    private static final Duration LIVE_CHANGE_INTERVAL = Duration.seconds(1.5);

    private final Map<RXCommand, Details> details = new LinkedHashMap<>();
    private final CheckBox sections = new CheckBox("Section headings");
    private final CheckBox icons = new CheckBox("Icons");
    private final CheckBox keyHints = new CheckBox("Key hints");
    private final CheckBox keywords = new CheckBox("Keywords, such as “hotkeys”");
    private final Label lastRun = new Label("Nothing run yet");

    private RXCommandPalette palette;
    private RXCommand open;
    private RXCommand save;
    private RXCommand sidebar;
    private RXCommand sync;
    private RXCommand live;
    private VBox page;
    private BooleanBinding changing;
    private int created;
    private int changes;

    @Override
    protected String title() {
        return "RXCommandPalette";
    }

    @Override
    protected String subtitle() {
        return "Find a command by typing and run it with Enter.";
    }

    @Override
    protected double sceneWidth() {
        return 1120.0;
    }

    @Override
    protected double sceneHeight() {
        return 760.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-command-palette-showcase.css").toExternalForm();
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        sections.setSelected(true);
        icons.setSelected(true);
        keyHints.setSelected(true);
        keywords.setSelected(true);
        open = command("Open file", "File", "folder-icon", "Shortcut+O", "load");
        save = command("Save", "File", "save-icon", "Shortcut+S", "write", "store");
        sidebar = command("Show sidebar", "View", "sidebar-icon", "Shortcut+B", "navigation", "panel");
        sync = command("Synchronize now", "File", "sync-icon", null, "cloud", "upload");
        RXCommand export = command("Export as", "File", "export-icon", null, "convert");
        export.getChildren().addAll(
                command("PDF document", null, null, null, "print"),
                command("PNG image", null, null, null, "picture"),
                command("Plain text", null, null, null, "txt"));
        live = command("Not changed yet", "Live", null, null);

        palette = new RXCommandPalette();
        palette.getCommands().addAll(
                command("New file", "File", "file-icon", "Shortcut+N", "create"),
                open, save, export, sidebar,
                command("Zoom in", "View", "zoom-icon", "Shortcut+Plus", "larger"),
                command("Keyboard shortcuts", "Help", "keyboard-icon", null, "keys", "hotkeys"));

        Label heading = new Label("Preview");
        heading.getStyleClass().add("preview-heading");
        Button show = new Button("Open command palette");
        show.setOnAction(event -> palette.show(show));
        Label recent = new Label();
        recent.textProperty().bind(Bindings.createStringBinding(() -> "Recent: " + recentTitles(),
                palette.getRecentCommands()));
        recent.setWrapText(true);
        page = new VBox(14.0, heading, show, lastRun, recent);
        page.getStyleClass().add("preview-page");
        page.setAlignment(Pos.CENTER);

        return new RXOverlayPane(page);
    }

    private RXCommand command(String text, String section, String icon, String keys, String... words) {
        RXCommand command = new RXCommand(text);
        command.setOnAction(event -> lastRun.setText("Last run: " + command.getText()));
        Details values = new Details(section, icon, keys, List.of(words));
        details.put(command, values);
        showDetails(command, values);
        return command;
    }

    private void showDetails(RXCommand command, Details values) {
        command.setSection(sections.isSelected() ? values.section() : null);
        command.setGraphic(icons.isSelected() && values.icon() != null ? icon(values.icon()) : null);
        command.setAccelerator(keyHints.isSelected() && values.keys() != null
                ? KeyCombination.valueOf(values.keys()) : null);
        command.getKeywords().setAll(keywords.isSelected() ? values.keywords() : List.of());
    }

    private String recentTitles() {
        ObservableList<RXCommand> recents = palette.getRecentCommands();
        return recents.isEmpty() ? "none"
                : recents.stream().map(RXCommand::getText).collect(Collectors.joining(", "));
    }

    private static Region icon(String styleClass) {
        Region icon = new Region();
        icon.getStyleClass().addAll("command-icon", styleClass);
        RXSizing.lockToPrefSize(icon);
        return icon;
    }

    // ==================== Panel ====================

    @Override
    protected List<Section> createSections() {
        TextField prompt = new TextField();
        prompt.setPromptText("Default of the language");
        prompt.textProperty().addListener((obs, old, text) ->
                palette.setPromptText(text.isEmpty() ? null : text));
        Slider capacity = createSlider(0.0, 6.0, palette.getRecentCapacity());
        capacity.valueProperty().addListener((obs, old, value) ->
                palette.setRecentCapacity((int) Math.round(value.doubleValue())));
        Button clear = new Button("Clear recent commands");
        clear.setOnAction(event -> palette.clearRecentCommands());
        clear.disableProperty().bind(Bindings.isEmpty(palette.getRecentCommands()));

        for (CheckBox shown : List.of(sections, icons, keyHints, keywords)) {
            shown.selectedProperty().addListener((obs, old, on) -> details.forEach(this::showDetails));
        }

        return List.of(
                section("Palette", createGrid(
                        row("Prompt text", prompt),
                        row("Recent", capacity, createValueLabel(capacity, "%.0f")),
                        row(clear))),
                section("Texts", textControls()),
                section("What commands show", new VBox(10.0, sections, icons, keyHints, keywords)),
                section("Commands", commandControls()),
                section("While the palette is open", liveControls()));
    }

    private Node textControls() {
        Label hint = new Label("Clear the text of a key to take it out of the line below the list; without any"
                + " the line goes. A cleared heading shows the built-in text.");
        hint.setWrapText(true);
        return createGrid(
                textRow("No commands", palette.emptyTextProperty()),
                textRow("No matches", palette.noMatchesTextProperty()),
                textRow("Recent heading", palette.recentHeaderTextProperty()),
                textRow("Other heading", palette.commandsHeaderTextProperty()),
                textRow("Unavailable", palette.unavailableTextProperty()),
                textRow("Arrow keys", palette.selectHintTextProperty()),
                textRow("Enter", palette.runHintTextProperty()),
                textRow("Escape", palette.closeHintTextProperty()),
                textRow("Escape in a level", palette.backHintTextProperty()),
                row(hint));
    }

    private Node[] textRow(String label, StringProperty text) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(text);
        return row(label, field);
    }

    private Node commandControls() {
        CheckBox disabled = new CheckBox("Disable “Save”");
        save.disableProperty().bind(disabled.selectedProperty());
        CheckBox added = new CheckBox("Add “Synchronize now” after “Save”");
        added.selectedProperty().addListener((obs, old, on) -> {
            if (on) {
                palette.getCommands().add(palette.getCommands().indexOf(save) + 1, sync);
            } else {
                palette.getCommands().remove(sync);
            }
        });
        CheckBox renamed = new CheckBox("Rename “Show sidebar” to “Hide sidebar”");
        renamed.selectedProperty().addListener((obs, old, on) ->
                sidebar.setText(on ? "Hide sidebar" : "Show sidebar"));

        Button add = new Button("Add");
        Button replace = new Button("Replace last");
        Button remove = new Button("Remove last");
        List<RXCommand> extra = new ArrayList<>();
        add.setOnAction(event -> {
            RXCommand command = created("Command ");
            extra.add(command);
            palette.getCommands().add(command);
        });
        replace.setOnAction(event -> {
            RXCommand last = extra.remove(extra.size() - 1);
            RXCommand command = created("Replacement ");
            extra.add(command);
            details.remove(last);
            palette.getCommands().set(palette.getCommands().indexOf(last), command);
        });
        remove.setOnAction(event -> {
            RXCommand last = extra.remove(extra.size() - 1);
            details.remove(last);
            palette.getCommands().remove(last);
        });
        replace.disableProperty().bind(Bindings.createBooleanBinding(extra::isEmpty, palette.getCommands()));
        remove.disableProperty().bind(replace.disableProperty());
        return new VBox(10.0, disabled, added, renamed, new HBox(8.0, add, replace, remove));
    }

    private RXCommand created(String name) {
        return command(name + ++created, "Added", null, null);
    }

    private Node liveControls() {
        CheckBox change = new CheckBox("Keep changing the commands");
        Label hint = new Label("Disables and enables “Open file” and renames a command at the end of the list. "
                + "If the active command becomes disabled, Enter runs nothing until you move or type.");
        hint.setWrapText(true);
        Timeline liveChanges = new Timeline(new KeyFrame(LIVE_CHANGE_INTERVAL, event -> changeWhileOpen()));
        liveChanges.setCycleCount(Animation.INDEFINITE);
        change.selectedProperty().addListener((obs, old, on) -> {
            if (on) {
                palette.getCommands().add(live);
            } else {
                palette.getCommands().remove(live);
            }
        });
        changing = change.selectedProperty().and(palette.showingProperty()).and(RXTreeShowingProperty.of(page));
        changing.addListener((obs, old, on) -> {
            if (on) {
                liveChanges.playFromStart();
            } else {
                liveChanges.stop();
                open.setDisable(false);
            }
        });
        return new VBox(10.0, change, hint);
    }

    private void changeWhileOpen() {
        changes++;
        open.setDisable(!open.isDisable());
        live.setText("Changed " + changes + (changes == 1 ? " time" : " times"));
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
