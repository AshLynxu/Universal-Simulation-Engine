package com.evolution;

import processing.core.PApplet;
import processing.event.MouseEvent;
import processing.opengl.PJOGL;
// import java.util.List;

import com.evolution.core.SimSettings;

public class Main extends PApplet {

    public static Main instance;
    String simId = "Visual-Sim-1";

    // REFACTOR: Use World object instead of raw lists/grids
    World localWorld;

    HeadlessSimulation watchedSim = null;
    static Telemetry telemetryWindow;
    Agent selectedAgent = null;
    boolean checkSelection = false;

    float rotX = 0, rotY = 0, zoom = 0.5f;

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

        // Init World
        localWorld = new World(SimSettings.worldWidth, SimSettings.worldHeight, SimSettings.worldDepth);
        spawnLocalAgents();
    }

    private void spawnLocalAgents() {
        // Clean spawning via World class
        localWorld.spawnRandom((x, y, z) -> new Bacterium(this, localWorld, x, y, z), 40);
        localWorld.spawnRandom((x, y, z) -> new HostCell(this, localWorld, x, y, z), 5);
    }

    public void viewLocal() {
        this.watchedSim = null;
        surface.setVisible(true);
        loop();
        surface.setTitle("Local Visual - Discrete Grid");
    }

    public void viewRemote(HeadlessSimulation sim) {
        this.watchedSim = sim;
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

        // Determine which world we are rendering
        World activeWorld = (watchedSim != null) ? watchedSim.world : localWorld;
        Object lock = (watchedSim != null) ? watchedSim.world : localWorld; // Lock on the world object

        long now = System.nanoTime();
        float dt = (float) ((now - lastTime) / 1_000_000_000.0);

        // Physics Logic
        if (watchedSim == null) {
            double frameTime = (now - lastTime);
            lastTime = now;
            if (frameTime > 250_000_000)
                frameTime = 250_000_000;
            accumulator += frameTime * telemetryWindow.simulationSpeed;

            while (accumulator >= NS_PER_TICK) {
                localWorld.update(); // Delegate to World
                accumulator -= NS_PER_TICK;
            }

            if (frameCount % 10 == 0)
                reportTelemetry(localWorld, simId);
        } else {
            lastTime = now; // Keep timer synced for interpolation
        }

        drawScene(activeWorld, lock, dt);
    }

    private void drawScene(World world, Object lockObj, float dt) {
        if (selectedAgent != null && selectedAgent.dead)
            selectedAgent = null;

        pushMatrix();
        lights();

        int cellSize = SimSettings.CELL_SIZE;
        float pixelW = world.width * cellSize;
        float pixelH = world.height * cellSize;
        float pixelD = world.depth * cellSize;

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
            // Iterate over population safely
            if (world.population != null) {
                float closestDist = 1000;
                Agent candidate = null;
                try {
                    for (Agent a : world.population) {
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
                } // Catch concurrent mod during rendering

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

    void reportTelemetry(World w, String id) {
        String sizeStr = w.width + "x" + w.height + "x" + w.depth;
        telemetryWindow.updateStats(id, w.population.size(), 1.0f, 1.0f, frameRate, sizeStr);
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