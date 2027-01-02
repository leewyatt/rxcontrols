package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock.Marker;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeInline;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeStyle;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import io.github.leewyatt.rxcontrols.internal.BBCodeParserAccess;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Creates the nodes for the blocks of a BBCode document.
 */
final class BBCodeRenderer {

    private static final int CODE_TAB_SIZE = 4;

    /**
     * A block of the document itself, not of another block, with its node. The passages in it are
     * numbered from 0, so that they stay the same when something is inserted in front of the block.
     */
    static final class RenderedBlock {

        private final BBCodeBlock block;
        // Those of a spoiler are added when it is opened
        private final List<BBCodeFlow> flows = new ArrayList<>(1);
        private Node node;
        private int firstPassage;

        private RenderedBlock(BBCodeBlock block) {
            this.block = block;
        }

        BBCodeBlock block() {
            return block;
        }

        Node node() {
            return node;
        }

        List<BBCodeFlow> flows() {
            return flows;
        }

        int firstPassage() {
            return firstPassage;
        }

        void setFirstPassage(int firstPassage) {
            this.firstPassage = firstPassage;
        }
    }

    /** Where in a block the next node goes. */
    private static final class Position {

        private final RenderedBlock block;
        private int passage;

        private Position(RenderedBlock block, int passage) {
            this.block = block;
            this.passage = passage;
        }

        /** Returns the position here, and moves this one behind some blocks. */
        private Position skip(List<BBCodeBlock> blocks) {
            Position here = new Position(block, passage);
            passage += DocumentText.countPassages(blocks);
            return here;
        }
    }

    private final RXBBCodeView view;
    private final Consumer<String> onLink;
    private final Consumer<BBCodeFlow> onFlowAdded;
    private final Consumer<Node> onContentAdded;

    // By address: a paragraph that is created anew must not load its images again
    private final Map<String, Image> images = new HashMap<>();
    private final Set<Image> ownImages = new HashSet<>();

    /**
     * Creates a renderer.
     *
     * @param view           the view
     * @param onLink         is called with the address of an activated link
     * @param onFlowAdded    is called for text that is created later than its block
     * @param onContentAdded is called for content that is put into another control, which can consume
     *                       the mouse events
     */
    BBCodeRenderer(RXBBCodeView view, Consumer<String> onLink, Consumer<BBCodeFlow> onFlowAdded,
                   Consumer<Node> onContentAdded) {
        this.view = view;
        this.onLink = onLink;
        this.onFlowAdded = onFlowAdded;
        this.onContentAdded = onContentAdded;
    }

    /** Creates the node of a block of the document. */
    RenderedBlock render(BBCodeBlock block) {
        RenderedBlock rendered = new RenderedBlock(block);
        rendered.node = blockNode(block, new Position(rendered, 0));
        return rendered;
    }

    // ==================== Blocks ====================

    private BlockBox box(String styleClass, List<BBCodeBlock> blocks, double spacing, Position position) {
        BlockBox box = new BlockBox(styleClass, spacing);
        List<Node> nodes = new ArrayList<>(blocks.size());
        for (BBCodeBlock block : blocks) {
            nodes.add(blockNode(block, position));
        }
        box.getChildren().setAll(nodes);
        return box;
    }

    private Node blockNode(BBCodeBlock block, Position position) {
        double spacing = view.getParagraphSpacing();
        if (block instanceof BBCodeBlock.Paragraph paragraph) {
            BBCodeFlow flow = flow(paragraph.content(), paragraph.alignment(), position);
            flow.getStyleClass().add("paragraph");
            return flow;
        }
        if (block instanceof BBCodeBlock.Heading heading) {
            BBCodeFlow flow = flow(heading.content(), heading.alignment(), position);
            flow.getStyleClass().addAll("heading", headingClass(heading.level()));
            return flow;
        }
        if (block instanceof BBCodeBlock.Quote quote) {
            return quoteNode(quote, spacing, position);
        }
        if (block instanceof BBCodeBlock.Code code) {
            return codeNode(code, position);
        }
        if (block instanceof BBCodeBlock.Spoiler spoiler) {
            return spoilerNode(spoiler, spacing, position);
        }
        if (block instanceof BBCodeBlock.Indent indent) {
            return box("indent", indent.blocks(), spacing, position);
        }
        if (block instanceof BBCodeBlock.Div div) {
            BlockBox box = box("div", div.blocks(), spacing, position);
            box.getStyleClass().addAll(div.styleClasses());
            box.setStyle(div.inlineStyle());
            return box;
        }
        if (block instanceof BBCodeBlock.ItemList list) {
            return listNode(list, spacing, position);
        }
        if (block instanceof BBCodeBlock.Table table) {
            return tableNode(table, spacing, position);
        }
        if (block instanceof BBCodeBlock.Custom custom) {
            return customNode(custom, spacing, position);
        }
        Region rule = new Region();
        rule.getStyleClass().add("rule");
        return rule;
    }

