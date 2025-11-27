package com.evolution.headless;

import java.util.Map;

// --- UI & CORE ---
import com.evolution.ui.Telemetry;
import com.evolution.core.World;

// --- AGENTS ---
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;
import com.evolution.impl.traffic.Car;

public class HeadlessSimulation implements Runnable {

    String simId;
    public World world;
    Telemetry telemetry;
    boolean running = true;
    public Object lock;

    public HeadlessSimulation(String id, Telemetry t, int w, int h, int d, Map<String, Integer> composition) {
        this.simId = id;
        this.telemetry = t;
        this.world = new World(w, h, d);
        this.lock = this.world; // Simple lock on the world object itself

        // Spawn Agents based on the passed Recipe
        for (Map.Entry<String, Integer> entry : composition.entrySet()) {
            String type = entry.getKey();
            int count = entry.getValue();

            switch (type) {
                case "Bacterium":
                    world.spawnRandom((x, y, z) -> new Bacterium(null, world, x, y, z), count);
                    break;
                case "Host Cell":
                    world.spawnRandom((x, y, z) -> new HostCell(null, world, x, y, z), count);
                    break;
                case "Voter":
                    world.spawnRandom((x, y, z) -> new Voter(null, world, x, y, z), count);
                    break;
                case "Car":
                    // Traffic grid alignment
                    world.spawnRandom((x, y, z) -> {
                        int rx = (x / 2) * 2;
                        int ry = (y / 2) * 2;
                        return new Car(null, world, rx, ry, 0);
                    }, count);
                    break;
            }
        }
    }

    @Override
    public void run() {
        long frameCount = 0;
        while (running) {
            int steps = telemetry.simulationSpeed;

            // Logic Update
            synchronized (lock) {
                for (int i = 0; i < steps; i++) {
                    world.update();
                }
            }

            // Reporting (Reduced frequency to save overhead)
            if (frameCount % 60 == 0) {
                report();
            }
            frameCount++;

            // Small sleep to prevent 100% CPU core usage if steps is low
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
            }
        }
    }

    private void report() {
        String sizeStr = world.width + "x" + world.height + "x" + world.depth;
        float[] stats = world.getGlobalStats();
        // Passing unpacked stats: [AvgVar1, AvgVar2, CountBac, CountHost, CountVoter]
        // Order: id, total, bac, host, voter, avg1, avg2, fps, size
        telemetry.updateStats(simId, world.population.size(), (int) stats[2], (int) stats[3], (int) stats[4], stats[0],
                stats[1], 0, sizeStr);
    }

    public void stop() {
        running = false;
    }
}