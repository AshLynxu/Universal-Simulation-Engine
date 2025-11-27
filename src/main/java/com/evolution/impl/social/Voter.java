package com.evolution.impl.social;

import processing.core.PApplet;

import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.SimSettings;
import com.evolution.core.World;

import java.util.List;

public class Voter extends Agent {

    public Voter(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("opinion", (float) (Math.random() * 2.0 - 1.0));
        this.behaviors.add(new SocialClustering());
    }

    @Override
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        float op = (float) data.get("opinion");
        int c;
        if (op < 0) {
            c = renderer.color(0, 100, 255, 100 + Math.abs(op) * 155);
        } else {
            c = renderer.color(255, 50, 0, 100 + Math.abs(op) * 155);
        }
        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 0.8f, c);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;
        renderer.pushMatrix();
        renderer.translate(visualPos.x, visualPos.y, visualPos.z);
        renderer.noStroke();
        float op = (float) data.get("opinion");
        if (op < 0) {
            renderer.fill(0, 100, 255, 100 + Math.abs(op) * 155);
        } else {
            renderer.fill(255, 50, 0, 100 + Math.abs(op) * 155);
        }
        renderer.box(scale * 0.8f);
        renderer.popMatrix();
    }

    class SocialClustering implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            if (Math.random() < 0.1) {
                me.moveRandom();
                return;
            }

            float myOp = (float) me.data.get("opinion");
            int bestDx = 0, bestDy = 0, bestDz = 0;
            float bestComfort = -999;

            int[][] dirs = { { 0, 0, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 },
                    { 0, 0, -1 } };

            for (int[] d : dirs) {
                int tx = me.x + d[0];
                int ty = me.y + d[1];
                int tz = me.z + d[2];

                float comfort = 0;

                // OPTIMIZED: Use spatial lookup instead of O(N^2) global scan
                // Check radius 3 for neighbors
                List<Agent> neighbors = world.getAgentsNearby(me, 3.0f);

                for (Agent a : neighbors) {
                    if (a == me)
                        continue;
                    // Strict grid check logic
                    if (Math.abs(tx - a.x) + Math.abs(ty - a.y) + Math.abs(tz - a.z) < 3) {
                        if (a.data.containsKey("opinion")) {
                            float otherOp = (float) a.data.get("opinion");
                            float diff = Math.abs(myOp - otherOp);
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