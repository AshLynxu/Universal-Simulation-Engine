package com.evolution;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class World {
    public int width, height, depth;

    // The Data - We lock on 'this' object for thread safety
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

    public void unregisterPosition(int x, int y, int z) {
        occupied.remove(posKey(x, y, z));
    }

    private String posKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    // Centralized Physics Step
    public void update() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();

        // We rebuild the occupancy map every frame if agents move,
        // OR we let agents update it. Rebuilding is safer for consistency.
        occupied.clear();
        for (Agent a : population) {
            if (!a.dead)
                registerPosition(a.x, a.y, a.z);
        }

        // Update Agents
        // We iterate a copy or index to avoid concurrent mod exceptions if logic is
        // complex
        for (int i = 0; i < population.size(); i++) {
            Agent a = population.get(i);
            a.update(population);

            if (!a.offspring.isEmpty()) {
                nextGen.addAll(a.offspring);
                a.offspring.clear();
            }
            if (a.dead)
                deaths.add(a);
        }

        population.removeAll(deaths);
        population.addAll(nextGen);
    }

    // Safe Spawning Logic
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

    // Functional Interface for spawning
    public interface AgentFactory {
        Agent create(int x, int y, int z);
    }
}