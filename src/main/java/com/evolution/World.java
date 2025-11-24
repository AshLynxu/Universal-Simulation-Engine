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