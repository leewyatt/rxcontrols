package io.github.leewyatt.rxcontrols.internal.chart;


import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The nodes of a chart with links, found by their names: those the application gives, and one
 * for every other name that a link uses.
 */
public final class LinkGraph {

    /** The nodes of the names that only links use. They stay the same as long as the name is there. */
    private Map<String, RXChartNode> added = new HashMap<>();
    private Map<String, RXChartNode> nodes = new LinkedHashMap<>();

    /**
     * Finds the nodes. They have the order in which the links name them first, and those that no
     * link names come last. The given ones change places among themselves to get their own order.
     *
     * @param links  the links
     * @param listed the nodes the application gives
     */
    public void read(List<RXChartLink> links, List<RXChartNode> listed) {
        Map<String, RXChartNode> given = new LinkedHashMap<>();
        for (RXChartNode node : listed) {
            if (node.getName() != null) {
                given.putIfAbsent(node.getName(), node);
            }
        }
        Set<String> names = new LinkedHashSet<>();
        for (RXChartLink link : links) {
            if (link.getSource() != null && link.getTarget() != null) {
                names.add(link.getSource());
                names.add(link.getTarget());
            }
        }
        names.addAll(given.keySet());
        // The theme colors go by the order, so a node that is given for its own color must not move the others.
        Iterator<RXChartNode> next = given.values().iterator();
        Map<String, RXChartNode> named = new HashMap<>();
        Map<String, RXChartNode> found = new LinkedHashMap<>();
        for (String name : names) {
            RXChartNode node;
            if (given.containsKey(name)) {
                node = next.next();
            } else {
                node = added.containsKey(name) ? added.get(name) : new RXChartNode(name);
                named.put(name, node);
            }
            found.put(node.getName(), node);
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
