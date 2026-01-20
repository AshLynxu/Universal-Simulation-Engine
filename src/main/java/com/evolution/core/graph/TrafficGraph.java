package com.evolution.core.graph;

import java.util.HashMap;
import java.util.Map;
import java.util.Collection;
import processing.core.PVector;
import com.evolution.core.SimSettings;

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
            GraphEdge e1 = new GraphEdge(a, b);

            // INITIALIZE PHEROMONES (Small randomness to break symmetry)
            e1.pheroHome = 1.0f + (float) Math.random();
            e1.pheroWork = 1.0f + (float) Math.random();

            a.outgoing.add(e1);
            b.incoming.add(e1);

            // Backward B -> A (if two-way)
            if (!isOneWay) {
                GraphEdge e2 = new GraphEdge(b, a);
                e2.pheroHome = 1.0f + (float) Math.random();
                e2.pheroWork = 1.0f + (float) Math.random();
                b.outgoing.add(e2);
                a.incoming.add(e2);
            }
        }
    }

    public GraphEdge findEdgeContaining(PVector p, float tolerance) {
        for (GraphNode n : nodes.values()) {
            for (GraphEdge e : n.outgoing) {
                // Check if point p is on segment e.from -> e.to
                // dist(A,C) + dist(C,B) == dist(A,B) approx
                float d1 = p.dist(e.from.pos);
                float d2 = p.dist(e.to.pos);
                if (Math.abs((d1 + d2) - e.length) < tolerance) {
                    return e;
                }
            }
        }
        return null;
    }

    // --- Stats ---
    private long totalTripDuration = 0;
    private int completedTrips = 0;

    public void recordTrip(int duration) {
        totalTripDuration += duration;
        completedTrips++;
    }

    public float getAverageTripDuration() {
        return (completedTrips == 0) ? 0 : (float) totalTripDuration / completedTrips;
    }

    public int getCompletedTrips() {
        return completedTrips;
    }

    public void updateACO() {
        // Evaporation
        float evaporationRate = 0.995f;
        float minPhero = 0.1f;

        for (GraphNode n : nodes.values()) {
            for (GraphEdge e : n.outgoing) {
                e.pheroHome = Math.max(minPhero, e.pheroHome * evaporationRate);
                e.pheroWork = Math.max(minPhero, e.pheroWork * evaporationRate);
            }
        }
    }

    public void render(processing.core.PApplet p) {
        float scale = SimSettings.CELL_SIZE;
        // Make roads visible and thick
        p.strokeWeight(scale * 0.4f);
        for (GraphNode n : nodes.values()) {
            for (GraphEdge e : n.outgoing) {
                // Dynamic color based on flow
                int queueSize = e.queue.size();
                if (queueSize > 0) {
                    // Green to Red based on traffic
                    p.stroke(p.lerpColor(p.color(0, 255, 0), p.color(255, 0, 0), Math.min(1.0f, queueSize / 10.0f)));
                } else {
                    p.stroke(200); // Light Gray for visible roads
                }

                // Draw edge
                p.line(e.from.pos.x * scale, e.from.pos.y * scale, 0, e.to.pos.x * scale, e.to.pos.y * scale, 0);

                // Draw count if cars exist
                if (queueSize > 0) {
                    p.fill(255);
                    float mx = (e.from.pos.x * scale + e.to.pos.x * scale) * 0.5f;
                    float my = (e.from.pos.y * scale + e.to.pos.y * scale) * 0.5f;
                    p.pushMatrix();
                    p.translate(mx, my, 5); // Floating text
                    p.textAlign(p.CENTER);
                    p.textSize(12);
                    p.text("" + queueSize, 0, 0);
                    p.popMatrix();
                }
            }

            // Draw Node (Intersection) - Only in DEBUG
            if (SimSettings.DEBUG_MODE) {
                p.noStroke();
                p.fill(0, 100, 255);
                p.pushMatrix();
                p.translate(n.pos.x * scale, n.pos.y * scale, 2);
                p.box(SimSettings.CELL_SIZE * 0.3f);
                p.popMatrix();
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