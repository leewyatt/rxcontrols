package io.github.leewyatt.rxcontrols.bbcode;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock.Marker;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle.Script;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Puts a document together from the tags that a {@link TagScanner} has found.
 */
final class DocumentBuilder {

    // Deeper blocks have no room left, and nodes that are nested too deeply exhaust the stack.
    private static final int MAX_BLOCK_DEPTH = 50;
    private static final int MAX_OPEN_SPANS = 64;
    private static final int MAX_COLUMN_SPAN = 100;
    private static final int MAX_INDENT_LEVEL = 10;

    // [quote=Ada;123], [quote=Ada;n123] and [quote="Ada, post: 1, member: 2"]
    private static final Pattern AUTHOR_SUFFIX =
            Pattern.compile(";n?\\d+$|,\\s*(?:post|member|topic|full|username)\\s*:.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern TAG = Pattern.compile("\\[/?([a-zA-Z][a-zA-Z0-9_-]*+)[^\\[\\]]*+]");

    private final BBCodeParser parser;
    private final String source;
    private final List<TagToken> tokens;
    private final List<BBCodeWarning> warnings;

    private final List<Frame> frames = new ArrayList<>();
    private int blockDepth;
    private TextAlignment alignment;
    private int headingLevel;

    private final List<TagToken> spans = new ArrayList<>();
    private BBCodeStyle style = BBCodeStyle.PLAIN;

    // The line in progress. The inline tags of the application hold the parts in front of them.
    private List<BBCodeInline> parts = new ArrayList<>();
    private final List<InlineTag> inlineTags = new ArrayList<>();
    private final StringBuilder run = new StringBuilder();
    private BBCodeStyle runStyle = BBCodeStyle.PLAIN;
    private int lineBreaks;

    DocumentBuilder(BBCodeParser parser, String source, List<TagToken> tokens, List<BBCodeWarning> warnings) {
        this.parser = parser;
        this.source = source;
        this.tokens = tokens;
        this.warnings = new ArrayList<>(warnings);
    }

    BBCodeDocument build() {
        frames.add(new Frame(FrameKind.ROOT, null));
        int position = 0;
        for (TagToken token : tokens) {
            appendText(source.substring(position, token.start), true);
            if (token.literal) {
                appendSource(token);
            } else if (token.closing) {
                close(token);
            } else {
                open(token);
            }
            position = token.end;
        }
        appendText(source.substring(position), true);
        while (frames.size() > 1) {
            endFrame();
        }
        endParagraph();
        warnings.sort((a, b) -> Integer.compare(a.position(), b.position()));
        return new BBCodeDocument(frames.get(0).blocks, warnings);
    }

    // ==================== Tags ====================

    private void open(TagToken token) {
        readStyle(token);
        switch (token.kind()) {
            case URL, EMAIL, LINK -> {
                if (token.body == null) {
                    openSpan(token);
                } else {
                    openSpan(token);
                    appendText(token.body, false);
                    closeSpan(token);
                }
            }
            case INLINE_TAG -> {
                if (token.body != null) {
                    appendPart(new BBCodeInline.Custom(tag(token, token.body), List.of(), style));
                } else {
                    openInlineTag(token);
                }
            }
            case BREAK -> lineBreaks++;
            case IMAGE -> appendImage(token);
            case INLINE_CODE -> appendCode(token.body);
            case PLAIN -> appendText(token.body, false);
            case CODE -> {
                if (token.value == null && token.attributes.isEmpty() && token.definition.argument() == null
                        && token.body.indexOf('\n') < 0 && hasTextInLine(token, token)) {
                    appendCode(token.body);
                } else {
                    addCode(token);
                }
            }
            case SPOILER -> {
                if (token.meaning instanceof TagToken closing && hasTextInLine(token, closing)) {
                    openSpan(token);
                } else {
                    openFrame(FrameKind.SPOILER, token);
                }
            }
            case QUOTE -> openFrame(FrameKind.QUOTE, token);
            case LIST -> openFrame(FrameKind.LIST, token);
            case TABLE -> openFrame(FrameKind.TABLE, token);
            case INDENT -> {
                int level = TagValues.integer(token.value, 1, Integer.MAX_VALUE, 1);
                for (int i = 0; i < Math.min(level, MAX_INDENT_LEVEL); i++) {
                    openFrame(FrameKind.INDENT, token);
                }
            }
            case DIV -> openFrame(FrameKind.DIV, token);
            case BLOCK_TAG -> {
                if (token.body != null) {
                    addBlock(new BBCodeBlock.Custom(tag(token, token.body), List.of()));
                } else {
                    openFrame(FrameKind.CUSTOM, token);
                }
            }
            case HEADING, PARAGRAPH, ALIGN -> openFormat(token);
            case ITEM -> openItem(token);
            case ROW -> openRow(token);
            case CELL -> openCell(token);
            case SECTION -> endParagraph();
            case RULE -> addBlock(new BBCodeBlock.Rule());
            default -> openSpan(token);
        }
    }

    private void close(TagToken token) {
        switch (token.kind()) {
            case BREAK, RULE, SECTION -> {
                // [hr][/hr] is one line
            }
            case ITEM -> endPart(token, FrameKind.ITEM);
            case ROW -> endPart(token, FrameKind.ROW);
            case CELL -> endPart(token, FrameKind.CELL);
            case INLINE_TAG -> closeInlineTag(token.opening);
            default -> {
                if (spans.contains(token.opening)) {
                    closeSpan(token.opening);
                } else if (token.kind().isContainer()) {
                    endFrame(token.opening);
                }
            }
        }
    }

    private static BBCodeTag tag(TagToken token, String text) {
        String value = token.value;
        return new BBCodeTag(token.definition.name(), value, token.attributes, text);
    }

    /** Reads the style classes and the inline style of a tag, as far as the parser allows them. */
    private void readStyle(TagToken token) {
        if (token.definition.styleClass() != null) {
            token.styleClasses = List.of(token.definition.styleClass());
            return;
        }
        boolean isUrl = token.kind() == TagDefinition.Kind.URL;
        if (!isUrl && token.kind() != TagDefinition.Kind.STYLED && token.kind() != TagDefinition.Kind.DIV) {
            return;
        }
        // [span=note] is short for [span class=note]
        String names = isUrl || token.value == null ? "" : token.value + " ";
        names = (names + token.attributes.getOrDefault("class", "")).trim();
        String css = token.attributes.getOrDefault("style", "").trim();
        if (!names.isEmpty() && parser.allowsStyleClasses()) {
            token.styleClasses = List.of(SPACES.split(names));
        }
        if (!css.isEmpty() && parser.allowsInlineStyles()) {
            token.inlineStyle = css;
        }
        if (!names.isEmpty() && token.styleClasses.isEmpty() || !css.isEmpty() && token.inlineStyle == null) {
            warn(BBCodeWarning.Type.STYLE_NOT_ALLOWED, token);
        }
    }

    private void appendSource(TagToken token) {
        appendText(source.substring(token.start, token.end), false);
    }

    private void misplaced(TagToken token) {
        warn(BBCodeWarning.Type.MISPLACED_TAG, token);
        appendSource(token);
    }

    private void warn(BBCodeWarning.Type type, TagToken token) {
        if (warnings.size() < BBCodeDocument.MAX_WARNINGS) {
            warnings.add(new BBCodeWarning(type, token.start, source.substring(token.start, token.end)));
        }
    }

    /** Whether there is something next to a tag in its line, from the first to the last of two. */
    private boolean hasTextInLine(TagToken first, TagToken last) {
        int position = first.start;
        for (int i = first.index - 1; ; i--) {
            while (position > 0 && isSpace(source.charAt(position - 1))) {
                position--;
            }
            if (position == 0 || TagScanner.isLineBreak(source.charAt(position - 1))) {
                break;
            }
            TagToken token = i < 0 ? null : tokens.get(i);
            if (token == null || token.end != position || isVisible(token)) {
                return true;
            }
            if (token.kind().isBlock()) {
                break;
            }
            position = token.start;
        }
        position = last.end;
        for (int i = last.index + 1; ; i++) {
            while (position < source.length() && isSpace(source.charAt(position))) {
                position++;
            }
            if (position == source.length() || TagScanner.isLineBreak(source.charAt(position))) {
                return false;
            }
            TagToken token = i == tokens.size() ? null : tokens.get(i);
            if (token == null || token.start != position || isVisible(token)) {
                return true;
            }
            if (token.kind().isBlock()) {
                return false;
            }
            position = token.end;
        }
    }

    private static boolean isVisible(TagToken token) {
        return token.literal || token.body != null && !token.kind().isBlock();
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t';
    }

    // ==================== Formatting ====================

    private void openSpan(TagToken token) {
        if (spans.size() < MAX_OPEN_SPANS) {
            spans.add(token);
            updateStyle();
        }
    }

    private void closeSpan(TagToken opening) {
        if (spans.remove(opening)) {
            updateStyle();
        }
    }

    private void updateStyle() {
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strikethrough = false;
        boolean concealed = false;
        Script script = Script.NONE;
        Color color = null;
        boolean highlighted = false;
        Color highlight = null;
        String fontFamily = null;
        TagValues.FontSize fontSize = null;
        String link = null;
        List<String> styleClasses = List.of();
        String inlineStyle = null;
        for (TagToken span : spans) {
            styleClasses = join(styleClasses, span.styleClasses);
            if (span.inlineStyle != null) {
                inlineStyle = inlineStyle == null ? span.inlineStyle : inlineStyle + "; " + span.inlineStyle;
            }
            switch (span.kind()) {
                case BOLD -> bold = true;
                case ITALIC -> italic = true;
                case UNDERLINE -> underline = true;
                case STRIKETHROUGH -> strikethrough = true;
                case CONCEAL, SPOILER -> concealed = true;
                case SUB -> script = Script.SUB;
                case SUPER -> script = Script.SUPER;
                case COLOR -> color = (Color) span.meaning;
                case HIGHLIGHT -> {
                    highlighted = true;
                    highlight = span.meaning instanceof Color value ? value : null;
                }
                case FONT -> fontFamily = (String) span.meaning;
                case SIZE -> fontSize = (TagValues.FontSize) span.meaning;
                case STYLED -> {
                    // Has nothing but the style
                }
                default -> link = (String) span.meaning;
            }
        }
        style = spans.isEmpty() ? BBCodeStyle.PLAIN
                : new BBCodeStyle(bold, italic, underline, strikethrough, false, concealed, script, color,
                highlighted, highlight, fontFamily, fontSize == null ? 1 : fontSize.scale(),
                fontSize == null ? 0 : fontSize.pixels(), link, styleClasses, inlineStyle);
    }

    private static List<String> join(List<String> first, List<String> second) {
        if (first.isEmpty() || second.isEmpty()) {
            return first.isEmpty() ? second : first;
        }
        Set<String> all = new LinkedHashSet<>(first);
        all.addAll(second);
        return List.copyOf(all);
    }

    // ==================== Lines ====================

    private void appendText(String text, boolean withLinks) {
        int start = 0;
        int length = text.length();
        while (start < length) {
            int end = start;
            while (end < length && !TagScanner.isLineBreak(text.charAt(end))) {
                end++;
            }
            boolean isEndOfLine = end < length;
            // Spaces alone do not make a line
            if (end > start && !(isEndOfLine && lineBreaks > 0 && text.substring(start, end).isBlank())) {
                appendLine(text.substring(start, end), withLinks);
            }
            if (isEndOfLine) {
                lineBreaks++;
                if (text.startsWith("\r\n", end)) {
                    end++;
                }
            }
            start = end + 1;
        }
    }

    private void appendLine(String text, boolean withLinks) {
        boolean isBlank = text.isBlank();
        if (isBlank && (isLineEmpty() || !isContentHost(currentBlock().kind))) {
            return;
        }
        beginContent();
        String line = isLineStart() ? withoutLeadingSpace(text) : text;
        if (!withLinks || !parser.isAutoLinks() || style.link() != null) {
            appendRun(line, style);
            return;
        }
        int position = 0;
        while (position < line.length()) {
            AutoLink link = AutoLink.find(line, position);
            String address = link == null ? null : parser.resolveLink(link.text(line));
            int end = link == null ? line.length() : address == null ? link.end() : link.start();
            appendRun(line.substring(position, end), style);
            if (address != null) {
                end = link.end();
                appendRun(link.text(line), withLink(style, address));
            }
            position = end;
        }
    }

    // Like on a web page. The wide spaces that begin a paragraph in Chinese and Japanese stay.
    private static String withoutLeadingSpace(String text) {
        int start = 0;
        while (start < text.length() && isSpace(text.charAt(start))) {
            start++;
        }
        return text.substring(start);
    }

    private static BBCodeStyle withLink(BBCodeStyle style, String link) {
        return new BBCodeStyle(style.bold(), style.italic(), style.underline(), style.strikethrough(),
                style.code(), style.concealed(), style.script(), style.color(), style.highlighted(),
                style.highlight(), style.fontFamily(), style.fontScale(), style.fontSize(), link,
                style.styleClasses(), style.inlineStyle());
    }

    private void appendCode(String code) {
        if (code.isBlank()) {
            return;
        }
        beginContent();
        appendRun(code.strip(), new BBCodeStyle(style.bold(), style.italic(), style.underline(),
                style.strikethrough(), true, style.concealed(), style.script(), style.color(),
                style.highlighted(), style.highlight(), style.fontFamily(), style.fontScale(),
                style.fontSize(), style.link(), style.styleClasses(), style.inlineStyle()));
    }

    private void appendRun(String text, BBCodeStyle textStyle) {
        if (text.isEmpty()) {
            return;
        }
        if (!textStyle.equals(runStyle)) {
            endRun();
            runStyle = textStyle;
        }
        run.append(text);
    }

    private void endRun() {
        if (run.length() > 0) {
            parts.add(new BBCodeInline.Text(run.toString(), runStyle));
            run.setLength(0);
        }
    }

    private void appendPart(BBCodeInline part) {
        beginContent();
        endRun();
        parts.add(part);
    }

    private void appendImage(TagToken token) {
        double width = TagValues.pixels(token.attributes.get("width"));
        double height = TagValues.pixels(token.attributes.get("height"));
        double[] size = token.value == null ? null : TagValues.dimensions(token.value);
        if (size != null) {
            width = size[0];
            height = size[1];
        }
        String description = token.attributes.containsKey("alt") ? token.attributes.get("alt")
                : token.attributes.get("title");
        if (description == null && size == null && token.valueOr("src") != null
                && !token.meaning.equals(token.body.trim())) {
            description = token.body.trim();
        }
        appendPart(new BBCodeInline.Image((String) token.meaning,
                description == null || description.isBlank() ? null : description, width, height, style));
    }

    private boolean isLineEmpty() {
        return run.length() == 0 && parts.isEmpty();
    }

    private boolean isLineStart() {
        return isLineEmpty() || run.length() > 0 && run.charAt(run.length() - 1) == '\n';
    }

    /** Gets ready for something in a line, after what separates it from the text in front of it. */
    private void beginContent() {
        ensureContentHost();
        if (lineBreaks > 0 && !isLineEmpty()) {
            if (lineBreaks > 1 && inlineTags.isEmpty()) {
                endParagraph();
            } else {
                run.append('\n');
            }
        }
        lineBreaks = 0;
    }

    private void endParagraph() {
        endRun();
        lineBreaks = 0;
        List<BBCodeInline> content = withoutTrailingSpace(parts);
        parts = new ArrayList<>();
        if (content.isEmpty()) {
            return;
        }
        currentFrame().blocks.add(headingLevel == 0 ? new BBCodeBlock.Paragraph(content, alignment)
                : new BBCodeBlock.Heading(headingLevel, content, alignment));
    }

    private static List<BBCodeInline> withoutTrailingSpace(List<BBCodeInline> parts) {
        while (!parts.isEmpty() && parts.get(parts.size() - 1) instanceof BBCodeInline.Text last) {
            String text = last.text().stripTrailing();
            if (!text.isEmpty()) {
                parts.set(parts.size() - 1, new BBCodeInline.Text(text, last.style()));
                break;
            }
            parts.remove(parts.size() - 1);
        }
        return parts;
    }

    // ==================== Inline tags of the application ====================

    private record InlineTag(TagToken token, List<BBCodeInline> partsBefore, BBCodeStyle style) {
    }

    private void openInlineTag(TagToken token) {
        if (inlineTags.size() == MAX_OPEN_SPANS) {
            return;
        }
        beginContent();
        endRun();
        inlineTags.add(new InlineTag(token, parts, style));
        parts = new ArrayList<>();
    }

    private void closeInlineTag(TagToken opening) {
        if (inlineTags.isEmpty() || inlineTags.get(inlineTags.size() - 1).token != opening) {
            return;
        }
        endRun();
        lineBreaks = 0;
        InlineTag tag = inlineTags.remove(inlineTags.size() - 1);
        List<BBCodeInline> content = parts;
        parts = tag.partsBefore;
        parts.add(new BBCodeInline.Custom(tag(opening, DocumentText.textOf(content)), content, tag.style));
    }

    // ==================== Blocks ====================

    private enum FrameKind {
        ROOT, QUOTE, SPOILER, INDENT, DIV, CUSTOM, LIST, ITEM, TABLE, ROW, CELL,
        /** Changes the paragraphs in it without being a block of its own. */
        FORMAT
    }

    private static final class Frame {

        private final FrameKind kind;
        private final TagToken token;
        private List<BBCodeBlock> blocks = new ArrayList<>();
        private List<BBCodeBlock.Item> items;
        private List<BBCodeBlock.Row> rows;
        private List<BBCodeBlock.Cell> cells;
        private TextAlignment outerAlignment;
        private int outerHeadingLevel;

        private Frame(FrameKind kind, TagToken token) {
            this.kind = kind;
            this.token = token;
            switch (kind) {
                case LIST -> items = new ArrayList<>();
                case TABLE -> rows = new ArrayList<>();
                case ROW -> cells = new ArrayList<>();
                default -> {
                }
            }
        }
    }

    private static boolean isContentHost(FrameKind kind) {
        return kind != FrameKind.LIST && kind != FrameKind.TABLE && kind != FrameKind.ROW;
    }

    private Frame currentFrame() {
        return frames.get(frames.size() - 1);
    }

    /** Returns the innermost block, looking through formats. */
    private Frame currentBlock() {
        int index = frames.size() - 1;
        while (frames.get(index).kind == FrameKind.FORMAT) {
            index--;
        }
        return frames.get(index);
    }

    private void push(FrameKind kind, TagToken token) {
        Frame frame = new Frame(kind, token);
        frame.outerAlignment = alignment;
        frame.outerHeadingLevel = headingLevel;
        if (kind == FrameKind.FORMAT) {
            Frame parent = currentFrame();
            frame.blocks = parent.blocks;
        }
        frames.add(frame);
    }

    private void pushTablePart(FrameKind kind, TagToken token) {
        push(kind, token);
        TextAlignment ownAlignment = alignmentOf(token.attributes.get("align"));
        if (ownAlignment != null) {
            alignment = ownAlignment;
        }
    }

    /** Begins an item or cell for content that is directly in a list or table. */
    private void ensureContentHost() {
        while (!isContentHost(currentBlock().kind)) {
            push(switch (currentBlock().kind) {
                case LIST -> FrameKind.ITEM;
                case TABLE -> FrameKind.ROW;
                default -> FrameKind.CELL;
            }, null);
        }
    }

    private void addBlock(BBCodeBlock block) {
        ensureContentHost();
        endParagraph();
        currentFrame().blocks.add(block);
    }

    private void addCode(TagToken token) {
        String code = token.body;
        if (code.startsWith("\n")) {
            code = code.substring(1);
        }
        code = code.stripTrailing();
        if (code.isBlank()) {
            return;
        }
        String language = token.valueOr("lang");
        addBlock(new BBCodeBlock.Code(code,
                language != null && !language.isBlank() ? language : token.definition.argument()));
    }

    private void openFrame(FrameKind kind, TagToken token) {
        if (blockDepth == MAX_BLOCK_DEPTH) {
            endParagraph();
            return;
        }
        ensureContentHost();
        endParagraph();
        blockDepth++;
        push(kind, token);
    }

    private void openFormat(TagToken token) {
        TextAlignment newAlignment = alignment;
        int newLevel = headingLevel;
        if (token.kind() == TagDefinition.Kind.HEADING) {
            String level = token.definition.argument() != null ? token.definition.argument() : token.value;
            newLevel = TagValues.integer(level, 1, 6, 1);
        } else if (token.kind() == TagDefinition.Kind.PARAGRAPH) {
            TextAlignment ownAlignment = alignmentOf(token.attributes.get("align"));
            newAlignment = ownAlignment != null ? ownAlignment : alignment;
        } else {
            String name = token.definition.argument() != null ? token.definition.argument() : token.value;
            newAlignment = alignmentOf(name);
        }
        endParagraph();
        if (blockDepth == MAX_BLOCK_DEPTH) {
            return;
        }
        blockDepth++;
        push(FrameKind.FORMAT, token);
        alignment = newAlignment;
        headingLevel = newLevel;
    }

    private static TextAlignment alignmentOf(String name) {
        return name == null ? null : switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "left", "start" -> TextAlignment.LEFT;
            case "center", "centre", "middle" -> TextAlignment.CENTER;
            case "right", "end" -> TextAlignment.RIGHT;
            case "justify" -> TextAlignment.JUSTIFY;
            default -> null;
        };
    }

