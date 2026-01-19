package com.evolution.impl;

import processing.core.PApplet;
import com.evolution.core.World;
import com.evolution.core.Agent;

import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;
import com.evolution.impl.traffic.Car;
import com.evolution.impl.traffic.TrafficLight;

public class AgentSpawner {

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
                world.spawnRandom((x, y, z) -> {
                    int rx = x, ry = y;
                    if (!world.hasTerrain) {
                        rx = (x / 2) * 2;
                        ry = (y / 2) * 2;
                    }
                    return new Car(p, world, rx, ry, 0);
                }, count);
                break;
            case "TrafficLight":
                world.spawnRandom((x, y, z) -> new TrafficLight(p, world, x, y, z), count);
                break;
            default:
                System.err.println("Unknown agent type: " + type);
                break;
        }
    }

    // Helper for direct spawning (used by OSM Loader)
    public static Agent createDirect(String type, World world, PApplet p, int x, int y, int z) {
        if (type.equals("TrafficLight"))
            return new TrafficLight(p, world, x, y, z);
        return null;
    }

    public static String[] getAvailableTypes() {
        return new String[] { "Bacterium", "Host Cell", "Voter", "Car", "TrafficLight" };
    }
}