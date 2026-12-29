package io.github.leewyatt.rxcontrols.bbcode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Finds the tags of a text and the ones that belong together. The time is proportional to the
 * length of the text, whatever is in it.
 *
 * <p>Tags that format text and tags that contain blocks are matched independently of each other:
 * bold text can begin in one list item and end in the next. A tag that formats text is closed by
 * the nearest closing tag of its name. A tag that contains blocks has to end inside of the one
 * around it.
 */
final class TagScanner {

    private static final int MAX_TAG_LENGTH = 2048;
    private static final Pattern WITH_SCHEME = Pattern.compile("(?:[a-zA-Z][a-zA-Z0-9+.-]*:|//).*", Pattern.DOTALL);
    // Neither a size nor a word like left
    private static final Pattern PATH = Pattern.compile("\\S*(?:/|\\.\\p{L})\\S*");

    private final BBCodeParser parser;
    private final String text;
    private final List<TagToken> tokens = new ArrayList<>();
    private final List<BBCodeWarning> warnings = new ArrayList<>();

    private final Map<String, Deque<TagToken>> openSpans = new HashMap<>();
    private final List<TagToken> openInlineTags = new ArrayList<>();
    private final List<TagToken> openContainers = new ArrayList<>();
    private final Map<String, Integer> openContainerCounts = new HashMap<>();
    private final Map<String, Integer> nextClosing = new HashMap<>();
    private int blocks;
    private int lastBlockStart = -1;

    TagScanner(BBCodeParser parser, String text) {
        this.parser = parser;
        this.text = text;
    }

    /** Returns the tags in the order of the text. */
    List<TagToken> scan() {
        int position = text.indexOf('[');
        while (position >= 0) {
            TagToken token = read(position);
            if (token == null) {
                position++;
            } else {
                token.index = tokens.size();
                token.blocksBefore = blocks;
                tokens.add(token);
                if (token.closing) {
                    close(token);
                } else {
                    open(token);
                }
                if (token.kind().isBlock() && !token.literal) {
                    blocks++;
                    lastBlockStart = token.start;
                }
                position = token.end;
            }
            position = text.indexOf('[', position);
        }
        openSpans.values().forEach(open -> open.forEach(this::rejectUnclosed));
        endContainersFrom(0);
        warnings.sort((a, b) -> Integer.compare(a.position(), b.position()));
        return tokens;
    }

    List<BBCodeWarning> warnings() {
        return warnings;
    }

    private void warn(BBCodeWarning.Type type, int start, int end) {
        if (warnings.size() < BBCodeDocument.MAX_WARNINGS) {
            warnings.add(new BBCodeWarning(type, start, text.substring(start, end)));
        }
    }

    private void reject(TagToken token, BBCodeWarning.Type type) {
        token.literal = true;
        warn(type, token.start, token.end);
    }

    private void rejectUnclosed(TagToken token) {
        if (!token.literal) {
            reject(token, BBCodeWarning.Type.UNCLOSED_TAG);
        }
    }

    // ==================== Opening tags ====================

    private void open(TagToken token) {
        TagDefinition definition = token.definition;
        switch (token.kind()) {
            case COLOR -> openSpan(token, TagValues.color(token.value));
            case HIGHLIGHT -> openSpan(token, token.value == null ? token : TagValues.color(token.value));
            case SIZE -> openSpan(token, TagValues.fontSize(token.value));
            case FONT -> openSpan(token, TagValues.fontFamily(token.value));
            case URL -> openLink(token, parser::resolveLink);
            case EMAIL -> openLink(token, parser::resolveMail);
            case LINK -> openLink(token, definition.target()::apply);
            case IMAGE -> openImage(token);
            case INLINE_CODE, PLAIN, CODE -> readBody(token);
            case INLINE_TAG, BLOCK_TAG -> openCustom(token);
            case BREAK, RULE, ITEM, SECTION, ROW, CELL -> {
                // Complete without a closing tag
            }
            default -> {
                if (token.kind().isSpan()) {
                    openSpan(token, token);
                } else {
                    openContainer(token);
                }
            }
        }
    }

