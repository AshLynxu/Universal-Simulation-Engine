package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import com.evolution.core.SimSettings;

public abstract class Agent {
    protected PApplet p;
    protected World world;

    // Universal Spatial Data
    public int x, y, z;
    public PVector visualPos;
    protected int boundsX, boundsY, boundsZ;

    // --- The Modular Brain ---
    protected List<Behavior> behaviors = new ArrayList<>();

    // --- The Universal State ---
    // Stores "health", "virulence", "opinion", "affinity", etc.
    public HashMap<String, Object> data = new HashMap<>();

    // --- Generic Lifecycle Flags ---
    public boolean remove = false; // Replaces 'dead'
    public List<Agent> spawnQueue = new ArrayList<>(); // Replaces 'offspring'

    public Agent(PApplet p, World world, int x, int y, int z) {
        this.p = p;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.boundsX = world.width;
        this.boundsY = world.height;
        this.boundsZ = world.depth;

        float scale = SimSettings.CELL_SIZE;
        this.visualPos = new PVector(x * scale, y * scale, z * scale);
    }

    // Run all attached behaviors (Physics, Biology, Politics, etc.)
    public void update() {
        for (Behavior b : behaviors) {
            b.apply(this, world);
        }
    }

    public abstract void display(PApplet renderer, float dt);

    // --- GENETICS HELPER ---
    // Returns a mutated version of the value
    // chance: 0.0 to 1.0 (probability of mutation)
    // range: max amount to change (e.g., +/- 5.0)
    public float mutate(float value, float chance, float range) {
        if (Math.random() < chance) {
            // Add a random value between -range and +range
            value += (float) ((Math.random() * range * 2) - range);
        }
        return value;
    }

    // --- Shared Actions ---

    public void move(int dx, int dy, int dz) {
        int nx = x + dx;
        int ny = y + dy;
        int nz = z + dz;

        // Clamp/Bounce logic
        if (nx < 0)
            nx = 0;
        if (nx >= boundsX)
            nx = boundsX - 1;
        if (ny < 0)
            ny = 0;
        if (ny >= boundsY)
            ny = boundsY - 1;
        if (nz > 0)
            nz = 0;
        if (nz <= -boundsZ)
            nz = -boundsZ + 1;

        x = nx;
        y = ny;
        z = nz;
    }

    public void moveRandom() {
        int dx = (int) (Math.random() * 3) - 1;
        int dy = (int) (Math.random() * 3) - 1;
        int dz = (int) (Math.random() * 3) - 1;
        move(dx, dy, dz);
    }

    public float dist(Agent other) {
        return (float) Math.sqrt(Math.pow(x - other.x, 2) + Math.pow(y - other.y, 2) + Math.pow(z - other.z, 2));
    }
}