package com.evolution.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Required for instanceof checks in getGlobalStats
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;

public class World {
    public int width, height, depth;

    // We use a synchronized list because we might add/remove during threaded
    // operations
    public List<Agent> population;

    // Global Clock
    public long tickCount = 0;

    // OPTIMIZED SPATIAL HASH
    // Mapping: HashKey (Int) -> List of Agents in that cell
    public Map<Integer, List<Agent>> spatialHash;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = Collections.synchronizedList(new ArrayList<>());

        // Use ConcurrentHashMap if we ever go multi-threaded in the future,
        // but HashMap is faster for single-thread logic logic.
        this.spatialHash = new HashMap<>();
    }

    // --- HASHING LOGIC ---
    private int getHashKey(int x, int y, int z) {
        // Simple flattened index
        int az = Math.abs(z);
        return x + (y * width) + (az * width * height);
    }

    // --- OPTIMIZATION: INCREMENTAL UPDATES ---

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
                spatialHash.remove(key); // Cleanup empty buckets
        }
    }

    public void moveAgent(Agent a, int oldX, int oldY, int oldZ, int newX, int newY, int newZ) {
        // 1. Remove from old bucket
        int oldKey = getHashKey(oldX, oldY, oldZ);
        List<Agent> oldCell = spatialHash.get(oldKey);
        if (oldCell != null) {
            oldCell.remove(a);
            if (oldCell.isEmpty())
                spatialHash.remove(oldKey);
        }

        // 2. Add to new bucket
        int newKey = getHashKey(newX, newY, newZ);
        spatialHash.computeIfAbsent(newKey, k -> new ArrayList<>()).add(a);
    }

    // --- QUERY LOGIC ---

    public boolean isOccupied(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || Math.abs(z) >= depth)
            return true; // Walls are occupied

        int key = getHashKey(x, y, z);
        List<Agent> list = spatialHash.get(key);

        // If list exists and has anything in it, it's occupied
        return list != null && !list.isEmpty();
    }

    public void update() {
        tickCount++;
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        // 1. RANDOMIZE UPDATE ORDER
        // This prevents "Left-to-Right" bias in movement, especially for traffic
        // (Collections.shuffle is O(N), acceptable for <5000 agents)
        // We synchronize because the UI thread might be trying to draw
        synchronized (population) {
            // Optional: Collections.shuffle(population);
            // Commented out for raw performance, enable if bias becomes visible
        }

        // 2. RUN LOGIC
        // We iterate by index to avoid ConcurrentModificationException if we modify the
        // list
        // (Though we use spawnQueue/remove flags to handle that safely)
        for (int i = 0; i < population.size(); i++) {
            Agent a = population.get(i);

            // Logic runs.
            // If agent calls move(), it triggers moveAgent() above.
            // If agent spawns, it adds to spawnQueue.
            a.update();

            if (!a.spawnQueue.isEmpty()) {
                nextGen.addAll(a.spawnQueue);
                a.spawnQueue.clear();
            }
            if (a.remove)
                deaths.add(a);
        }

        // 3. PROCESS DEATHS (Cleanup Hash)
        for (Agent dead : deaths) {
            unregisterAgent(dead);
            population.remove(dead);
        }

        // 4. PROCESS BIRTHS (Register Hash)
        for (Agent born : nextGen) {
            registerAgent(born);
            population.add(born);
        }
    }

    // --- LOOKUP UTILS ---

    public List<Agent> getAgentsNearby(Agent origin, float range) {
        List<Agent> neighbors = new ArrayList<>();

        // Optimization: Linear Scan is faster for sparse populations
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
            // Grid Scan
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

        // Synchronize to avoid reading while array is being shuffled/modified
        synchronized (population) {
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
        }

        float avg1 = (count == 0) ? 0 : sumTrait1 / count;
        float avg2 = (count == 0) ? 0 : sumTrait2 / count;

        return new float[] { avg1, avg2, (float) bacCount, (float) hostCount, (float) voterCount };
    }

    public void spawnRandom(AgentFactory factory, int count) {
        int spawned = 0;
        int attempts = 0;
        while (spawned < count && attempts < count * 10) {
            int rx = (int) (Math.random() * width);
            int ry = (int) (Math.random() * height);
            int rz = (int) (Math.random() * -depth);

            if (!isOccupied(rx, ry, rz)) {
                Agent a = factory.create(rx, ry, rz);
                population.add(a);
                registerAgent(a); // IMPORTANT: Register immediately
                spawned++;
            }
            attempts++;
        }
    }

    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}