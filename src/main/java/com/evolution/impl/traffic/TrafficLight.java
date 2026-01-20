package com.evolution.impl.traffic;

import processing.core.PApplet;
import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.World;
import com.evolution.core.SimSettings;
import com.evolution.core.graph.GraphNode;
import com.evolution.core.graph.GraphEdge;
import java.util.LinkedList; // Added import

public class TrafficLight extends Agent {

    public GraphNode node; // The intersection I control

    // 0 = Red, 1 = Green
    // (We skip yellow for simplicity in this version, but you can add it)
    public int state = 0;

    public int timer = 0;
    public int interval = 300; // Legacy fixed interval

    // SOTL: Track when each lane was last served to calculate starvation
    public long[] lastServedTimes;

    // History for Graphing
    public LinkedList<int[]> history = new LinkedList<>();

    public TrafficLight(PApplet p, World world, GraphNode node) {
        super(p, world, (int) node.pos.x, (int) node.pos.y, 0);
        this.node = node;
        this.node.activeSignal = this; // Link to Node
        this.behaviors.add(new SmartCycle());

        // Default
        this.state = 0; // Default index 0 enabled
    }

    public boolean isGreen(GraphEdge incomingEdge) {
        if (state < 0 || state >= node.incoming.size())
            return false; // Malfunction = Red
        // Check if the edge provided matches the currently active index
        return node.incoming.get(state) == incomingEdge;
    }

    // Fallback constructor
    public TrafficLight(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
    }

    @Override
    public void drawBatch(PApplet r) {
        float scale = SimSettings.CELL_SIZE;

        // --- 1. Draw Central Hub (Pole) ---
        // Use drawCube directly to be batch-safe (avoiding pushMatrix/box inside
        // beginShape)
        // Pole is tall and thin
        r.fill(50); // Dark Grey
        drawCube(r, visualPos.x, visualPos.y, visualPos.z - (scale * 2.0f), scale * 0.2f, r.color(50));
        // Actually drawCube draws a cube of size S.
        // We want a non-uniform box. But drawCube is uniform.
        // For batch compat, we can just draw a stack of cubes or a simple cube for now.
        // Or copy the drawCube logic for non-uniform usage.

        // Simplified Pole: Just one block for now to ensure visibility
        drawCube(r, visualPos.x, visualPos.y, visualPos.z, scale * 0.3f, r.color(50));

        // --- 2. Draw Individual Signal Heads per Income Edge ---
        if (node != null) {
            float lightSize = scale * 0.4f;

            for (int i = 0; i < node.incoming.size(); i++) {
                GraphEdge e = node.incoming.get(i);

                // Calculate position: Slightly back along the incoming road
                // Vector from Node to Start of Edge
                float dx = e.from.pos.x - node.pos.x;
                float dy = e.from.pos.y - node.pos.y;

                // Normalize
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len > 0) {
                    dx /= len;
                    dy /= len;
                }

                // FIX: Coordinate multiplication
                // visualPos.x is the center of the intersection in PIXELS
                // We want to move 'back' 0.8 cells worth of pixels
                float pixelOffsetX = dx * scale * 0.8f;
                float pixelOffsetY = dy * scale * 0.8f;

                float finalX = visualPos.x + pixelOffsetX;
                float finalY = visualPos.y + pixelOffsetY;
                float finalZ = visualPos.z - (scale * 1.5f); // Height

                // Determine color
                boolean isGo = (i == state);
                int c = isGo ? r.color(0, 255, 0) : r.color(255, 0, 0);

                // Glow hack for batching? simple fill is enough usually.
                drawCube(r, finalX, finalY, finalZ, lightSize, c);
            }
        }
    }

    @Override
    public void drawLegacy(PApplet r) {
        drawBatch(r);
    }

    class SmartCycle implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            if (node == null || node.incoming.isEmpty())
                return;

            // Record History (Every 5 ticks)
            if (world.tickCount % 5 == 0) {
                // Store queue sizes + current active state index at the end
                int[] stats = new int[node.incoming.size() + 1];
                for (int i = 0; i < node.incoming.size(); i++) {
                    stats[i] = node.incoming.get(i).queue.size();
                }
                stats[stats.length - 1] = state; // Last element is the active green light index

                history.add(stats);
                if (history.size() > 100)
                    history.removeFirst();
            }

            // Self-Organizing Logic
            // Switch to the edge with the longest queue?
            // Hysteresis: Don't switch too fast.

            timer++;
            if (timer < 100)
                return; // Minimum green time (~1.5s) to prevent oscillation

            // --- SELF-ORGANIZING TRAFFIC CONTROL (SOTL) ---
            // Principle: Maximizing Throughput + Fairness
            // Score = QueueLength + (StarvationWeight * WaitTime)

            // 1. Initialize Starvation Tracker if needed
            if (lastServedTimes == null || lastServedTimes.length != node.incoming.size()) {
                lastServedTimes = new long[node.incoming.size()];
                java.util.Arrays.fill(lastServedTimes, world.tickCount);
            }

            // 2. Mark current lane as served (resetting its wait time)
            if (state >= 0 && state < lastServedTimes.length) {
                lastServedTimes[state] = world.tickCount;
            }

            // 3. Evaluate Competitors
            int bestIndex = -1;
            float maxScore = -1;

            // Weight: How much does waiting time matter vs queue size?
            // 0.02 means 50 ticks (approx 0.8s) of waiting is equivalent to 1 car in queue.
            float starvationWeight = 0.02f;

            for (int i = 0; i < node.incoming.size(); i++) {
                GraphEdge e = node.incoming.get(i);
                int queueSize = e.queue.size();
                long waitTime = world.tickCount - lastServedTimes[i];

                // Score Calculation
                float score = queueSize + (waitTime * starvationWeight);

                if (score > maxScore) {
                    maxScore = score;
                    bestIndex = i;
                }
            }

            // 4. Evaluate Current State
            float currentScore = 0;
            if (state >= 0 && state < node.incoming.size()) {
                // For the current state, waitTime is effectively 0 (since we just reset it)
                // So score is just queue size
                currentScore = node.incoming.get(state).queue.size();
            }

            // 5. Decision to Switch
            // Hysteresis: Challenger needs to be significantly better to justify the
            // "Red-Red" switching cost
            // (Simulated here by just requiring a score gap)
            float threshold = currentScore + 3.0f; // Challenger needs +3 score (e.g., 3 more cars, or 150 ticks wait)

            if (bestIndex != -1 && bestIndex != state) {
                if (maxScore > threshold) {
                    state = bestIndex;
                    timer = 0;
                    // Reset the new guy's time effectively next tick
                    lastServedTimes[state] = world.tickCount;
                }
            }
        }
    }
}