package com.evolution;

import processing.core.PApplet;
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
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        float v = (float) data.get("virulence");
        float energyPct = (float) data.getOrDefault("energy", 0.0f) / 600.0f;

        int r = (int) (v * 2.5f * energyPct);
        int g = (int) ((255 - (v * 2)) * energyPct);
        int b = (int) (100 * energyPct);
        int color = renderer.color(r, g, b);

        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 0.6f, color);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        renderer.pushMatrix();
        renderer.translate(visualPos.x, visualPos.y, visualPos.z);
        renderer.noStroke();

        float v = (float) data.get("virulence");
        float energyPct = (float) data.getOrDefault("energy", 0.0f) / 600.0f;

        renderer.fill(v * 2.5f * energyPct, (255 - (v * 2)) * energyPct, 100 * energyPct);
        renderer.box(scale * 0.6f);
        renderer.popMatrix();
    }

    class PredatorBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {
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

            float energy = (float) me.data.get("energy");
            energy -= 1.5f;
            me.data.put("energy", energy);

            if (energy <= 0) {
                me.remove = true;
                return;
            }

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