    private void openSpan(TagToken token, Object meaning) {
        token.meaning = meaning;
        if (meaning == null) {
            // Still has to be matched, so that its closing tag does not close another one
            reject(token, BBCodeWarning.Type.INVALID_VALUE);
        }
        openSpans.computeIfAbsent(token.definition.name(), name -> new ArrayDeque<>()).push(token);
    }

    private void openContainer(TagToken token) {
        openContainers.add(token);
        openContainerCounts.merge(token.definition.name(), 1, Integer::sum);
    }

    private interface Resolver {
        String resolve(String value);
    }

    private void openLink(TagToken token, Resolver resolver) {
        if (token.value != null) {
            openSpan(token, resolver.resolve(token.value));
            return;
        }
        int start = token.end;
        int closing = findClosing(token);
        String address = closing < 0 || closing - start > MAX_TAG_LENGTH ? null
                : resolver.resolve(text.substring(start, closing).trim());
        if (address == null) {
            openSpan(token, null);
        } else {
            token.meaning = address;
            readBody(token);
            token.body = token.body.trim();
        }
    }

    private void openImage(TagToken token) {
        int closing = findClosing(token);
        if (closing < 0) {
            reject(token, BBCodeWarning.Type.UNCLOSED_TAG);
            return;
        }
        String address = null;
        boolean isInTag = false;
        // An image can be written into its address, which is long then, but has no brackets
        if (closing - token.end <= MAX_TAG_LENGTH || text.indexOf('[', token.end) == closing) {
            String content = text.substring(token.end, closing);
            String ownAddress = addressInTag(token, content);
            isInTag = ownAddress != null;
            if (!isInTag) {
                address = parser.resolveImage(content);
            } else if (!content.toLowerCase(Locale.ROOT).contains("[" + nameOf(token))) {
                address = parser.resolveImage(ownAddress);
            }
        }
        if (address == null) {
            // The closing tag can be the one of the next image, so what is between them stays as it is
            openSpan(token, null);
        } else {
            token.meaning = address;
            readBody(token);
            if (!isInTag) {
                token.body = "";
            }
        }
    }

    /**
     * Returns the address that is in the tag of an image, as in {@code [img=address]description[/img]},
     * or {@code null} if it is between the tags, as in {@code [img=80x60]address[/img]}.
     */
    private String addressInTag(TagToken token, String content) {
        String source = token.attributes.get("src");
        if (source != null || token.value == null) {
            return source;
        }
        // A description can begin like an address: "Photo: Paris"
        boolean isAddressBetween = WITH_SCHEME.matcher(content.trim()).matches()
                && parser.resolveImage(content) != null;
        boolean isAddress = WITH_SCHEME.matcher(token.value).matches()
                || PATH.matcher(token.value).matches() && !isAddressBetween;
        return isAddress ? token.value : null;
    }

    private void openCustom(TagToken token) {
        switch (token.definition.content()) {
            case NONE -> token.body = "";
            case TEXT -> readBody(token);
            case MARKUP -> {
                if (token.kind() == TagDefinition.Kind.BLOCK_TAG) {
                    openContainer(token);
                } else {
                    openSpan(token, token);
                    openInlineTags.add(token);
                }
            }
        }
    }

    /** Takes everything up to the closing tag as the content of a tag. */
    private boolean readBody(TagToken token) {
        int closing = findClosing(token);
        if (closing < 0) {
            reject(token, BBCodeWarning.Type.UNCLOSED_TAG);
            return false;
        }
        token.body = text.substring(token.end, closing).replace("\r\n", "\n").replace('\r', '\n');
        token.end = closing + nameOf(token).length() + "[/]".length();
        return true;
    }

    private String nameOf(TagToken token) {
        int end = token.start + 1;
        while (isNamePart(text.charAt(end))) {
            end++;
        }
        return text.substring(token.start + 1, end).toLowerCase(Locale.ROOT);
    }

    /** Returns where the closing tag of a tag begins, or {@code -1}. */
    private int findClosing(TagToken token) {
        String name = nameOf(token);
        int from = token.end;
        Integer known = nextClosing.get(name);
        if (known != null && (known < 0 || known >= from)) {
            return known;
        }
        String closing = "[/" + name + "]";
        int position = text.indexOf("[/", from);
        while (position >= 0 && !text.regionMatches(true, position, closing, 0, closing.length())) {
            position = text.indexOf("[/", position + 1);
        }
        nextClosing.put(name, position);
        return position;
    }

