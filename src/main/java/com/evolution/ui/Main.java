package com.evolution.ui;

import processing.core.PApplet;
import processing.event.MouseEvent;
import processing.opengl.PJOGL;

import com.evolution.core.SimSettings;
import com.evolution.core.World;
import com.evolution.core.Agent;
import com.evolution.headless.HeadlessSimulation;
import com.evolution.impl.AgentSpawner;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class Main extends PApplet {

    public static Main instance;
    String simId = "Visual-Sim-1";

    // THE WORLD & LOCK
    public final Object worldLock = new Object();
    public volatile World localWorld;

    // --- MAP CACHING ---
    private static String cachedMapPath = "";
    private static byte[][][] cachedTerrain = null;
    private static int cachedW = 0, cachedH = 0;

    // --- LOADING STATE ---
    private volatile boolean isLoading = false;
    private volatile float loadingProgress = 0.0f;
    private volatile String loadingMessage = "";

    HeadlessSimulation watchedSim = null;
    static Telemetry telemetryWindow;
    Agent selectedAgent = null;
    boolean checkSelection = false;

    boolean useBatchRendering = true;
    double lastDrawTimeMs = 0;
    double lastLogicTimeMs = 0;

    // --- CAMERA ---
    float rotX = -0.5f, rotY = 0.5f;
    float zoom = 0.5f;
    float panX = 0, panY = 0;

    long lastTime = 0;
    double accumulator = 0;
    final double NS_PER_TICK = 1_000_000_000.0 / 64.0;

    // --- STATIC CONFIG ---
    public static int INIT_W = 40, INIT_H = 30, INIT_D = 40;
    public static Map<String, Integer> INIT_COMPOSITION = new HashMap<>();
    public static String INIT_MAP_PATH = null;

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
        surface.setResizable(true);

        if (telemetryWindow == null)
            telemetryWindow = new Telemetry();

        frameRate(2000);
        PJOGL pgl = (PJOGL) beginPGL();
        pgl.gl.setSwapInterval(0);
        endPGL();

        // 1. Placeholder
        localWorld = new World(INIT_W, INIT_H, INIT_D);
        lastTime = System.nanoTime();

        // 2. Trigger async load
        reloadSimulation(INIT_W, INIT_H, INIT_D, INIT_COMPOSITION, INIT_MAP_PATH);
    }

    public void reloadSimulation(int w, int h, int d, Map<String, Integer> composition, String mapPath) {
        // Start Loading State
        isLoading = true;
        loadingProgress = 0.0f;
        loadingMessage = "Initializing...";

        new Thread(() -> {
            int finalW = w;
            int finalH = h;
            boolean mapIsCached = false;

            // 0. CHECK CACHE
            if (mapPath != null && mapPath.equals(cachedMapPath) && cachedTerrain != null) {
                loadingMessage = "Restoring Cache...";
                loadingProgress = 0.5f;
                finalW = cachedW;
                finalH = cachedH;
                mapIsCached = true;
                try {
                    Thread.sleep(200);
                } catch (Exception e) {
                } // Tiny visual pause
            }
            // 1. DYNAMIC RESIZE
            else if (mapPath != null && new File(mapPath).exists()) {
                // Pass a lambda to update progress UI
                int[] dims = com.evolution.io.OsmLoader.scanDimensions(mapPath, 4.0f, (msg, pct) -> {
                    loadingMessage = msg;
                    loadingProgress = pct * 0.2f; // Scanning is first 20%
                });

                if (dims != null) {
                    finalW = dims[0];
                    finalH = dims[1];
                    panX = 0;
                    panY = 0;
                    zoom = Math.max(0.005f, 50.0f / Math.max(finalW, finalH));
                }
            }

            // 2. BUILD WORLD
            World tempWorld = new World(finalW, finalH, d);
            tempWorld.tickCount = 0;

            if (mapIsCached) {
                tempWorld.terrain = cachedTerrain;
                tempWorld.hasTerrain = true;
                loadingProgress = 0.8f;
            } else if (mapPath != null && new File(mapPath).exists()) {
                // Pass lambda again, scaling progress from 20% to 90%
                com.evolution.io.OsmLoader.load(this, tempWorld, mapPath, (msg, pct) -> {
                    loadingMessage = msg;
                    loadingProgress = 0.2f + (pct * 0.7f);
                });

                cachedMapPath = mapPath;
                cachedTerrain = tempWorld.terrain;
                cachedW = finalW;
                cachedH = finalH;
            }

            // 3. SPAWN
            loadingMessage = "Spawning Agents...";
            loadingProgress = 0.95f;
            for (Map.Entry<String, Integer> entry : composition.entrySet()) {
                AgentSpawner.spawn(entry.getKey(), entry.getValue(), tempWorld, this);
            }

            // 4. SWAP
            synchronized (worldLock) {
                SimSettings.worldWidth = finalW;
                SimSettings.worldHeight = finalH;
                SimSettings.worldDepth = d;
                localWorld = tempWorld;
            }

            // Finish
            isLoading = false;

        }).start();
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

        // --- 1. HANDLE LOADING SCREEN ---
        if (isLoading) {
            drawLoadingScreen();
            return; // Skip normal drawing
        }

        int speed = (telemetryWindow != null) ? telemetryWindow.simulationSpeed : 1;
        World activeWorld = (watchedSim != null) ? watchedSim.world : localWorld;
        if (activeWorld == null)
            return;

        Object lock = (watchedSim != null) ? watchedSim.world : worldLock;
        long now = System.nanoTime();
        float dt = (float) ((now - lastTime) / 1_000_000_000.0);

        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;
            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * speed;

            long batchLogicStart = 0;
            boolean logicRan = false;

            synchronized (worldLock) {
                while (accumulator >= NS_PER_TICK) {
                    if (localWorld != null) {
                        if (!logicRan)
                            batchLogicStart = System.nanoTime(); // Start timer on first update
                        localWorld.update();
                        logicRan = true;
                    }
                    accumulator -= NS_PER_TICK;
                }
            }

            // FIX: Only update logic stats if logic actually ran
            if (logicRan) {
                long logicEnd = System.nanoTime();
                double frameLogicMs = (logicEnd - batchLogicStart) / 1_000_000.0;
                // Weighted average for smoothing
                lastLogicTimeMs = lastLogicTimeMs * 0.9 + frameLogicMs * 0.1;
            }

            if (frameCount % 10 == 0 && telemetryWindow != null && localWorld != null)
                reportTelemetry(localWorld, simId);
        } else {
            lastTime = now;
        }

        drawScene(activeWorld, lock, dt);
    }

    private void drawLoadingScreen() {
        hint(DISABLE_DEPTH_TEST);

        fill(20, 20, 25, 200);
        rect(0, 0, width, height);

        float boxW = 400;
        float boxH = 100;
        float bx = width / 2 - boxW / 2;
        float by = height / 2 - boxH / 2;

        fill(50);
        rect(bx, by + 40, boxW, 20, 10);

        fill(0, 200, 100);
        float fillW = boxW * constrain(loadingProgress, 0, 1);
        rect(bx, by + 40, fillW, 20, 10);

        fill(255);
        textAlign(CENTER, CENTER);
        textSize(20);
        text(loadingMessage, width / 2, by + 10);
        textSize(12);
        text((int) (loadingProgress * 100) + "%", width / 2, by + 50);

        hint(ENABLE_DEPTH_TEST);
    }

    private void drawScene(World world, Object lockObj, float dt) {
        if (selectedAgent != null && selectedAgent.remove)
            selectedAgent = null;

        // FIX: Start timing here to include map rendering
        long renderStart = System.nanoTime();

        pushMatrix();
        lights();

        int cellSize = SimSettings.CELL_SIZE;
        float pixelW = world.width * cellSize;
        float pixelH = world.height * cellSize;
        float pixelD = world.depth * cellSize;

        translate(width / 2 + panX, height / 2 + panY, -pixelD / 2);
        scale(zoom);
        rotateX(rotX);
        rotateY(rotY);
        translate(-pixelW / 2, -pixelH / 2, pixelD / 2);

        // Wireframe Bounds
        pushMatrix();
        translate(pixelW / 2, pixelH / 2, -pixelD / 2);
        noFill();
        stroke(60);
        box(pixelW, pixelH, pixelD);
        popMatrix();

        if (world.hasTerrain) {
            drawTerrain(world, cellSize);
        }

        // Render Traffic Graph (Flow Overlay)
        if (world.trafficGraph != null) {
            world.trafficGraph.render(this);
        }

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
        popMatrix();

        // FIX: End timing here
        long renderEnd = System.nanoTime();
        lastDrawTimeMs = lastDrawTimeMs * 0.9 + ((renderEnd - renderStart) / 1_000_000.0) * 0.1;

        if (checkSelection && selectedAgent != null)
            selectedAgent = null;
        checkSelection = false;

        drawLegend(world);

        HudOverlay.draw(this, frameRate, lastDrawTimeMs, lastLogicTimeMs, useBatchRendering);
    }

    private void drawLegend(World w) {
        // 2D Overlay
        hint(DISABLE_DEPTH_TEST);
        camera(); // Reset camera to 2D
        noLights();

        float hudW = 240;
        float hudH = 140;
        float hudX = width - hudW - 20;
        float hudY = height - hudH - 20;

        fill(0, 0, 0, 150);
        rect(hudX, hudY, hudW, hudH, 10);

        fill(255);
        textSize(14);
        textAlign(LEFT, TOP);

        int carCount = 0;
        int tlCount = 0;
        // Check car count from stats
        float[] stats = w.getGlobalStats();
        // Index 3 is Host/Car
        carCount = (int) stats[3];

        // Count Traffic Lights
        if (w.population != null) {
            for (int i = 0; i < w.population.size(); i++) {
                Agent a = w.population.get(i);
                if (a instanceof com.evolution.impl.traffic.TrafficLight)
                    tlCount++;
            }
        }

        text("Cars in Zone: " + carCount, hudX + 10, hudY + 10);
        text("Traffic Lights: " + tlCount, hudX + 10, hudY + 30);

        // Legend Colors
        float ly = hudY + 55;

        // Nodes
        fill(0, 100, 255);
        rect(hudX + 10, ly, 15, 15);
        fill(255);
        textSize(12);
        text("Intersection (Blue)", hudX + 35, ly);

        // Edges (Empty)
        ly += 25;
        fill(200);
        rect(hudX + 10, ly, 15, 5); // Thin line-like
        fill(255);
        text("Road (Empty)", hudX + 35, ly - 5);

        // Edges (Full)
        ly += 25;
        fill(255, 0, 0);
        rect(hudX + 10, ly, 15, 5);
        fill(255);
        text("Road (Congested)", hudX + 35, ly - 5);

        hint(ENABLE_DEPTH_TEST);
    }

    private void drawTerrain(World world, float scale) {
        pushMatrix();
        noStroke();
        fill(80);
        for (int x = 0; x < world.width; x++) {
            for (int y = 0; y < world.height; y++) {
                if (world.isRoad(x, y, 0)) {
                    pushMatrix();
                    translate(x * scale, y * scale, 1);
                    rect(0, 0, scale, scale);
                    popMatrix();
                }
            }
        }
        popMatrix();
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

        if (key == 'c' || key == 'C') {
            if (localWorld != null) {
                localWorld.spawnRandom((x, y, z) -> new com.evolution.impl.traffic.Car(this, localWorld, x, y, z), 20);
                System.out.println("Adding 20 Cars...");
            }
        }
    }

    void reportTelemetry(World w, String id) {
        String sizeStr = w.width + "x" + w.height + "x" + w.depth;
        float[] stats = w.getGlobalStats();
        telemetryWindow.updateStats(id, w.population.size(), (int) stats[2], (int) stats[3], (int) stats[4], stats[0],
                stats[1], frameRate, sizeStr);

        if (selectedAgent instanceof com.evolution.impl.traffic.TrafficLight) {
            telemetryWindow.updateTrafficGraph(((com.evolution.impl.traffic.TrafficLight) selectedAgent).history);
        } else {
            telemetryWindow.updateTrafficGraph(null);
        }
    }

    public void mouseDragged() {
        if (mouseButton == RIGHT) {
            panX += (mouseX - pmouseX);
            panY += (mouseY - pmouseY);
        } else {
            rotY += (mouseX - pmouseX) * 0.01f;
            rotX -= (mouseY - pmouseY) * 0.01f;
        }
    }

    public void mouseWheel(MouseEvent event) {
        float e = event.getCount();
        if (e > 0)
            zoom *= 0.9f;
        else
            zoom *= 1.1f;
        zoom = constrain(zoom, 0.002f, 20.0f);
    }

    public void mouseClicked(MouseEvent event) {
        if (event.getCount() == 2)
            checkSelection = true;
    }
}