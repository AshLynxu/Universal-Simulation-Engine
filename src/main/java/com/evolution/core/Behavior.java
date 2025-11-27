package com.evolution.core;

public interface Behavior {
    // A generic behavior takes the agent and the world state
    // It can read/write to agent.data and query the world
    void apply(Agent me, World world);
}