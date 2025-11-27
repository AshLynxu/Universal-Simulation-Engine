package com.evolution.headless;

// --- UI & CORE ---
import com.evolution.ui.Telemetry;
import com.evolution.core.World;

// --- AGENTS ---
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;

public class HeadlessSimulation implements Runnable {

    String simId;
    public World world;
    Telemetry telemetry;
    boolean running = true;
    public Object lock;

    public HeadlessSimulation(String id, Telemetry t, int w, int h, int d) {
        this.simId = id;
        this.telemetry = t;
        this.world = new World(w, h, d);
        this.lock = this.world;

        world.spawnRandom((x, y, z) -> new Bacterium(null, world, x, y, z), 40);
        world.spawnRandom((x, y, z) -> new HostCell(null, world, x, y, z), 5);
    }

    @Override
    public void run() {
        long frameCount = 0;
        while (running) {
            int steps = telemetry.simulationSpeed;
            synchronized (lock) {
                for (int i = 0; i < steps; i++)
                    world.update();
            }
            if (frameCount % 60 == 0)
                report();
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
        // Passing unpacked stats: [AvgVar1, AvgVar2, CountBac, CountHost, CountVoter]
        // Order: id, total, bac, host, voter, avg1, avg2, fps, size
        telemetry.updateStats(simId, world.population.size(), (int) stats[2], (int) stats[3], (int) stats[4], stats[0],
                stats[1], 0, sizeStr);
    }

    public void stop() {
        running = false;
    }

    public int getWidth() {
        return world.width;
    }

    public int getHeight() {
        return world.height;
    }

    public int getDepth() {
        return world.depth;
    }
}