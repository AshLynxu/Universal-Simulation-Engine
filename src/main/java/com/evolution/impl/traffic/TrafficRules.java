package com.evolution.impl.traffic;

import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.World;

public class TrafficRules implements Behavior {

    private int direction; // 0=E, 1=W, 2=S, 3=N

    public TrafficRules() {
        this.direction = (int) (Math.random() * 4);
    }

    @Override
    public void apply(Agent me, World world) {
        int dx = 0, dy = 0;
        switch (direction) {
            case 0:
                dx = 1;
                break;
            case 1:
                dx = -1;
                break;
            case 2:
                dy = 1;
                break;
            case 3:
                dy = -1;
                break;
        }

        int targetX = me.x + dx;
        int targetY = me.y + dy;

        // 1. MAP CONSTRAINT: Is the target a road?
        // If world has terrain, we strictly follow it.
        if (world.hasTerrain && !world.isRoad(targetX, targetY, 0)) {
            pickNewValidDirection(me, world);
            return;
        }

        // 2. COLLISION CHECK
        if (world.isOccupied(targetX, targetY, me.z)) {
            // Brake
            if (Math.random() < 0.1)
                pickNewValidDirection(me, world);
        } else {
            me.move(dx, dy, 0);

            // 3. INTERSECTION LOGIC
            // If we can turn left or right onto another road, maybe do it
            if (Math.random() < 0.2) {
                // Check orthogonal directions
                // (Simplified: just pick random and see if it sticks next frame)
                pickNewValidDirection(me, world);
            }
        }
    }

    private void pickNewValidDirection(Agent me, World world) {
        // Try to find a direction that leads to a road
        int[] dirs = { 0, 1, 2, 3 };
        // Shuffle simple (or just random pick)
        int pick = (int) (Math.random() * 4);

        // Basic lookahead
        for (int i = 0; i < 4; i++) {
            int d = (pick + i) % 4;
            int tx = me.x, ty = me.y;
            if (d == 0)
                tx++;
            else if (d == 1)
                tx--;
            else if (d == 2)
                ty++;
            else if (d == 3)
                ty--;

            if (world.isRoad(tx, ty, 0)) {
                this.direction = d;
                return;
            }
        }
    }
}