    private void openItem(TagToken token) {
        if (currentBlock().kind == FrameKind.ITEM) {
            endBlock();
        }
        if (currentBlock().kind == FrameKind.LIST) {
            endParagraph();
            push(FrameKind.ITEM, token);
        } else {
            misplaced(token);
        }
    }

    private void openRow(TagToken token) {
        if (currentBlock().kind == FrameKind.CELL) {
            endBlock();
        }
        if (currentBlock().kind == FrameKind.ROW) {
            endBlock();
        }
        if (currentBlock().kind == FrameKind.TABLE) {
            pushTablePart(FrameKind.ROW, token);
        } else {
            misplaced(token);
        }
    }

    private void openCell(TagToken token) {
        if (currentBlock().kind == FrameKind.CELL) {
            endBlock();
        }
        if (currentBlock().kind == FrameKind.TABLE) {
            push(FrameKind.ROW, null);
        }
        if (currentBlock().kind == FrameKind.ROW) {
            pushTablePart(FrameKind.CELL, token);
        } else {
            misplaced(token);
        }
    }

    private void endPart(TagToken token, FrameKind kind) {
        if (kind == FrameKind.ROW && currentBlock().kind == FrameKind.CELL) {
            endBlock();
        }
        FrameKind current = currentBlock().kind;
        if (current == kind) {
            endBlock();
        } else if (current != FrameKind.LIST && current != FrameKind.TABLE && current != FrameKind.ROW) {
            misplaced(token);
        }
    }

