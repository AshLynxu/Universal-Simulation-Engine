package com.evolution;

import processing.core.PApplet;
import java.util.List;

public class HostCell extends Agent {

    int infectionLoad = 0; // How many bacteria are inside?

    public HostCell(PApplet p, float x, float y, float z, int w, int h, int d) {
        super(p, x, y, z, w, h, d);
        this.size = 40; // Much bigger
        this.vel.mult(0.2f); // Move slow

        // Biological Properties
        this.properties.put("resistance", (float) (Math.random() * 100)); // Armor
        this.properties.put("regen", 0.1f);
    }

    @Override
    public void update(List<Agent> others) {
        move();

        // 1. Natural Regeneration
        if (infectionLoad == 0 && health < 100) {
            health += properties.get("regen");
        }

        // 2. Infection Logic
        if (infectionLoad > 0) {
            // Bacteria multiply inside!
            if (Math.random() < 0.05 * infectionLoad) {
                infectionLoad++;
            }

            // Damage from infection
            health -= (infectionLoad * 0.5);

            // LYSIS (Bursting)
            if (health <= 0) {
                dieAndBurst();
            }
        }
    }

    private void dieAndBurst() {
        this.dead = true;
        // Spawn 5-10 new bacteria from the wreckage
        int count = Math.max(5, infectionLoad);
        for (int i = 0; i < count; i++) {
            // Inherit nothing for now (fresh spawn), or could inherit attacker traits
            Bacterium b = new Bacterium(p, pos.x, pos.y, pos.z, boundsX, boundsY, boundsZ);
            offspring.add(b);
        }
    }

    // Called by bacteria to try and enter
    public boolean tryInfect(float virulence) {
        float resistance = properties.get("resistance");

        // Evolution: If Virulence > Resistance, infection succeeds
        // We add some randomness so weak bacteria sometimes get lucky
        if (virulence + Math.random() * 20 > resistance) {
            infectionLoad++;
            return true; // Success
        }
        return false; // Blocked by immune system
    }

    @Override
    public void display() {
        if (p == null)
            return;

        p.pushMatrix();
        p.translate(pos.x, pos.y, pos.z);
        p.noStroke();

        // Visualizing Infection:
        if (infectionLoad > 0) {
            // Turn RED/SICK if infected
            p.fill(255, 100 - infectionLoad * 5, 100);
        } else {
            // Blue/White if healthy
            float brightness = 155 + properties.get("resistance");
            p.fill(100, 100, brightness, 200);
        }

        p.sphere(size);
        p.popMatrix();
    }
}