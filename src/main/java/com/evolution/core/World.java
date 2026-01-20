package com.evolution.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;
import com.evolution.impl.traffic.Car; // Added Import
import com.evolution.core.graph.TrafficGraph;
import com.evolution.io.DataLogger; // Added Import

public class World {
    public int width, height, depth;
    public List<Agent> population;
    public long tickCount = 0;
    public Map<Integer, List<Agent>> spatialHash;
    public TrafficGraph trafficGraph;

    // 0 = Empty, 1 = Road/Walkable, 2 = Wall/Building
    public byte[][][] terrain;
    public boolean hasTerrain = false;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = Collections.synchronizedList(new ArrayList<>());
        this.spatialHash = new HashMap<>();
        this.trafficGraph = new TrafficGraph();
        this.terrain = new byte[w][h][Math.max(1, d)];
    }

    // --- TERRAIN METHODS ---
    public void setTerrain(int x, int y, int z, byte type) {
        if (isValid(x, y, z)) {
            terrain[x][y][Math.abs(z)] = type;
            hasTerrain = true;
        }
    }

    public boolean isRoad(int x, int y, int z) {
        if (!hasTerrain)
            return true;
        if (!isValid(x, y, z))
            return false;
        return terrain[x][y][Math.abs(z)] == 1;
    }

    // --- SPAWN LOGIC (FIXED) ---
    public void spawnRandom(AgentFactory factory, int count) {
        boolean hasGraph = (trafficGraph != null && !trafficGraph.nodes.isEmpty());
        if (hasTerrain || hasGraph) {
            spawnOnRoads(factory, count);
        } else {
            spawnInVoid(factory, count);
        }
    }

    private void spawnInVoid(AgentFactory factory, int count) {
        int spawned = 0;
        int attempts = 0;
        int maxAttempts = count * 50;

        while (spawned < count && attempts < maxAttempts) {
            int rx = (int) (Math.random() * width);
            int ry = (int) (Math.random() * height);
            int rz = (int) (Math.random() * -depth);

            if (!isOccupied(rx, ry, rz)) {
                Agent a = factory.create(rx, ry, rz);
                population.add(a);
                registerAgent(a);
                spawned++;
            }
            attempts++;
        }
    }

    private void spawnOnRoads(AgentFactory factory, int count) {
        // 1. COLLECT VALID SPAWN POINTS
        // Use Graph Data if available (since terrain raster is gone)
        List<int[]> candidates = new ArrayList<>();

        if (trafficGraph != null && !trafficGraph.nodes.isEmpty()) {
            // A. Add Nodes (Intersections)
            for (com.evolution.core.graph.GraphNode n : trafficGraph.nodes.values()) {
                int nx = (int) n.pos.x;
                int ny = (int) n.pos.y;
                if (!isOccupied(nx, ny, 0)) {
                    candidates.add(new int[] { nx, ny, 0 });
                }

                // B. Add Edges (Road Segments) - To increase capacity
                for (com.evolution.core.graph.GraphEdge e : n.outgoing) {
                    float len = e.length;
                    int steps = (int) len;
                    // Step every 1 unit (approx 1 cell)
                    for (int i = 1; i < steps; i++) {
                        float t = (float) i / steps;
                        int ex = (int) (e.from.pos.x + (e.to.pos.x - e.from.pos.x) * t);
                        int ey = (int) (e.from.pos.y + (e.to.pos.y - e.from.pos.y) * t);

                        // Check if valid and empty
                        if (isValid(ex, ey, 0) && !isOccupied(ex, ey, 0)) {
                            // Ensure uniqueness?
                            // Using list, duplicates might occur if edges overlap or are bi-directional
                            // Bi-directional edges cover same pixels.
                            // But usually GraphEdge is directed. Bi-directional means 2 edges.
                            // If we pick a pixel on Forward edge, and spawn there, isOccupied handles the
                            // Backward edge collision.
                            candidates.add(new int[] { ex, ey, 0 });
                        }
                    }
                }
            }

            // Deduplicate candidates based on spatial hash logic implicitly via set?
            // Actually, list is fine. When we spawn, we check `isOccupied`.

        } else {
            // Fallback: Scan the floor (Z=0) for roads (if terrain exists)
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    if (isRoad(x, y, 0) && !isOccupied(x, y, 0)) {
                        candidates.add(new int[] { x, y, 0 });
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            System.out.println("Warning: No road tiles or graph nodes found for spawning!");
            return;
        }

        // 2. SHUFFLE FOR RANDOMNESS
        Collections.shuffle(candidates);

        // 3. SPAWN UP TO COUNT
        int limit = Math.min(count, candidates.size());

        for (int i = 0; i < limit; i++) {
            int[] pos = candidates.get(i);

            // Re-check occupancy (just in case factory creates multi-cell agents)
            if (!isOccupied(pos[0], pos[1], pos[2])) {
                Agent a = factory.create(pos[0], pos[1], pos[2]);
                population.add(a);
                registerAgent(a);
            }
        }

        System.out.println("Spawned " + limit + " agents on roads (Requested: " + count + ")");
    }

    // --- CORE LOGIC (Preserved) ---

    private boolean isValid(int x, int y, int z) {
        return x >= 0 && x < width && y >= 0 && y < height && Math.abs(z) < depth;
    }

    private int getHashKey(int x, int y, int z) {
        int az = Math.abs(z);
        return x + (y * width) + (az * width * height);
    }

    public void registerAgent(Agent a) {
        int key = getHashKey(a.x, a.y, a.z);
        spatialHash.computeIfAbsent(key, k -> new ArrayList<>()).add(a);
    }

    public void unregisterAgent(Agent a) {
        int key = getHashKey(a.x, a.y, a.z);
        List<Agent> cell = spatialHash.get(key);
        if (cell != null) {
            cell.remove(a);
            if (cell.isEmpty())
                spatialHash.remove(key);
        }
    }

    public void moveAgent(Agent a, int oldX, int oldY, int oldZ, int newX, int newY, int newZ) {
        int oldKey = getHashKey(oldX, oldY, oldZ);
        List<Agent> oldCell = spatialHash.get(oldKey);
        if (oldCell != null) {
            oldCell.remove(a);
            if (oldCell.isEmpty())
                spatialHash.remove(oldKey);
        }
        int newKey = getHashKey(newX, newY, newZ);
        spatialHash.computeIfAbsent(newKey, k -> new ArrayList<>()).add(a);
    }

    public boolean isOccupied(int x, int y, int z) {
        if (!isValid(x, y, z))
            return true;
        int key = getHashKey(x, y, z);
        List<Agent> list = spatialHash.get(key);
        return list != null && !list.isEmpty();
    }

    public void update() {
        tickCount++;

        // Update Graph (ACO Evaporation etc)
        if (trafficGraph != null) {
            trafficGraph.updateACO();

            // Log Stats every 100 ticks
            if (tickCount % 100 == 0) {
                int activeCars = 0;
                synchronized (population) {
                    for (Agent a : population) {
                        if (a instanceof Car && !((Car) a).remove)
                            activeCars++;
                    }
                }
                DataLogger.getInstance().log(tickCount, trafficGraph.getAverageTripDuration(), activeCars,
                        trafficGraph.getCompletedTrips());
            }
        }

        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        synchronized (population) {
            // Logic runs here
        }

        for (int i = 0; i < population.size(); i++) {
            Agent a = population.get(i);
            a.update();
            if (!a.spawnQueue.isEmpty()) {
                nextGen.addAll(a.spawnQueue);
                a.spawnQueue.clear();
            }
            if (a.remove)
                deaths.add(a);
        }

        for (Agent dead : deaths) {
            unregisterAgent(dead);
            population.remove(dead);
        }
        for (Agent born : nextGen) {
            registerAgent(born);
            population.add(born);
        }
    }

    public List<Agent> getAgentsNearby(Agent origin, float range) {
        List<Agent> neighbors = new ArrayList<>();
        double searchVolume = 8 * range * range * range;

        if (searchVolume > population.size()) {
            float rSq = range * range;
            for (Agent a : population) {
                if (a != origin) {
                    float dx = origin.x - a.x;
                    float dy = origin.y - a.y;
                    float dz = origin.z - a.z;
                    if (dx * dx + dy * dy + dz * dz <= rSq) {
                        neighbors.add(a);
                    }
                }
            }
        } else {
            int r = (int) Math.ceil(range);
            int minX = Math.max(0, origin.x - r);
            int maxX = Math.min(width - 1, origin.x + r);
            int minY = Math.max(0, origin.y - r);
            int maxY = Math.min(height - 1, origin.y + r);
            int originZ = Math.abs(origin.z);
            int minZ = Math.max(0, originZ - r);
            int maxZ = Math.min(depth - 1, originZ + r);

            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int key = getHashKey(x, y, -z);
                        List<Agent> cellContents = spatialHash.get(key);
                        if (cellContents != null) {
                            for (Agent a : cellContents) {
                                if (a != origin && a.dist(origin) <= range) {
                                    neighbors.add(a);
                                }
                            }
                        }
                    }
                }
            }
        }
        return neighbors;
    }

    public float[] getGlobalStats() {
        float sumTrait1 = 0;
        float sumTrait2 = 0;
        int count = 0;
        int bacCount = 0;
        int hostCount = 0;
        int voterCount = 0;
        int carCount = 0; // Added Car Count

        synchronized (population) {
            for (Agent a : population) {
                if (a instanceof Bacterium)
                    bacCount++;
                else if (a instanceof HostCell)
                    hostCount++;
                else if (a instanceof Voter)
                    voterCount++;
                else if (a instanceof Car) // Check for Car
                    carCount++;

                if (a.data.containsKey("virulence"))
                    sumTrait1 += (float) a.data.get("virulence");
                else if (a.data.containsKey("opinion"))
                    sumTrait1 += (float) a.data.get("opinion");

                if (a.data.containsKey("resistance"))
                    sumTrait2 += (float) a.data.get("resistance");
                else if (a.data.containsKey("health"))
                    sumTrait2 += (float) a.data.get("health");

                count++;
            }
        }
        float avg1 = (count == 0) ? 0 : sumTrait1 / count;
        float avg2 = (count == 0) ? 0 : sumTrait2 / count;

        // Return Car count in the Host slot (hack) or repurpose fields
        // Order: avg1, avg2, bac, host, voter
        // Let's use the 'host' slot for Cars if it's a Traffic world, or just sum them.
        // Better: Use the 'voter' slot for Cars if voter is 0?
        // Or simply add it to the 'total' (count) and let the UI handle the breakdown
        // logic if it was flexible.
        // But Telemetry expects fixed array.
        // Let's replace 'Host' with 'Car' if Cars exist, as they likely won't mix.
        float slot3 = (carCount > 0) ? (float) carCount : (float) hostCount;

        return new float[] { avg1, avg2, (float) bacCount, slot3, (float) voterCount };
    }

    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}