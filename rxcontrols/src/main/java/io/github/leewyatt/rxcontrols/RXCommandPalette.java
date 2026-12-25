package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.CommandPaletteAccess;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Row;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXCommandPaletteSkin;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

import java.util.Objects;

/**
 * A search field and a list of {@link RXCommand commands} in a card over the window: the
 * user types a few letters, picks a command with the arrow keys or the mouse, and the
 * palette closes and runs it.
 *
 * <p>The palette is not added to the scene graph by the application. {@link #show(Node)}
 * puts it into the nearest {@link RXOverlayPane} above the given node, so there must be
 * one, usually around the content of the window. One palette per window is enough; it
 * keeps its commands and its recent commands between uses.</p>
 *
 * <pre>{@code
 * RXCommandPalette palette = new RXCommandPalette();
 * palette.getCommands().addAll(
 *         new RXCommand("Open settings", event -> openSettings()),
 *         new RXCommand("New window", event -> newWindow()));
 *
 * KeyCombination keys = KeyCombination.valueOf("Shortcut+Shift+P");
 * scene.getAccelerators().put(keys, () -> palette.show(root));
 * }</pre>
 *
 * <h2>Finding commands</h2>
 *
 * <p>With nothing typed, the palette lists the {@link #getRecentCommands() recent
 * commands} first and then all {@link #getCommands() commands} in their order, under the
 * headings of their {@link RXCommand#sectionProperty() sections}. A query is compared as a
 * whole, without regard to case, with the text and the keywords of each command and of
 * its children. Commands whose text equals the query come first, then those with an equal
 * keyword, then those whose text contains it, then those with a keyword containing it;
 * within each group they keep their order. Only if none of these finds anything, commands
 * whose text has the typed characters in this order, with others between them, are
 * listed. For abbreviations such as {@code tb} for "Toggle bookmark", add them as
 * keywords.</p>
 *
 * <p>The first command that can be run is active at once. Up and Down move to another one
 * and Enter runs it. Choosing a command with {@link RXCommand#getChildren() children} lists
 * those; Escape, Backspace in the empty field or the back button return. Escape at the
 * root or a click beside the card closes the palette and runs nothing.</p>
 *
 * <h2>Running a command</h2>
 *
 * <p>The palette first closes, gives the focus back to where it was and turns
 * {@link #showingProperty() showing} to {@code false}. Then it calls the command's
 * {@link RXCommand#onActionProperty() onAction} handler, once. The handler may show a
 * dialog or move the focus. If the command was removed, disabled or given another handler
 * while the palette closed, nothing runs.</p>
 *
 * <p>The commands may change at any time, also while the palette is showing. If the
 * active command goes or turns into another action, no command is active until the user
 * types or moves again, so Enter never runs a command that has just taken its place.</p>
 *
 * <h2>Texts</h2>
 *
 * <p>The texts around the commands are properties: what an empty list says, the two
 * headings the palette adds, the word on a command that cannot be run, and the hints in the
 * line below the list. They start with the built-in text, translated for the default locale
 * when the palette is created, and a new text shows at once. A palette whose commands open
 * pages may say so:</p>
 *
 * <pre>{@code
 * palette.setRunHintText("Open");
 * palette.setNoMatchesText("No page with this name");
 * }</pre>
 *
 * <h2>Accelerators of the scene</h2>
 *
 * <p>The palette registers no key combination. The application chooses the one that shows
 * it, and {@link RXCommand#acceleratorProperty()} is only a hint. The accelerators of the
 * scene stay active while the palette is showing: a key the palette does not use itself
 * still reaches them. An accelerator that must not act behind the palette checks for
 * it:</p>
 *
 * <pre>{@code
 * scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+K"), () -> {
 *     if (!palette.isShowing()) {
 *         sideBarSearch.requestFocus();
 *     }
 * });
 * }</pre>
 *
 * <p>Showing the palette again from a listener of its own {@code showing} property is not
 * supported; use {@code Platform.runLater} to show it after the notification. Use the
 * palette on the JavaFX application thread only. The default style class is
 * {@code rx-command-palette}.</p>
 */
public class RXCommandPalette extends Control {

    // ==================== Constants ====================

    /**
     * Default number of recent commands.
     */
    public static final int DEFAULT_RECENT_CAPACITY = 3;

    private static final String DEFAULT_STYLE_CLASS = "rx-command-palette";

    static {
        CommandPaletteAccess.install(new CommandPaletteAccess.Bridge() {
            @Override
            public CommandPaletteModel model(RXCommandPalette palette) {
                return palette.model;
            }

            @Override
            public void submit(RXCommandPalette palette) {
                palette.submit();
            }
        });
    }

