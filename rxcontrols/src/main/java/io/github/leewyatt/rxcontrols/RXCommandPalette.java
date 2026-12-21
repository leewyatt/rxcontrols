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
