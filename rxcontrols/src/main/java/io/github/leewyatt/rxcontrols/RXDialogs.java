package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.RXDialog.CloseReason;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Convenience factory for the most common {@link RXDialog} use cases — message,
 * confirmation, text input and busy dialogs — without hand-assembling content,
 * buttons and a result converter each time. A thin facade: every method builds a
 * plain {@code RXDialog}, so anything not covered here is still done directly on
 * the control. Results are delivered through a {@link CompletableFuture}.
 *
 * <pre>{@code
 * RXDialogs.confirm(owner, "Delete?", "This cannot be undone.")
 *          .thenAccept(button -> { if (button == ButtonType.OK) delete(); });
 *
 * RXDialogs.error(owner, "Upload failed", exception.getMessage());
 *
 * RXDialogs.input(owner, "Rename", "New name:", current)
 *          .thenAccept(name -> { if (name != null) rename(name); });
 *
 * RXDialogs.busy(owner, "Loading…", task);
 * RXDialogs.busy(owner, new RXBarSpinner(), null, otherTask);
 * }</pre>
 *
 * <p>For anything richer, {@link #create(Node)} returns a {@link Builder} that maps
 * to the same control (custom content, button sets, modality, and validity-gated
 * confirmation).</p>
 *
 * <p><b>Dismissal.</b> ESC and backdrop clicks dismiss every dialog except {@link #busy(Node)}.
 * A dismissal resolves to the dialog's cancel-type button if it has one ({@code confirm}'s
 * Cancel), otherwise to {@code null} — a dismissal never activates an affirmative button,
 * so a stray ESC or backdrop click cannot trigger an action. (A confirmation that must force an
 * explicit choice can switch this off via {@link Builder#closeOnEscape(boolean)} /
 * {@link Builder#closeOnBackdropClick(boolean)}.)</p>
 */
public final class RXDialogs {

    private RXDialogs() {
    }

    /**
     * The kind of message a dialog carries. Adds the type's style class to the dialog
     * ({@code .rx-dialog.warning}) so the stylesheet can accent the heading;
     * {@link #NONE} adds nothing.
     */
    public enum Type {
        /** No accent; no style class is added. */
        NONE,
        /** Informational message; style class {@code information}. */
        INFORMATION,
        /** Warning message; style class {@code warning}. */
        WARNING,
        /** Error message; style class {@code error}. */
        ERROR,
        /** A question awaiting the user's decision; style class {@code confirmation}. */
        CONFIRMATION
    }

    // ==================== One-line factories ====================

    /**
     * Shows an informational message. With no {@code buttons} a single OK is used;
     * pass button types to offer extra actions — the future reports which was clicked
     * (compare it against your own {@link ButtonType} instances).
     *
     * @param owner   a node inside the target overlay pane (the dialog covers that pane)
     * @param title   the heading text
     * @param message the body text
     * @param buttons the buttons to offer; empty for a single OK
     * @return a future completed with the clicked button (or the dismiss result)
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if there is no {@link RXOverlayPane} above
     *                               {@code owner}, or that pane is not in a scene
     */
    public static CompletableFuture<ButtonType> information(Node owner, String title, String message,
                                                            ButtonType... buttons) {
        return message(owner, Type.INFORMATION, title, message, buttons);
    }

    /**
     * Shows a warning message. With no {@code buttons} a single OK is used; pass
     * button types to offer extra actions.
     *
     * @param owner   a node inside the target overlay pane
     * @param title   the heading text
     * @param message the body text
     * @param buttons the buttons to offer; empty for a single OK
     * @return a future completed with the clicked button (or the dismiss result)
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if there is no {@link RXOverlayPane} above
     *                               {@code owner}, or that pane is not in a scene
     */
    public static CompletableFuture<ButtonType> warning(Node owner, String title, String message,
                                                        ButtonType... buttons) {
        return message(owner, Type.WARNING, title, message, buttons);
    }

    /**
     * Shows an error message. With no {@code buttons} a single OK is used; pass button
     * types to offer extra actions (for example an OK plus a "Retry" or "Report").
     *
     * @param owner   a node inside the target overlay pane
     * @param title   the heading text
     * @param message the body text
     * @param buttons the buttons to offer; empty for a single OK
     * @return a future completed with the clicked button (or the dismiss result)
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if there is no {@link RXOverlayPane} above
     *                               {@code owner}, or that pane is not in a scene
     */
    public static CompletableFuture<ButtonType> error(Node owner, String title, String message,
                                                      ButtonType... buttons) {
        return message(owner, Type.ERROR, title, message, buttons);
    }

    /**
     * Shows a confirmation question with Cancel and OK buttons.
     *
     * @param owner   a node inside the target overlay pane
     * @param title   the heading text
     * @param message the body text
     * @return a future completed with the chosen button (or the dismiss result)
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if there is no {@link RXOverlayPane} above
     *                               {@code owner}, or that pane is not in a scene
     */
    public static CompletableFuture<ButtonType> confirm(Node owner, String title, String message) {
        return confirm(owner, title, message, ButtonType.CANCEL, ButtonType.OK);
    }

    /**
     * Shows a confirmation question with an explicit button set.
     *
     * @param owner   a node inside the target overlay pane
     * @param title   the heading text
     * @param message the body text
     * @param buttons the buttons to offer
     * @return a future completed with the chosen button (or the dismiss result)
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if there is no {@link RXOverlayPane} above
     *                               {@code owner}, or that pane is not in a scene
     */
    public static CompletableFuture<ButtonType> confirm(Node owner, String title, String message,
                                                        ButtonType... buttons) {
        return create(owner).type(Type.CONFIRMATION).title(title).message(message).buttons(buttons).show();
    }

    /**
     * Shows a single-line text-input dialog with Cancel and OK buttons.
     *
     * @param owner       a node inside the target overlay pane
     * @param title       the heading text
     * @param message     a prompt shown above the field, or {@code null}
     * @param initialText the field's initial text (selected for quick replacement), or {@code null}
     * @return a future completed with the entered text on OK, or {@code null} when cancelled / dismissed
     * @throws IllegalStateException if {@code owner} is {@code null}, there is no
     *                               {@link RXOverlayPane} above it, or that pane is
     *                               not in a scene
     */
    public static CompletableFuture<String> input(Node owner, String title, String message, String initialText) {
        TextField field = new TextField(initialText == null ? "" : initialText);

        RXDialogContent content = new RXDialogContent();
        content.setHeaderText(title);
        if (message != null && !message.isEmpty()) {
            Label label = new Label(message);
            label.setWrapText(true);
            content.setContent(new VBox(8.0, label, field));
        } else {
            content.setContent(field);
        }

        RXDialog<String> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        dialog.setResultConverter(buttonType -> buttonType == ButtonType.OK ? field.getText() : null);

        CompletableFuture<String> future = new CompletableFuture<>();
        dialog.setResultHandler(future::complete);
        dialog.show(owner);
        field.requestFocus();
        field.selectAll();
        return future;
    }

    /**
     * Shows a single-choice dialog: a drop-down of {@code choices} with {@code defaultChoice}
     * pre-selected, plus Cancel and OK. The selection-input sibling of {@link #input}, mirroring
     * the native {@code ChoiceDialog}.
     *
     * @param owner         a node inside the target overlay pane
     * @param title         the heading text
     * @param message       a prompt shown above the chooser, or {@code null}
     * @param defaultChoice the initially selected choice, or {@code null}
     * @param choices       the available choices
     * @param <T>           the choice type
     * @return a future completed with the chosen value on OK, or {@code null} when cancelled / dismissed
     * @throws IllegalStateException if {@code owner} is {@code null}, there is no
     *                               {@link RXOverlayPane} above it, or that pane is
     *                               not in a scene
     */
    public static <T> CompletableFuture<T> choice(Node owner, String title, String message,
                                                  T defaultChoice, Collection<T> choices) {
        ComboBox<T> combo = new ComboBox<>(FXCollections.observableArrayList(choices));
        combo.setValue(defaultChoice);
        combo.setMaxWidth(Double.MAX_VALUE);

        RXDialogContent content = new RXDialogContent();
        content.setHeaderText(title);
        if (message != null && !message.isEmpty()) {
            Label label = new Label(message);
            label.setWrapText(true);
            content.setContent(new VBox(8.0, label, combo));
        } else {
            content.setContent(combo);
        }

        RXDialog<T> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        dialog.setResultConverter(buttonType -> buttonType == ButtonType.OK ? combo.getValue() : null);

        CompletableFuture<T> future = new CompletableFuture<>();
        dialog.setResultHandler(future::complete);
        dialog.show(owner);
        return future;
    }

    /**
     * Shows a single-choice dialog with the choices given inline.
     *
     * @param owner         a node inside the target overlay pane
     * @param title         the heading text
     * @param message       a prompt shown above the chooser, or {@code null}
     * @param defaultChoice the initially selected choice, or {@code null}
     * @param choices       the available choices
     * @param <T>           the choice type
     * @return a future completed with the chosen value on OK, or {@code null} when cancelled / dismissed
     * @throws IllegalStateException if {@code owner} is {@code null}, there is no
     *                               {@link RXOverlayPane} above it, or that pane is
     *                               not in a scene
     */
    @SafeVarargs
    public static <T> CompletableFuture<T> choice(Node owner, String title, String message,
                                                  T defaultChoice, T... choices) {
        return choice(owner, title, message, defaultChoice, Arrays.asList(choices));
    }

    // ==================== Busy dialogs ====================

    private static final KeyCodeCombination PLAIN_ENTER = new KeyCodeCombination(KeyCode.ENTER);

    /**
     * Shows an indeterminate circular indicator without a message.
     *
     * @param owner a node inside the target overlay pane
     * @return a handle to close when the work finishes
     * @throws IllegalStateException if the owner has no overlay pane in a scene
     */
    public static Busy busy(Node owner) {
        return busy(owner, null);
    }

    /**
     * Shows an indeterminate circular indicator with an optional message.
     *
     * @param owner   a node inside the target overlay pane
     * @param message text below the indicator, or {@code null} or empty to omit it
     * @return a handle whose {@link Busy#close()} dismisses the dialog
     * @throws IllegalStateException if the owner has no overlay pane in a scene
     */
    public static Busy busy(Node owner, String message) {
        return busy(owner, defaultBusyIndicator(), message);
    }

    /**
     * Shows a custom busy indicator. Supply a display-only node that is not
     * in use elsewhere, such as a label with a graphic. The dialog releases
     * the node when it finishes closing. For interactive content such as a
     * cancel button or an editable field, use {@link RXDialog} directly.
     *
     * @param owner     a node inside the target overlay pane
     * @param indicator the node to display in place of the circular indicator
     * @param message   text below the indicator, or {@code null} or empty to omit it
     * @return a handle whose {@link Busy#close()} dismisses the dialog
     * @throws NullPointerException if {@code indicator} is {@code null}
     * @throws IllegalStateException if the owner has no overlay pane in a scene
     */
    public static Busy busy(Node owner, Node indicator, String message) {
        Objects.requireNonNull(indicator, "indicator");
        RXDialog<Void> dialog = new RXDialog<>();
        dialog.getStyleClass().add("busy");
        VBox busyContent = new VBox(indicator);
        busyContent.getStyleClass().add("busy-content");
        busyContent.setFillWidth(false);
        if (message != null && !message.isEmpty()) {
            dialog.getStyleClass().add("with-message");
            busyContent.getChildren().add(busyMessage(message));
        }
        dialog.setContent(busyContent);
        dialog.setCloseOnEscape(false);
        dialog.setCloseOnBackdropClick(false);
        // Default buttons register Enter on the whole scene, even below a modal backdrop.
        dialog.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (PLAIN_ENTER.match(event)) {
                event.consume();
            }
        });
        dialog.setResultHandler(ignored -> busyContent.getChildren().clear());
        dialog.show(owner);
        return new Busy(dialog);
    }

    /**
     * Shows a circular indicator until the task completes normally or exceptionally.
     *
     * @param owner   a node inside the target overlay pane
     * @param message text below the indicator, or {@code null} or empty to omit it
     * @param task    the work whose completion dismisses the dialog
     * @return a handle that can also close the dialog manually
     * @throws NullPointerException if {@code task} is {@code null}
     * @throws IllegalStateException if the owner has no overlay pane in a scene
     */
    public static Busy busy(Node owner, String message, CompletionStage<?> task) {
        return busy(owner, defaultBusyIndicator(), message, task);
    }

    /**
     * Shows a {@linkplain #busy(Node, Node, String) custom indicator} until the
     * task completes normally or exceptionally.
     *
     * @param owner     a node inside the target overlay pane
     * @param indicator the display-only node to show while the task runs
     * @param message   text below the indicator, or {@code null} or empty to omit it
     * @param task      the work whose completion dismisses the dialog
     * @return a handle that can also close the dialog manually
     * @throws NullPointerException if {@code indicator} or {@code task} is {@code null}
     * @throws IllegalStateException if the owner has no overlay pane in a scene
     */
    public static Busy busy(Node owner, Node indicator, String message, CompletionStage<?> task) {
        Objects.requireNonNull(task, "task");
        Busy handle = busy(owner, indicator, message);
        // The task may finish on a worker thread. Close on the FX application thread.
        task.whenComplete((result, error) -> Platform.runLater(handle::close));
        return handle;
    }

    private static RXCircularProgressIndicator defaultBusyIndicator() {
        RXCircularProgressIndicator defaultIndicator = new RXCircularProgressIndicator();
        defaultIndicator.getStyleClass().add("default-indicator");
        return defaultIndicator;
    }

    private static Label busyMessage(String text) {
        Label message = new Label(text);
        message.getStyleClass().add("message");
        message.setWrapText(true);
        return message;
    }

    // ==================== Builder ====================

    /**
     * Starts a fluent build for cases the one-line factories do not cover (custom
     * content, button sets, modality, validity gating).
     *
     * @param owner a node inside the target overlay pane
     * @return a new builder
     * @throws NullPointerException if {@code owner} is {@code null}
     */
    public static Builder create(Node owner) {
        return new Builder(owner);
    }

    /**
     * Fluent builder for a one-off {@link RXDialog}. Unset options keep the control's
     * own defaults. Terminal {@link #show()} returns the result future.
     */
    public static final class Builder {

        private final Node owner;
        private Type type = Type.NONE;
        private String title;
        private String message;
        private Node content;
        private final List<ButtonType> buttons = new ArrayList<>();
        private Boolean modal;
        private Boolean closeOnEscape;
        private Boolean closeOnBackdropClick;
        private Boolean dragEnabled;
        private Boolean resizeEnabled;
        private RXDialog.ActionsLayout actionsLayout;
        private Boolean closeButtonVisible;
        private ObservableValue<Boolean> validCondition;

        Builder(Node owner) {
            this.owner = Objects.requireNonNull(owner, "owner");
        }

        /**
         * Sets the message type (heading accent + style class). Defaults to {@link Type#NONE}.
         *
         * @param value the type, or {@code null} for {@link Type#NONE}
         * @return this builder
         */
        public Builder type(Type value) {
            this.type = value == null ? Type.NONE : value;
            return this;
        }

        /**
         * Sets the heading text used when no explicit {@link #content(Node)} is given.
         *
         * @param value the heading text
         * @return this builder
         */
        public Builder title(String value) {
            this.title = value;
            return this;
        }

        /**
         * Sets the body text used when no explicit {@link #content(Node)} is given.
         *
         * @param value the body text
         * @return this builder
         */
        public Builder message(String value) {
            this.message = value;
            return this;
        }

        /**
         * Sets an explicit content node, overriding {@link #title(String)} /
         * {@link #message(String)}. Use {@link RXDialogContent} for a custom
         * body with the standard heading and padding.
         *
         * @param value the content node
         * @return this builder
         */
        public Builder content(Node value) {
            this.content = value;
            return this;
        }

        /**
         * Sets the buttons. When unset, a single OK button is used.
         *
         * @param value the button types
         * @return this builder
         */
        public Builder buttons(ButtonType... value) {
            buttons.clear();
            buttons.addAll(Arrays.asList(value));
            return this;
        }

        /**
         * Overrides the dialog's modality.
         *
         * @param value {@code true} for modal
         * @return this builder
         */
        public Builder modal(boolean value) {
            this.modal = value;
            return this;
        }

        /**
         * Overrides whether ESC closes the dialog.
         *
         * @param value {@code true} to close on ESC
         * @return this builder
         */
        public Builder closeOnEscape(boolean value) {
            this.closeOnEscape = value;
            return this;
        }

        /**
         * Overrides whether a backdrop click closes the dialog.
         *
         * @param value {@code true} to close on backdrop click
         * @return this builder
         */
        public Builder closeOnBackdropClick(boolean value) {
            this.closeOnBackdropClick = value;
            return this;
        }

        /**
         * Enables dragging the dialog by its title band.
         *
         * @param value {@code true} to allow dragging
         * @return this builder
         */
        public Builder dragEnabled(boolean value) {
            this.dragEnabled = value;
            return this;
        }

        /**
         * Enables resizing the dialog by its edges.
         *
         * @param value {@code true} to allow resizing
         * @return this builder
         */
        public Builder resizeEnabled(boolean value) {
            this.resizeEnabled = value;
            return this;
        }

        /**
         * Sets the action-bar layout (for example {@link RXDialog.ActionsLayout#PLATFORM}
         * to follow OS button ordering).
         *
         * @param value the actions layout
         * @return this builder
         */
        public Builder actionsLayout(RXDialog.ActionsLayout value) {
            this.actionsLayout = value;
            return this;
        }

        /**
         * Shows or hides the dialog's close (X) button. It is dialog chrome (overlaid at the
         * card's trailing top corner), so it works over any content.
         *
         * @param value {@code true} to show the close (X) button
         * @return this builder
         */
        public Builder closeButtonVisible(boolean value) {
            this.closeButtonVisible = value;
            return this;
        }

        /**
         * Gates the affirmative (default / first non-cancel) button on a validity
         * condition: while {@code condition} is not {@code true}, clicking that button
         * is vetoed and the dialog stays open. Other buttons (Cancel, ESC, backdrop) are
         * unaffected.
         *
         * @param condition the validity condition
         * @return this builder
         */
        public Builder validWhen(ObservableValue<Boolean> condition) {
            this.validCondition = condition;
            return this;
        }

        /**
         * Builds, shows and returns the dialog's result future.
         *
         * @return a future completed with the chosen button (or the dismiss result)
         * @throws IllegalStateException if there is no {@link RXOverlayPane} above the
         *                               owner, or that pane is not in a scene
         */
        public CompletableFuture<ButtonType> show() {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setContent(content != null ? content : new RXDialogContent(title, message));
            if (closeButtonVisible != null) {
                dialog.setCloseButtonVisible(closeButtonVisible);
            }
            if (buttons.isEmpty()) {
                dialog.getButtonTypes().setAll(ButtonType.OK);
            } else {
                dialog.getButtonTypes().setAll(buttons);
            }
            String typeStyleClass = typeStyleClass(type);
            if (typeStyleClass != null) {
                dialog.getStyleClass().add(typeStyleClass);
            }
            if (actionsLayout != null) {
                dialog.setActionsLayout(actionsLayout);
            }
            if (modal != null) {
                dialog.setModal(modal);
            }
            if (closeOnEscape != null) {
                dialog.setCloseOnEscape(closeOnEscape);
            }
            if (closeOnBackdropClick != null) {
                dialog.setCloseOnBackdropClick(closeOnBackdropClick);
            }
            if (dragEnabled != null) {
                dialog.setDragEnabled(dragEnabled);
            }
            if (resizeEnabled != null) {
                dialog.setResizeEnabled(resizeEnabled);
            }
            dialog.setResultConverter(buttonType -> buttonType);

            if (validCondition != null) {
                ButtonType affirmative = affirmativeButton(dialog.getButtonTypes());
                dialog.addEventHandler(RXDialogEvent.CLOSE_REQUEST, event -> {
                    // Gate only an explicit affirmative button click; ESC / backdrop / close-X
                    // (any non-ACTION_BUTTON reason) always dismiss, so a gated dialog is never stuck.
                    if (event.getCloseReason() == CloseReason.ACTION_BUTTON
                            && event.getButtonType() == affirmative
                            && !Boolean.TRUE.equals(validCondition.getValue())) {
                        event.consume();
                    }
                });
            }

            CompletableFuture<ButtonType> future = new CompletableFuture<>();
            dialog.setResultHandler(future::complete);
            dialog.show(owner);
            return future;
        }
    }

    // ==================== Busy handle ====================

    /**
     * Handle for a {@linkplain RXDialogs#busy(Node, String) busy dialog}.
     * Call {@link #close()} when the work finishes unless a task already
     * handles dismissal.
     *
     * <p>Busy dialogs ignore Escape and backdrop clicks. They consume unmodified
     * Enter while focus is inside the dialog. If focus moves outside it, for
     * example to a sidebar outside the covered {@link RXOverlayPane}, Enter
     * can still trigger a scene-wide accelerator such as a default button.</p>
     */
    public static final class Busy {

        private final RXDialog<?> dialog;

        Busy(RXDialog<?> dialog) {
            this.dialog = dialog;
        }

        /**
         * Dismisses the busy dialog. A no-op if it has already been dismissed.
         */
        public void close() {
            dialog.close();
        }

        /**
         * Returns whether the busy dialog is still showing.
         *
         * @return {@code true} while the dialog is showing
         */
        public boolean isShowing() {
            return dialog.isShowing();
        }
    }

    // ==================== Internals ====================

    private static CompletableFuture<ButtonType> message(Node owner, Type type, String title, String message,
                                                         ButtonType[] buttons) {
        Builder builder = create(owner).type(type).title(title).message(message);
        if (buttons.length > 0) {
            builder.buttons(buttons);
        }
        return builder.show();
    }

    // Spelled out rather than derived from the constant name, so renaming a
    // constant cannot silently rename a stylesheet hook.
    private static String typeStyleClass(Type type) {
        return switch (type) {
            case NONE -> null;
            case INFORMATION -> "information";
            case WARNING -> "warning";
            case ERROR -> "error";
            case CONFIRMATION -> "confirmation";
        };
    }

    // The button a validity gate applies to: the default button if there is one,
    // else the first non-cancel button, else the last button.
    private static ButtonType affirmativeButton(List<ButtonType> buttons) {
        for (ButtonType buttonType : buttons) {
            ButtonData data = buttonType.getButtonData();
            if (data != null && data.isDefaultButton()) {
                return buttonType;
            }
        }
        for (ButtonType buttonType : buttons) {
            ButtonData data = buttonType.getButtonData();
            if (data == null || !data.isCancelButton()) {
                return buttonType;
            }
        }
        return buttons.isEmpty() ? ButtonType.OK : buttons.get(buttons.size() - 1);
    }
}