    // ==================== Closing tags ====================

    private void close(TagToken token) {
        TagDefinition.Kind kind = token.kind();
        if (kind.isSpan()) {
            closeSpan(token);
        } else if (kind.isContainer()) {
            closeContainer(token);
        } else if (kind == TagDefinition.Kind.IMAGE) {
            // Only of an image without a valid address: the others contain their closing tag
            closeSpan(token);
        } else if (kind == TagDefinition.Kind.INLINE_CODE || kind == TagDefinition.Kind.PLAIN
                || kind == TagDefinition.Kind.CODE) {
            reject(token, BBCodeWarning.Type.UNOPENED_TAG);
        }
    }

    private void closeSpan(TagToken token) {
        Deque<TagToken> open = openSpans.get(token.definition.name());
        if (open == null || open.isEmpty()) {
            reject(token, BBCodeWarning.Type.UNOPENED_TAG);
            return;
        }
        TagToken opening = open.pop();
        token.opening = opening;
        if (token.kind() == TagDefinition.Kind.INLINE_TAG) {
            closeInlineTag(opening);
        }
        token.literal = opening.literal;
    }

    // In contrast to formatting, a tag of the application becomes a node in a line. It contains
    // what is in it completely.
    private void closeInlineTag(TagToken opening) {
        int index = openInlineTags.lastIndexOf(opening);
        if (index < 0) {
            return;
        }
        for (int i = openInlineTags.size() - 1; i > index; i--) {
            rejectUnclosed(openInlineTags.remove(i));
        }
        openInlineTags.remove(index);
        if (lastBlockStart > opening.start) {
            reject(opening, BBCodeWarning.Type.MISPLACED_TAG);
        }
    }

    private void closeContainer(TagToken token) {
        String name = token.definition.name();
        if (openContainerCounts.getOrDefault(name, 0) == 0) {
            reject(token, BBCodeWarning.Type.UNOPENED_TAG);
            return;
        }
        int index = openContainers.size() - 1;
        while (!openContainers.get(index).definition.name().equals(name)) {
            index--;
        }
        endContainersFrom(index + 1);
        TagToken opening = openContainers.remove(index);
        openContainerCounts.merge(name, -1, Integer::sum);
        token.opening = opening;
        concealShortSpoiler(opening, token);
    }

    private void endContainersFrom(int index) {
        for (int i = openContainers.size() - 1; i >= index; i--) {
            TagToken token = openContainers.remove(i);
            openContainerCounts.merge(token.definition.name(), -1, Integer::sum);
            if (token.kind().isOpenEnded()) {
                warn(BBCodeWarning.Type.UNCLOSED_TAG, token.start, token.end);
            } else {
                rejectUnclosed(token);
            }
        }
    }

    // Marks a spoiler without a line break or block in it. Whether it stays in the line depends on
    // what is next to it, which is not known before all tags are.
    private void concealShortSpoiler(TagToken opening, TagToken closing) {
        if (opening.kind() == TagDefinition.Kind.SPOILER && opening.value == null
                && closing.blocksBefore == opening.blocksBefore + 1
                && closing.start - opening.end <= MAX_TAG_LENGTH
                && !hasLineBreak(opening.end, closing.start)) {
            opening.meaning = closing;
        }
    }

