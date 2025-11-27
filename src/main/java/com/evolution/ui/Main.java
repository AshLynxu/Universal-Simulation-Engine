package com.evolution.ui;

import processing.core.PApplet;
import processing.event.MouseEvent;
import processing.opengl.PJOGL;

import com.evolution.core.Agent;
import com.evolution.core.SimSettings;
import com.evolution.core.World;
import com.evolution.headless.HeadlessSimulation;
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;
import com.evolution.impl.traffic.Car;

public class Main extends PApplet {

    public static Main instance;
    String simId = "Visual-Sim-1";
    World localWorld;
    HeadlessSimulation watchedSim = null;
    static Telemetry telemetryWindow;
    Agent selectedAgent = null;
    boolean checkSelection = false;

    // Benchmarking
    boolean useBatchRendering = true;
    double lastDrawTimeMs = 0;
    double lastLogicTimeMs = 0;

    float rotX = -0.5f, rotY = 0.5f, zoom = 0.5f;
    long lastTime = 0;
    double accumulator = 0;
    final double NS_PER_TICK = 1_000_000_000.0 / 64.0;

    public static void main(String[] args) {
        telemetryWindow = new Telemetry();
    }

    @Override
    public void settings() {
        size(800, 600, P3D);
    }

    @Override
    public void setup() {
        instance = this;
        surface.setLocation(760, 50);

        if (telemetryWindow == null)
            telemetryWindow = new Telemetry();

        frameRate(2000);
        PJOGL pgl = (PJOGL) beginPGL();
        pgl.gl.setSwapInterval(0);
        endPGL();

        lastTime = System.nanoTime();
        localWorld = new World(SimSettings.worldWidth, SimSettings.worldHeight, SimSettings.worldDepth);
        spawnLocalAgents();
    }

    private void spawnLocalAgents() {
        // Clear any default agents
        localWorld.population.clear();
        localWorld.spatialHash.clear();

        System.out.println("Spawning Traffic Simulation...");

        // Spawn 400 Cars
        // We align them to a grid (roads) so they don't start inside each other
        int carCount = 10000;

        localWorld.spawnRandom((x, y, z) -> {
            // SNAP TO ROAD GRID:
            // Only place cars on coordinates divisible by 2 to create "lanes"
            // This helps them align initially
            int roadX = (x / 2) * 2;
            int roadY = (y / 2) * 2;

            // Force Z to 0 (Ground level)
            return new Car(this, localWorld, roadX, roadY, 0);
        }, carCount);
    }

    public void viewLocal() {
        this.watchedSim = null;
        surface.setVisible(true);
        loop();
    }

    public void viewRemote(HeadlessSimulation sim) {
        this.watchedSim = sim;
        surface.setVisible(true);
        loop();
    }

    public void hideWindow() {
        noLoop();
        surface.setVisible(false);
    }

    @Override
    public void draw() {
        background(30, 30, 35);
        int speed = (telemetryWindow != null) ? telemetryWindow.simulationSpeed : 1;

        World activeWorld = (watchedSim != null) ? watchedSim.world : localWorld;
        Object lock = (watchedSim != null) ? watchedSim.world : localWorld;

        long now = System.nanoTime();
        float dt = (float) ((now - lastTime) / 1_000_000_000.0);

        // --- CALCULATION (CPU) ---
        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;
            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * speed;

            long logicStart = System.nanoTime();
            synchronized (localWorld) {
                while (accumulator >= NS_PER_TICK) {
                    localWorld.update();
                    accumulator -= NS_PER_TICK;
                }
            }
            long logicEnd = System.nanoTime();
            lastLogicTimeMs = lastLogicTimeMs * 0.9 + ((logicEnd - logicStart) / 1_000_000.0) * 0.1;

            if (frameCount % 10 == 0 && telemetryWindow != null)
                reportTelemetry(localWorld, simId);
        } else {
            lastTime = now;
            lastLogicTimeMs = 0;
        }

