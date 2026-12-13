package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXSearchField.Row;
import javafx.geometry.Orientation;

/**
 * The list of the search field's popup: recent searches first, then suggestions,
 * as tall as its first visible rows measure. A cell reaches the popup through it,
 * for a suggestion's text and to remove a recent search.
 *
 * @param <T> the suggestion type
 */
public final class SearchListView<T> extends RXListView<Row<T>> {

    private final SearchPopupContent<T> content;

    SearchListView(SearchPopupContent<T> content) {
        this.content = content;
    }

    // ==================== For the cells ====================

    /**
     * Returns the text a suggestion shows: its converter text, or {@code toString()}.
     *
     * @param item the suggestion
     * @return the text, never {@code null}
     */
    public String suggestionText(T item) {
        return content.displayText(item);
    }

    /**
     * Removes a recent search as the built-in remove button does.
     *
     * @param text the recent search
     */
    public void removeHistory(String text) {
        content.removeHistory(text);
    }

    // ==================== Size and layout ====================

    /**
     * Returns the height of the first visible rows, measured when layout asks, so
     * the styles in effect at that moment count.
     *
     * @param width the width, or {@code -1}
     * @return the preferred height
     */
    @Override
    protected double computePrefHeight(double width) {
        return content.listPrefHeight(width);
    }

    /**
     * Returns {@link Orientation#HORIZONTAL}: rows that wrap are taller in a
     * narrower list, so the parent asks for the height at the width it gives, and
     * asks again when the width changes.
     *
     * @return the horizontal content bias
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /**
     * Lays the rows out, then lets the popup report the highlight again when a cell
     * shows the highlighted row only now: a row scrolled into view, or a cell bound
     * to new rows.
     */
    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        content.afterListLayout();
    }
}
