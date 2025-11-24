package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        // Store biology stats in generic map
        this.data.put("virulence", (float) (10 + Math.random() * 80));

        // Add "Predator" behavior
        this.behaviors.add(new PredatorBehavior());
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

        float v = (float) data.get("virulence");
        renderer.fill(v * 2.5f, 255 - (v * 2), 100); // Green/Red gradient
        renderer.box(scale * 0.6f);
        renderer.popMatrix();
    }

    class PredatorBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            me.moveRandom(); // Standard movement

            // Check interactions
            for (Agent other : world.population) {
                // Must check type safely
                if (other instanceof HostCell && !other.remove) {
                    if (me.dist(other) <= 1.5) {
                        float myVirulence = (float) me.data.get("virulence");
                        // Call method on Host
                        if (((HostCell) other).tryInfect(myVirulence)) {
                            me.remove = true; // Entered host
                        }
                    }
                }
            }
        }
    }
}