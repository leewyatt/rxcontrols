package io.github.leewyatt.rxcontrols.samples.sampler;

import javafx.scene.Node;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Creates default previews for component variants without a showcase.
 */
final class SamplerInstances {

    private static final Logger LOG = Logger.getLogger(SamplerInstances.class.getName());

    private SamplerInstances() {
    }

    /**
     * Creates a node of the given type with its no-argument constructor.
     *
     * @return the node, or {@code null} when the type is not a node or cannot be created
     *         without arguments
     */
    static Node create(Class<?> type) {
        if (!Node.class.isAssignableFrom(type)) {
            return null;
        }
        try {
            return (Node) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.log(Level.FINE, "No default instance of " + type.getName(), e);
            return null;
        }
    }
}
