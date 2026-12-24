package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.input.DragboardHelper;
import com.sun.javafx.tk.TKClipboard;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Drags files over nodes the way a scene does it for a drag of the system: the
 * nodes the pointer leaves and enters are told first, then the node under it.
 * The dragboard exists only in memory; the clipboard of the system and the
 * mouse are not involved. Use it on the FX thread.
 */
final class FileDrag {

    private final Dragboard dragboard;
    private final List<Node> path = new ArrayList<>();
    private int fileReads;

    /**
     * Starts a drag.
     *
     * @param files the dragged files, or {@code null} for a drag of something else
     * @param modes what the source of the drag offers
     */
    FileDrag(List<File> files, TransferMode... modes) {
        TKClipboard clipboard = (TKClipboard) Proxy.newProxyInstance(FileDrag.class.getClassLoader(),
                new Class<?>[] {TKClipboard.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getContent" -> arguments[0] == DataFormat.FILES ? read(files) : null;
                    case "hasContent" -> arguments[0] == DataFormat.FILES && files != null;
                    case "getContentTypes" -> files == null ? Set.of(DataFormat.PLAIN_TEXT) : Set.of(DataFormat.FILES);
                    case "getTransferModes" -> Set.of(modes);
                    default -> null;
                });
        dragboard = DragboardHelper.createDragboard(clipboard);
    }

    /** Starts a drag of files that can be copied. */
    static FileDrag copying(List<File> files) {
        return new FileDrag(files, TransferMode.COPY, TransferMode.MOVE);
    }

    /** Moves the pointer onto a node; returns whether a drop would be taken there. */
    boolean over(Node node) {
        moveTo(node);
        // A platform proposes a mode; without one nothing can be accepted.
        DragEvent event = event(DragEvent.DRAG_OVER, node, TransferMode.MOVE);
        Event.fireEvent(node, event);
        return event.getAcceptedTransferMode() == TransferMode.COPY;
    }

    /** Drops on the node under the pointer; returns whether the drop was completed. */
    boolean drop() {
        Node node = path.get(0);
        DragEvent event = event(DragEvent.DRAG_DROPPED, node, TransferMode.COPY);
        Event.fireEvent(node, event);
        moveTo(null);
        return event.isDropCompleted();
    }

    /** Moves the pointer out of the window. */
    void leave() {
        moveTo(null);
    }

    /** How often the files were read from the dragboard. */
    int fileReads() {
        return fileReads;
    }

    private List<File> read(List<File> files) {
        fileReads++;
        return files;
    }

    private void moveTo(Node node) {
        List<Node> entered = new ArrayList<>();
        for (Node current = node; current != null; current = current.getParent()) {
            entered.add(current);
        }
        List<Node> left = new ArrayList<>(path);
        left.removeAll(entered);
        Collections.reverse(left);
        List<Node> added = new ArrayList<>(entered);
        added.removeAll(path);
        Collections.reverse(added);
        path.clear();
        path.addAll(entered);
        for (Node current : left) {
            Event.fireEvent(current, event(DragEvent.DRAG_EXITED_TARGET, current, null));
        }
        for (Node current : added) {
            Event.fireEvent(current, event(DragEvent.DRAG_ENTERED_TARGET, current, null));
        }
    }

    private DragEvent event(EventType<DragEvent> type, Node node, TransferMode mode) {
        return new DragEvent(null, node, type, dragboard, 0.0, 0.0, 0.0, 0.0, mode, null, null, null);
    }
}
