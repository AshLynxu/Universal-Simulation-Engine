package com.evolution;

import processing.core.PApplet;
import java.util.List;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, int x, int y, int z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        this.properties.put("virulence", (float) (10 + Math.random() * 80));
    }

    @Override
    public void update(List<Agent> others) {
        // Move randomly (Brownian motion)
        moveRandom();

        // Check for collision with Host (Same Grid Cell)
        for (Agent other : others) {
            if (other instanceof HostCell && !other.dead) {
                // Discrete Collision: Are we in the same cell?
                // Or very close (neighboring cell)
                if (this.dist(other) <= 1.5) {
                    interactWithHost((HostCell) other);
                    if (this.dead)
                        return;
                }
            }
        }
    }

    private void interactWithHost(HostCell host) {
        float myVirulence = properties.get("virulence");
        if (host.tryInfect(myVirulence)) {
            this.dead = true;
        }
        // No bounce logic needed in discrete space, we just stay there
    }

    @Override
    public void display(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;

        renderer.pushMatrix();
        // Scale grid coordinates to screen pixels
        renderer.translate(x * scale, y * scale, z * scale);
        renderer.noStroke();

        float v = properties.get("virulence");
        renderer.fill(v * 2.5f, 255 - (v * 2), 100);

        // Draw slightly smaller than a full cell
        renderer.box(scale * 0.6f);
        renderer.popMatrix();
    }
}