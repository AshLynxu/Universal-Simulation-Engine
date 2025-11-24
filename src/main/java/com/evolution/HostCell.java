package com.evolution;

import processing.core.PApplet;
import java.util.List;

public class HostCell extends Agent {

    int infectionLoad = 0;

    public HostCell(PApplet p, int x, int y, int z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        this.properties.put("resistance", (float) (Math.random() * 100));
    }

    @Override
    public void update(List<Agent> others) {
        // Hosts move slower? Or maybe stay still in discrete space?
        // Let's make them move very rarely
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
            // Spawn neighbors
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
    public void display(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;

        renderer.pushMatrix();
        renderer.translate(x * scale, y * scale, z * scale);
        renderer.noStroke();

        if (infectionLoad > 0) {
            renderer.fill(255, 100 - infectionLoad * 5, 100);
        } else {
            float brightness = 155 + properties.get("resistance");
            renderer.fill(100, 100, brightness, 200);
        }

        // Hosts look like big cubes
        renderer.box(scale * 1.5f);
        renderer.popMatrix();
    }
}