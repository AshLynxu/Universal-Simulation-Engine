package com.evolution;

public class HeadlessSimulation implements Runnable {

    String simId;
    public World world; // Logic is now here
    Telemetry telemetry;
    boolean running = true;

    // Lock is now the world object itself
    public Object lock;

    public HeadlessSimulation(String id, Telemetry t, int w, int h, int d) {
        this.simId = id;
        this.telemetry = t;
        this.world = new World(w, h, d);
        this.lock = this.world; // Sync on the world data container

        // Clean Spawning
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
        telemetry.updateStats(simId, world.population.size(), 1.0f, 1.0f, 0, sizeStr);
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