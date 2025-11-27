package com.evolution.headless;

import java.util.Map;

// --- UI & CORE ---
import com.evolution.ui.Telemetry;
import com.evolution.core.World;

// --- FACTORY ---
import com.evolution.impl.AgentSpawner;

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
        this.lock = this.world;

        // DESIGN PATTERN: Factory
        // We delegate the creation logic to the Spawner.
        // We pass 'null' for PApplet because this is headless.
        for (Map.Entry<String, Integer> entry : composition.entrySet()) {
            AgentSpawner.spawn(entry.getKey(), entry.getValue(), world, null);
        }
    }

    @Override
    public void run() {
        long frameCount = 0;
        while (running) {
            int steps = telemetry.simulationSpeed;

            synchronized (lock) {
                for (int i = 0; i < steps; i++) {
                    world.update();
                }
            }

            if (frameCount % 60 == 0) {
                report();
            }
            frameCount++;

            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
            }
        }
    }

    private void report() {
        String sizeStr = world.width + "x" + world.height + "x" + world.depth;
        float[] stats = world.getGlobalStats();
        telemetry.updateStats(simId, world.population.size(), (int) stats[2], (int) stats[3], (int) stats[4], stats[0],
                stats[1], 0, sizeStr);
    }

    public void stop() {
        running = false;
    }
}