    private boolean hasLineBreak(int start, int end) {
        for (int i = start; i < end; i++) {
            if (isLineBreak(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    static boolean isLineBreak(char c) {
        return c == '\n' || c == '\r';
    }

    // ==================== Syntax ====================

    /**
     * Reads the tag that begins at a bracket. Returns {@code null} if there is none that the parser
     * knows.
     */
    private TagToken read(int start) {
        int position = start + 1;
        boolean closing = position < text.length() && text.charAt(position) == '/';
        if (closing) {
            position++;
        }
        int nameStart = position;
        if (position < text.length() && text.charAt(position) == '*') {
            position++;
        } else if (position < text.length() && isLetter(text.charAt(position))) {
            while (position < text.length() && isNamePart(text.charAt(position))) {
                position++;
            }
        } else {
            return null;
        }
        String name = text.substring(nameStart, position).toLowerCase(Locale.ROOT);
        TagDefinition definition = parser.definition(name);
        if (closing) {
            position = skipSpaces(position);
            return definition != null && position < text.length() && text.charAt(position) == ']'
                    ? new TagToken(definition, true, null, Map.of(), start, position + 1) : null;
        }

        TagSyntax syntax = new TagSyntax(position, Math.min(text.length(), start + MAX_TAG_LENGTH));
        if (!syntax.read()) {
            return null;
        }
        if (definition == null) {
            warn(BBCodeWarning.Type.UNKNOWN_TAG, start, syntax.position);
            return null;
        }
        // [spoiler=] is a title that was left out
        String value = syntax.value == null || syntax.value.isBlank() ? null : syntax.value;
        return new TagToken(definition, false, value, syntax.attributes, start, syntax.position);
    }

    private int skipSpaces(int from) {
        int position = from;
        while (position < text.length() && isSpace(text.charAt(position))) {
            position++;
        }
        return position;
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t';
    }

    private static boolean isLetter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }

    private static boolean isNamePart(char c) {
        return isLetter(c) || c >= '0' && c <= '9' || c == '-' || c == '_' || c == '*';
    }

    /** Reads what follows the name of an opening tag. */
    private final class TagSyntax {

        private final int limit;
        private int position;
        private String value;
        private Map<String, String> attributes = Map.of();

        private TagSyntax(int position, int limit) {
            this.position = position;
            this.limit = limit;
        }

        /** Returns whether there is a complete tag; then the position is behind its last bracket. */
        private boolean read() {
            if (peek() == '=') {
                position++;
                value = readValue();
                if (value == null) {
                    return false;
                }
            } else if (!isSpace(peek()) && peek() != ']' && peek() != '/') {
                return false;
            }
            while (true) {
                while (isSpace(peek())) {
                    position++;
                }
                if (peek() == '/') {
                    // [hr/]
                    position++;
                    if (peek() != ']') {
                        return false;
                    }
                }
                if (peek() == ']') {
                    position++;
                    return true;
                }
                if (!readAttribute()) {
                    return false;
                }
            }
        }

        private char peek() {
            return position < limit ? text.charAt(position) : 0;
        }

        private boolean readAttribute() {
            int start = position;
            while (isNamePart(peek())) {
                position++;
            }
            if (position == start || peek() != '=') {
                return false;
            }
            String name = text.substring(start, position).toLowerCase(Locale.ROOT);
            position++;
            String attribute = readValue();
            if (attribute == null) {
                return false;
            }
            if (attributes.isEmpty()) {
                attributes = new LinkedHashMap<>();
            }
            attributes.putIfAbsent(name, attribute);
            return true;
        }

        private String readValue() {
            while (isSpace(peek())) {
                position++;
            }
            return peek() == '"' || peek() == '\'' ? readQuoted() : readUnquoted();
        }

        private String readQuoted() {
            char quote = peek();
            StringBuilder result = new StringBuilder();
            position++;
            while (true) {
                char c = peek();
                if (c == 0 || isLineBreak(c)) {
                    return null;
                }
                position++;
                if (c == '\\' && (peek() == quote || peek() == '\\')) {
                    result.append(peek());
                    position++;
                } else if (c == quote && (peek() == ']' || peek() == '/' || isSpace(peek()))) {
                    return result.toString();
                } else {
                    result.append(c);
                }
            }
        }

        // Goes up to the end of the tag or to the name of the next attribute, to have names like
        // [quote=Ada Lovelace]. Brackets in pairs belong to the value: [url=https://a.org/?id[]=1].
        private String readUnquoted() {
            int start = position;
            boolean isInBrackets = false;
            while (true) {
                char c = peek();
                if (c == 0 || isLineBreak(c) || c == '[' && isInBrackets) {
                    return null;
                }
                if (c == '[') {
                    isInBrackets = true;
                } else if (c == ']' && isInBrackets) {
                    isInBrackets = false;
                } else if (c == ']' || !isInBrackets && isSpace(c) && isAttributeAt(position + 1)) {
                    return text.substring(start, position).trim();
                }
                position++;
            }
        }

        private boolean isAttributeAt(int start) {
            int end = start;
            while (end < limit && isNamePart(text.charAt(end))) {
                end++;
            }
            return end > start && end < limit && text.charAt(end) == '=';
        }
    }
}
