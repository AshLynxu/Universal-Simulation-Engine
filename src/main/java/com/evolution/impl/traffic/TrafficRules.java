package com.evolution.impl.traffic;

import com.evolution.core.Agent;
import com.evolution.core.Behavior;
import com.evolution.core.World;

public class TrafficRules implements Behavior {

    // 0=East (+X), 1=West (-X), 2=South (+Y), 3=North (-Y)
    private int direction;

    public TrafficRules() {
        // Pick a random start direction
        this.direction = (int) (Math.random() * 4);
    }

    @Override
    public void apply(Agent me, World world) {
        // 1. Calculate the target coordinate based on direction
        int dx = 0, dy = 0;

        switch (direction) {
            case 0:
                dx = 1;
                break; // East
            case 1:
                dx = -1;
                break; // West
            case 2:
                dy = 1;
                break; // South
            case 3:
                dy = -1;
                break; // North
        }

        // 2. Look Ahead (Traffic Logic)
        // We check the coordinate we WANT to move to.
        int targetX = me.x + dx;
        int targetY = me.y + dy;
        int targetZ = me.z; // Cars stay on the ground

        // BOUNDARY CHECK: If hitting a wall, turn around immediately
        if (targetX < 0 || targetX >= world.width || targetY < 0 || targetY >= world.height) {
            pickNewDirection();
            return;
        }

        // COLLISION CHECK: Is someone already there?
        if (world.isOccupied(targetX, targetY, targetZ)) {
            // BRAKE! Do not move.
            // Optional: Small chance to get impatient and try turning
            if (Math.random() < 0.05) {
                pickNewDirection();
            }
        } else {
            // ROAD CLEAR: Move forward
            me.move(dx, dy, 0);

            // 3. Intersection Logic
            // If we hit a "grid intersection" (e.g., coordinates divisible by 10),
            // there is a 30% chance we turn onto a new street.
            if (me.x % 10 == 0 && me.y % 10 == 0) {
                if (Math.random() < 0.3) {
                    pickNewDirection();
                }
            }
        }
    }

    private void pickNewDirection() {
        this.direction = (int) (Math.random() * 4);
    }
}