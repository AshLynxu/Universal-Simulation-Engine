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
        // 1. Biology Simulation
        localWorld.spawnRandom((x, y, z) -> new Bacterium(this, localWorld, x, y, z), 30);
        localWorld.spawnRandom((x, y, z) -> new HostCell(this, localWorld, x, y, z), 5);

        // 2. Politics Simulation (Running in the same engine!)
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

        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;
            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * speed;

            while (accumulator >= NS_PER_TICK) {
                localWorld.update();
                accumulator -= NS_PER_TICK;
            }

            if (frameCount % 10 == 0 && telemetryWindow != null)
                reportTelemetry(localWorld, simId);
        } else {
            lastTime = now;
        }

        drawScene(activeWorld, lock, dt);
    }

    private void drawScene(World world, Object lockObj, float dt) {
        // FIX: Check remove flag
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

        synchronized (lockObj) {
            if (world.population != null) {
                for (Agent a : world.population) {
                    a.display(this, dt);

                    if (checkSelection) {
                        float sx = screenX(a.visualPos.x, a.visualPos.y, a.visualPos.z);
                        float sy = screenY(a.visualPos.x, a.visualPos.y, a.visualPos.z);
                        if (dist(mouseX, mouseY, sx, sy) < 30) {
                            selectedAgent = a;
                            checkSelection = false;
                        }
                    }

                    if (a == selectedAgent) {
                        pushMatrix();
                        translate(a.visualPos.x, a.visualPos.y, a.visualPos.z);
                        noFill();
                        stroke(255, 255, 0);
                        box(cellSize * 1.8f);
                        popMatrix();
                    }
                }
            }
        }
        popMatrix();

        // FIX: Reset selection if no agent was hit (double click empty space)
        if (checkSelection && selectedAgent != null) {
            selectedAgent = null;
        }
        checkSelection = false;

        fill(255);
        textSize(14);
        text("FPS: " + (int) frameRate, 20, 20);
    }

    void reportTelemetry(World w, String id) {
        String sizeStr = w.width + "x" + w.height + "x" + w.depth;
        telemetryWindow.updateStats(id, w.population.size(), 1.0f, 1.0f, frameRate, sizeStr);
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