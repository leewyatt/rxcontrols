package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeInline;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle.Script;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.FontCssMetaData;
import javafx.css.PseudoClass;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.PaintConverter;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.HitInfo;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * A passage of a BBCode document: text in several formats that wraps as one, with images in it.
 *
 * <p>Nothing but text and images takes part in the layout. What is drawn behind the text (highlights,
 * the selection) and in front of it (the cover of concealed text) are unmanaged paths. Runs without a
 * style of their own take their font and color from the flow and not from a style sheet, which would
 * cost more than all the rest of a long document.
 *
 * <p>An offset counts the characters of the text that can be copied. The layout counts differently:
 * for it an image is one character, however long its description is, and a {@code Text} of the
 * application has as many as it shows, which can change.
 *
 * <p>The coordinates of a text flow start at the left also in a view from right to left, unlike those
 * of other nodes.
 */
final class BBCodeFlow extends TextFlow {

    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");
    private static final PseudoClass FOCUSED = PseudoClass.getPseudoClass("focused");

    private static final double SCRIPT_SCALE = 0.75;
    private static final double SUPER_SHIFT = -0.36;
    private static final double SUB_SHIFT = 0.16;
    // Monospaced fonts look larger than others of the same size
    private static final double CODE_SCALE = 0.92;

    private static final double MIN_BRIGHTNESS_FOR_BLACK = 0.6;
    private static final int MAX_HEIGHTS = 8;

    private final int passage;
    private final boolean isCode;
    private final String codeFamily;
    private final String coverName;

    private final List<Part> parts = new ArrayList<>();
    private int length;
    private boolean hasImages;
    private boolean hasNodes;

    private final List<Zone> zones = new ArrayList<>();
    private final List<Layer> layers = new ArrayList<>();
    private Layer selection;
    private Layer focusRing;
    private Zone hoveredZone;
    private Zone focusedZone;

    private int selectionStart;
    private int selectionEnd;

    /**
     * Creates an empty flow.
     *
     * @param passage    the number of the passage among those of the block, or -1 if it cannot be selected
     * @param isCode     whether all of the text is code
     * @param codeFamily the font family of code
     * @param coverName  what assistive technologies say for text that is still concealed
     */
    BBCodeFlow(int passage, boolean isCode, String codeFamily, String coverName) {
        this.passage = passage;
        this.isCode = isCode;
        this.codeFamily = codeFamily;
        this.coverName = coverName == null ? "" : coverName;
    }

    int passage() {
        return passage;
    }

    int length() {
        return length;
    }

    // ==================== Parts ====================

    /** A run of characters or a node in the text. */
    private static final class Part {

        private final Node node;
        private final BBCodeInline content;
        private final BBCodeStyle style;
        private final int start;
        private final int end;
        private int layoutStart;
        private int layoutEnd;
        // The concealed text that this belongs to, until that is shown
        private Zone cover;

        private Part(Node node, BBCodeInline content, int start, int length, int layoutStart) {
            this.node = node;
            this.content = content;
            style = content.style();
            this.start = start;
            this.end = start + length;
            moveTo(layoutStart);
        }

        private void moveTo(int newLayoutStart) {
            int layoutLength = 1;
            if (!node.isManaged()) {
                layoutLength = 0;
            } else if (node instanceof Text text) {
                layoutLength = text.getText() == null ? 0 : text.getText().length();
            }
            layoutStart = newLayoutStart;
            layoutEnd = newLayoutStart + layoutLength;
        }

        private boolean canHaveFocus() {
            return node instanceof Run || node instanceof BBCodeImage;
        }

        private String text() {
            if (node instanceof Run run) {
                return run.getText();
            }
            return node instanceof BBCodeImage image ? image.description() : "";
        }

