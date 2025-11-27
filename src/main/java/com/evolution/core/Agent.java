package com.evolution.core;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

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
    public HashMap<String, Object> data = new HashMap<>();

    // --- Generic Lifecycle Flags ---
    public boolean remove = false;
    public List<Agent> spawnQueue = new ArrayList<>();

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

    public void update() {
        for (Behavior b : behaviors) {
            b.apply(this, world);
        }
    }

    // --- VISUALIZATION ENGINE ---

    public void updateVisuals(float dt) {
        float scale = SimSettings.CELL_SIZE;
        PVector target = new PVector(x * scale, y * scale, z * scale);
        float smoothFactor = 1.0f - (float) Math.exp(-10.0f * dt);

        visualPos.x += (target.x - visualPos.x) * smoothFactor;
        visualPos.y += (target.y - visualPos.y) * smoothFactor;
        visualPos.z += (target.z - visualPos.z) * smoothFactor;
    }

    // FAST: Adds vertices to global batch
    public abstract void drawBatch(PApplet renderer);

    // SLOW: Old method for benchmarking comparison
    public abstract void drawLegacy(PApplet renderer);

    // --- BATCHING HELPER ---
    protected static void drawCube(PApplet r, float x, float y, float z, float size, int c) {
        float s = size / 2.0f;
        r.fill(c);

        // Front
        r.normal(0, 0, 1);
        r.vertex(x - s, y - s, z + s);
        r.vertex(x + s, y - s, z + s);
        r.vertex(x + s, y + s, z + s);
        r.vertex(x - s, y + s, z + s);

        // Back
        r.normal(0, 0, -1);
        r.vertex(x - s, y - s, z - s);
        r.vertex(x - s, y + s, z - s);
        r.vertex(x + s, y + s, z - s);
        r.vertex(x + s, y - s, z - s);

        // Left
        r.normal(-1, 0, 0);
        r.vertex(x - s, y - s, z - s);
        r.vertex(x - s, y - s, z + s);
        r.vertex(x - s, y + s, z + s);
        r.vertex(x - s, y + s, z - s);

        // Right
        r.normal(1, 0, 0);
        r.vertex(x + s, y - s, z - s);
        r.vertex(x + s, y + s, z - s);
        r.vertex(x + s, y + s, z + s);
        r.vertex(x + s, y - s, z + s);

        // Top
        r.normal(0, -1, 0);
        r.vertex(x - s, y - s, z - s);
        r.vertex(x + s, y - s, z - s);
        r.vertex(x + s, y - s, z + s);
        r.vertex(x - s, y - s, z + s);

        // Bottom
        r.normal(0, 1, 0);
        r.vertex(x - s, y + s, z - s);
        r.vertex(x - s, y + s, z + s);
        r.vertex(x + s, y + s, z + s);
        r.vertex(x + s, y + s, z - s);
    }

    public float mutate(float value, float chance, float range) {
        if (Math.random() < chance) {
            value += (float) ((Math.random() * range * 2) - range);
        }
        return value;
    }

    // --- OPTIMIZED MOVEMENT (Phase 3) ---

    /**
     * Attempts to move the agent.
     * Now triggers an IMMEDIATE spatial hash update in the World.
     */
    public void move(int dx, int dy, int dz) {
        int nx = x + dx;
        int ny = y + dy;
        int nz = z + dz;

        // 1. Boundary Checks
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

        // 2. Optimization: Don't do expensive hash updates if we didn't actually move
        if (nx == x && ny == y && nz == z)
            return;

        // 3. ATOMIC MOVE: Update World Hash immediately
        // This prevents "Ghosting" (two agents moving to same spot in same frame)
        world.moveAgent(this, x, y, z, nx, ny, nz);

        // 4. Update Local State
        this.x = nx;
        this.y = ny;
        this.z = nz;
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