    private static String headingClass(int level) {
        return switch (level) {
            case 1 -> "h1";
            case 2 -> "h2";
            case 3 -> "h3";
            case 4 -> "h4";
            case 5 -> "h5";
            default -> "h6";
        };
    }

    private Node quoteNode(BBCodeBlock.Quote quote, double spacing, Position position) {
        if (quote.author() == null) {
            return box("quote", quote.blocks(), spacing, position);
        }
        BlockBox box = new BlockBox("quote", spacing / 2);
        BBCodeFlow author = flow(List.of(new BBCodeInline.Text(quote.author(), BBCodeStyle.PLAIN)), null, position);
        author.getStyleClass().add("author");
        box.getChildren().add(author);
        if (!quote.blocks().isEmpty()) {
            box.getChildren().add(box("content", quote.blocks(), spacing, position));
        }
        return box;
    }

    private Node codeNode(BBCodeBlock.Code code, Position position) {
        BBCodeFlow text = newFlow(position, true);
        text.getStyleClass().add("code");
        text.setTabSize(CODE_TAB_SIZE);
        text.addText(new BBCodeInline.Text(code.text(), BBCodeStyle.PLAIN));
        text.complete(onLink, false);
        HorizontalScroller scroller = new HorizontalScroller(text, false);
        HBox.setHgrow(scroller, Priority.ALWAYS);

        RXCopyButton copyButton = new RXCopyButton();
        copyButton.setCopiedText(null);
        copyButton.setAccessibleText(Translations.text("RXTextView.copyMenuItem"));
        copyButton.setContentFactory(() -> RXCopyButton.textContent(code.text()));
        RXSizing.lockToPrefSize(copyButton);

        Region block;
        if (code.language() == null) {
            block = new HBox(scroller, copyButton);
        } else {
            Label language = new Label(code.language());
            language.getStyleClass().add("language");
            language.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(language, Priority.ALWAYS);
            HBox header = new HBox(language, copyButton);
            header.getStyleClass().add("header");
            block = new VBox(header, scroller);
        }
        block.getStyleClass().add("code-block");
        // Code is written from left to right everywhere
        block.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        return block;
    }

    private Node spoilerNode(BBCodeBlock.Spoiler spoiler, double spacing, Position position) {
        Position inside = position.skip(spoiler.blocks());
        RXTitledPane pane = new RXTitledPane(spoiler.title() == null ? view.getSpoilerTitle() : spoiler.title());
        pane.getStyleClass().add("spoiler");
        // Also saves loading the images that are often in there
        pane.setContentFactory(() -> {
            int firstNew = inside.block.flows.size();
            Node content = box("content", spoiler.blocks(), spacing, inside);
            onContentAdded.accept(content);
            List<BBCodeFlow> flows = inside.block.flows;
            flows.subList(firstNew, flows.size()).forEach(onFlowAdded);
            return content;
        });
        return pane;
    }

    private Node listNode(BBCodeBlock.ItemList list, double spacing, Position position) {
        BBCodeItemList node = new BBCodeItemList(spacing / 2);
        int number = list.start();
        for (BBCodeBlock.Item item : list.items()) {
            node.add(marker(list.marker(), number), box("item", item.blocks(), spacing / 2, position));
            number++;
        }
        node.complete();
        return node;
    }

