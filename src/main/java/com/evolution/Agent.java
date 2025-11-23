package com.evolution;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import processing.core.PApplet;
import processing.core.PVector;

public abstract class Agent {
    protected PApplet p;
    protected PVector pos;
    protected PVector vel;
    protected float size;
    // World boundaries (Stored locally so we don't need a Window to exist)
    protected int boundsX, boundsY, boundsZ;

    // --- New Life-Cycle Properties ---
    public float health = 100;
    public boolean dead = false;
    public List<Agent> offspring = new ArrayList<>(); // Buffer for new babies

    public HashMap<String, Float> properties = new HashMap<>();

    public Agent(PApplet p, float x, float y, float z, int w, int h, int d) {
        this.p = p;
        this.boundsX = w;
        this.boundsY = h;
        this.boundsZ = d;
        this.pos = new PVector(x, y, z);
        this.vel = PVector.random3D();
    }

    public void move() {
        pos.add(vel);
        checkBounds();
    }

    protected void checkBounds() {
        if (pos.x < 0 || pos.x > boundsX)
            vel.x *= -1;
        if (pos.y < 0 || pos.y > boundsY)
            vel.y *= -1;
        if (pos.z > 0 || pos.z < -boundsZ)
            vel.z *= -1;
    }

    // Updated: Now takes the population list to check for collisions
    public abstract void update(List<Agent> others);

    // Only called if p is not null
    public abstract void display();

    public float getSpeed() {
        return vel.mag();
    }

    public float getSize() {
        return size;
    }
}
