package com.evolution;

import processing.core.PApplet;
import processing.event.MouseEvent;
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

    // These are Grid Units
    int gridW, gridH, gridD;

    float rotX = 0, rotY = 0, zoom = 0.5f;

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

        if (watchedSim == null) {
            int steps = telemetryWindow.simulationSpeed;
            for (int i = 0; i < steps; i++)
                physicsStep();
            agentsRenderList = localPopulation;
            if (frameCount % 10 == 0)
                reportTelemetry(localPopulation, simId);
        } else {
            lock = watchedSim.lock;
            synchronized (lock) {
                agentsRenderList = watchedSim.getPopulation();
            }
        }

        drawScene(agentsRenderList, lock);
    }

    private void drawScene(List<Agent> agents, Object lockObj) {
        if (selectedAgent != null && selectedAgent.dead)
            selectedAgent = null;

        pushMatrix();
        lights();

        // Scale Factor for Rendering
        int cellSize = SimSettings.CELL_SIZE;
        float pixelW = gridW * cellSize;
        float pixelH = gridH * cellSize;
        float pixelD = gridD * cellSize;

        // Center Camera
        translate(width / 2, height / 2, -pixelD / 2);
        scale(zoom);
        rotateY(rotX);
        rotateX(rotY);

        // Focus Offset
        if (selectedAgent != null) {
            translate(-selectedAgent.x * cellSize, -selectedAgent.y * cellSize, -selectedAgent.z * cellSize);
        } else {
            translate(-pixelW / 2, -pixelH / 2, pixelD / 2);
        }

        // Draw Grid Bounds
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
                        a.display(this);

                        // Selection Logic (Discrete)
                        if (checkSelection) {
                            float sx = screenX(a.x * cellSize, a.y * cellSize, a.z * cellSize);
                            float sy = screenY(a.x * cellSize, a.y * cellSize, a.z * cellSize);
                            float d = dist(mouseX, mouseY, sx, sy);
                            if (d < 50 && d < closestDist) {
                                closestDist = d;
                                candidate = a;
                            }
                        }

                        if (a == selectedAgent) {
                            pushMatrix();
                            translate(a.x * cellSize, a.y * cellSize, a.z * cellSize);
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