package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.List;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, int x, int y, int z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        this.properties.put("virulence", (float) (10 + Math.random() * 80));
    }

    @Override
    public void update(List<Agent> others) {
        moveRandom();
        for (Agent other : others) {
            if (other instanceof HostCell && !other.dead) {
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
    }

    @Override
    public void display(PApplet renderer, float dt) {
        float scale = SimSettings.CELL_SIZE;
        PVector target = new PVector(x * scale, y * scale, z * scale);

        // --- TIME-BASED SMOOTHING ---
        // Slide speed factor: 10.0 means it covers distance in ~0.3 seconds
        float smoothFactor = 1.0f - (float) Math.exp(-10.0f * dt);

        // Linear Interpolation relative to time, not frames
        visualPos.x += (target.x - visualPos.x) * smoothFactor;
        visualPos.y += (target.y - visualPos.y) * smoothFactor;
        visualPos.z += (target.z - visualPos.z) * smoothFactor;

        renderer.pushMatrix();
        renderer.translate(visualPos.x, visualPos.y, visualPos.z);
        renderer.noStroke();

        float v = properties.get("virulence");
        renderer.fill(v * 2.5f, 255 - (v * 2), 100);
        renderer.box(scale * 0.6f);
        renderer.popMatrix();
    }
}