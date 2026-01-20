package com.evolution.impl.traffic;

import processing.core.PApplet;
import java.util.List;
import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.SimSettings;
import com.evolution.core.World;
import com.evolution.core.graph.GraphEdge;
import com.evolution.core.graph.GraphNode;

public class Car extends Agent {

    public enum Goal {
        GOING_TO_WORK, WORKING, GOING_HOME, RESTING
    }

    public Goal state = Goal.GOING_TO_WORK;
    public GraphNode homeNode;
    public GraphNode workNode;

    // Physics / Position State
    public processing.core.PVector pos = new processing.core.PVector();

    // Graph Traversal State
    public GraphEdge currentEdge;
    public float distanceOnEdge = 0;
    public float speed = 2.0f;

    // Timer for waiting at work/home
    public int waitTimer = 0;

    // Stats
    public int tripStartTime = 0;

    public Car(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.behaviors.clear(); // Clear default physics behaviors if any
        this.behaviors.add(new GraphNav());

        // Initialize Pos
        this.pos.set(x, y, 0);

        // Find nearest nodes for Home/Work
        if (world.trafficGraph != null && !world.trafficGraph.nodes.isEmpty()) {
            setupLongDistanceCommute(world);
        }
    }

    private void setupLongDistanceCommute(World world) {
        // 1. Pick a Home (Nearest to spawn) which defines our starting context
        this.homeNode = world.trafficGraph.getNearestNode(x, y);
        if (this.homeNode == null)
            return;

        // 2. CHECK SPATIAL CONTEXT: Are we at Home or on the Road?
        float distToHome = PApplet.dist(x, y, homeNode.pos.x, homeNode.pos.y);

        if (distToHome > 1.5f) {
            // We are likely spawned on a road mid-way. Find that edge.
            GraphEdge road = world.trafficGraph.findEdgeContaining(this.pos, 1.5f);
            if (road != null) {
                this.currentEdge = road;
                this.distanceOnEdge = road.from.pos.dist(this.pos);
                this.state = Goal.GOING_TO_WORK; // Force commute
                this.homeNode = road.from; // Assume we came from the start of this road

                // Add to queue logic if possible, or just float
                // To obey capacity, we should add to queue.
                road.queue.add(this);
            } else {
                // Fallback snap
                snapToHome();
            }
        } else {
            // We are at home node
            snapToHome();
        }

        // 3. Pick a Work Node that is FAR away (Independent of start position)
        List<GraphNode> nodes = new java.util.ArrayList<>(world.trafficGraph.nodes.values());
        GraphNode bestWork = null;
        float maxDist = -1;

        // Try 10 random candidates and pick the furthest one
        for (int i = 0; i < 10; i++) {
            GraphNode candidate = nodes.get((int) (Math.random() * nodes.size()));
            float d = PApplet.dist(homeNode.pos.x, homeNode.pos.y, candidate.pos.x, candidate.pos.y);
            if (d > maxDist) {
                maxDist = d;
                bestWork = candidate;
            }
        }
        this.workNode = bestWork;
    }

    private void snapToHome() {
        this.pos.set(homeNode.pos.x, homeNode.pos.y, 0);
        this.x = (int) homeNode.pos.x;
        this.y = (int) homeNode.pos.y;
        this.currentEdge = null; // Waiting at node
    }

    @Override
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        int c = renderer.color(255, 200, 0); // Taxi Yellow

        if (state == Goal.WORKING)
            c = renderer.color(0, 0, 255); // Blue working
        if (state == Goal.RESTING)
            c = renderer.color(100); // Grey resting

