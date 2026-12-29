package io.github.leewyatt.rxcontrols.bbcode;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle.Script;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Writes documents down in a short form for the tests: {@code p(a <b>b)} is a paragraph with a plain
 * and a bold run.
 */
final class BBCodeText {

    private BBCodeText() {
    }

    static String parse(String text) {
        return of(BBCodeParser.getDefault().parse(text));
    }

    static String of(BBCodeDocument document) {
        return blocks(document.blocks());
    }

    private static String blocks(List<BBCodeBlock> blocks) {
        return blocks.stream().map(BBCodeText::block).collect(Collectors.joining(" "));
    }

    private static String block(BBCodeBlock block) {
        if (block instanceof BBCodeBlock.Paragraph paragraph) {
            return "p" + (paragraph.alignment() == null ? "" : ":" + paragraph.alignment().name().toLowerCase())
                    + "(" + line(paragraph.content()) + ")";
        }
        if (block instanceof BBCodeBlock.Heading heading) {
            return "h" + heading.level() + "(" + line(heading.content()) + ")";
        }
        if (block instanceof BBCodeBlock.Quote quote) {
            return "quote" + named(quote.author()) + "(" + blocks(quote.blocks()) + ")";
        }
        if (block instanceof BBCodeBlock.Code code) {
            return "code" + named(code.language()) + "(" + code.text().replace("\n", "|") + ")";
        }
        if (block instanceof BBCodeBlock.Spoiler spoiler) {
            return "spoiler" + named(spoiler.title()) + "(" + blocks(spoiler.blocks()) + ")";
        }
        if (block instanceof BBCodeBlock.Indent indent) {
            return "indent(" + blocks(indent.blocks()) + ")";
        }
        if (block instanceof BBCodeBlock.Div div) {
            return "div" + look(div.styleClasses(), div.inlineStyle()) + "(" + blocks(div.blocks()) + ")";
        }
        if (block instanceof BBCodeBlock.ItemList list) {
            return list.marker().name().toLowerCase() + (list.start() == 1 ? "" : list.start()) + list.items().stream()
                    .map(item -> "[" + blocks(item.blocks()) + "]").collect(Collectors.joining());
        }
        if (block instanceof BBCodeBlock.Table table) {
            return "table" + table.rows().stream().map(row -> "(" + row.cells().stream()
                    .map(cell -> (cell.header() ? "th" : "td") + (cell.columnSpan() == 1 ? "" : cell.columnSpan())
                            + "[" + blocks(cell.blocks()) + "]")
                    .collect(Collectors.joining()) + ")").collect(Collectors.joining());
        }
        if (block instanceof BBCodeBlock.Custom custom) {
            return custom.tag().name() + named(custom.tag().value()) + "("
                    + (custom.blocks().isEmpty() ? custom.tag().text() : blocks(custom.blocks())) + ")";
        }
        return "rule";
    }

    private static String named(String name) {
        return name == null ? "" : "=" + name;
    }

    private static String line(List<BBCodeInline> parts) {
        return parts.stream().map(BBCodeText::part).collect(Collectors.joining());
    }

    private static String part(BBCodeInline part) {
        String style = style(part.style());
        String prefix = style.isEmpty() ? "" : "<" + style + ">";
        if (part instanceof BBCodeInline.Text text) {
            return prefix + text.text().replace("\n", "|");
        }
        if (part instanceof BBCodeInline.Image image) {
            return prefix + "{img " + image.source() + named(image.description())
                    + (image.width() == 0 && image.height() == 0 ? ""
                    : " " + (int) image.width() + "x" + (int) image.height()) + "}";
        }
        BBCodeInline.Custom custom = (BBCodeInline.Custom) part;
        return prefix + "{" + custom.tag().name() + named(custom.tag().value()) + " "
                + (custom.content().isEmpty() ? custom.tag().text() : line(custom.content())) + "}";
    }

    private static String style(BBCodeStyle style) {
        StringBuilder result = new StringBuilder();
        result.append(style.bold() ? "b" : "").append(style.italic() ? "i" : "")
                .append(style.underline() ? "u" : "").append(style.strikethrough() ? "s" : "")
                .append(style.code() ? "code" : "").append(style.concealed() ? "hidden" : "")
                .append(style.script() == Script.NONE ? "" : style.script().name().toLowerCase())
                .append(style.highlighted() ? "mark" + (style.highlight() == null ? "" : style.highlight()) : "")
                .append(style.color() == null ? "" : style.color())
                .append(style.fontFamily() == null ? "" : style.fontFamily())
                .append(style.fontScale() == 1 ? "" : "x" + style.fontScale())
                .append(style.fontSize() == 0 ? "" : style.fontSize() + "px")
                .append(style.link() == null ? "" : "->" + style.link())
                .append(look(style.styleClasses(), style.inlineStyle()));
        return result.toString();
    }

    private static String look(List<String> styleClasses, String inlineStyle) {
        return styleClasses.stream().map(name -> "." + name).collect(Collectors.joining())
                + (inlineStyle == null ? "" : "{" + inlineStyle + "}");
    }
}
