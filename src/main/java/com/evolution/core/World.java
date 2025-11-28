package com.evolution.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;

public class World {
    public int width, height, depth;
    public List<Agent> population;
    public long tickCount = 0;
    public Map<Integer, List<Agent>> spatialHash;

    // 0 = Empty, 1 = Road/Walkable, 2 = Wall/Building
    public byte[][][] terrain;
    public boolean hasTerrain = false;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = Collections.synchronizedList(new ArrayList<>());
        this.spatialHash = new HashMap<>();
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
        if (hasTerrain) {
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
        // 1. COLLECT ALL VALID ROAD TILES
        List<int[]> candidates = new ArrayList<>();

        // Scan the floor (Z=0) for roads
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (isRoad(x, y, 0) && !isOccupied(x, y, 0)) {
                    candidates.add(new int[] { x, y, 0 });
                }
            }
        }

        if (candidates.isEmpty()) {
            System.out.println("Warning: No road tiles found for spawning!");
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

    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}