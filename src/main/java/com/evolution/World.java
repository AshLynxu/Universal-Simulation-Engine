package com.evolution;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class World {
    public int width, height, depth;
    public List<Agent> population;

    // SPATIAL HASH: Sparse storage.
    // Key = Flattened 1D Index (x + y*w + z*w*h)
    // Value = List of agents at that coordinate
    // This allows O(1) lookup without allocating arrays for empty space.
    public Map<Integer, List<Agent>> spatialHash;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = new ArrayList<>();
        // Initialize map. No loop needed = No Lag at start.
        this.spatialHash = new HashMap<>();
    }

    // Helper: Convert 3D coord to unique 1D integer
    private int getHashKey(int x, int y, int z) {
        int az = Math.abs(z); // Handle negative Z
        return x + (y * width) + (az * width * height);
    }

    public boolean isOccupied(int x, int y, int z) {
        // O(1) Lookup
        if (x < 0 || x >= width || y < 0 || y >= height || Math.abs(z) >= depth)
            return false;
        return spatialHash.containsKey(getHashKey(x, y, z));
    }

    public void update() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        // 1. REBUILD SPATIAL HASH (O(Population))
        // We clear the map structure. This is much faster than iterating a huge 3D
        // array.
        spatialHash.clear();

        for (Agent a : population) {
            if (!a.remove) {
                // Bounds check
                if (a.x >= 0 && a.x < width && a.y >= 0 && a.y < height && Math.abs(a.z) < depth) {
                    int key = getHashKey(a.x, a.y, a.z);
                    // Create list if needed, then add agent
                    spatialHash.computeIfAbsent(key, k -> new ArrayList<>()).add(a);
                }
            }
        }

        // 2. RUN LOGIC (O(N))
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

        // 3. CLEANUP
        population.removeAll(deaths);
        population.addAll(nextGen);
    }

    // --- SPATIAL LOOKUP (Updated for Hash) ---
    public List<Agent> getAgentsNearby(Agent origin, float range) {
        List<Agent> neighbors = new ArrayList<>();
        int r = (int) Math.ceil(range);

        // Clamp search bounds
        int minX = Math.max(0, origin.x - r);
        int maxX = Math.min(width - 1, origin.x + r);
        int minY = Math.max(0, origin.y - r);
        int maxY = Math.min(height - 1, origin.y + r);
        int originZ = Math.abs(origin.z);
        int minZ = Math.max(0, originZ - r);
        int maxZ = Math.min(depth - 1, originZ + r);

        // Loop through the cubic area around the agent
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    int key = getHashKey(x, y, -z); // Note: world uses negative Z for coords

                    // O(1) Check if this cell has anyone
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
        return neighbors;
    }

    public float[] getGlobalStats() {
        float sumTrait1 = 0;
        float sumTrait2 = 0;
        int count = 0;
        int bacCount = 0;
        int hostCount = 0;
        int voterCount = 0;

        for (Agent a : population) {
            if (a instanceof Bacterium)
                bacCount++;
            else if (a instanceof HostCell)
                hostCount++;
            else if (a instanceof Voter)
                voterCount++;

            if (a.data.containsKey("virulence"))
                sumTrait1 += (float) a.data.get("virulence");
            else if (a.data.containsKey("opinion"))
                sumTrait1 += (float) a.data.get("opinion");

            if (a.data.containsKey("health"))
                sumTrait2 += (float) a.data.get("health");
            else if (a.data.containsKey("resistance"))
                sumTrait2 += (float) a.data.get("resistance");

            count++;
        }

        float avg1 = (count == 0) ? 0 : sumTrait1 / count;
        float avg2 = (count == 0) ? 0 : sumTrait2 / count;

        return new float[] { avg1, avg2, (float) bacCount, (float) hostCount, (float) voterCount };
    }

    public void spawnRandom(AgentFactory factory, int count) {
        int spawned = 0;
        int attempts = 0;
        while (spawned < count && attempts < 2000) {
            int rx = (int) (Math.random() * width);
            int ry = (int) (Math.random() * height);
            int rz = (int) (Math.random() * -depth);

            if (!isOccupied(rx, ry, rz)) {
                Agent a = factory.create(rx, ry, rz);
                population.add(a);
                // Immediately add to hash so next spawn checks see it
                int key = getHashKey(rx, ry, rz);
                spatialHash.computeIfAbsent(key, k -> new ArrayList<>()).add(a);
                spawned++;
            }
            attempts++;
        }
    }

    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}