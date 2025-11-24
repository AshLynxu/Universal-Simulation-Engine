package com.evolution;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class World {
    public int width, height, depth;
    public List<Agent> population;
    public Set<String> occupied;

    public World(int w, int h, int d) {
        this.width = w;
        this.height = h;
        this.depth = d;
        this.population = new ArrayList<>();
        this.occupied = new HashSet<>();
    }

    public boolean isOccupied(int x, int y, int z) {
        return occupied.contains(posKey(x, y, z));
    }

    public void registerPosition(int x, int y, int z) {
        occupied.add(posKey(x, y, z));
    }

    private String posKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    public void update() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        // 1. Rebuild Occupancy Map
        occupied.clear();
        for (Agent a : population) {
            if (!a.remove)
                registerPosition(a.x, a.y, a.z);
        }

        // 2. Run Logic
        for (int i = 0; i < population.size(); i++) {
            Agent a = population.get(i);
            a.update(); // Runs behaviors

            if (!a.spawnQueue.isEmpty()) {
                nextGen.addAll(a.spawnQueue);
                a.spawnQueue.clear();
            }
            if (a.remove)
                deaths.add(a);
        }

        // 3. Cleanup
        population.removeAll(deaths);
        population.addAll(nextGen);
    }

    // --- NEW: Enhanced Statistics ---
    // Returns: [AvgVar1, AvgVar2, CountBac, CountHost, CountVoter]
    public float[] getGlobalStats() {
        float sumTrait1 = 0;
        float sumTrait2 = 0;
        int count = 0;

        // Counters for types
        int bacCount = 0;
        int hostCount = 0;
        int voterCount = 0;

        for (Agent a : population) {
            // 1. Count Types
            if (a instanceof Bacterium)
                bacCount++;
            else if (a instanceof HostCell)
                hostCount++;
            else if (a instanceof Voter)
                voterCount++;

            // 2. Sum Traits
            if (a.data.containsKey("virulence")) {
                sumTrait1 += (float) a.data.get("virulence");
            } else if (a.data.containsKey("opinion")) {
                sumTrait1 += (float) a.data.get("opinion");
            }

            if (a.data.containsKey("health")) {
                sumTrait2 += (float) a.data.get("health");
            } else if (a.data.containsKey("resistance")) {
                sumTrait2 += (float) a.data.get("resistance");
            }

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
                registerPosition(rx, ry, rz);
                spawned++;
            }
            attempts++;
        }
    }

    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}