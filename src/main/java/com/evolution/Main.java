package com.evolution;

import processing.core.PApplet;
import processing.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class Main extends PApplet {

    String simId = "Visual-Sim-1";
    List<Agent> population;

    // Reference to the singleton Telemetry window
    // (We assume the user started the app via Telemetry)
    static Telemetry telemetryWindow;

    Agent selectedAgent = null;
    boolean checkSelection = false;

    // Dimensions loaded from SimSettings
    int worldW, worldH, worldD;

    float rotX = 0, rotY = 0, zoom = 0.8f;

    public static void main(String[] args) {
        // ENTRY POINT: Only start the Control Panel.
        // The Control Panel will call PApplet.main() later.
        telemetryWindow = new Telemetry();
    }

    @Override
    public void settings() {
        // We use the configured size, OR fallback to 800x600 if they entered crazy
        // numbers
        // Note: This sets the WINDOW size.
        // If you want the window size to match the World Width, use
        // SimSettings.worldWidth
        // But usually, we keep window fixed and scale the world inside.
        size(800, 600, P3D);
    }

    @Override
    public void setup() {
        surface.setLocation(760, 50);

        // Load Configuration
        this.worldW = SimSettings.worldWidth;
        this.worldH = SimSettings.worldHeight;
        this.worldD = SimSettings.worldDepth;

        population = new ArrayList<>();

        for (int i = 0; i < 40; i++) {
            spawnRandomAgent(Bacterium.class);
        }
        for (int i = 0; i < 5; i++) {
            spawnRandomAgent(HostCell.class);
        }
    }

    private void spawnRandomAgent(Class<?> type) {
        float x = random(worldW);
        float y = random(worldH);
        float z = random(-worldD, 0);

        if (type == Bacterium.class) {
            population.add(new Bacterium(this, x, y, z, worldW, worldH, worldD));
        } else if (type == HostCell.class) {
            population.add(new HostCell(this, x, y, z, worldW, worldH, worldD));
        }
    }

    @Override
    public void draw() {
        background(26, 26, 26);

        if (telemetryWindow == null) {
            // Fallback if ran directly without Telemetry
            textSize(20);
            text("Please run via Telemetry Class", 50, 50);
            return;
        }

        int steps = telemetryWindow.simulationSpeed;
        for (int i = 0; i < steps; i++)
            physicsStep();

        // Camera Logic
        if (selectedAgent != null && selectedAgent.dead)
            selectedAgent = null;

        pushMatrix();
        lights();

        // Center the camera on the configured world size
        translate(width / 2, height / 2, -worldD / 2);
        scale(zoom);
        rotateY(rotX);
        rotateX(rotY);

        if (selectedAgent != null) {
            translate(-selectedAgent.pos.x, -selectedAgent.pos.y, -selectedAgent.pos.z);
        } else {
            // Center view on the world center
            translate(-worldW / 2, -worldH / 2, worldD / 2);
        }

        // Render World Bounds
        pushMatrix();
        translate(worldW / 2, worldH / 2, -worldD / 2);
        noFill();
        stroke(255, 50);
        box(worldW, worldH, worldD);
        popMatrix();

        // Render Agents
        float closestDist = 1000;
        Agent candidate = null;

        for (Agent a : population) {
            a.display();
            if (checkSelection) {
                float sx = screenX(a.pos.x, a.pos.y, a.pos.z);
                float sy = screenY(a.pos.x, a.pos.y, a.pos.z);
                float d = dist(mouseX, mouseY, sx, sy);
                if (d < 50 && d < closestDist) {
                    closestDist = d;
                    candidate = a;
                }
            }
            if (a == selectedAgent) {
                pushMatrix();
                translate(a.pos.x, a.pos.y, a.pos.z);
                noFill();
                stroke(255, 255, 0);
                box(a.getSize() * 2.5f);
                popMatrix();
            }
        }
        if (checkSelection) {
            selectedAgent = candidate;
            checkSelection = false;
        }
        popMatrix();

        // HUD
        if (selectedAgent != null) {
            fill(255, 255, 0);
            textSize(16);
            text("TARGET LOCKED", 20, height - 30);
        }

        if (frameCount % 10 == 0)
            reportTelemetry();
    }

    private void physicsStep() {
        List<Agent> nextGen = new ArrayList<>();
        List<Agent> deaths = new ArrayList<>();
        for (Agent a : population) {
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

    void reportTelemetry() {
        float totalSpeed = 0;
        float totalSize = 0;
        for (Agent a : population) {
            totalSpeed += a.getSpeed();
            totalSize += a.getSize();
        }
        float avgSpeed = population.isEmpty() ? 0 : totalSpeed / population.size();
        float avgSize = population.isEmpty() ? 0 : totalSize / population.size();

        String sizeStr = worldW + "x" + worldH + "x" + worldD;
        telemetryWindow.updateStats(simId, population.size(), avgSpeed, avgSize, frameRate, sizeStr);
    }

    // Input handlers...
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