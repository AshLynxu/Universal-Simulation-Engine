package com.evolution;

import java.util.ArrayList;
import java.util.List;

public class HeadlessSimulation implements Runnable {

    String simId;
    List<Agent> population;
    Telemetry telemetry;
    boolean running = true;
    public final Object lock = new Object();

    int width, height, depth; // In Grid Cells

    public HeadlessSimulation(String id, Telemetry t, int w, int h, int d) {
        this.simId = id;
        this.telemetry = t;
        this.width = w;
        this.height = h;
        this.depth = d;

        this.population = new ArrayList<>();

        // Spawn randomly in Grid
        for (int i = 0; i < 40; i++) {
            int rx = (int) (Math.random() * w);
            int ry = (int) (Math.random() * h);
            int rz = (int) (Math.random() * -d);
            population.add(new Bacterium(null, rx, ry, rz, w, h, d));
        }
        for (int i = 0; i < 5; i++) {
            int rx = (int) (Math.random() * w);
            int ry = (int) (Math.random() * h);
            int rz = (int) (Math.random() * -d);
            population.add(new HostCell(null, rx, ry, rz, w, h, d));
        }
    }

    @Override
    public void run() {
        long frameCount = 0;
        while (running) {
            int steps = telemetry.simulationSpeed;
            synchronized (lock) {
                for (int i = 0; i < steps; i++)
                    physicsStep();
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

    private void physicsStep() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();
        List<Agent> snapshot = new ArrayList<>(population);

        for (Agent a : snapshot) {
            if (a.dead)
                continue;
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

    private void report() {
        // Just report count for now
        float avgSpeed = 1.0f; // Discrete speed is constant
        float avgSize = 1.0f;
        String sizeStr = width + "x" + height + "x" + depth;
        telemetry.updateStats(simId, population.size(), avgSpeed, avgSize, 0, sizeStr);
    }

    public void stop() {
        running = false;
    }

    public List<Agent> getPopulation() {
        return population;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getDepth() {
        return depth;
    }
}