package com.evolution.impl;

import processing.core.PApplet;
import com.evolution.core.World;

// IMPORTS FOR ALL AGENTS
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;
import com.evolution.impl.traffic.Car;

public class AgentSpawner {

    /**
     * Centralized method to spawn agents by name.
     * Handles specific initialization logic (like grid alignment for Cars).
     */
    public static void spawn(String type, int count, World world, PApplet p) {

        System.out.println("Spawner: creating " + count + " " + type);

        switch (type) {
            case "Bacterium":
                world.spawnRandom((x, y, z) -> new Bacterium(p, world, x, y, z), count);
                break;

            case "Host Cell":
                world.spawnRandom((x, y, z) -> new HostCell(p, world, x, y, z), count);
                break;

            case "Voter":
                world.spawnRandom((x, y, z) -> new Voter(p, world, x, y, z), count);
                break;

            case "Car":
                // Encapsulated Traffic Logic: Snap to grid
                world.spawnRandom((x, y, z) -> {
                    int rx = (x / 2) * 2;
                    int ry = (y / 2) * 2;
                    return new Car(p, world, rx, ry, 0);
                }, count);
                break;

            default:
                System.err.println("Unknown agent type: " + type);
                break;
        }
    }

    // Optional: Return list of available types for the UI dropdown to use
    // dynamically
    public static String[] getAvailableTypes() {
        return new String[] { "Bacterium", "Host Cell", "Voter", "Car" };
    }
}