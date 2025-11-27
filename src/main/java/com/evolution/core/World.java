package com.evolution.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;

public class World {
    public int width, height, depth;
    public List<Agent> population;

    // Global Clock for Time Slicing
    public long tickCount = 0;

    // SPATIAL HASH
    public Map<Integer, List<Agent>> spatialHash;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = new ArrayList<>();
        this.spatialHash = new HashMap<>();
    }

    private int getHashKey(int x, int y, int z) {
        int az = Math.abs(z);
        return x + (y * width) + (az * width * height);
    }

    public boolean isOccupied(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || Math.abs(z) >= depth)
            return false;

        // Fast Check: Does key exist and is list non-empty?
        int key = getHashKey(x, y, z);
        List<Agent> list = spatialHash.get(key);
        return list != null && !list.isEmpty();
    }

    public void update() {
        tickCount++;
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        // 1. REBUILD SPATIAL HASH (GC OPTIMIZED)
        // Instead of throwing away the map (clear()), we reuse the lists inside.
        // This drastically reduces "Garbage Collection" stutter.
        for (List<Agent> bucket : spatialHash.values()) {
            bucket.clear();
        }

        for (Agent a : population) {
            if (!a.remove) {
                if (a.x >= 0 && a.x < width && a.y >= 0 && a.y < height && Math.abs(a.z) < depth) {
                    int key = getHashKey(a.x, a.y, a.z);
                    // computeIfAbsent only creates a NEW ArrayList if the key is missing
                    spatialHash.computeIfAbsent(key, k -> new ArrayList<>()).add(a);
                }
            }
        }

        // Periodic Cleanup: Every 100 ticks, remove empty buckets to keep Map small
        if (tickCount % 100 == 0) {
            spatialHash.values().removeIf(List::isEmpty);
        }

        // 2. RUN LOGIC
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

    // --- HYBRID SPATIAL LOOKUP ---
    // Automatically chooses the fastest method
    public List<Agent> getAgentsNearby(Agent origin, float range) {
        List<Agent> neighbors = new ArrayList<>();

        // HEURISTIC: Volume vs Population
        // Volume of a cube search = (2r)^3
        // If the number of grid cells to check is larger than the total population,
        // it is faster to just scan the population list directly (Linear Scan).
        // Range 8.0 -> 16^3 = 4096 cells. If pop < 4000, Linear is faster.
        double searchVolume = 8 * range * range * range;

        if (searchVolume > population.size()) {
            // METHOD A: Linear Scan (Fast for large ranges / sparse worlds)
            float rSq = range * range;
            for (Agent a : population) {
                if (a != origin) {
                    // Manual distSq check to avoid sqrt cost
                    float dx = origin.x - a.x;
                    float dy = origin.y - a.y;
                    float dz = origin.z - a.z;
                    if (dx * dx + dy * dy + dz * dz <= rSq) {
                        neighbors.add(a);
                    }
                }
            }
        } else {
            // METHOD B: Grid Scan (Fast for small ranges / dense worlds)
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

            if (a.data.containsKey("resistance"))
                sumTrait2 += (float) a.data.get("resistance");
            else if (a.data.containsKey("health"))
                sumTrait2 += (float) a.data.get("health");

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