    /** Ends the innermost block with the formats in it. */
    private void endBlock() {
        while (currentFrame().kind == FrameKind.FORMAT) {
            endFrame();
        }
        endFrame();
    }

    /** Ends the frames of an opening tag and all that are in them, unless they have ended already. */
    private void endFrame(TagToken opening) {
        for (int i = 1; i < frames.size(); i++) {
            if (frames.get(i).token == opening) {
                while (frames.size() > i) {
                    endFrame();
                }
                return;
            }
        }
        endParagraph();
    }

    private void endFrame() {
        endParagraph();
        Frame frame = frames.remove(frames.size() - 1);
        alignment = frame.outerAlignment;
        headingLevel = frame.outerHeadingLevel;
        TagToken token = frame.token;
        List<BBCodeBlock> content = frame.blocks;
        switch (frame.kind) {
            case ITEM -> currentBlock().items.add(new BBCodeBlock.Item(content));
            case CELL -> currentBlock().cells.add(new BBCodeBlock.Cell(
                    token != null && token.definition.argument() != null,
                    token == null ? 1 : TagValues.integer(token.attributes.get("colspan"), 1, MAX_COLUMN_SPAN, 1),
                    content));
            case ROW -> {
                if (!frame.cells.isEmpty()) {
                    currentBlock().rows.add(new BBCodeBlock.Row(frame.cells));
                }
            }
            default -> {
                if (frame.kind != FrameKind.FORMAT) {
                    blockDepth--;
                    BBCodeBlock block = blockOf(frame);
                    if (block != null) {
                        currentFrame().blocks.add(block);
                    }
                } else {
                    blockDepth--;
                }
            }
        }
    }

