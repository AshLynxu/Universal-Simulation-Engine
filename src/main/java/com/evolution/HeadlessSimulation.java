package com.evolution;

import java.util.ArrayList;
import java.util.List;

public class HeadlessSimulation implements Runnable {

    String simId;
    List<Agent> population;
    Telemetry telemetry;
    boolean running = true;

    int width, height, depth;

    public HeadlessSimulation(String id, Telemetry t, int w, int h, int d) {
        this.simId = id;
        this.telemetry = t;
        this.width = w;
        this.height = h;
        this.depth = d;

        this.population = new ArrayList<>();

        // Spawn based on custom world size
        for (int i = 0; i < 40; i++) {
            population.add(new Bacterium(null, (float) (Math.random() * w), (float) (Math.random() * h),
                    (float) (Math.random() * -d), w, h, d));
        }
        for (int i = 0; i < 5; i++) {
            population.add(new HostCell(null, (float) (Math.random() * w), (float) (Math.random() * h),
                    (float) (Math.random() * -d), w, h, d));
        }
    }

    @Override
    public void run() {
        long frameCount = 0;
        while (running) {
            int steps = telemetry.simulationSpeed;
            for (int i = 0; i < steps; i++)
                physicsStep();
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
        List<Agent> snapshot = new ArrayList<>(population); // Copy for thread safety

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
        float totalSpeed = 0;
        float totalSize = 0;
        for (Agent a : population) {
            totalSpeed += a.getSpeed();
            totalSize += a.getSize();
        }
        float avgSpeed = population.isEmpty() ? 0 : totalSpeed / population.size();
        float avgSize = population.isEmpty() ? 0 : totalSize / population.size();
        String sizeStr = width + "x" + height + "x" + depth;
        telemetry.updateStats(simId, population.size(), avgSpeed, avgSize, 0, sizeStr);
    }

    public void stop() {
        running = false;
    }
}