    private final CommandPaletteModel model = new CommandPaletteModel(DEFAULT_RECENT_CAPACITY);
    // Created by the first show, then reused.
    private RXDialog<Row> dialog;
    // The row the close now requested is to run. Every other close finds none here.
    private Row candidate;

    // ==================== Constructors ====================

    /**
     * Creates a palette without commands.
     */
    public RXCommandPalette() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The dialog gives the focus to the first node that takes it: the query field.
        setFocusTraversable(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXCommandPaletteSkin(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Commands ====================

    /**
     * The commands to choose from, in the order they are listed. Changes show at once.
     * {@code null} entries and a second occurrence of the same command are ignored.
     *
     * @return the mutable list of commands
     */
    public final ObservableList<RXCommand> getCommands() {
        return model.getCommands();
    }

    // ==================== Prompt Text ====================

    private final StringProperty promptText =
            new SimpleStringProperty(this, "promptText", Translations.text("RXCommandPalette.prompt"));

    /**
     * The text shown in the empty query field. Initially a translated text for the default
     * locale; {@code null} shows none.
     *
     * @return the prompt-text property
     */
    public final StringProperty promptTextProperty() {
        return promptText;
    }

    /**
     * Returns the prompt text.
     *
     * @return the prompt text, or {@code null}
     */
    public final String getPromptText() {
        return promptText.get();
    }

    /**
     * Sets the prompt text.
     *
     * @param value the prompt text, or {@code null} for none
     */
    public final void setPromptText(String value) {
        promptText.set(value);
    }

    // ==================== List Texts ====================

    private final StringProperty emptyText =
            new SimpleStringProperty(this, "emptyText", Translations.text("RXCommandPalette.noCommands"));

    /**
     * What the list says when nothing is typed and there is no command. Initial value is
     * {@code "No commands"}, translated; {@code null} and an empty text say nothing.
     *
     * @return the empty text property
     */
    public final StringProperty emptyTextProperty() {
        return emptyText;
    }

    /**
     * Returns the empty text.
     *
     * @return the empty text, or {@code null}
     */
    public final String getEmptyText() {
        return emptyText.get();
    }

    /**
     * Sets the empty text.
     *
     * @param value the empty text, or {@code null} for none
     */
    public final void setEmptyText(String value) {
        emptyText.set(value);
    }

    private final StringProperty noMatchesText =
            new SimpleStringProperty(this, "noMatchesText", Translations.text("RXCommandPalette.noMatches"));

    /**
     * What the list says when no command matches the query. Initial value is
     * {@code "No matching commands"}, translated; {@code null} and an empty text say nothing.
     *
     * @return the no-matches text property
     */
    public final StringProperty noMatchesTextProperty() {
        return noMatchesText;
    }

    /**
     * Returns the no-matches text.
     *
     * @return the no-matches text, or {@code null}
     */
    public final String getNoMatchesText() {
        return noMatchesText.get();
    }

    /**
     * Sets the no-matches text.
     *
     * @param value the no-matches text, or {@code null} for none
     */
    public final void setNoMatchesText(String value) {
        noMatchesText.set(value);
    }

    private final StringProperty recentHeaderText =
            new SimpleStringProperty(this, "recentHeaderText", Translations.text("RXCommandPalette.recent"));

    /**
     * The heading of the {@link #getRecentCommands() recent commands}. Initial value is
     * {@code "Recent"}, translated. {@code null} and an empty text use the built-in text, in the
     * language of the default locale at that moment.
     *
     * @return the recent header text property
     */
    public final StringProperty recentHeaderTextProperty() {
        return recentHeaderText;
    }

    /**
     * Returns the recent header text.
     *
     * @return the recent header text, or {@code null}
     */
    public final String getRecentHeaderText() {
        return recentHeaderText.get();
    }

    /**
     * Sets the recent header text.
     *
     * @param value the recent header text, or {@code null} for the built-in one
     */
    public final void setRecentHeaderText(String value) {
        recentHeaderText.set(value);
    }

    private final StringProperty commandsHeaderText =
            new SimpleStringProperty(this, "commandsHeaderText", Translations.text("RXCommandPalette.commands"));

    /**
     * The heading of the commands without a {@link RXCommand#sectionProperty() section}, shown
     * only while there are other headings. Initial value is {@code "Commands"}, translated.
     * {@code null} and an empty text use the built-in text, in the language of the default
     * locale at that moment.
     *
     * @return the commands header text property
     */
    public final StringProperty commandsHeaderTextProperty() {
        return commandsHeaderText;
    }

    /**
     * Returns the commands header text.
     *
     * @return the commands header text, or {@code null}
     */
    public final String getCommandsHeaderText() {
        return commandsHeaderText.get();
    }

    /**
     * Sets the commands header text.
     *
     * @param value the commands header text, or {@code null} for the built-in one
     */
    public final void setCommandsHeaderText(String value) {
        commandsHeaderText.set(value);
    }

    private final StringProperty unavailableText =
            new SimpleStringProperty(this, "unavailableText", Translations.text("RXCommandPalette.unavailable"));

    /**
     * The word on a command that cannot be run now. It is shown in full, so keep it short: in
     * a narrow window a long text leaves no room for the text of the command. Initial value is
     * {@code "Unavailable"}, translated. {@code null} and an empty text show no word; screen
     * readers then say the built-in one, in the language of the default locale at that moment.
     *
     * @return the unavailable text property
     */
    public final StringProperty unavailableTextProperty() {
        return unavailableText;
    }

    /**
     * Returns the unavailable text.
     *
     * @return the unavailable text, or {@code null}
     */
    public final String getUnavailableText() {
        return unavailableText.get();
    }

    /**
     * Sets the unavailable text.
     *
     * @param value the unavailable text, or {@code null} for no word
     */
    public final void setUnavailableText(String value) {
        unavailableText.set(value);
    }

    // ==================== Key Hint Texts ====================

    private final StringProperty selectHintText =
            new SimpleStringProperty(this, "selectHintText", Translations.text("RXCommandPalette.selectHint"));

    /**
     * The hint for the arrow keys in the line below the list. Initial value is {@code "Select"},
     * translated. {@code null} and an empty text take the hint out together with its keys; the
     * line goes when no hint is left.
     *
     * @return the select hint text property
     */
    public final StringProperty selectHintTextProperty() {
        return selectHintText;
    }

    /**
     * Returns the select hint text.
     *
     * @return the select hint text, or {@code null}
     */
    public final String getSelectHintText() {
        return selectHintText.get();
    }

    /**
     * Sets the select hint text.
     *
     * @param value the select hint text, or {@code null} for no hint
     */
    public final void setSelectHintText(String value) {
        selectHintText.set(value);
    }

    private final StringProperty runHintText =
            new SimpleStringProperty(this, "runHintText", Translations.text("RXCommandPalette.runHint"));

    /**
     * The hint for Enter in the line below the list. Initial value is {@code "Run"}, translated.
     * {@code null} and an empty text take the hint out together with its key.
     *
     * @return the run hint text property
     */
    public final StringProperty runHintTextProperty() {
        return runHintText;
    }

    /**
     * Returns the run hint text.
     *
     * @return the run hint text, or {@code null}
     */
    public final String getRunHintText() {
        return runHintText.get();
    }

    /**
     * Sets the run hint text.
     *
     * @param value the run hint text, or {@code null} for no hint
     */
    public final void setRunHintText(String value) {
        runHintText.set(value);
    }

    private final StringProperty closeHintText =
            new SimpleStringProperty(this, "closeHintText", Translations.text("RXCommandPalette.closeHint"));

    /**
     * The hint for Escape in the line below the list, while all commands are listed. Initial value
     * is {@code "Close"}, translated. {@code null} and an empty text take the hint out together
     * with its key.
     *
     * @return the close hint text property
     */
    public final StringProperty closeHintTextProperty() {
        return closeHintText;
    }

    /**
     * Returns the close hint text.
     *
     * @return the close hint text, or {@code null}
     */
    public final String getCloseHintText() {
        return closeHintText.get();
    }

    /**
     * Sets the close hint text.
     *
     * @param value the close hint text, or {@code null} for no hint
     */
    public final void setCloseHintText(String value) {
        closeHintText.set(value);
    }

    private final StringProperty backHintText =
            new SimpleStringProperty(this, "backHintText", Translations.text("RXCommandPalette.backHint"));

    /**
     * The hint for Escape in the line below the list, while the children of a command are listed.
     * Initial value is {@code "Back"}, translated. {@code null} and an empty text take the hint
     * out together with its key.
     *
     * @return the back hint text property
     */
    public final StringProperty backHintTextProperty() {
        return backHintText;
    }

    /**
     * Returns the back hint text.
     *
     * @return the back hint text, or {@code null}
     */
    public final String getBackHintText() {
        return backHintText.get();
    }

    /**
     * Sets the back hint text.
     *
     * @param value the back hint text, or {@code null} for no hint
     */
    public final void setBackHintText(String value) {
        backHintText.set(value);
    }

    // ==================== Recent Commands ====================

    private final IntegerProperty recentCapacity =
            new SimpleIntegerProperty(this, "recentCapacity", DEFAULT_RECENT_CAPACITY) {
                @Override
                protected void invalidated() {
                    model.setRecentCapacity(get());
                }
            };

    /**
     * How many recent commands are kept. A smaller value drops the oldest ones at once;
     * {@code 0}, or a negative value, drops all and keeps none. Initial value is
     * {@link #DEFAULT_RECENT_CAPACITY}.
     *
     * @return the recent-capacity property
     */
    public final IntegerProperty recentCapacityProperty() {
        return recentCapacity;
    }

    /**
     * Returns how many recent commands are kept.
     *
     * @return the capacity
     */
    public final int getRecentCapacity() {
        return recentCapacity.get();
    }

    /**
     * Sets how many recent commands are kept.
     *
     * @param value the capacity
     */
    public final void setRecentCapacity(int value) {
        recentCapacity.set(value);
    }

    /**
     * The commands run from this palette, the last one first and each one once. A command
     * gets here when its handler has returned normally, and leaves when it is removed from
     * the palette or turns into another action. The list is kept in memory by this
     * palette only; it cannot be filled or restored from outside.
     *
     * @return the read-only, observable list of recent commands
     */
    public final ObservableList<RXCommand> getRecentCommands() {
        return model.getRecentCommands();
    }

    /**
     * Empties the list of recent commands.
     */
    public final void clearRecentCommands() {
        model.clearRecents();
    }

    // ==================== Showing ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing");

    /**
     * Whether the palette is showing. Turns {@code true} just before the query field takes
     * the focus, and {@code false} once the focus is given back, before the chosen command
     * runs.
     *
     * @return the read-only showing property
     */
    public final ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the palette is showing.
     *
     * @return {@code true} while showing
     */
    public final boolean isShowing() {
        return showing.get();
    }

    /**
     * Shows the palette in the nearest {@link RXOverlayPane} above the owner, with an empty
     * query and all commands. If it is already showing, it stays as it is, also in another
     * window, and the query field takes the focus.
     *
     * @param owner a node inside the overlay pane, or the pane itself
     * @throws NullPointerException  if the owner is {@code null}
     * @throws IllegalStateException if there is no overlay pane above the owner, or that
     *                               pane is not in a scene
     */
    public final void show(Node owner) {
        Objects.requireNonNull(owner, "owner");
        if (isShowing()) {
            model.requestFocus();
            return;
        }
        if (dialog == null) {
            dialog = createDialog();
        }
        model.open();
        try {
            dialog.show(owner);
        } finally {
            if (!dialog.isShowing()) {
                endSession();
            }
        }
    }

    /**
     * Closes the palette without running a command, also from the children of a command.
     * Does nothing if it is not showing.
     */
    public final void close() {
        if (dialog != null) {
            dialog.close();
        }
    }

    private RXDialog<Row> createDialog() {
        RXDialog<Row> host = new RXDialog<>();
        host.setContent(this);
        // Bound, so a stylesheet for all dialogs cannot set them: a command runs at once,
        // not after a transition, and a close button would cover the query field.
        host.animatedProperty().bind(new SimpleBooleanProperty(false));
        host.closeButtonVisibleProperty().bind(new SimpleBooleanProperty(false));
        host.setResultConverter(buttonType -> buttonType == ButtonType.OK ? candidate : null);
        host.setResultHandler(this::onDialogHidden);
        host.showingProperty().addListener((observable, wasShowing, isShowing) -> {
            if (isShowing) {
                showing.set(true);
            }
        });
        return host;
    }

    private void submit() {
        Row row = model.getSnapshot().activeRow();
        if (!isShowing() || row == null || row.branch()) {
            return;
        }
        candidate = row;
        try {
            dialog.close(ButtonType.OK);
        } finally {
            // A request someone consumed keeps the palette open; the next close must not
            // run this command.
            candidate = null;
        }
    }

    // The dialog has given the focus back and left the scene graph.
    private void onDialogHidden(Row row) {
        endSession();
        showing.set(false);
        if (row == null || !model.canRun(row)) {
            return;
        }
        row.handler().handle(new ActionEvent(row.command(), this));
        model.addRecent(row);
    }

    private void endSession() {
        dialog.setOwner(null);
        dialog.setResult(null);
        model.close();
    }
}
