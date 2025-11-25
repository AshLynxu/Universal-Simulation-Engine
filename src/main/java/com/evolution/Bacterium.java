package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;
import java.util.List;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("virulence", (float) (10 + Math.random() * 80));
        this.data.put("energy", 600.0f);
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
        float energyPct = (float) data.get("energy") / 600.0f;
        renderer.fill(v * 2.5f * energyPct, (255 - (v * 2)) * energyPct, 100 * energyPct);

        renderer.box(scale * 0.6f);
        renderer.popMatrix();
    }

    class PredatorBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            // 1. HUNTING LOGIC (Optimized with Spatial Grid)
            Agent target = findNearestHost(me, world, 8.0f);

            if (target != null) {
                int dx = Integer.compare(target.x, me.x);
                int dy = Integer.compare(target.y, me.y);
                int dz = Integer.compare(target.z, me.z);
                if (Math.random() < 0.15)
                    me.moveRandom();
                else
                    me.move(dx, dy, dz);
            } else {
                me.moveRandom();
            }

            // 2. Metabolic Cost
            float energy = (float) me.data.get("energy");
            energy -= 1.5f;
            me.data.put("energy", energy);

            if (energy <= 0) {
                me.remove = true;
                return;
            }

            // 3. Infection Logic (Check VERY close neighbors)
            // Optimization: Only check agents in the immediate 1-block radius
            List<Agent> contacts = world.getAgentsNearby(me, 1.5f);
            for (Agent other : contacts) {
                if (other instanceof HostCell && !other.remove) {
                    if (me.dist(other) <= 1.5) {
                        float myVirulence = (float) me.data.get("virulence");
                        if (((HostCell) other).tryInfect(myVirulence)) {
                            me.remove = true;
                            return;
                        }
                    }
                }
            }
        }

        private Agent findNearestHost(Agent me, World world, float range) {
            Agent best = null;
            float minDist = range;

            // NEW: Only scan neighbors provided by the Grid, not the whole world
            List<Agent> nearby = world.getAgentsNearby(me, range);

            for (Agent a : nearby) {
                if (a instanceof HostCell && !a.remove) {
                    float d = me.dist(a);
                    if (d < minDist) {
                        minDist = d;
                        best = a;
                    }
                }
            }
            return best;
        }
    }
}