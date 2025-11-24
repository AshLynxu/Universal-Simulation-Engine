package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;

public class Voter extends Agent {

    public Voter(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);

        // State: Opinion from -1.0 (Left/Blue) to 1.0 (Right/Red)
        this.data.put("opinion", (float) (Math.random() * 2.0 - 1.0));

        // Behavior: Move towards similar opinions
        this.behaviors.add(new SocialClustering());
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

        // Color based on Opinion
        float op = (float) data.get("opinion");
        if (op < 0) {
            renderer.fill(0, 100, 255, 100 + Math.abs(op) * 155); // Blue
        } else {
            renderer.fill(255, 50, 0, 100 + Math.abs(op) * 155); // Red
        }

        renderer.box(scale * 0.8f);
        renderer.popMatrix();
    }

    // Logic: Move towards like-minded people
    class SocialClustering implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            // Random movement to prevent freezing and encourage mixing
            if (Math.random() < 0.1) {
                me.moveRandom();
                return;
            }

            float myOp = (float) me.data.get("opinion");
            int bestDx = 0, bestDy = 0, bestDz = 0;
            float bestComfort = -999;

            // Check all 6 directions + stay still
            int[][] dirs = { { 0, 0, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 },
                    { 0, 0, -1 } };

            for (int[] d : dirs) {
                int tx = me.x + d[0];
                int ty = me.y + d[1];
                int tz = me.z + d[2];

                float comfort = 0;
                for (Agent a : world.population) {
                    if (a == me)
                        continue;

                    // Check local neighborhood
                    if (Math.abs(tx - a.x) + Math.abs(ty - a.y) + Math.abs(tz - a.z) < 3) {
                        if (a.data.containsKey("opinion")) {
                            float otherOp = (float) a.data.get("opinion");
                            float diff = Math.abs(myOp - otherOp);

                            // If similar (diff < 0.5), we like it. If opposite, we hate it.
                            if (diff < 0.5)
                                comfort += 1.0;
                            else
                                comfort -= 2.0;
                        }
                    }
                }

                if (comfort > bestComfort) {
                    bestComfort = comfort;
                    bestDx = d[0];
                    bestDy = d[1];
                    bestDz = d[2];
                }
            }
            me.move(bestDx, bestDy, bestDz);
        }
    }
}