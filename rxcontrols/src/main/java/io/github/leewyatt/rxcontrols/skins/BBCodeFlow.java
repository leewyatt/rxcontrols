package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle.Script;
import javafx.beans.property.ObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.FontCssMetaData;
import javafx.css.PseudoClass;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.css.converter.PaintConverter;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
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
import java.util.function.Consumer;

/**
 * A passage of a BBCode document: text in several formats that wraps as one, with images in it.
 *
 * <p>Nothing but text and images takes part in the layout. What is drawn behind the text (highlights,
 * the selection) and in front of it (the cover of concealed text) are unmanaged paths. The runs take
 * their font and color from the flow and not from a style sheet, which would cost more than all the
 * rest of a long document.
 *
 * <p>An offset counts the characters of the text that can be copied. The layout counts differently:
 * for it an image is one character, however long its description is.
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

    private final int passage;
    private final boolean isCode;
    private final String codeFamily;

    private final List<Part> parts = new ArrayList<>();
    private int length;
    private int layoutLength;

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
     */
    BBCodeFlow(int passage, boolean isCode, String codeFamily) {
        this.passage = passage;
        this.isCode = isCode;
        this.codeFamily = codeFamily;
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
        private final BBCodeStyle style;
        private final int start;
        private final int end;
        private final int layoutStart;
        private final int layoutEnd;

        private Part(Node node, BBCodeStyle style, int start, int length, int layoutStart) {
            this.node = node;
            this.style = style;
            this.start = start;
            this.end = start + length;
            this.layoutStart = layoutStart;
            this.layoutEnd = layoutStart + (node instanceof Run ? length : 1);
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
    private static final class Run extends Text {

        private static final List<CssMetaData<? extends Styleable, ?>> LINK_STYLEABLES =
                Text.getClassCssMetaData().stream()
                        .filter(item -> item.getProperty().equals("-fx-fill")
                                || item.getProperty().equals("-fx-underline"))
                        .toList();

        private final boolean isLink;
        private Runnable action;

        private Run(String text, boolean isLink) {
            super(text);
            this.isLink = isLink;
            // The flow finds out itself what is under the mouse: the bounds of a run that wraps
            // include what is next to it.
            setMouseTransparent(true);
        }

        @Override
        public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
            return isLink ? LINK_STYLEABLES : List.of();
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

    /** Adds characters at the end. */
    void addText(String text, BBCodeStyle style) {
        Run run = new Run(text, style.link() != null);
        if (style.link() != null) {
            run.getStyleClass().add("link");
        }
        if (style.underline()) {
            run.setUnderline(true);
        }
        if (style.strikethrough()) {
            run.setStrikethrough(true);
        }
        add(run, style, text.length());
    }

    /**
     * Adds a node at the end.
     *
     * @param node  the node
     * @param text  what is copied for the node
     * @param style the format of the text around it
     */
    void addNode(Node node, String text, BBCodeStyle style) {
        add(node, style, text.length());
    }

    private void add(Node node, BBCodeStyle style, int textLength) {
        Part part = new Part(node, style, length, textLength, layoutLength);
        parts.add(part);
        length = part.end;
        layoutLength = part.layoutEnd;
    }

    /**
     * Shows what has been added.
     *
     * @param onAction is called when a link is activated
     */
    void complete(Consumer<String> onAction) {
        List<Node> nodes = new ArrayList<>(parts.size());
        for (Part part : parts) {
            nodes.add(part.node);
        }
        addBackgrounds();
        addZones(onAction);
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
        return layoutLength;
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
        Font base = fontOrDefault();
        for (Part part : parts) {
            if (part.node instanceof Run run) {
                run.setFont(fontOf(base, part.style));
                run.setTranslateY(switch (part.style.script()) {
                    case SUB -> base.getSize() * SUB_SHIFT;
                    case SUPER -> base.getSize() * SUPER_SHIFT;
                    default -> 0;
                });
            } else if (part.node instanceof BBCodeImage image) {
                image.setFontSize(base.getSize());
            }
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
                BBCodeStyle style = part.style;
                if (style.color() != null) {
                    run.setFill(style.color());
                } else if (style.highlight() != null) {
                    // The color of the theme can be unreadable on one that the text has set
                    run.setFill(isBright(style.highlight()) ? Color.BLACK : Color.WHITE);
                } else if (style.link() == null) {
                    run.setFill(textFill.get());
                }
            }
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
        private final int start;
        private final int end;
        private final Run focusRun;
        private Layer cover;

        private Zone(String link, int start, int end, Run focusRun) {
            this.link = link;
            this.start = start;
            this.end = end;
            this.focusRun = focusRun;
        }

        /** Returns the address, or {@code null} for concealed text. */
        String link() {
            return link;
        }
    }

    private void addZones(Consumer<String> onAction) {
        // Concealed text first: it covers the links in it
        addZones(onAction, true);
        addZones(onAction, false);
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
                addZone(onAction, concealed ? null : style.link(), first, last);
            }
            first = last + 1;
        }
    }

    private void addZone(Consumer<String> onAction, String link, int first, int last) {
        Run focusRun = null;
        StringBuilder text = new StringBuilder();
        for (Part part : parts.subList(first, last + 1)) {
            if (part.node instanceof Run run) {
                focusRun = focusRun == null ? run : focusRun;
                text.append(run.getText());
            }
        }
        Zone zone = new Zone(link, parts.get(first).layoutStart, parts.get(last).layoutEnd, focusRun);
        zones.add(zone);
        if (link == null) {
            zone.cover = new Layer(LayerKind.COVER, "cover");
            zone.cover.add(zone.start, zone.end);
            layers.add(zone.cover);
            setContentVisible(zone, false);
        }
        if (focusRun == null || focusRun.isFocusTraversable()) {
            return;
        }
        focusRun.setFocusTraversable(true);
        if (link != null) {
            focusRun.setAccessibleRole(AccessibleRole.HYPERLINK);
            focusRun.setAccessibleText(text.toString());
        } else {
            focusRun.setAccessibleRole(AccessibleRole.BUTTON);
        }
        Run run = focusRun;
        run.action = () -> {
            Zone current = zoneOf(run);
            if (current != null) {
                activate(current, onAction);
            }
        };
        run.focusedProperty().addListener((observable, oldValue, focused) -> updateFocusRing(run));
    }

    /** Returns the link or concealed text of the run that has the focus, or {@code null}. */
    Zone zoneOf(Node run) {
        for (Zone zone : zones) {
            if (zone.focusRun == run) {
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
        setContentVisible(zone, true);
        if (zone.focusRun != null && zoneOf(zone.focusRun) == null) {
            zone.focusRun.setFocusTraversable(false);
            zone.focusRun.setAccessibleRole(AccessibleRole.TEXT);
            updateFocusRing(zone.focusRun);
        }
    }

    /** Themes and applications may give the cover a translucent color, so what it covers is not drawn. */
    private void setContentVisible(Zone zone, boolean visible) {
        for (Part part : parts) {
            if (part.layoutStart >= zone.start && part.layoutEnd <= zone.end) {
                if (part.node instanceof Run) {
                    // An invisible node could not have the focus
                    part.node.setOpacity(visible ? 1 : 0);
                } else {
                    part.node.setVisible(visible);
                }
            }
        }
    }

    /** Returns the link or concealed text at a point of this flow, or {@code null}. */
    Zone zoneAt(double x, double y) {
        if (zones.isEmpty()) {
            return null;
        }
        int index = hit(x, y).getCharIndex();
        for (Zone zone : zones) {
            if (index >= zone.start && index < zone.end) {
                double contentX = x - snappedLeftInset();
                double contentY = y - snappedTopInset();
                for (Box box : boxesOf(zone.start, zone.end)) {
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
        for (Part part : parts) {
            if (part.layoutStart >= zone.start && part.layoutEnd <= zone.end && part.node instanceof Run) {
                part.node.pseudoClassStateChanged(pseudoClass, active);
            }
        }
    }

    private void updateFocusRing(Run run) {
        Zone zone = run.isFocused() ? zoneOf(run) : null;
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
        focusRing.ranges.clear();
        if (zone != null) {
            focusRing.add(zone.start, zone.end);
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
                highlights.computeIfAbsent(part.style.highlight(), this::addHighlight)
                        .add(part.layoutStart, part.layoutEnd);
            }
            if (part.style.code()) {
                if (code == null) {
                    code = new Layer(LayerKind.ROUNDED, "code-background");
                    layers.add(code);
                }
                code.add(part.layoutStart, part.layoutEnd);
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
            selection = new Layer(LayerKind.PLAIN, "selection");
            int behindText = 0;
            while (getChildren().get(behindText) instanceof Path) {
                behindText++;
            }
            layers.add(selection);
            getChildren().add(behindText, selection.path);
        }
        selection.ranges.clear();
        if (newEnd > newStart) {
            selection.add(toLayout(newStart), toLayout(newEnd));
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

    /** Shapes that follow some characters through all lines. */
    private final class Layer {

        private final Path path = new Path();
        private final LayerKind kind;
        private final List<int[]> ranges = new ArrayList<>(1);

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

        private void add(int start, int end) {
            if (!ranges.isEmpty() && ranges.get(ranges.size() - 1)[1] == start) {
                ranges.get(ranges.size() - 1)[1] = end;
            } else {
                ranges.add(new int[]{start, end});
            }
        }

        private void draw() {
            if (isNeedsLayout()) {
                // Is drawn after it
                return;
            }
            List<PathElement> elements = new ArrayList<>();
            for (int[] range : ranges) {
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
                addBox(boxes, box);
                box = new Box();
                box.include(isRightToLeft ? width - move.getX() : move.getX(), move.getY());
            } else if (element instanceof LineTo line && box != null) {
                box.include(isRightToLeft ? width - line.getX() : line.getX(), line.getY());
            }
        }
        addBox(boxes, box);
        return boxes;
    }

    private static void addBox(List<Box> boxes, Box box) {
        if (box == null || box.right - box.left <= 0) {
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
        List<Box> boxes = layoutLength == 0 ? List.of() : boxesOf(0, 1);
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
        return Math.min(partAt(index).toText(index), length);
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

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        for (Layer layer : layers) {
            layer.draw();
        }
    }

    @Override
    protected double computePrefWidth(double height) {
        double width = super.computePrefWidth(height);
        for (Part part : parts) {
            if (part.node instanceof BBCodeImage image) {
                // It might be scaled down right now
                width = Math.max(width, snappedLeftInset() + image.fullWidth() + snappedRightInset());
            }
        }
        return width;
    }

    @Override
    protected double computePrefHeight(double width) {
        fitImages(width);
        return super.computePrefHeight(width);
    }

    @Override
    protected void setWidth(double value) {
        fitImages(value);
        super.setWidth(value);
    }

    private void fitImages(double width) {
        if (width < 0) {
            return;
        }
        for (Part part : parts) {
            if (part.node instanceof BBCodeImage image) {
                Insets insets = getInsets();
                image.setAvailableWidth(width - insets.getLeft() - insets.getRight());
            }
        }
    }
}