    private Region marker(Marker marker, int number) {
        if (!marker.isOrdered()) {
            Region bullet = new Region();
            bullet.getStyleClass().addAll("bullet", switch (marker) {
                case CIRCLE -> "circle";
                case SQUARE -> "square";
                default -> "disc";
            });
            RXSizing.lockToPrefSize(bullet);
            return bullet;
        }
        BBCodeFlow text = newFlow(null, false);
        text.getStyleClass().add("number");
        text.addText(new BBCodeInline.Text(DocumentText.format(marker, number) + ".", BBCodeStyle.PLAIN));
        text.complete(onLink, false);
        return text;
    }

    private Node tableNode(BBCodeBlock.Table table, double spacing, Position position) {
        BBCodeTable node = new BBCodeTable();
        for (BBCodeBlock.Row row : table.rows()) {
            node.addRow();
            for (BBCodeBlock.Cell cell : row.cells()) {
                BlockBox box = box("cell", cell.blocks(), spacing / 2, position);
                if (cell.header()) {
                    box.getStyleClass().add("header");
                }
                node.addCell(box, cell.columnSpan());
            }
        }
        node.complete(() -> new BlockBox("cell", 0));
        return new HorizontalScroller(node, true);
    }

    private Node customNode(BBCodeBlock.Custom custom, double spacing, Position position) {
        Position inside = position.skip(List.of(custom));
        BBCodeTagContext context = new BBCodeTagContext(custom.tag(), () -> {
            Node node = custom.blocks().isEmpty()
                    ? textNode(custom.tag().text(), inside) : box("content", custom.blocks(), spacing, inside);
            onContentAdded.accept(node);
            return node;
        });
        Node node = createNode(context);
        return node == null ? context.getContent() : node;
    }

    private BBCodeFlow textNode(String text, Position position) {
        // Without text there is no passage
        BBCodeFlow flow = newFlow(text.isEmpty() ? null : position, false);
        flow.getStyleClass().add("paragraph");
        if (!text.isEmpty()) {
            flow.addText(new BBCodeInline.Text(text, BBCodeStyle.PLAIN));
        }
        flow.complete(onLink, false);
        return flow;
    }

    private Node createNode(BBCodeTagContext context) {
        Callback<BBCodeTagContext, Node> factory =
                BBCodeParserAccess.factories(view.getParser()).get(context.getTag().name());
        if (factory == null) {
            factory = view.getTagFactory();
        }
        return factory == null ? null : factory.call(context);
    }

    // ==================== Text ====================

    private BBCodeFlow newFlow(Position position, boolean isCode) {
        if (position == null) {
            return new BBCodeFlow(-1, isCode, codeFamily(), view.getSpoilerTitle());
        }
        BBCodeFlow flow = new BBCodeFlow(position.passage++, isCode, codeFamily(), view.getSpoilerTitle());
        position.block.flows.add(flow);
        return flow;
    }

    private BBCodeFlow flow(List<BBCodeInline> content, TextAlignment alignment, Position position) {
        BBCodeFlow flow = newFlow(position, false);
        if (alignment != null) {
            flow.setTextAlignment(toLineAlignment(alignment));
        }
        addTo(flow, content);
        flow.complete(onLink, false);
        return flow;
    }

    // Right is the end of the lines for a text flow, but in a document it is always the same side
    private TextAlignment toLineAlignment(TextAlignment alignment) {
        if (view.getEffectiveNodeOrientation() != NodeOrientation.RIGHT_TO_LEFT) {
            return alignment;
        }
        return switch (alignment) {
            case LEFT -> TextAlignment.RIGHT;
            case RIGHT -> TextAlignment.LEFT;
            default -> alignment;
        };
    }

    private void addTo(BBCodeFlow flow, List<BBCodeInline> content) {
        for (BBCodeInline part : content) {
            if (part instanceof BBCodeInline.Text run) {
                flow.addText(run);
            } else if (part instanceof BBCodeInline.Image image) {
                flow.addNode(imageNode(image), image);
            } else if (part instanceof BBCodeInline.Custom custom) {
                Node node = createNode(new BBCodeTagContext(custom.tag(), () -> {
                    BBCodeFlow inner;
                    if (custom.content().isEmpty()) {
                        inner = textNode(custom.tag().text(), null);
                    } else {
                        inner = newFlow(null, false);
                        inner.getStyleClass().add("paragraph");
                        addTo(inner, custom.content());
                        inner.complete(onLink, custom.style().concealed());
                    }
                    onContentAdded.accept(inner);
                    return inner;
                }));
                if (node != null) {
                    flow.addNode(node, custom);
                } else if (!custom.content().isEmpty()) {
                    addTo(flow, custom.content());
                } else if (!custom.tag().text().isEmpty()) {
                    flow.addText(new BBCodeInline.Text(custom.tag().text(), custom.style()));
                }
            }
        }
    }

