package com.evolution;

import processing.core.PApplet;
import processing.event.MouseEvent;
import processing.opengl.PJOGL;
import com.evolution.core.SimSettings;

public class Main extends PApplet {

    public static Main instance;
    String simId = "Visual-Sim-1";
    World localWorld;
    HeadlessSimulation watchedSim = null;
    static Telemetry telemetryWindow;
    Agent selectedAgent = null;
    boolean checkSelection = false;

    // --- BENCHMARKING FLAGS ---
    boolean useBatchRendering = true;
    double lastDrawTimeMs = 0;
    double lastLogicTimeMs = 0; // NEW: Track calculation time

    float rotX = -0.5f, rotY = 0.5f, zoom = 0.5f;
    long lastTime = 0;
    double accumulator = 0;
    final double NS_PER_TICK = 1_000_000_000.0 / 60.0;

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
        localWorld.spawnRandom((x, y, z) -> new Bacterium(this, localWorld, x, y, z), 30);
        localWorld.spawnRandom((x, y, z) -> new HostCell(this, localWorld, x, y, z), 5);
        localWorld.spawnRandom((x, y, z) -> new Voter(this, localWorld, x, y, z), 50);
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

        // --- CALCULATION PHASE (CPU) ---
        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;
            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * speed;

            // MEASURE LOGIC TIME
            long logicStart = System.nanoTime();

            while (accumulator >= NS_PER_TICK) {
                localWorld.update();
                accumulator -= NS_PER_TICK;
            }

            long logicEnd = System.nanoTime();
            // Weighted average for smoother reading
            double currentLogicMs = (logicEnd - logicStart) / 1_000_000.0;
            // If speed is 0 (Paused), logic time is 0.
            lastLogicTimeMs = lastLogicTimeMs * 0.9 + currentLogicMs * 0.1;

            if (frameCount % 10 == 0 && telemetryWindow != null)
                reportTelemetry(localWorld, simId);
        } else {
            lastTime = now;
            lastLogicTimeMs = 0; // Remote sims calculate on their own threads
        }

        // --- RENDER PHASE (GPU) ---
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

        // --- RENDER BENCHMARKING ---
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

        if (checkSelection && selectedAgent != null) {
            selectedAgent = null;
        }
        checkSelection = false;

        noLights();
        hint(DISABLE_DEPTH_TEST);

        drawHUD();

        hint(ENABLE_DEPTH_TEST);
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

    private void drawHUD() {
        fill(255);
        textSize(14);
        textAlign(LEFT, BASELINE);

        int y = 20;
        text("FPS: " + (int) frameRate, 20, y);
        y += 20;

        if (useBatchRendering) {
            fill(100, 255, 100);
            text("Mode: BATCH (Fast)", 20, y);
        } else {
            fill(255, 100, 100);
            text("Mode: LEGACY (Slow)", 20, y);
        }
        y += 20;

        // --- DISPLAY BOTH METRICS ---
        fill(200);
        text(String.format("Draw Time (GPU): %.2f ms", lastDrawTimeMs), 20, y);
        y += 20;

        // Color code logic load (Green = Light, Red = Heavy)
        if (lastLogicTimeMs > 10.0)
            fill(255, 100, 100);
        else
            fill(200);
        text(String.format("Logic Time (CPU): %.2f ms", lastLogicTimeMs), 20, y);
        y += 20;

        fill(150);
        text("[Press 'B' to toggle Render Mode]", 20, y);

        drawLegend();
    }

    private void drawLegend() {
        int x = 20;
        int y = height - 140;

        fill(0, 0, 0, 150);
        noStroke();
        rect(x - 10, y - 10, 240, 140);

        textSize(12);
        textAlign(LEFT, CENTER);

        fill(255);
        text("Bacteria (Virulence)", x, y);
        y += 20;
        fill(50, 255, 50);
        rect(x, y, 15, 15);
        fill(200);
        text("Weak", x + 25, y + 7);
        fill(255, 50, 50);
        rect(x + 90, y, 15, 15);
        fill(200);
        text("Strong", x + 115, y + 7);
        y += 30;

        fill(255);
        text("Host Cells (Health)", x, y);
        y += 20;
        fill(100, 100, 255);
        rect(x, y, 15, 15);
        fill(200);
        text("Healthy", x + 25, y + 7);
        fill(255, 100, 100);
        rect(x + 90, y, 15, 15);
        fill(200);
        text("Infected", x + 115, y + 7);
        y += 30;

        fill(255);
        text("Voters (Opinion)", x, y);
        y += 20;
        fill(0, 100, 255);
        rect(x, y, 15, 15);
        fill(200);
        text("Left", x + 25, y + 7);
        fill(255, 50, 0);
        rect(x + 90, y, 15, 15);
        fill(200);
        text("Right", x + 115, y + 7);
    }

    @Override
    public void keyPressed() {
        if (key == 'b' || key == 'B') {
            useBatchRendering = !useBatchRendering;
        }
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