        private boolean isBlank() {
            return node instanceof Run run && run.getText().chars()
                    .allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c));
        }

        private int toLayout(int offset) {
            if (node instanceof Run) {
                return layoutStart + offset - start;
            }
            return offset <= start ? layoutStart : layoutEnd;
        }

        private int toText(int layoutOffset) {
            if (node instanceof Run) {
                return start + layoutOffset - layoutStart;
            }
            return layoutOffset <= layoutStart ? start : end;
        }
    }

    /** Characters in one format. */
    private static class Run extends Text {

        private Runnable action;

        private Run(String text) {
            super(text);
            // The flow finds out itself what is under the mouse: the bounds of a run that wraps
            // include what is next to it.
            setMouseTransparent(true);
        }

        @Override
        public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
            return List.of();
        }

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            if (attribute == AccessibleAttribute.VISITED) {
                return Boolean.FALSE;
            }
            if (attribute == AccessibleAttribute.TEXT && getAccessibleText() != null) {
                return getAccessibleText();
            }
            return super.queryAccessibleAttribute(attribute, parameters);
        }

        @Override
        public void executeAccessibleAction(AccessibleAction accessibleAction, Object... parameters) {
            if (accessibleAction == AccessibleAction.FIRE && action != null) {
                action.run();
            } else {
                super.executeAccessibleAction(accessibleAction, parameters);
            }
        }
    }

    /**
     * Characters that take their color and underline from the style sheet, as those of a link do. The
     * values of the style sheet have properties of their own, for two reasons: what the tags of the text
     * ask for goes before them, and JavaFX 17 keeps the values it has found for one node for all nodes
     * with the same rules, but without those that code has set there.
     */
    private class ThemedRun extends Run {

        private static final CssMetaData<ThemedRun, Paint> FILL =
                new CssMetaData<>("-fx-fill", PaintConverter.getInstance(), null) {
                    @Override
                    public boolean isSettable(ThemedRun node) {
                        return true;
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(ThemedRun node) {
                        return (StyleableProperty<Paint>) node.themeFill;
                    }
                };

        private static final CssMetaData<ThemedRun, Boolean> UNDERLINE =
                new CssMetaData<>("-fx-underline", BooleanConverter.getInstance(), Boolean.FALSE) {
                    @Override
                    public boolean isSettable(ThemedRun node) {
                        return true;
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(ThemedRun node) {
                        return (StyleableProperty<Boolean>) node.themeUnderline;
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = List.of(FILL, UNDERLINE);

        final BBCodeStyle style;

        private final ObjectProperty<Paint> themeFill =
                new SimpleStyleableObjectProperty<>(FILL, this, "themeFill") {
                    @Override
                    protected void invalidated() {
                        updateFill(ThemedRun.this, style);
                    }
                };

        private final BooleanProperty themeUnderline =
                new SimpleStyleableBooleanProperty(UNDERLINE, this, "themeUnderline", false) {
                    @Override
                    protected void invalidated() {
                        setUnderline(style.underline() || get());
                    }
                };

        private ThemedRun(String text, BBCodeStyle style) {
            super(text);
            this.style = style;
            if (style.link() != null) {
                getStyleClass().add("link");
            }
        }

        @Override
        public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
            return STYLEABLES;
        }
    }

    /** Characters to which the text gives a style class or CSS. All properties of a text can be set. */
    private final class StyledRun extends ThemedRun {

        private static final CssMetaData<StyledRun, Font> FONT = new FontCssMetaData<>("-fx-font", null) {
            @Override
            public boolean isSettable(StyledRun node) {
                return true;
            }

            @Override
            @SuppressWarnings("unchecked")
            public StyleableProperty<Font> getStyleableProperty(StyledRun node) {
                return (StyleableProperty<Font>) node.themeFont;
            }
        };

        private static final CssMetaData<StyledRun, Boolean> STRIKETHROUGH =
                new CssMetaData<>("-fx-strikethrough", BooleanConverter.getInstance(), Boolean.FALSE) {
                    @Override
                    public boolean isSettable(StyledRun node) {
                        return true;
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(StyledRun node) {
                        return (StyleableProperty<Boolean>) node.themeStrikethrough;
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> own =
                    List.of(ThemedRun.FILL, ThemedRun.UNDERLINE, FONT, STRIKETHROUGH);
            Set<String> names = own.stream().map(CssMetaData::getProperty).collect(Collectors.toSet());
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Text.getClassCssMetaData());
            styleables.removeIf(styleable -> names.contains(styleable.getProperty()));
            styleables.addAll(own);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }

        private final ObjectProperty<Font> themeFont =
                new SimpleStyleableObjectProperty<>(FONT, this, "themeFont") {
                    @Override
                    protected void invalidated() {
                        updateFont(StyledRun.this, style);
                    }
                };

        private final BooleanProperty themeStrikethrough =
                new SimpleStyleableBooleanProperty(STRIKETHROUGH, this, "themeStrikethrough", false) {
                    @Override
                    protected void invalidated() {
                        setStrikethrough(style.strikethrough() || get());
                    }
                };

        private StyledRun(String text, BBCodeStyle style) {
            super(text, style);
            getStyleClass().addAll(style.styleClasses());
            setStyle(style.inlineStyle());
        }

        @Override
        public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
            return STYLEABLES;
        }
    }

    /** Adds characters at the end. */
    void addText(BBCodeInline.Text content) {
        String text = content.text();
        BBCodeStyle style = content.style();
        Run run;
        if (!style.styleClasses().isEmpty() || style.inlineStyle() != null) {
            run = new StyledRun(text, style);
        } else {
            run = style.link() == null ? new Run(text) : new ThemedRun(text, style);
        }
        if (style.underline()) {
            run.setUnderline(true);
        }
        if (style.strikethrough()) {
            run.setStrikethrough(true);
        }
        add(run, content, text.length());
    }

    /**
     * Adds a node at the end.
     *
     * @param node    the node
     * @param content what it shows
     */
    void addNode(Node node, BBCodeInline content) {
        add(node, content, DocumentText.textOf(content).length());
    }

    private void add(Node node, BBCodeInline content, int textLength) {
        Part part = new Part(node, content, length, textLength, layoutLength());
        parts.add(part);
        hasImages |= node instanceof BBCodeImage;
        hasNodes |= !(node instanceof Run) && !(node instanceof BBCodeImage);
        length = part.end;
    }

    private int layoutLength() {
        return parts.isEmpty() ? 0 : parts.get(parts.size() - 1).layoutEnd;
    }

    /**
     * Shows what has been added.
     *
     * @param onAction  is called when a link is activated
     * @param isCovered whether the text around this one already conceals all of it
     */
    void complete(Consumer<String> onAction, boolean isCovered) {
        List<Node> nodes = new ArrayList<>(parts.size());
        for (Part part : parts) {
            nodes.add(part.node);
        }
        addBackgrounds();
        // Concealed text first: it covers the links in it
        if (!isCovered) {
            addZones(onAction, true);
        }
        addZones(onAction, false);
        for (Layer layer : layers) {
            nodes.add(layer.kind == LayerKind.COVER ? nodes.size() : 0, layer.path);
        }
        getChildren().setAll(nodes);
        updateFonts();
        updateFills();
    }

    private Part partAt(int layoutIndex) {
        int low = 0;
        int high = parts.size() - 1;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (parts.get(middle).layoutEnd <= layoutIndex) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return parts.get(low);
    }

    private int toLayout(int offset) {
        for (Part part : parts) {
            if (offset < part.end) {
                return part.toLayout(offset);
            }
        }
        return layoutLength();
    }

    // ==================== Font and color ====================

    private static final FontCssMetaData<BBCodeFlow> FONT = new FontCssMetaData<>("-fx-font", Font.getDefault()) {
        @Override
        public boolean isSettable(BBCodeFlow node) {
            return !node.font.isBound();
        }

        @Override
        @SuppressWarnings("unchecked")
        public StyleableProperty<Font> getStyleableProperty(BBCodeFlow node) {
            return (StyleableProperty<Font>) node.font;
        }
    };

    private static final CssMetaData<BBCodeFlow, Paint> TEXT_FILL =
            new CssMetaData<>("-fx-text-fill", PaintConverter.getInstance(), Color.BLACK) {
                @Override
                public boolean isSettable(BBCodeFlow node) {
                    return !node.textFill.isBound();
                }

                @Override
                @SuppressWarnings("unchecked")
                public StyleableProperty<Paint> getStyleableProperty(BBCodeFlow node) {
                    return (StyleableProperty<Paint>) node.textFill;
                }
            };

    private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

    static {
        List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(TextFlow.getClassCssMetaData());
        Collections.addAll(styleables, FONT, TEXT_FILL);
        STYLEABLES = Collections.unmodifiableList(styleables);
    }

    private final ObjectProperty<Font> font =
            new SimpleStyleableObjectProperty<>(FONT, this, "font", Font.getDefault()) {
                @Override
                protected void invalidated() {
                    updateFonts();
                }
            };

    private final ObjectProperty<Paint> textFill =
            new SimpleStyleableObjectProperty<>(TEXT_FILL, this, "textFill", Color.BLACK) {
                @Override
                protected void invalidated() {
                    updateFills();
                }
            };

    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return STYLEABLES;
    }

    private Font fontOrDefault() {
        return font.get() == null ? Font.getDefault() : font.get();
    }

    private void updateFonts() {
        for (Part part : parts) {
            if (part.node instanceof Run run) {
                updateFont(run, part.style);
            } else if (part.node instanceof BBCodeImage image) {
                image.setFontSize(fontOrDefault().getSize());
            }
        }
    }

    private void updateFont(Run run, BBCodeStyle style) {
        Font base = run instanceof StyledRun styled && styled.themeFont.get() != null
                ? styled.themeFont.get() : fontOrDefault();
        run.setFont(fontOf(base, style));
        // A style can move the characters of the others
        if (style.script() != Script.NONE) {
            run.setTranslateY(base.getSize() * (style.script() == Script.SUB ? SUB_SHIFT : SUPER_SHIFT));
        }
    }

    private Font fontOf(Font base, BBCodeStyle style) {
        boolean code = isCode || style.code();
        if (!code && !style.bold() && !style.italic() && style.fontFamily() == null && style.fontScale() == 1
                && style.fontSize() == 0 && style.script() == Script.NONE) {
            return base;
        }
        double size = style.fontSize() > 0 ? style.fontSize() : base.getSize() * style.fontScale();
        if (style.script() != Script.NONE) {
            size *= SCRIPT_SCALE;
        }
        if (code) {
            size *= CODE_SCALE;
        }
        String family = code ? codeFamily : style.fontFamily() != null ? style.fontFamily() : base.getFamily();
        String baseStyle = base.getStyle().toLowerCase(Locale.ROOT);
        boolean bold = style.bold() || baseStyle.contains("bold");
        boolean italic = style.italic() || baseStyle.contains("italic") || baseStyle.contains("oblique");
        return Font.font(family, bold ? FontWeight.BOLD : FontWeight.NORMAL,
                italic ? FontPosture.ITALIC : FontPosture.REGULAR, size);
    }

    private void updateFills() {
        for (Part part : parts) {
            if (part.node instanceof Run run) {
                updateFill(run, part.style);
            }
        }
    }

    private void updateFill(Run run, BBCodeStyle style) {
        Paint ownFill = run instanceof ThemedRun themed ? themed.themeFill.get() : null;
        boolean isChosen = ownFill != null && run instanceof StyledRun && style.link() == null;
        if (style.color() != null) {
            run.setFill(style.color());
        } else if (style.highlight() != null && !isChosen) {
            // The color of the theme can be unreadable on one that the text has set
            run.setFill(isBright(style.highlight()) ? Color.BLACK : Color.WHITE);
        } else {
            run.setFill(ownFill == null ? textFill.get() : ownFill);
        }
    }

    private static boolean isBright(Color color) {
        return 0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue()
                > MIN_BRIGHTNESS_FOR_BLACK;
    }

    // ==================== Links and concealed text ====================

    /** Characters that react to a click: a link, or text that is concealed until then. */
    static final class Zone {

        private final String link;
        private final List<Part> parts;
        // What gets the focus: the first characters or image, for a link the first that can be seen
        private Part target;
        private Layer cover;

        private Zone(String link, List<Part> parts) {
            this.link = link;
            this.parts = List.copyOf(parts);
        }

        private void updateTarget() {
            if (target == null && (link == null || isVisible())) {
                target = parts.stream().filter(part -> part.canHaveFocus() && (link == null || part.cover == null))
                        .findFirst().orElse(null);
            }
        }

        // Between concealed parts, a space does not show that there is a link
        private boolean isVisible() {
            return parts.stream().anyMatch(part -> part.cover == null && !part.isBlank());
        }

        private int layoutStart() {
            return parts.get(0).layoutStart;
        }

        private int layoutEnd() {
            return parts.get(parts.size() - 1).layoutEnd;
        }

        /** Returns the address, or {@code null} for concealed text. */
        String link() {
            return link;
        }

        /** Returns what a press on this is for. */
        Purpose purpose() {
            return new Purpose(link, link == null ? parts.stream().map(part -> part.content).toList() : null);
        }
    }

    /**
     * The link to follow or the content to show. It is the same after the nodes were replaced, and does
     * not keep them in memory.
     */
    record Purpose(String link, List<BBCodeInline> concealed) {
    }

    private void addZones(Consumer<String> onAction, boolean concealed) {
        int first = 0;
        while (first < parts.size()) {
            BBCodeStyle style = parts.get(first).style;
            int last = first;
            if (concealed ? style.concealed() : style.link() != null) {
                while (last + 1 < parts.size() && (concealed ? parts.get(last + 1).style.concealed()
                        : style.link().equals(parts.get(last + 1).style.link()))) {
                    last++;
                }
                addZone(onAction, new Zone(concealed ? null : style.link(), parts.subList(first, last + 1)));
            }
            first = last + 1;
        }
    }

    private void addZone(Consumer<String> onAction, Zone zone) {
        zones.add(zone);
        if (zone.link == null) {
            zone.cover = new Layer(LayerKind.COVER, "cover");
            zone.cover.parts.addAll(zone.parts);
            layers.add(zone.cover);
            zone.parts.forEach(part -> part.cover = zone);
            zone.updateTarget();
            setContentVisible(zone, false);
        }
        updateTabStop(onAction, zone);
    }

    /** A link that is still concealed as a whole has none: nobody can know where it leads. */
    private void updateTabStop(Consumer<String> onAction, Zone zone) {
        zone.updateTarget();
        if (zone.target == null) {
            return;
        }
        Node node = zone.target.node;
        Runnable action = () -> {
            Zone current = zoneOf(node);
            if (current != null) {
                activate(current, onAction);
            }
        };
        if (node instanceof Run run) {
            run.action = action;
        } else if (node instanceof BBCodeImage image) {
            image.setAction(action);
        }
        if (zone.link != null) {
            node.setAccessibleRole(AccessibleRole.HYPERLINK);
            node.setAccessibleText(zone.parts.stream().filter(part -> part.cover == null).map(Part::text)
                    .collect(Collectors.joining()));
        } else {
            node.setAccessibleRole(AccessibleRole.BUTTON);
        }
        if (!node.isFocusTraversable()) {
            node.setFocusTraversable(true);
            node.focusedProperty().addListener((observable, oldValue, focused) -> updateFocusRing(node));
        }
    }

    /** Returns the link or concealed text of what has the focus, or {@code null}. */
    Zone zoneOf(Node node) {
        for (Zone zone : zones) {
            if (zone.target != null && zone.target.node == node) {
                return zone;
            }
        }
        return null;
    }

    /** Follows a link or shows concealed text. */
    void activate(Zone zone, Consumer<String> onAction) {
        if (zone.link != null) {
            onAction.accept(zone.link);
            return;
        }
        zones.remove(zone);
        layers.remove(zone.cover);
        getChildren().remove(zone.cover.path);
        zone.parts.forEach(part -> part.cover = null);
        setContentVisible(zone, true);
        for (Zone link : zones) {
            if (link.link != null) {
                updateTabStop(onAction, link);
            }
        }
        if (zone.target == null) {
            return;
        }
        Node node = zone.target.node;
        if (zoneOf(node) == null) {
            node.setFocusTraversable(false);
            node.setAccessibleRole(node instanceof Run ? AccessibleRole.TEXT : AccessibleRole.IMAGE_VIEW);
        }
        updateFocusRing(node);
    }

    /** Themes and applications may give the cover a translucent color, so what it covers is not drawn. */
    private void setContentVisible(Zone zone, boolean visible) {
        for (Part part : zone.parts) {
            if (part.canHaveFocus()) {
                // An invisible node could not have the focus, and the opacity is up to the style sheets
                part.node.setClip(visible ? null : new Rectangle());
                String name = part == zone.target ? coverName : "";
                part.node.setAccessibleText(visible ? part.text() : name);
            } else {
                part.node.setVisible(visible);
            }
        }
    }

    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        // The application can give a name to the content of its tags
        boolean isNamed = getAccessibleText() != null && !getAccessibleText().isEmpty();
        if (attribute != AccessibleAttribute.TEXT || isNamed) {
            return super.queryAccessibleAttribute(attribute, parameters);
        }
        StringBuilder text = new StringBuilder();
        Zone lastCover = null;
        for (Part part : parts) {
            if (part.cover != null) {
                if (part.cover != lastCover) {
                    text.append(coverName);
                    lastCover = part.cover;
                }
            } else if (part.canHaveFocus()) {
                text.append(part.text());
            } else {
                Object nodeText = part.node.queryAccessibleAttribute(attribute, parameters);
                text.append(nodeText == null ? "" : nodeText);
            }
        }
        return text.toString();
    }

    /** Returns the link or concealed text at a point of this flow, or {@code null}. */
    Zone zoneAt(double x, double y) {
        if (zones.isEmpty()) {
            return null;
        }
        int index = hit(x, y).getCharIndex();
        for (Zone zone : zones) {
            if (index >= zone.layoutStart() && index < zone.layoutEnd()) {
                double contentX = x - snappedLeftInset();
                double contentY = y - snappedTopInset();
                for (Box box : boxesOf(zone.layoutStart(), zone.layoutEnd())) {
                    if (contentX >= box.left && contentX <= box.right && contentY >= box.top
                            && contentY <= box.bottom) {
                        return zone;
                    }
                }
                return null;
            }
        }
        return null;
    }

    /** Shows which link the mouse is over: all of it, also when it has several formats. */
    void setHoveredZone(Zone zone) {
        if (zone != hoveredZone) {
            setPseudoClass(hoveredZone, HOVER, false);
            hoveredZone = zone;
            setPseudoClass(zone, HOVER, true);
        }
    }

    private void setPseudoClass(Zone zone, PseudoClass pseudoClass, boolean active) {
        if (zone == null) {
            return;
        }
        for (Part part : zone.parts) {
            if (part.node instanceof Run) {
                part.node.pseudoClassStateChanged(pseudoClass, active);
            }
        }
    }

    private void updateFocusRing(Node node) {
        Zone zone = node.isFocused() ? zoneOf(node) : null;
        setPseudoClass(focusedZone, FOCUSED, false);
        focusedZone = zone;
        setPseudoClass(zone, FOCUSED, true);
        if (focusRing == null) {
            if (zone == null) {
                return;
            }
            focusRing = new Layer(LayerKind.OUTLINE, "focus-ring");
            layers.add(focusRing);
            getChildren().add(focusRing.path);
        }
        focusRing.parts.clear();
        if (zone != null) {
            focusRing.parts.addAll(zone.parts);
        }
        // Also when it is empty: the style sheet might draw the outline of nothing
        focusRing.path.setVisible(zone != null);
        focusRing.draw();
    }

    // ==================== Behind the text ====================

    private void addBackgrounds() {
        Layer code = null;
        // null for the color of the theme
        Map<Color, Layer> highlights = new HashMap<>();
        for (Part part : parts) {
            if (part.style.highlighted()) {
                highlights.computeIfAbsent(part.style.highlight(), this::addHighlight).parts.add(part);
            }
            if (part.style.code()) {
                if (code == null) {
                    code = new Layer(LayerKind.ROUNDED, "code-background");
                    layers.add(code);
                }
                code.parts.add(part);
            }
        }
    }

    private Layer addHighlight(Color color) {
        Layer layer = new Layer(LayerKind.PLAIN, color == null ? "highlight" : null);
        if (color != null) {
            layer.path.setFill(color);
        }
        layers.add(layer);
        return layer;
    }

    /**
     * Shows a part of the text as selected.
     *
     * @param start the first offset, can be before the text
     * @param end   the offset behind the last character, can be behind the text
     */
    void select(int start, int end) {
        int newStart = Math.max(0, start);
        int newEnd = Math.min(length, end);
        if (newStart >= newEnd) {
            newStart = 0;
            newEnd = 0;
        }
        if (newStart == selectionStart && newEnd == selectionEnd) {
            return;
        }
        selectionStart = newStart;
        selectionEnd = newEnd;
        if (selection == null) {
            selection = new Layer(LayerKind.PLAIN, "selection") {
                @Override
                List<int[]> ranges() {
                    return selectionStart == selectionEnd ? List.of()
                            : List.of(new int[]{toLayout(selectionStart), toLayout(selectionEnd)});
                }
            };
            // Right behind the text
            getChildren().add(parts.isEmpty() ? 0 : getChildren().indexOf(parts.get(0).node), selection.path);
            layers.add(selection);
        }
        selection.draw();
        for (Part part : parts) {
            if (part.node instanceof BBCodeImage image) {
                image.setSelected(part.start < newEnd && part.end > newStart);
            }
        }
    }

    private enum LayerKind {

        /** Behind the text, exactly as large. */
        PLAIN(0, 0),

        /** Behind the text and a little larger, with round corners. */
        ROUNDED(2, 3),

        /** In front of the text. */
        COVER(0, 3),

        /** A line around the text. */
        OUTLINE(1, 3);

        private final double outset;
        private final double radius;

        LayerKind(double outset, double radius) {
            this.outset = outset;
            this.radius = radius;
        }
    }

    /** Shapes that follow some parts of the text through all lines. */
    private class Layer {

        private final Path path = new Path();
        private final LayerKind kind;
        private final List<Part> parts = new ArrayList<>(1);

        private Layer(LayerKind kind, String styleClass) {
            this.kind = kind;
            if (styleClass != null) {
                path.getStyleClass().add(styleClass);
            }
            if (kind != LayerKind.OUTLINE) {
                path.setStroke(null);
            }
            path.setManaged(false);
            path.setMouseTransparent(true);
            // Like the coordinates of the flow
            path.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        }

        /** Returns where the characters to draw are for the layout, those without a gap as one range. */
        List<int[]> ranges() {
            List<int[]> ranges = new ArrayList<>();
            int[] last = null;
            for (Part part : parts) {
                if (last != null && last[1] == part.layoutStart) {
                    last[1] = part.layoutEnd;
                } else {
                    last = new int[]{part.layoutStart, part.layoutEnd};
                    ranges.add(last);
                }
            }
            return ranges;
        }

        private void draw() {
            if (isNeedsLayout()) {
                // Is drawn after it
                return;
            }
            List<PathElement> elements = new ArrayList<>();
            for (int[] range : ranges()) {
                for (Box box : boxesOf(range[0], range[1])) {
                    box.addTo(elements, kind.outset, kind.radius);
                }
            }
            path.getElements().setAll(elements);
            path.setLayoutX(snappedLeftInset());
            path.setLayoutY(snappedTopInset());
        }
    }

    /** The place of some characters in one line. */
    private static final class Box {

        private double left = Double.POSITIVE_INFINITY;
        private double top = Double.POSITIVE_INFINITY;
        private double right = Double.NEGATIVE_INFINITY;
        private double bottom = Double.NEGATIVE_INFINITY;

        private void include(double x, double y) {
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }

        private boolean continues(Box other) {
            return top == other.top && bottom == other.bottom
                    && left <= other.right + 0.5 && right >= other.left - 0.5;
        }

        private void addTo(List<PathElement> elements, double outset, double radius) {
            double x1 = left - outset;
            double x2 = right + outset;
            double r = Math.min(radius, Math.min(x2 - x1, bottom - top) / 2);
            if (r <= 0) {
                Collections.addAll(elements, new MoveTo(x1, top), new LineTo(x2, top), new LineTo(x2, bottom),
                        new LineTo(x1, bottom), new ClosePath());
                return;
            }
            Collections.addAll(elements, new MoveTo(x1 + r, top),
                    new LineTo(x2 - r, top), new ArcTo(r, r, 0, x2, top + r, false, true),
                    new LineTo(x2, bottom - r), new ArcTo(r, r, 0, x2 - r, bottom, false, true),
                    new LineTo(x1 + r, bottom), new ArcTo(r, r, 0, x1, bottom - r, false, true),
                    new LineTo(x1, top + r), new ArcTo(r, r, 0, x1 + r, top, false, true), new ClosePath());
        }
    }

    // ==================== Geometry ====================

    private boolean isRightToLeft() {
        return getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private double contentWidth() {
        return getWidth() - snappedLeftInset() - snappedRightInset();
    }

    /** Returns where some characters are, relative to the content area. */
    private List<Box> boxesOf(int start, int end) {
        List<Box> boxes = new ArrayList<>();
        // The shape counts from the right then
        boolean isRightToLeft = isRightToLeft();
        double width = contentWidth();
        Box box = null;
        for (PathElement element : rangeShape(start, end)) {
            if (element instanceof MoveTo move) {
                addBox(boxes, box, width);
                box = new Box();
                box.include(isRightToLeft ? width - move.getX() : move.getX(), move.getY());
            } else if (element instanceof LineTo line && box != null) {
                box.include(isRightToLeft ? width - line.getX() : line.getX(), line.getY());
            }
        }
        addBox(boxes, box, width);
        return boxes;
    }

    private static void addBox(List<Box> boxes, Box box, double width) {
        if (box == null) {
            return;
        }
        // The space at which a line wraps can be outside
        box.left = Math.max(0, box.left);
        box.right = Math.min(width, box.right);
        if (box.right <= box.left) {
            return;
        }
        if (!boxes.isEmpty() && box.continues(boxes.get(boxes.size() - 1))) {
            Box last = boxes.get(boxes.size() - 1);
            last.include(box.left, box.top);
            last.include(box.right, box.bottom);
        } else {
            boxes.add(box);
        }
    }

    private HitInfo hit(double x, double y) {
        double contentX = x - snappedLeftInset();
        if (isRightToLeft() && HitTest.COUNTS_FROM_RIGHT) {
            contentX = contentWidth() - contentX;
        }
        return hitTest(new Point2D(contentX, y - snappedTopInset()));
    }

    /** Returns the height of the first line. */
    double firstLineHeight() {
        List<Box> boxes = layoutLength() == 0 ? List.of() : boxesOf(0, 1);
        return boxes.isEmpty() ? fontOrDefault().getSize() : boxes.get(0).bottom - boxes.get(0).top;
    }

    /** Returns the offset between two characters that is closest to a point of this flow. */
    int offsetAt(double x, double y) {
        if (parts.isEmpty()) {
            return 0;
        }
        int index = hit(x, y).getInsertionIndex();
        Part part = partAt(Math.max(0, index - 1));
        int offset = Math.min(part.toText(index), length);
        if (part.node instanceof Run run && offset > part.start && offset < part.end
                && Character.isLowSurrogate(run.getText().charAt(offset - part.start))) {
            offset++;
        }
        return offset;
    }

    /** Returns the offset of the character at a point of this flow. */
    int characterAt(double x, double y) {
        if (parts.isEmpty()) {
            return 0;
        }
        int index = Math.max(0, hit(x, y).getCharIndex());
        Part part = partAt(index);
        return part.node instanceof Run ? Math.min(part.toText(index), length) : part.start;
    }

    /** Which way {@link TextFlow#hitTest} counts in text from right to left; JavaFX has changed that. */
    private static final class HitTest {

        private static final boolean COUNTS_FROM_RIGHT = countsFromRight();

        private static boolean countsFromRight() {
            Text text = new Text("abc");
            TextFlow flow = new TextFlow(text);
            flow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            flow.resize(flow.prefWidth(-1), flow.prefHeight(-1));
            flow.layout();
            return flow.hitTest(new Point2D(flow.getWidth() + 1, 1)).getInsertionIndex() == 0;
        }
    }

    // ==================== Layout ====================

    // The preferred width and the heights for the last widths, if there are images. A parent can ask
    // for the height at one width and then give another, as a scroll pane does because of its scroll
    // bar. Fitting the images to both requests a layout each time, which would never end.
    private double knownPrefWidth = -1;
    private final Map<Double, Double> heights = new HashMap<>();
    private boolean areNodesLaidOut;
    private boolean isPreparing;

    @Override
    public void requestLayout() {
        // The constructor of the parent class can call this
        if (heights != null && !isPreparing) {
            knownPrefWidth = -1;
            heights.clear();
            areNodesLaidOut = false;
        }
        super.requestLayout();
    }

    /** Gives the images their size for a width of this flow, and the nodes of the application theirs. */
    private void prepare(double width) {
        if (!hasImages && (!hasNodes || areNodesLaidOut)) {
            return;
        }
        isPreparing = true;
        for (Part part : parts) {
            if (part.node instanceof BBCodeImage image) {
                Insets insets = getInsets();
                image.setAvailableWidth(width - insets.getLeft() - insets.getRight());
            } else if (!(part.node instanceof Run) && !areNodesLaidOut) {
                // The flow asks for the baseline before the layout, but most nodes know it only after it
                part.node.autosize();
                if (part.node instanceof Parent parent) {
                    parent.layout();
                }
            }
        }
        areNodesLaidOut = true;
        isPreparing = false;
    }

    @Override
    protected void layoutChildren() {
        prepare(getWidth());
        super.layoutChildren();
        if (hasNodes) {
            int layoutStart = 0;
            for (Part part : parts) {
                part.moveTo(layoutStart);
                layoutStart = part.layoutEnd;
            }
        }
        for (Layer layer : layers) {
            layer.draw();
        }
    }

    @Override
    protected double computePrefWidth(double height) {
        if (hasImages && knownPrefWidth >= 0) {
            return knownPrefWidth;
        }
        prepare(Double.MAX_VALUE);
        knownPrefWidth = super.computePrefWidth(height);
        return knownPrefWidth;
    }

    @Override
    protected double computePrefHeight(double width) {
        Double known = heights.get(width);
        if (known != null) {
            return known;
        }
        prepare(width < 0 ? Double.MAX_VALUE : width);
        double height = super.computePrefHeight(width);
        if (hasImages) {
            if (heights.size() == MAX_HEIGHTS) {
                heights.clear();
            }
            heights.put(width, height);
        }
        return height;
    }

    @Override
    protected void setWidth(double value) {
        prepare(value);
        super.setWidth(value);
    }
}
