package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;
import java.util.List;

public class HostCell extends Agent {

    int infectionLoad = 0;
    int age = 0;
    final int GLOBAL_CAP = 1000;

    public HostCell(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        // Default random genetics (for the very first generation)
        this.data.put("resistance", (float) (Math.random() * 100));
        this.data.put("health", 100.0f);
        this.behaviors.add(new HostBehavior());
    }

    public boolean tryInfect(float virulence) {
        float res = (float) data.get("resistance");

        // EVOLUTIONARY PRESSURE:
        // High virulence beats resistance.
        if (virulence + Math.random() * 20 > res) {
            infectionLoad++;

            // STORE GENETICS: The virus injects its RNA/DNA.
            // We overwrite previous strain (Simplified: dominant strain takes over)
            this.data.put("viral_rna", virulence);

            return true;
        }
        return false;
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

        if (infectionLoad > 0) {
            renderer.fill(255, 100 - infectionLoad * 5, 100);
        } else {
            float res = (float) data.get("resistance");
            renderer.fill(100, 100, 155 + res, 200);
        }
        renderer.box(scale * 1.5f);
        renderer.popMatrix();
    }

    class HostBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            age++;

            // 1. REPRODUCTION (INHERITANCE)
            if (infectionLoad == 0 && world.population.size() < GLOBAL_CAP) {
                if (Math.random() < 0.015) {
                    int neighbors = countNeighbors(me, world);
                    if (neighbors < 3) {
                        tryReproduce(me, world);
                    }
                }
            }

            // 2. Old Age
            if (age > 1200 && Math.random() < 0.01) {
                me.remove = true;
                return;
            }

            // 3. Movement
            if (Math.random() < 0.05)
                me.moveRandom();

            // 4. Disease Progression
            float hp = (float) me.data.get("health");
            if (infectionLoad > 0) {
                if (Math.random() < 0.05 * infectionLoad)
                    infectionLoad++;

                hp -= (infectionLoad * 0.5);
                me.data.put("health", hp);

                // DEATH & MUTATION
                if (hp <= 0) {
                    me.remove = true;
                    int count = 2 + (int) (Math.random() * 3);

                    // Retrieve the viral RNA stored during infection
                    float parentVirulence = (float) me.data.getOrDefault("viral_rna", 50.0f);

                    for (int i = 0; i < count; i++) {
                        Bacterium bac = new Bacterium(p, world, x, y, z);

                        // EVOLUTION: Child mutates based on parent strain
                        // 30% chance to mutate by +/- 5.0
                        float newVirulence = me.mutate(parentVirulence, 0.3f, 5.0f);
                        bac.data.put("virulence", newVirulence);

                        me.spawnQueue.add(bac);
                    }
                }
            }
        }

        private int countNeighbors(Agent me, World world) {
            List<Agent> neighbors = world.getAgentsNearby(me, 2.5f);
            int count = 0;
            for (Agent a : neighbors) {
                if (a != me && me.dist(a) < 2.5)
                    count++;
            }
            return count;
        }

        private void tryReproduce(Agent me, World world) {
            int[][] dirs = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
            int attempts = 0;
            while (attempts < 6) {
                int[] d = dirs[(int) (Math.random() * dirs.length)];
                int nx = me.x + d[0];
                int ny = me.y + d[1];
                int nz = me.z + d[2];

                if (nx >= 0 && nx < world.width && ny >= 0 && ny < world.height && nz <= 0 && nz > -world.depth) {
                    if (!world.isOccupied(nx, ny, nz)) {
                        HostCell child = new HostCell(p, world, nx, ny, nz);

                        // EVOLUTION: Inherit Resistance
                        float parentRes = (float) me.data.get("resistance");
                        // 30% chance to mutate resistance by +/- 5.0
                        child.data.put("resistance", me.mutate(parentRes, 0.3f, 5.0f));

                        me.spawnQueue.add(child);
                        return;
                    }
                }
                attempts++;
            }
        }
    }
}