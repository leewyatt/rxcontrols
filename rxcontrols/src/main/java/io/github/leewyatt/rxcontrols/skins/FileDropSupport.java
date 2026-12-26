package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.internal.FileUploadViewAccess;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake;
import io.github.leewyatt.rxcontrols.internal.upload.RejectionTexts;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Takes the files dropped on a file upload control or on its drop target, and
 * marks the control while files are dragged over either of them.
 *
 * <p>The control often lies inside its drop target. What it takes is consumed
 * there, so the target does not take it once more.</p>
 */
final class FileDropSupport {

    private static final PseudoClass DRAG_ACCEPT_PSEUDO = PseudoClass.getPseudoClass("drag-accept");
    private static final PseudoClass DRAG_REJECT_PSEUDO = PseudoClass.getPseudoClass("drag-reject");

    private final RXFileUploadView control;
    private final Runnable refusalAction;
    private final EventHandler<DragEvent> dragHandler = this::handle;

    /** The drop target the handler is installed on, or {@code null}. */
    private Node connectedTarget;

    /** Which of the control and the drop target the pointer is in. */
    private final Set<Object> hovered = new HashSet<>();

    /**
     * The files being dragged, empty when there are none to take. Kept until the
     * pointer has left: on some platforms each look at the dragboard is slow.
     */
    private List<File> files;

    private Reason refusal;
    private String refusalText;

    /**
     * Creates the support and lets the control take files.
     *
     * @param control       the control
     * @param disposer      releases the handler on the control
     * @param refusalAction runs when {@link #getRefusalText()} changes
     */
    FileDropSupport(RXFileUploadView control, RXSkinDisposer disposer, Runnable refusalAction) {
        this.control = control;
        this.refusalAction = refusalAction;
        disposer.registerEventHandler(control, DragEvent.ANY, dragHandler);
    }

    /**
     * Returns why the files being dragged are certain to be refused.
     *
     * @return the text, or {@code null} while no such files are over the control or the
     *         application wants no text for them
     */
    String getRefusalText() {
        return refusalText;
    }

    /**
     * Lets another node take files for the control, instead of the one before.
     *
     * @param target the node, or {@code null} for none
     */
    void connect(Node target) {
        Node newTarget = target == control ? null : target;
        if (newTarget == connectedTarget) {
            return;
        }
        if (connectedTarget != null) {
            connectedTarget.removeEventHandler(DragEvent.ANY, dragHandler);
            left(connectedTarget);
        }
        connectedTarget = newTarget;
        if (newTarget != null) {
            newTarget.addEventHandler(DragEvent.ANY, dragHandler);
        }
    }

    /** Lets go of the drop target and removes the marks from the control. */
    void dispose() {
        connect(null);
        end();
    }

    // ==================== Drag events ====================

    private void handle(DragEvent event) {
        EventType<DragEvent> type = event.getEventType();
        if (type == DragEvent.DRAG_ENTERED) {
            hovered.add(event.getSource());
        } else if (type == DragEvent.DRAG_OVER) {
            over(event);
        } else if (type == DragEvent.DRAG_DROPPED) {
            drop(event);
        } else if (type == DragEvent.DRAG_EXITED) {
            left(event.getSource());
        }
    }

    private void over(DragEvent event) {
        if (files == null) {
            files = filesToCopy(event.getDragboard());
        }
        if (files.isEmpty() || control.isDisabled()) {
            mark(false, null);
            return;
        }
        // Accepted even if none can be added: otherwise there is no drop, and with it
        // no chance to say why.
        event.acceptTransferModes(TransferMode.COPY);
        event.consume();
        mark(true, FileIntake.certainRefusal(files, limits(), control.getItems().size()));
    }

    private void drop(DragEvent event) {
        List<File> dropped = filesToCopy(event.getDragboard());
        // First, because adding the files runs code of the application.
        end();
        if (dropped.isEmpty() || control.isDisabled()) {
            return;
        }
        event.consume();
        event.setDropCompleted(FileUploadViewAccess.receive(control, dropped));
    }

    private void left(Object node) {
        hovered.remove(node);
        if (hovered.isEmpty()) {
            end();
        }
    }

    private void end() {
        hovered.clear();
        files = null;
        mark(false, null);
    }

    // ==================== Marks ====================

    private void mark(boolean dragged, Reason reason) {
        control.pseudoClassStateChanged(DRAG_ACCEPT_PSEUDO, dragged && reason == null);
        control.pseudoClassStateChanged(DRAG_REJECT_PSEUDO, reason != null);
        if (reason != refusal) {
            refusal = reason;
            String text = reason == null ? null
                    : RejectionTexts.refusal(files, reason, limits(), control.getRejectionTextFactory());
            refusalText = text == null || text.isEmpty() ? null : text;
            refusalAction.run();
        }
    }

    private FileIntake.Limits limits() {
        return FileIntake.Limits.of(control.getMaxFiles(), control.getMaxFileSize(), control.getAcceptedExtensions(),
                control.isFolderDropEnabled());
    }

    private static List<File> filesToCopy(Dragboard dragboard) {
        if (!dragboard.getTransferModes().contains(TransferMode.COPY)) {
            return List.of();
        }
        List<File> files = dragboard.getFiles();
        return files == null ? List.of() : files;
    }
}