        // --- RENDER (GPU) ---
        drawScene(activeWorld, lock, dt);
    }

    private void drawScene(World world, Object lockObj, float dt) {
        if (selectedAgent != null && selectedAgent.remove)
            selectedAgent = null;

        pushMatrix();
        lights();

        int cellSize = SimSettings.CELL_SIZE;
        float pixelW = world.width * cellSize;
        float pixelH = world.height * cellSize;
        float pixelD = world.depth * cellSize;

        translate(width / 2, height / 2, -pixelD / 2);
        scale(zoom);
        rotateX(rotX);
        rotateY(rotY);

        if (selectedAgent != null) {
            translate(-selectedAgent.visualPos.x, -selectedAgent.visualPos.y, -selectedAgent.visualPos.z);
        } else {
            translate(-pixelW / 2, -pixelH / 2, pixelD / 2);
        }

        pushMatrix();
        translate(pixelW / 2, pixelH / 2, -pixelD / 2);
        noFill();
        stroke(100);
        box(pixelW, pixelH, pixelD);
        popMatrix();

        long renderStart = System.nanoTime();
        noStroke();

        synchronized (lockObj) {
            if (world.population != null) {
                if (useBatchRendering) {
                    beginShape(QUADS);
                    for (Agent a : world.population) {
                        a.updateVisuals(dt);
                        a.drawBatch(this);
                        handleSelection(a);
                    }
                    endShape();
                } else {
                    for (Agent a : world.population) {
                        a.updateVisuals(dt);
                        a.drawLegacy(this);
                        handleSelection(a);
                    }
                }
                if (selectedAgent != null) {
                    pushMatrix();
                    translate(selectedAgent.visualPos.x, selectedAgent.visualPos.y, selectedAgent.visualPos.z);
                    noFill();
                    stroke(255, 255, 0);
                    strokeWeight(2);
                    box(cellSize * 1.8f);
                    strokeWeight(1);
                    popMatrix();
                }
            }
        }
        long renderEnd = System.nanoTime();
        lastDrawTimeMs = lastDrawTimeMs * 0.9 + ((renderEnd - renderStart) / 1_000_000.0) * 0.1;

        popMatrix();

        if (checkSelection && selectedAgent != null)
            selectedAgent = null;
        checkSelection = false;

        // --- HUD via REUSABLE COMPONENT ---
        HudOverlay.draw(this, frameRate, lastDrawTimeMs, lastLogicTimeMs, useBatchRendering);
    }

    private void handleSelection(Agent a) {
        if (checkSelection) {
            float sx = screenX(a.visualPos.x, a.visualPos.y, a.visualPos.z);
            float sy = screenY(a.visualPos.x, a.visualPos.y, a.visualPos.z);
            if (dist(mouseX, mouseY, sx, sy) < 30) {
                selectedAgent = a;
                checkSelection = false;
            }
        }
    }

    @Override
    public void keyPressed() {
        if (key == 'b' || key == 'B')
            useBatchRendering = !useBatchRendering;
    }

    void reportTelemetry(World w, String id) {
        String sizeStr = w.width + "x" + w.height + "x" + w.depth;
        float[] stats = w.getGlobalStats();
        telemetryWindow.updateStats(id, w.population.size(), (int) stats[2], (int) stats[3], (int) stats[4], stats[0],
                stats[1], frameRate, sizeStr);
    }

    public void mouseDragged() {
        rotY += (mouseX - pmouseX) * 0.01f;
        rotX -= (mouseY - pmouseY) * 0.01f;
    }

    public void mouseWheel(MouseEvent event) {
        zoom -= event.getCount() * 0.05f;
        zoom = constrain(zoom, 0.1f, 5.0f);
    }

    public void mouseClicked(MouseEvent event) {
        if (event.getCount() == 2)
            checkSelection = true;
    }
}