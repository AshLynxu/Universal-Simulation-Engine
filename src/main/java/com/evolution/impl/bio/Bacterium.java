package com.evolution.impl.bio;

import processing.core.PApplet;

import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.SimSettings;
import com.evolution.core.World;

import java.util.List;

public class Bacterium extends Agent {

    int offset;
    int targetDx = 0, targetDy = 0, targetDz = 0;
    boolean dormant = false;

    public Bacterium(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("virulence", (float) (10 + Math.random() * 80));
        this.data.put("energy", 600.0f);
        this.behaviors.add(new PredatorBehavior());
        this.offset = (int) (Math.random() * 4);
    }

    @Override
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        float v = (float) data.get("virulence");
        float energyPct = (float) data.getOrDefault("energy", 0.0f) / 600.0f;

        int r = (int) (v * 2.5f * energyPct);
        int g = (int) ((255 - (v * 2)) * energyPct);
        int b = (int) (100 * energyPct);

        if (dormant) {
            r /= 2;
            g /= 2;
            b /= 2;
        }

        int color = renderer.color(r, g, b);
        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 0.6f, color);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        drawBatch(renderer);
    }

    class PredatorBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {

            float energy = (float) me.data.get("energy");

            // 1. DORMANCY LOGIC
            if (energy < 150.0f) {
                dormant = true;
                energy -= 0.1f;

                // EVOLUTIONARY DRIFT (Fix for extinction):
                // Even while sleeping, bacteria mutate to try and match potential new hosts.
                // 2% chance per tick to shift virulence slightly.
                if (Math.random() < 0.02) {
                    float currentV = (float) me.data.get("virulence");
                    // Mutate towards higher virulence generally to break walls
                    float drift = (float) (Math.random() * 4.0 - 1.0); // Bias +1.0
                    me.data.put("virulence", currentV + drift);
                }

            } else {
                dormant = false;
            }

            if (dormant) {
                Agent food = findNearestHost(me, world, 4.0f);

                if (food != null) {
                    dormant = false;
                    if (energy < 50)
                        energy = 50;

                    // WAKE UP BOOST (Fix for extinction):
                    // If we woke up, it means we smell food. Adapt immediately to it.
                    // We take a gamble: Shift virulence closer to what might be needed.
                    float myV = (float) me.data.get("virulence");
                    me.data.put("virulence", myV + 5.0f); // Aggressive spike upon waking

                } else {
                    me.data.put("energy", energy);
                    if (energy <= 0)
                        me.remove = true;
                    tryInfectContact(me, world);
                    return;
                }
            }

            // 2. HUNTING
            if ((world.tickCount + offset) % 4 == 0) {
                Agent target = findNearestHost(me, world, 8.0f);
                if (target != null) {
                    targetDx = Integer.compare(target.x, me.x);
                    targetDy = Integer.compare(target.y, me.y);
                    targetDz = Integer.compare(target.z, me.z);
                    if (Math.random() < 0.15) {
                        targetDx = (int) (Math.random() * 3) - 1;
                        targetDy = (int) (Math.random() * 3) - 1;
                        targetDz = (int) (Math.random() * 3) - 1;
                    }
                } else {
                    targetDx = (int) (Math.random() * 3) - 1;
                    targetDy = (int) (Math.random() * 3) - 1;
                    targetDz = (int) (Math.random() * 3) - 1;
                }
            }

            me.move(targetDx, targetDy, targetDz);

            // 3. METABOLISM
            energy -= 1.5f;
            me.data.put("energy", energy);

            if (energy <= 0) {
                me.remove = true;
                return;
            }

            // 4. INFECTION
            tryInfectContact(me, world);
        }

        private void tryInfectContact(Agent me, World world) {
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