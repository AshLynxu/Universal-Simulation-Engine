package com.evolution.core.graph;

import processing.core.PVector;
import java.util.ArrayList;
import java.util.List;

public class GraphNode {
    public String id;
    public PVector pos; // Grid coordinates (x, y)
    public List<GraphEdge> outgoing; // Roads starting here
    public List<GraphEdge> incoming; // Roads ending here (needed for traffic light logic)

    // Formatting/Logic
    public Object activeSignal = null; // Reference to TrafficLight (Linkage)

    public GraphNode(String id, float x, float y) {
        this.id = id;
        this.pos = new PVector(x, y);
        this.outgoing = new ArrayList<>();
        this.incoming = new ArrayList<>();
    }
}