package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import java.util.List;

public class HostCell extends Agent {

    int infectionLoad = 0;

    public HostCell(PApplet p, int x, int y, int z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        this.properties.put("resistance", (float) (Math.random() * 100));
    }

    @Override
    public void update(List<Agent> others) {
        if (Math.random() < 0.1)
            moveRandom();

        if (infectionLoad > 0) {
            if (Math.random() < 0.05 * infectionLoad)
                infectionLoad++;
            health -= (infectionLoad * 0.5);
            if (health <= 0)
                dieAndBurst();
        }
    }

    private void dieAndBurst() {
        this.dead = true;
        int count = Math.max(5, infectionLoad);
        for (int i = 0; i < count; i++) {
            offspring.add(new Bacterium(p, x, y, z, boundsX, boundsY, boundsZ));
        }
    }

    public boolean tryInfect(float virulence) {
        float resistance = properties.get("resistance");
        if (virulence + Math.random() * 20 > resistance) {
            infectionLoad++;
            return true;
        }
        return false;
    }

    @Override
    public void display(PApplet renderer, float dt) {
        float scale = SimSettings.CELL_SIZE;
        PVector target = new PVector(x * scale, y * scale, z * scale);

        // Time-Based Smoothing
        float smoothFactor = 1.0f - (float) Math.exp(-10.0f * dt);
        visualPos.x += (target.x - visualPos.x) * smoothFactor;
        visualPos.y += (target.y - visualPos.y) * smoothFactor;
        visualPos.z += (target.z - visualPos.z) * smoothFactor;

        renderer.pushMatrix();
        renderer.translate(visualPos.x, visualPos.y, visualPos.z);
        renderer.noStroke();

        if (infectionLoad > 0) {
            renderer.fill(255, 100 - infectionLoad * 5, 100);
        } else {
            float brightness = 155 + properties.get("resistance");
            renderer.fill(100, 100, brightness, 200);
        }

        renderer.box(scale * 1.5f);
        renderer.popMatrix();
    }
}