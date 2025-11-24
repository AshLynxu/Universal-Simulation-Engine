package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.List;

import com.evolution.core.SimSettings;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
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
        float smoothFactor = 1.0f - (float) Math.exp(-10.0f * dt);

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