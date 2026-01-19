package com.evolution.core.graph;

import java.util.HashMap;
import java.util.Map;
import java.util.Collection;
import processing.core.PVector;

public class TrafficGraph {
    // Map ID -> Node
    public Map<String, GraphNode> nodes = new HashMap<>();

    public GraphNode getNode(String id) {
        return nodes.get(id);
    }

    public GraphNode addNode(String id, float x, float y) {
        if (nodes.containsKey(id))
            return nodes.get(id);
        GraphNode n = new GraphNode(id, x, y);
        nodes.put(id, n);
        return n;
    }

    public void addEdge(String fromId, String toId, boolean isOneWay) {
        GraphNode a = nodes.get(fromId);
        GraphNode b = nodes.get(toId);

        if (a != null && b != null) {
            // Forward A -> B
            a.outgoing.add(new GraphEdge(a, b));

            // Backward B -> A (if two-way)
            if (!isOneWay) {
                b.outgoing.add(new GraphEdge(b, a));
            }
        }
    }

    // Nearest Neighbor Search (O(N) - Optimized via spatial hash in future if
    // needed)
    public GraphNode getNearestNode(float x, float y) {
        GraphNode best = null;
        float minDstSq = Float.MAX_VALUE;

        for (GraphNode n : nodes.values()) {
            float dx = n.pos.x - x;
            float dy = n.pos.y - y;
            float dSq = dx * dx + dy * dy;
            if (dSq < minDstSq) {
                minDstSq = dSq;
                best = n;
            }
        }
        return best;
    }

    public Collection<GraphNode> getAllNodes() {
        return nodes.values();
    }
}