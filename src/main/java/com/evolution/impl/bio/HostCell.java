package com.evolution.impl.bio;

import processing.core.PApplet;

import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.SimSettings;
import com.evolution.core.World;

import java.util.List;

public class HostCell extends Agent {

    int infectionLoad = 0;
    int age = 0;
    final int GLOBAL_CAP = 1000;
    int offset;

    // NEW: Stress tracking
    boolean underAttack = false;

    public HostCell(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("resistance", (float) (Math.random() * 100));
        this.data.put("health", 100.0f);
        this.behaviors.add(new HostBehavior());
        this.offset = (int) (Math.random() * 10);
    }

    public boolean tryInfect(float virulence) {
        float res = (float) data.get("resistance");
        if (virulence + Math.random() * 30 > res) {
            infectionLoad++;
            this.data.put("viral_rna", virulence);
            // Mark as under attack!
            this.underAttack = true;
            return true;
        }
        return false;
    }

    @Override
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        int c;
        if (infectionLoad > 0) {
            c = renderer.color(255, 100 - infectionLoad * 5, 100);
        } else {
            float res = (float) data.get("resistance");
            c = renderer.color(100, 100, 155 + res, 200);
        }
        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 1.5f, c);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        drawBatch(renderer);
    }

    class HostBehavior implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            age++;

            // 1. REPRODUCTION (Time Sliced)
            if ((world.tickCount + offset) % 10 == 0) {
                if (infectionLoad == 0 && world.population.size() < GLOBAL_CAP) {
                    // Check environment for stress if not already infected
                    if (!underAttack) {
                        checkForPredators(me, world);
                    }

                    if (Math.random() < 0.20) {
                        int neighbors = countNeighbors(me, world);
                        if (neighbors < 5) {
                            tryReproduce(me, world);
                        }
                    }
                }
            }

            // 2. IMMUNE SYSTEM / HEALING
            if (infectionLoad > 0 && Math.random() < 0.05) {
                infectionLoad--;
                // If we heal completely, we are still "alert" (underAttack remains true for a
                // bit)
                // This ensures the next child gets the resistance boost
            }

            // 3. DISEASE PROGRESSION
            float hp = (float) me.data.get("health");
            if (infectionLoad > 0) {
                if (Math.random() < 0.1 * infectionLoad)
                    infectionLoad++;

                hp -= (infectionLoad * 0.5);
                me.data.put("health", hp);

                if (hp <= 0) {
                    me.remove = true;
                    int count = 2 + (int) (Math.random() * 3);
                    float parentVirulence = (float) me.data.getOrDefault("viral_rna", 50.0f);

                    for (int i = 0; i < count; i++) {
                        Bacterium bac = new Bacterium(p, world, x, y, z);
                        float newVirulence = me.mutate(parentVirulence, 0.3f, 5.0f);
                        bac.data.put("virulence", newVirulence);
                        bac.data.put("energy", 800.0f);
                        me.spawnQueue.add(bac);
                    }
                }
            } else {
                // Recovery
                if (hp < 100)
                    me.data.put("health", hp + 0.1f);

                // Reset stress if fully healthy and safe
                if (hp >= 99 && infectionLoad == 0 && Math.random() < 0.01) {
                    underAttack = false;
                }
            }

            // 4. MOVEMENT
            if (Math.random() < 0.05)
                me.moveRandom();
        }

        private void checkForPredators(Agent me, World world) {
            // Quick scan for nearby bacteria to trigger stress response
            List<Agent> nearby = world.getAgentsNearby(me, 4.0f);
            for (Agent a : nearby) {
                if (a instanceof Bacterium) {
                    underAttack = true;
                    return;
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
                        float parentRes = (float) me.data.get("resistance");

                        // --- STRESS-INDUCED MUTATION ---
                        if (underAttack) {
                            // High mutation rate to adapt to threat
                            // 50% chance to shift resistance significantly (+/- 10)
                            child.data.put("resistance", me.mutate(parentRes, 0.5f, 10.0f));
                        } else {
                            // Stable environment: Low/No mutation
                            // 5% chance for small drift (+/- 1)
                            child.data.put("resistance", me.mutate(parentRes, 0.05f, 1.0f));
                        }

                        me.spawnQueue.add(child);
                        return;
                    }
                }
                attempts++;
            }
        }
    }
}