        // Draw slightly smaller to see gaps
        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 0.8f, c);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        drawBatch(renderer);
    }

    // --- ACO Behavior ---
    class GraphNav implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            if (homeNode == null || workNode == null)
                return;

            // Handle States
            if (state == Goal.WORKING) {
                waitTimer++;
                if (waitTimer > 500) {
                    state = Goal.GOING_HOME;
                    waitTimer = 0;
                    depart(workNode);
                    tripStartTime = (int) world.tickCount;
                }
                return;
            }
            if (state == Goal.RESTING) {
                waitTimer++;
                if (waitTimer > 500) {
                    state = Goal.GOING_TO_WORK;
                    waitTimer = 0;
                    depart(homeNode);
                    tripStartTime = (int) world.tickCount;
                }
                return;
            }

            // --- Movement Logic ---
            if (currentEdge == null) {
                // If we are lost, snap to nearest or home
                depart(homeNode);
                return;
            }

            // Move
            // Use Edge Flow Speed
            speed = currentEdge.getCurrentSpeed();
            distanceOnEdge += speed;

            // Check Arrival at Intersection
            if (distanceOnEdge >= currentEdge.length) {
                // TRAFFIC LIGHT CHECK
                if (currentEdge.to.activeSignal != null) {
                    TrafficLight tl = (TrafficLight) currentEdge.to.activeSignal;
                    if (!tl.isGreen(currentEdge)) {
                        // Red Light! Stop here.
                        // Visual Fix: Stop before the intersection center so we don't "run" the light
                        // Stop 1.5 units before the end of the edge
                        float stopParam = Math.max(0, currentEdge.length - 1.5f);
                        distanceOnEdge = stopParam;
                        return;
                    }
                }

                arriveAtNode(currentEdge.to);
            }

            // --- COLLISION PREVENTION (Simple) ---
            // If I am getting too close to the car in front, slow down?
            // Since we use queue index, we can just check queue position?
            // For now, flow speed covers the macroscopic behavior.

            // Update Visual Position (Interpolate)
            if (currentEdge != null) {
                float t = distanceOnEdge / currentEdge.length;
                float nx = PApplet.lerp(currentEdge.from.pos.x, currentEdge.to.pos.x, t);
                float ny = PApplet.lerp(currentEdge.from.pos.y, currentEdge.to.pos.y, t);

                // Update Logical Pos
                pos.set(nx, ny, 0);

                // Update Base Class Spatial Hash Fields
                x = (int) nx;
                y = (int) ny;

                // Update Display (Screen Space)
                float scale = SimSettings.CELL_SIZE;
                visualPos.set(nx * scale, ny * scale, 0);
            }
        }

        void depart(GraphNode n) {
            // Pick best outgoing edge
            GraphEdge next = pickNextEdge(n);

            if (next != null) {
                // CAPACITY CHECK
                if (next.queue.size() < next.capacity) {
                    currentEdge = next;
                    distanceOnEdge = 0;
                    currentEdge.queue.add(Car.this);
                } else {
                    // Start Waiting in Queue at Intersection
                    // Effectively we stay at 'n' but we are "stuck"
                    // We will try again next frame (update loop handles this implicitly if
                    // currentEdge is null?)
                    // Actually, if we return here with currentEdge = null, the update loop calls
                    // depart() again.
                    currentEdge = null;
                }
            } else {
                currentEdge = null;
            }
        }

        void arriveAtNode(GraphNode n) {
            // Remove from old queue
            if (currentEdge != null) {
                currentEdge.queue.remove(Car.this);

                // DEPOSIT PHEROMONE (Trail laying)
                // If I just came from Home going to Work, I leave a "To Home" trail on this
                // edge
                if (state == Goal.GOING_TO_WORK) {
                    currentEdge.pheroHome += 0.5f;
                } else if (state == Goal.GOING_HOME) {
                    currentEdge.pheroWork += 0.5f;
                }
            }

            // Check if Goal Reached
            if (state == Goal.GOING_TO_WORK && n == workNode) {
                state = Goal.WORKING;
                currentEdge = null;
                recordTripStats(world);
                return;
            }
            if (state == Goal.GOING_HOME && n == homeNode) {
                state = Goal.RESTING;
                currentEdge = null;
                recordTripStats(world);
                return;
            }

            // Continue Journey
            depart(n);
        }

        void recordTripStats(World world) {
            if (tripStartTime > 0) {
                int duration = (int) world.tickCount - tripStartTime;
                // Assuming we can access a static logger or add to world stats
                world.trafficGraph.recordTrip(duration);
            }
        }

        GraphEdge pickNextEdge(GraphNode n) {
            if (n.outgoing.isEmpty())
                return null; // Dead end

            // ACO Selection
            GraphNode target = (state == Goal.GOING_TO_WORK) ? workNode : homeNode;

            GraphEdge best = null;
            float totalWeight = 0;
            float[] weights = new float[n.outgoing.size()];

            for (int i = 0; i < n.outgoing.size(); i++) {
                GraphEdge e = n.outgoing.get(i);

                // 1. Pheromone Attraction
                float phero = (state == Goal.GOING_TO_WORK) ? e.pheroWork : e.pheroHome;

                // 2. Heuristic (Distance to Target) - Strong guide
                float distAfter = e.to.pos.dist(target.pos);
                float heuristic = 1000.0f / (distAfter + 10.0f);

                // 3. Congestion Cost (Avoid Traffic)
                float congestion = 1.0f + (e.queue.size() * 5.0f);

                // Formula: (Phero^1.0) * (Heuristic^2.0) / (Cost^1.0)
                float w = (phero * (heuristic * heuristic)) / congestion;

                weights[i] = w;
                totalWeight += w;
            }

            // Roulette Wheel Selection
            float r = (float) Math.random() * totalWeight;
            float sum = 0;
            for (int i = 0; i < n.outgoing.size(); i++) {
                sum += weights[i];
                if (sum >= r)
                    return n.outgoing.get(i);
            }

            return n.outgoing.get(0); // Fallback
        }
    }
}