package com.evolution;

import processing.core.PApplet;
import processing.core.PVector; // Need PVector for visual interpolation
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public abstract class Agent {
    protected PApplet p;

    // Discrete Logic Coordinates
    public int x, y, z;

    // Smooth Visual Coordinates (for rendering only)
    public PVector visualPos;

    protected int boundsX, boundsY, boundsZ;

    public float health = 100;
    public boolean dead = false;
    public List<Agent> offspring = new ArrayList<>();

    public HashMap<String, Float> properties = new HashMap<>();

    public Agent(PApplet p, int x, int y, int z, int w, int h, int d) {
        this.p = p;
        this.x = x;
        this.y = y;
        this.z = z;
        this.boundsX = w;
        this.boundsY = h;
        this.boundsZ = d;

        // Initialize visual pos to actual start pos (scaled)
        float scale = SimSettings.CELL_SIZE;
        this.visualPos = new PVector(x * scale, y * scale, z * scale);
    }

    public void moveRandom() {
        int dx = (int) (Math.random() * 3) - 1;
        int dy = (int) (Math.random() * 3) - 1;
        int dz = (int) (Math.random() * 3) - 1;

        x += dx;
        y += dy;
        z += dz;
        checkBounds();
    }

    protected void checkBounds() {
        if (x < 0)
            x = 0;
        if (x >= boundsX)
            x = boundsX - 1;
        if (y < 0)
            y = 0;
        if (y >= boundsY)
            y = boundsY - 1;
        if (z > 0)
            z = 0;
        if (z <= -boundsZ)
            z = -boundsZ + 1;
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