package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.HighlightSegmenter;
import io.github.leewyatt.rxcontrols.skins.RXHighlightTextViewSkin;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.PaintConverter;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A text control that also highlights one or more keywords inside its text.
 *
 * <p>Extends {@link RXTextView} with keyword matching: keywords are supplied via
 * {@link #getKeywords()} and matched either literally or as regular expressions,
 * case-sensitively or not, according to {@link #getMatchRules()}. The read-only
 * {@link #matchedProperty() matched} reports whether any keyword matched, so callers can
 * drive search / filter UIs (see {@link #isMatched()}).
 *
 * <p>Selection works as in {@link RXTextView}, but is off by default
 * ({@code selectable} is {@code false}); call {@code setSelectable(true)} to let users
 * select and copy. For the same reason the view is not focus traversable by default;
 * call {@code setFocusTraversable(true)} as well when it should be a Tab stop.
 *
 * <p>Keyword matching runs on the JavaFX application thread; very large text combined
 * with a catastrophically backtracking regular expression can stall it, so callers
 * should keep keyword patterns simple.
 */
public class RXHighlightTextView extends RXTextView {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-highlight-text-view";

    /**
     * Default matching rule: literal substring, case-insensitive.
     */
    private static final MatchRules DEFAULT_MATCH_RULES = MatchRules.LITERAL_IGNORE_CASE;

    /**
     * Default {@link #highlightFillProperty() highlightFill}: the keyword background.
     */
    private static final Paint DEFAULT_HIGHLIGHT_FILL = Color.web("#ffff00");

    // ==================== Constructors ====================

    /**
     * Creates an empty highlight-text control.
     */
    public RXHighlightTextView() {
        this("");
    }

    /**
     * Creates a highlight-text control with the given text and no keywords.
     *
     * @param text the text to display; {@code null} is treated as empty
     */
    public RXHighlightTextView(String text) {
        super(text);
        init();
    }

    /**
     * Creates a highlight-text control with the given text and keywords.
     *
     * @param text     the text to display; {@code null} is treated as empty
     * @param keywords the keywords to highlight; {@code null} adds none
     */
    public RXHighlightTextView(String text, String... keywords) {
        super(text);
        if (keywords != null) {
            Collections.addAll(this.keywords, keywords);
        }
        init();
    }

    private void init() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Highlight text is most often placed in lists / cards as search results, where it
        // should not capture drags from the enclosing cell; default to non-selectable. This
        // only overrides the inherited default — setSelectable(true) re-enables selection.
        setSelectable(false);
        // Nothing to do on a non-selectable view's focus, so it is no Tab stop either.
        setFocusTraversable(false);
        InvalidationListener recompute = obs -> recompute();
        textProperty().addListener(recompute);
        keywords.addListener(recompute);
        matchRules.addListener(recompute);
        recompute();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXHighlightTextViewSkin(this);
    }

    private void recompute() {
        MatchRules rules = getMatchRules();
        if (rules == null) {
            rules = DEFAULT_MATCH_RULES;
        }
        List<IndexRange> ranges = HighlightSegmenter.highlightRanges(
                getText(), keywords, rules.isRegex(), rules.isIgnoreCase());
        matched.set(!ranges.isEmpty());
        highlightRanges.set(ranges);
    }

    // ==================== Keywords ====================

    private final ObservableList<String> keywords = FXCollections.observableArrayList();

    /**
     * The list of keywords to highlight. Empty or blank entries are ignored; each
     * remaining entry is matched literally or as a regular expression depending on
     * {@link #matchRulesProperty()}. Occurrences of one keyword are matched
     * non-overlapping (via {@code Matcher.find()}); ranges from different keywords that
     * overlap or touch are merged into a single contiguous highlight.
     *
     * @return the live, mutable keyword list
     */
    public final ObservableList<String> getKeywords() {
        return keywords;
    }

    // ==================== Match Rules ====================

    private final ObjectProperty<MatchRules> matchRules =
            new SimpleObjectProperty<>(this, "matchRules", DEFAULT_MATCH_RULES);

    /**
     * How keywords are matched against the text (literal / regex, case sensitivity).
     * Defaults to {@link MatchRules#LITERAL_IGNORE_CASE}; {@code null} is treated as
     * the default.
     *
     * @return the match-rules property
     */
    public final ObjectProperty<MatchRules> matchRulesProperty() {
        return matchRules;
    }

    /**
     * Returns the matching rule.
     *
     * @return the match rule
     */
    public final MatchRules getMatchRules() {
        return matchRules.get();
    }

    /**
     * Sets the matching rule.
     *
     * @param value the match rule
     */
    public final void setMatchRules(MatchRules value) {
        matchRules.set(value);
    }

    // ==================== Matched (read-only) ====================

    private final ReadOnlyBooleanWrapper matched =
            new ReadOnlyBooleanWrapper(this, "matched", false);

    /**
     * Whether any keyword currently matches the text.
     *
     * @return the read-only matched property
     */
    public final ReadOnlyBooleanProperty matchedProperty() {
        return matched.getReadOnlyProperty();
    }

    /**
     * Returns whether any keyword currently matches the text.
     *
     * @return {@code true} if at least one keyword matches
     */
    public final boolean isMatched() {
        return matched.get();
    }

    // ==================== Highlight Ranges (read-only, skin-facing) ====================

    private final ReadOnlyObjectWrapper<List<IndexRange>> highlightRanges =
            new ReadOnlyObjectWrapper<>(this, "highlightRanges", List.of());

    /**
     * The merged, ordered, non-overlapping character ranges that currently match a
     * keyword — the single source of truth the skin consumes to paint the keyword
     * background highlight. Recomputed once per text / keyword / rule change (the same
     * pass that updates {@link #matchedProperty() matched}), so the matched flag and the
     * rendered highlights can never disagree.
     *
     * @return the read-only highlight-ranges property
     */
    public final ReadOnlyObjectProperty<List<IndexRange>> highlightRangesProperty() {
        return highlightRanges.getReadOnlyProperty();
    }

    /**
     * Returns the current highlight ranges (unmodifiable).
     *
     * @return the merged, ordered, non-overlapping highlight ranges
     */
    public final List<IndexRange> getHighlightRanges() {
        return highlightRanges.get();
    }

    // ==================== Highlight Fill ====================

    private final ObjectProperty<Paint> highlightFill =
            new StyleableObjectProperty<>(DEFAULT_HIGHLIGHT_FILL) {
                @Override
                public CssMetaData<? extends Styleable, Paint> getCssMetaData() {
                    return StyleableProperties.HIGHLIGHT_FILL;
                }

                @Override
                public Object getBean() {
                    return RXHighlightTextView.this;
                }

                @Override
                public String getName() {
                    return "highlightFill";
                }
            };

    /**
     * The background fill painted behind matched keywords. Styleable via
     * {@code -rx-highlight-fill}. Initial value is yellow ({@code #ffff00}); setting
     * {@code null} renders no keyword background (transparent) per the JavaFX
     * {@code Shape.setFill} convention.
     *
     * <p>Keyword highlighting only paints a background — it never changes the keyword text
     * colour. The matched glyphs keep the inherited {@link #textFillProperty() textFill}.
     *
     * @return the highlight-fill property
     */
    public final ObjectProperty<Paint> highlightFillProperty() {
        return highlightFill;
    }

    /**
     * Returns the keyword background fill.
     *
     * @return the highlight fill, or {@code null}
     */
    public final Paint getHighlightFill() {
        return highlightFill.get();
    }

    /**
     * Sets the keyword background fill.
     *
     * @param value the highlight fill, or {@code null} for no background
     */
    public final void setHighlightFill(Paint value) {
        highlightFill.set(value);
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXHighlightTextView, Paint> HIGHLIGHT_FILL =
                new CssMetaData<>("-rx-highlight-fill", PaintConverter.getInstance(), DEFAULT_HIGHLIGHT_FILL) {

                    @Override
                    public boolean isSettable(RXHighlightTextView node) {
                        return !node.highlightFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXHighlightTextView node) {
                        return (StyleableProperty<Paint>) node.highlightFillProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            final List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(RXTextView.getClassCssMetaData());
            styleables.add(HIGHLIGHT_FILL);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CssMetaData associated with this class, including that of its
     * superclasses.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }

    // ==================== Match Rules enum ====================

    /**
     * How keywords are matched against the text.
     */
    public enum MatchRules {
        /**
         * Literal substring match, case-sensitive.
         */
        LITERAL_CASE_SENSITIVE(false, false),
        /**
         * Literal substring match, case-insensitive.
         */
        LITERAL_IGNORE_CASE(false, true),
        /**
         * Regular-expression match, case-sensitive.
         */
        REGEX(true, false),
        /**
         * Regular-expression match, case-insensitive.
         */
        REGEX_IGNORE_CASE(true, true);

        private final boolean regex;
        private final boolean ignoreCase;

        MatchRules(boolean regex, boolean ignoreCase) {
            this.regex = regex;
            this.ignoreCase = ignoreCase;
        }

        /**
         * Returns whether keywords are treated as regular expressions.
         *
         * @return {@code true} if keywords are treated as regular expressions
         */
        public boolean isRegex() {
            return regex;
        }

        /**
         * Returns whether matching ignores case.
         *
         * @return {@code true} if matching ignores case
         */
        public boolean isIgnoreCase() {
            return ignoreCase;
        }
    }
}
