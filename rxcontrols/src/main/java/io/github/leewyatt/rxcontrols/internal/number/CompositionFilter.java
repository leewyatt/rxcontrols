package io.github.leewyatt.rxcontrols.internal.number;

import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.scene.control.IndexRange;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Event filter that keeps text of an input method away from a text field if the edit
 * filter of the field rejects it. The field would count rejected text as being there and
 * later take away as many characters of the number.
 */
public final class CompositionFilter implements EventHandler<InputMethodEvent> {

    private final TextField field;
    private final NumberFieldChangeFilter filter;
    // Where text that is not final yet is in the field, or null.
    private IndexRange composition;

    /**
     * Creates a filter for the input method events of a text field.
     *
     * @param field  the text field
     * @param filter the edit filter of the field
     */
    public CompositionFilter(TextField field, NumberFieldChangeFilter filter) {
        this.field = field;
        this.filter = filter;
    }

    /**
     * Consumes an event with text the field rejects. Text that is final is passed on
     * without the composition after it if only that is rejected.
     *
     * @param event the event
     */
    @Override
    public void handle(InputMethodEvent event) {
        if (event.getTarget() != field || !field.isEditable() || field.isDisabled()
                || field.textProperty().isBound()) {
            return;
        }
        String composed = event.getComposed().stream()
                .map(InputMethodTextRun::getText).collect(Collectors.joining());
        String committed = event.getCommitted();
        if (composed.isEmpty() && composition != null) {
            // The field takes the composition back, also if it rejects the final text.
            composition = null;
            return;
        }
        IndexRange replaced = composition == null ? field.getSelection() : composition;
        // The text may have become shorter meanwhile.
        int start = Math.min(replaced.getStart(), field.getLength());
        int end = Math.min(replaced.getEnd(), field.getLength());
        String before = field.getText(0, start) + committed;
        String after = field.getText(end, field.getLength());
        boolean keepsCommitted = !committed.isEmpty() && filter.isAcceptable(before + after);
        if (!composed.isEmpty() && (committed.isEmpty() || keepsCommitted)
                && filter.isAcceptable(before + composed + after)) {
            composition = new IndexRange(before.length(), before.length() + composed.length());
        } else if (!composed.isEmpty() || !keepsCommitted) {
            event.consume();
            if (keepsCommitted) {
                Event.fireEvent(field, new InputMethodEvent(event.getEventType(), List.of(), committed, 0));
            }
        }
    }
}