    private BBCodeBlock blockOf(Frame frame) {
        TagToken token = frame.token;
        List<BBCodeBlock> content = frame.blocks;
        return switch (frame.kind) {
            case QUOTE -> {
                String author = authorOf(token);
                yield content.isEmpty() && author == null ? null : new BBCodeBlock.Quote(author, content);
            }
            case SPOILER -> {
                String title = titleOf(token);
                yield content.isEmpty() && title == null ? null : new BBCodeBlock.Spoiler(title, content);
            }
            case INDENT -> content.isEmpty() ? null : new BBCodeBlock.Indent(content);
            // Without content it can still be a colored bar
            case DIV -> content.isEmpty() && token.styleClasses.isEmpty() && token.inlineStyle == null ? null
                    : new BBCodeBlock.Div(token.styleClasses, token.inlineStyle, content);
            case LIST -> frame.items.isEmpty() ? null : listOf(token, frame.items);
            case TABLE -> frame.rows.isEmpty() ? null : new BBCodeBlock.Table(frame.rows);
            default -> new BBCodeBlock.Custom(tag(token, DocumentText.of(content).text()), content);
        };
    }

    /** Returns a value without the tags in it, as they are possible in names. */
    private String withoutTags(String value) {
        return TAG.matcher(value).replaceAll(match ->
                parser.definition(match.group(1).toLowerCase(Locale.ROOT)) == null
                        ? Matcher.quoteReplacement(match.group()) : "");
    }

