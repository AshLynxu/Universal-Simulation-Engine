package com.evolution;

import java.util.List;

import processing.core.PApplet;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, float x, float y, float z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        // Use Math.random() instead of p.random() to be safe in headless mode
        this.size = (float) (10 + Math.random() * 15);
        // --- Natural Properties ---
        // Virulence: Ability to penetrate Host Cell resistance
        this.properties.put("virulence", (float) (10 + Math.random() * 80));
        // Metabolism: Speed of movement
        this.properties.put("metabolism", (float) (0.5f + Math.random() * 1.5f));
    }

    @Override
    public void update(List<Agent> others) {
        move();

        // Hunt for Host Cells
        for (Agent other : others) {
            if (other instanceof HostCell && !other.dead) {
                float dist = pos.dist(other.pos);

                // Collision detection (Simple sphere intersection)
                if (dist < (this.size + other.size) / 2) {
                    interactWithHost((HostCell) other);
                    if (this.dead)
                        return; // Stop updating if we entered the cell
                }
            }
        }
    }

    private void interactWithHost(HostCell host) {
        float myVirulence = properties.get("virulence");

        // Try to enter
        boolean success = host.tryInfect(myVirulence);

        if (success) {
            // We are now inside the host.
            // We remove ourselves from the world simulation.
            this.dead = true;
        } else {
            // We failed! Bounce off or take damage?
            // Let's bounce off for now
            this.vel.mult(-1);
        }
    }

    @Override
    public void display() {
        // Guard clause: If running headless, do not draw!
        if (p == null)
            return;

        p.pushMatrix();
        p.translate(pos.x, pos.y, pos.z);
        p.noStroke();

        // Color based on Virulence
        // High Virulence = Bright Red/Purple, Low = Green
        float v = properties.get("virulence");
        p.fill(v * 2.5f, 255 - (v * 2), 100);

        p.sphere(size);
        p.popMatrix();
    }
}
