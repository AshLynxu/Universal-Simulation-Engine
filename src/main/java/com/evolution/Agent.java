package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import com.evolution.core.SimSettings;

public abstract class Agent {
    protected PApplet p;
    protected World world; // Reference to the environment

    public int x, y, z;
    public PVector visualPos;

    public float health = 100;
    public boolean dead = false;
    public List<Agent> offspring = new ArrayList<>();
    public HashMap<String, Float> properties = new HashMap<>();

    public Agent(PApplet p, World world, int x, int y, int z) {
        this.p = p;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;

        float scale = SimSettings.CELL_SIZE;
        this.visualPos = new PVector(x * scale, y * scale, z * scale);
    }

    public void moveRandom() {
        int dx = (int) (Math.random() * 3) - 1;
        int dy = (int) (Math.random() * 3) - 1;
        int dz = (int) (Math.random() * 3) - 1;

        // Proposed new position
        int nx = x + dx;
        int ny = y + dy;
        int nz = z + dz;

        // Check Bounds
        if (nx < 0)
            nx = 0;
        if (nx >= world.width)
            nx = world.width - 1;
        if (ny < 0)
            ny = 0;
        if (ny >= world.height)
            ny = world.height - 1;
        if (nz > 0)
            nz = 0;
        if (nz <= -world.depth)
            nz = -world.depth + 1;

        // Collision Check (Optional: Agents block each other?)
        // if (!world.isOccupied(nx, ny, nz)) { ... }

        x = nx;
        y = ny;
        z = nz;
    }

    public abstract void update(List<Agent> others);

    public abstract void display(PApplet renderer, float dt);

    public float dist(Agent other) {
        return (float) Math.sqrt(Math.pow(x - other.x, 2) + Math.pow(y - other.y, 2) + Math.pow(z - other.z, 2));
    }

    public float getSpeed() {
        return 1.0f;
    }

    public float getSize() {
        return 1.0f;
    }
}