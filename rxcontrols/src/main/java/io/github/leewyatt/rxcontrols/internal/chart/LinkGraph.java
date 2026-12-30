package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartLink;
import io.github.leewyatt.rxcontrols.RXChartNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The nodes of a chart with links, found by their names: those the application gives, and one
 * for every other name that a link uses.
 */
public final class LinkGraph {

    /** The nodes of the names that only links use. They stay the same as long as the name is there. */
    private Map<String, RXChartNode> added = new HashMap<>();
    private Map<String, RXChartNode> nodes = new LinkedHashMap<>();

    /**
     * Finds the nodes.
     *
     * @param links  the links
     * @param listed the nodes the application gives
     */
    public void read(List<RXChartLink> links, List<RXChartNode> listed) {
        Map<String, RXChartNode> found = new LinkedHashMap<>();
        for (RXChartNode node : listed) {
            if (node.getName() != null) {
                found.putIfAbsent(node.getName(), node);
            }
        }
        Map<String, RXChartNode> named = new HashMap<>();
        for (RXChartLink link : links) {
            if (link.getSource() == null || link.getTarget() == null) {
                continue;
            }
            for (String name : List.of(link.getSource(), link.getTarget())) {
                if (!found.containsKey(name)) {
                    RXChartNode node = added.containsKey(name) ? added.get(name) : new RXChartNode(name);
                    named.put(name, node);
                    found.put(name, node);
                }
            }
        }
        added = named;
        nodes = found;
    }

    /**
     * Returns the nodes in their order.
     *
     * @return the nodes
     */
    public List<RXChartNode> nodes() {
        return new ArrayList<>(nodes.values());
    }

    /**
     * Returns the node of a name.
     *
     * @param name the name
     * @return the node, or {@code null} if there is none
     */
    public RXChartNode node(String name) {
        return nodes.get(name);
    }
}
