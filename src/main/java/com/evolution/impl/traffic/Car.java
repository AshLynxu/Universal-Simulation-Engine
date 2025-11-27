package com.evolution.impl.traffic;

import processing.core.PApplet;
import com.evolution.core.Agent;
import com.evolution.core.SimSettings;
import com.evolution.core.World;

public class Car extends Agent {

    public Car(PApplet p, World world, int x, int y, int z) {
        super(p, world, x, y, z);

        // Plug in the brain
        this.behaviors.add(new TrafficRules());

        // Metadata (Optional, for future UI)
        this.data.put("type", "Taxi");
    }

    @Override
    public void drawBatch(PApplet renderer) {
        float scale = SimSettings.CELL_SIZE;

        // Draw a Yellow Taxi
        int c = renderer.color(255, 200, 0);

        // We make the car slightly smaller (0.8 scale) so we can see the "gaps" in
        // traffic
        drawCube(renderer, visualPos.x, visualPos.y, visualPos.z, scale * 0.8f, c);
    }

    @Override
    public void drawLegacy(PApplet renderer) {
        drawBatch(renderer);
    }
}