    private String codeFamily() {
        String family = view.getCodeFontFamily();
        return family == null || family.isBlank() ? PlatformFont.MONOSPACED : family;
    }

    /** The font family that code is usually shown in on this platform. */
    private static final class PlatformFont {

        private static final String MONOSPACED = find("Menlo", "Consolas", "DejaVu Sans Mono", "Liberation Mono");

        private static String find(String... families) {
            for (String family : families) {
                if (Font.font(family).getFamily().equals(family)) {
                    return family;
                }
            }
            return "Monospaced";
        }
    }

    // ==================== Images ====================

    private Node imageNode(BBCodeInline.Image image) {
        String description = image.description();
        if (description == null) {
            String source = image.source();
            String path = source.replaceFirst("[?#].*$", "");
            description = path.substring(path.lastIndexOf('/') + 1);
        }
        return new BBCodeImage(images.computeIfAbsent(image.source(), this::load), description, image.width(),
                image.height(), view.getMaxImageWidth(), view.getMaxImageHeight());
    }

    private Image load(String source) {
        Function<String, Image> factory = view.getImageFactory();
        if (factory != null) {
            return factory.apply(source);
        }
        try {
            Image image = new Image(source, true);
            ownImages.add(image);
            return image;
        } catch (IllegalArgumentException e) {
            // Not an address that JavaFX can load from
            return null;
        }
    }

    /** Forgets the images that are no longer in the document. */
    void retainImages(List<BBCodeBlock> blocks) {
        if (images.isEmpty()) {
            return;
        }
        Set<String> sources = new HashSet<>();
        collectSources(blocks, sources);
        images.entrySet().removeIf(entry -> {
            if (sources.contains(entry.getKey())) {
                return false;
            }
            cancel(entry.getValue());
            return true;
        });
    }

    /** Forgets all images, for example to ask another factory for them. */
    void clearImages() {
        images.values().forEach(this::cancel);
        images.clear();
    }

    private void cancel(Image image) {
        // One of the application might be shown somewhere else
        if (image != null && ownImages.remove(image)) {
            image.cancel();
        }
    }

    private static void collectSources(List<BBCodeBlock> blocks, Set<String> sources) {
        for (BBCodeBlock block : blocks) {
            if (block instanceof BBCodeBlock.Paragraph paragraph) {
                collectInlineSources(paragraph.content(), sources);
            } else if (block instanceof BBCodeBlock.Heading heading) {
                collectInlineSources(heading.content(), sources);
            } else if (block instanceof BBCodeBlock.Quote quote) {
                collectSources(quote.blocks(), sources);
            } else if (block instanceof BBCodeBlock.Spoiler spoiler) {
                collectSources(spoiler.blocks(), sources);
            } else if (block instanceof BBCodeBlock.Indent indent) {
                collectSources(indent.blocks(), sources);
            } else if (block instanceof BBCodeBlock.Div div) {
                collectSources(div.blocks(), sources);
            } else if (block instanceof BBCodeBlock.Custom custom) {
                collectSources(custom.blocks(), sources);
            } else if (block instanceof BBCodeBlock.ItemList list) {
                list.items().forEach(item -> collectSources(item.blocks(), sources));
            } else if (block instanceof BBCodeBlock.Table table) {
                table.rows().forEach(row -> row.cells().forEach(cell -> collectSources(cell.blocks(), sources)));
            }
        }
    }

    private static void collectInlineSources(List<BBCodeInline> content, Set<String> sources) {
        for (BBCodeInline part : content) {
            if (part instanceof BBCodeInline.Image image) {
                sources.add(image.source());
            } else if (part instanceof BBCodeInline.Custom custom) {
                collectInlineSources(custom.content(), sources);
            }
        }
    }
}
