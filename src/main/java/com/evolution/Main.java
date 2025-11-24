package com.evolution;

import processing.core.PApplet;
import processing.event.MouseEvent;
import processing.opengl.PJOGL;
import java.util.ArrayList;
import java.util.List;

public class Main extends PApplet {

    public static Main instance;
    String simId = "Visual-Sim-1";
    List<Agent> localPopulation;
    HeadlessSimulation watchedSim = null;
    static Telemetry telemetryWindow;
    Agent selectedAgent = null;
    boolean checkSelection = false;

    int gridW, gridH, gridD;
    float rotX = 0, rotY = 0, zoom = 0.5f;

    // --- PHYSICS TIME VARIABLES ---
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

        frameRate(2000);
        PJOGL pgl = (PJOGL) beginPGL();
        pgl.gl.setSwapInterval(0);
        endPGL();

        lastTime = System.nanoTime();

        this.gridW = SimSettings.worldWidth;
        this.gridH = SimSettings.worldHeight;
        this.gridD = SimSettings.worldDepth;
        localPopulation = new ArrayList<>();
        spawnLocalAgents();
    }

    private void spawnLocalAgents() {
        for (int i = 0; i < 40; i++) {
            int rx = (int) (random(gridW));
            int ry = (int) (random(gridH));
            int rz = (int) (random(-gridD, 0));
            localPopulation.add(new Bacterium(this, rx, ry, rz, gridW, gridH, gridD));
        }
        for (int i = 0; i < 5; i++) {
            int rx = (int) (random(gridW));
            int ry = (int) (random(gridH));
            int rz = (int) (random(-gridD, 0));
            localPopulation.add(new HostCell(this, rx, ry, rz, gridW, gridH, gridD));
        }
    }

    public void viewLocal() {
        this.watchedSim = null;
        this.gridW = SimSettings.worldWidth;
        this.gridH = SimSettings.worldHeight;
        this.gridD = SimSettings.worldDepth;
        surface.setVisible(true);
        loop();
        surface.setTitle("Local Visual - Discrete Grid");
    }

    public void viewRemote(HeadlessSimulation sim) {
        this.watchedSim = sim;
        this.gridW = sim.getWidth();
        this.gridH = sim.getHeight();
        this.gridD = sim.getDepth();
        surface.setVisible(true);
        loop();
        surface.setTitle("WATCHING: " + sim.simId);
    }

    public void hideWindow() {
        noLoop();
        surface.setVisible(false);
    }

    @Override
    public void draw() {
        background(26, 26, 26);
        if (telemetryWindow == null)
            return;

        List<Agent> agentsRenderList = null;
        Object lock = this;

        long now = System.nanoTime();
        // Calculate Delta Time in Seconds for Rendering Smoothing
        float dt = (float) ((now - lastTime) / 1_000_000_000.0);

        // Physics Accumulator Logic
        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;

            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * telemetryWindow.simulationSpeed;

            while (accumulator >= NS_PER_TICK) {
                physicsStep();
                accumulator -= NS_PER_TICK;
            }

            agentsRenderList = localPopulation;
            if (frameCount % 10 == 0)
                reportTelemetry(localPopulation, simId);
        } else {
            lock = watchedSim.lock;
            synchronized (lock) {
                agentsRenderList = watchedSim.getPopulation();
            }
            lastTime = now;
        }

        drawScene(agentsRenderList, lock, dt);
    }

    // Updated: Accepts dt
    private void drawScene(List<Agent> agents, Object lockObj, float dt) {
        if (selectedAgent != null && selectedAgent.dead)
            selectedAgent = null;

        pushMatrix();
        lights();

        int cellSize = SimSettings.CELL_SIZE;
        float pixelW = gridW * cellSize;
        float pixelH = gridH * cellSize;
        float pixelD = gridD * cellSize;

        translate(width / 2, height / 2, -pixelD / 2);
        scale(zoom);
        rotateY(rotX);
        rotateX(rotY);

        if (selectedAgent != null) {
            translate(-selectedAgent.visualPos.x, -selectedAgent.visualPos.y, -selectedAgent.visualPos.z);
        } else {
            translate(-pixelW / 2, -pixelH / 2, pixelD / 2);
        }

        pushMatrix();
        translate(pixelW / 2, pixelH / 2, -pixelD / 2);
        noFill();
        stroke(255, 30);
        box(pixelW, pixelH, pixelD);
        popMatrix();

        synchronized (lockObj) {
            if (agents != null) {
                float closestDist = 1000;
                Agent candidate = null;
                try {
                    for (Agent a : agents) {
                        // Pass dt to agent for smooth lerping
                        a.display(this, dt);

                        if (checkSelection) {
                            float sx = screenX(a.visualPos.x, a.visualPos.y, a.visualPos.z);
                            float sy = screenY(a.visualPos.x, a.visualPos.y, a.visualPos.z);
                            float d = dist(mouseX, mouseY, sx, sy);
                            if (d < 50 && d < closestDist) {
                                closestDist = d;
                                candidate = a;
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
                } catch (Exception e) {
                }

                if (checkSelection) {
                    selectedAgent = candidate;
                    checkSelection = false;
                }
            }
        }
        popMatrix();

        if (selectedAgent != null) {
            fill(255, 255, 0);
            textSize(16);
            text("LOCKED: " + selectedAgent.x + "," + selectedAgent.y + "," + selectedAgent.z, 20, height - 30);
        }

        fill(255);
        textSize(12);
        text("FPS: " + (int) frameRate, 20, 20);
    }

    private void physicsStep() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();
        for (Agent a : localPopulation) {
            a.update(localPopulation);
            if (!a.offspring.isEmpty()) {
                nextGen.addAll(a.offspring);
                a.offspring.clear();
            }
            if (a.dead)
                deaths.add(a);
        }
        localPopulation.removeAll(deaths);
        localPopulation.addAll(nextGen);
    }

    void reportTelemetry(List<Agent> agents, String id) {
        String sizeStr = gridW + "x" + gridH + "x" + gridD;
        telemetryWindow.updateStats(id, agents.size(), 1.0f, 1.0f, frameRate, sizeStr);
    }

    public void mouseDragged() {
        rotX += (mouseX - pmouseX) * 0.01f;
        rotY -= (mouseY - pmouseY) * 0.01f;
    }

    public void mouseWheel(MouseEvent event) {
        zoom -= event.getCount() * 0.1f;
        zoom = constrain(zoom, 0.1f, 5.0f);
    }

    public void mouseClicked(MouseEvent event) {
        if (event.getCount() == 2)
            checkSelection = true;
    }
}