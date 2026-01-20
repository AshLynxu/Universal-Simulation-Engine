package com.evolution.core.graph;

import com.evolution.core.Agent;
import java.util.ArrayList;
import java.util.List;

public class GraphEdge {
    public GraphNode from;
    public GraphNode to;
    public float length;

    // Capacity
    public int capacity = 10;

    // Traffic Dynamic Data
    public List<Agent> queue = new ArrayList<>(); // Cars currently on this edge

    // ACO Pheromones
    public float pheroHome = 1.0f; // Trail leading to Home (Deposited by those leaving Home)
    public float pheroWork = 1.0f; // Trail leading to Work (Deposited by those leaving Work)

    // Geometry Data (for lane rendering if needed)
    public float maxSpeed = 1.0f;

    public GraphEdge(GraphNode from, GraphNode to) {
        this.from = from;
        this.to = to;
        this.length = from.pos.dist(to.pos);
        // Estimate Capacity: Length (in grid cells) * Pixels Per Cell / Car Size
        // Car size is approx 0.8 * CELL_SIZE. Gap is 0.5 * CELL_SIZE
        // So roughly Length / 1.5
        this.capacity = Math.max(1, (int) (this.length / 1.5f));
    }

    public float getCurrentSpeed() {
        // Density Speed Model
        // Speed = MaxSpeed * (1 - Density)
        // Density = CurrentCars / Capacity
        if (queue.isEmpty())
            return maxSpeed;

        float density = (float) queue.size() / capacity;
        // Ensure strictly non-zero so traffic doesn't freeze completely forever unless
        // jammed 100%
        float flowFactor = 1.0f - Math.min(0.9f, density);
        return maxSpeed * flowFactor;
    }
}