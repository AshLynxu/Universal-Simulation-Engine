package com.evolution;

import processing.core.PApplet;
import processing.core.PVector;
import com.evolution.core.SimSettings;

public class HostCell extends Agent {

    int infectionLoad = 0;

    public HostCell(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.data.put("resistance", (float) (Math.random() * 100));
        this.data.put("health", 100.0f);

        this.behaviors.add(new HostBehavior());
    }

    public boolean tryInfect(float virulence) {
        float res = (float) data.get("resistance");
        if (virulence + Math.random() * 20 > res) {
            infectionLoad++;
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
            if (Math.random() < 0.1)
                me.moveRandom();

            float hp = (float) me.data.get("health");
            if (infectionLoad > 0) {
                if (Math.random() < 0.05 * infectionLoad)
                    infectionLoad++;
                hp -= (infectionLoad * 0.5);
                me.data.put("health", hp);

                if (hp <= 0) {
                    me.remove = true; // Burst
                    int count = Math.max(5, infectionLoad);
                    for (int i = 0; i < count; i++) {
                        me.spawnQueue.add(new Bacterium(p, world, x, y, z));
                    }
                }
            }
        }
    }
}