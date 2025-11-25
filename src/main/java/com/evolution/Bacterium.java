package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;

public class Bacterium extends Agent {

    public Bacterium(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("virulence", (float) (10 + Math.random() * 80));
        this.data.put("energy", 600.0f); // Increased start energy (was 400) to compensate for worse eyesight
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
            // 1. HUNTING LOGIC (Reduced Range)
            // Range reduced to 8.0 (was 15.0) to prevent "God Mode" in small worlds
            Agent target = findNearestHost(me, world, 8.0f);

            if (target != null) {
                int dx = Integer.compare(target.x, me.x);
                int dy = Integer.compare(target.y, me.y);
                int dz = Integer.compare(target.z, me.z);
                if (Math.random() < 0.15)
                    me.moveRandom(); // 15% noise/error in movement
                else
                    me.move(dx, dy, dz);
            } else {
                me.moveRandom();
            }

            // 2. Metabolic Cost
            float energy = (float) me.data.get("energy");
            // Standard move cost. If tracking, cost is implicit in time spent.
            energy -= 1.5f;
            me.data.put("energy", energy);

            if (energy <= 0) {
                me.remove = true;
                return;
            }

            // 3. Infection Logic
            for (Agent other : world.population) {
                if (other instanceof HostCell && !other.remove) {
                    if (me.dist(other) <= 1.5) {
                        float myVirulence = (float) me.data.get("virulence");
                        if (((HostCell) other).tryInfect(myVirulence)) {
                            // Reward: If we infect, we might reproduce immediately or just survive?
                            // For now, the bacterium is "consumed" to enter the host.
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

            for (Agent a : world.population) {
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