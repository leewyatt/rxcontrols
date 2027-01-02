package io.github.leewyatt.rxcontrols.bbcode;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A tag of the application for which a view needs a node: the tag with its values, and what is between
 * the opening and the closing tag.
 */
public final class BBCodeTagContext {

    private final BBCodeTag tag;
    private Supplier<Node> contentFactory;
    private Node content;

    /**
     * Creates the context of a tag.
     *
     * @param tag            the tag
     * @param contentFactory creates the node of what is between the tags; called at most once
     */
    public BBCodeTagContext(BBCodeTag tag, Supplier<Node> contentFactory) {
        this.tag = Objects.requireNonNull(tag, "tag");
        this.contentFactory = Objects.requireNonNull(contentFactory, "contentFactory");
    }

    /**
     * Returns the tag with its values.
     *
     * @return the tag
     */
    public BBCodeTag getTag() {
        return tag;
    }

    /**
     * Returns a node with what is between the opening and the closing tag, for the node of the tag
     * to put somewhere. It is always the same node.
     *
     * @return the content
     */
    public Node getContent() {
        if (content == null) {
            content = contentFactory.get();
            contentFactory = null;
        }
        return content;
    }
}
