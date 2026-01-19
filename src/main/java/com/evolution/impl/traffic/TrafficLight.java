package com.evolution.impl.traffic;

import processing.core.PApplet;
import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.World;
import com.evolution.core.SimSettings;

public class TrafficLight extends Agent {

    // 0 = Red, 1 = Green
    // (We skip yellow for simplicity in this version, but you can add it)
    public int state = 0;

    public int timer = 0;
    public int interval = 300; // ~5 seconds at 60tps

    public TrafficLight(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);
        this.behaviors.add(new LightCycle());

        // Randomize start so they don't all switch in sync
        this.timer = (int) (Math.random() * interval);
        this.state = (Math.random() < 0.5) ? 0 : 1;

        // Static agents don't need to move/update as often, but we need the timer.
        // We set a flag 'isStatic' implicitly by not giving it movement behaviors.
    }

    @Override
    public void drawBatch(PApplet r) {
        float scale = SimSettings.CELL_SIZE;
        int c;
        if (state == 0)
            c = r.color(255, 0, 0); // Red
        else
            c = r.color(0, 255, 0); // Green

        // Draw a smaller box floating significantly above road (z - 1.5)
        // Note: In our coord system, negative Z is "Up" visually
        drawCube(r, visualPos.x, visualPos.y, visualPos.z - (scale * 1.5f), scale * 0.5f, c);

        // Draw a "Pole" (Thin line down to ground)
        if (r.g.is3D()) {
            // We can't batch lines easily in QUADS, so we might skip the pole
            // or draw a thin box
            drawCube(r, visualPos.x, visualPos.y, visualPos.z - (scale * 0.75f), scale * 0.1f, r.color(50));
        }
    }

    @Override
    public void drawLegacy(PApplet r) {
        drawBatch(r);
    }

    class LightCycle implements Behavior {
        @Override
        public void apply(Agent me, World world) {
            timer++;
            if (timer > interval) {
                timer = 0;
                state = (state == 0) ? 1 : 0; // Toggle
            }
        }
    }
}