    private String authorOf(TagToken token) {
        String value = token.valueOr("author");
        if (value == null) {
            value = token.attributes.get("name");
        }
        if (value == null) {
            return null;
        }
        String name = AUTHOR_SUFFIX.matcher(withoutTags(value)).replaceAll("").trim();
        return name.isEmpty() ? null : name;
    }

    private String titleOf(TagToken token) {
        String title = token.valueOr("title");
        String text = title == null ? "" : withoutTags(title).trim();
        return text.isEmpty() ? null : text;
    }

    private BBCodeBlock listOf(TagToken token, List<BBCodeBlock.Item> items) {
        String type = token.value != null ? token.value : token.attributes.get("type");
        if (type == null) {
            type = token.definition.argument();
        }
        Marker marker = markerOf(type);
        int start = TagValues.integer(token.attributes.get("start"), 0, Short.MAX_VALUE, 1);
        if (marker == null) {
            // Each bulleted list in another one has another marker, like on a web page
            int depth = 0;
            for (Frame frame : frames) {
                if (frame.kind == FrameKind.LIST && !isOrdered(frame.token)) {
                    depth++;
                }
            }
            marker = depth == 0 ? Marker.DISC : depth == 1 ? Marker.CIRCLE : Marker.SQUARE;
        } else if (type != null && marker == Marker.DECIMAL) {
            start = TagValues.integer(token.attributes.getOrDefault("start", type), 0, Short.MAX_VALUE, 1);
        }
        return new BBCodeBlock.ItemList(marker, start, items);
    }

    private static boolean isOrdered(TagToken token) {
        String type = token.value != null ? token.value : token.attributes.get("type");
        Marker marker = markerOf(type != null ? type : token.definition.argument());
        return marker != null && marker.isOrdered();
    }

    /** Returns the marker of a kind of list, or {@code null} for the one that fits the depth. */
    private static Marker markerOf(String type) {
        if (type == null) {
            return null;
        }
        return switch (type.trim()) {
            case "a", "lower-alpha", "lower-latin" -> Marker.LOWER_ALPHA;
            case "A", "upper-alpha", "upper-latin" -> Marker.UPPER_ALPHA;
            case "i", "lower-roman" -> Marker.LOWER_ROMAN;
            case "I", "upper-roman" -> Marker.UPPER_ROMAN;
            case "circle" -> Marker.CIRCLE;
            case "square" -> Marker.SQUARE;
            case "disc", "bullet", "*", "none", "" -> null;
            default -> Marker.DECIMAL;
        };
    }
}
