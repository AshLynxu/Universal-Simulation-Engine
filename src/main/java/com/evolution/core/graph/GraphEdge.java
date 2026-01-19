package com.evolution.core.graph;

public class GraphEdge {
    public GraphNode from;
    public GraphNode to;
    public float length;

    // Geometry Data (for lane rendering if needed)
    public float maxSpeed = 0.5f;

    public GraphEdge(GraphNode from, GraphNode to) {
        this.from = from;
        this.to = to;
        this.length = from.pos.dist(to.pos);
    }
}