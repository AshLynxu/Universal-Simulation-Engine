package com.evolution.ui;

import processing.core.PApplet;
import static processing.core.PConstants.*;

public class HudOverlay {

    public static void draw(PApplet p, float fps, double gpuTime, double cpuTime, boolean batchMode) {
        p.noLights();

        // FIX: Access static constant directly (DISABLE_DEPTH_TEST instead of
        // p.DISABLE_DEPTH_TEST)
        p.hint(DISABLE_DEPTH_TEST);

        // --- 1. Top Left Stats ---
        int statsW = 240;
        int statsH = 110;
        drawStyledBox(p, 20, 20, statsW, statsH);

        p.fill(255);
        p.textSize(14);

        // FIX: Access static constants directly (LEFT, BASELINE)
        p.textAlign(LEFT, BASELINE);

        int y = 45;
        p.text("FPS: " + (int) fps + " | TPS: 64", 35, y);
        y += 20;

        if (batchMode) {
            p.fill(100, 255, 100);
            p.text("Mode: BATCH (Fast)", 35, y);
        } else {
            p.fill(255, 100, 100);
            p.text("Mode: LEGACY (Slow)", 35, y);
        }
        y += 20;

        p.fill(200);
        p.text(String.format("Draw Time (GPU): %.2f ms", gpuTime), 35, y);
        y += 20;

        if (cpuTime > 10.0)
            p.fill(255, 100, 100);
        else
            p.fill(200);
        p.text(String.format("Logic Time (CPU): %.2f ms", cpuTime), 35, y);
        y += 20;

        p.fill(150);
        p.textSize(12);
        p.text("[Press 'B' to toggle Render Mode]", 35, y);

        // --- 2. Bottom Left Legend ---
        drawLegend(p);

        // FIX: Re-enable depth test using static constant
        p.hint(ENABLE_DEPTH_TEST);
    }

    private static void drawLegend(PApplet p) {
        int x = 20;

        int padding = 15;
        int lineHeight = 20;
        int groupGap = 30;
        int iconSize = 15;

        int contentHeight = (lineHeight + groupGap) * 2 + (lineHeight + iconSize);
        int boxHeight = contentHeight + (padding * 2);

        int bottomMargin = 20;
        int y = p.height - boxHeight - bottomMargin;

        drawStyledBox(p, x, y, 240, boxHeight);

        p.textSize(12);

        // FIX: Access static constants directly
        p.textAlign(LEFT, CENTER);

        int tx = x + padding;
        int ty = y + padding + 7;

        // Bacteria
        p.fill(255);
        p.text("Bacteria (Virulence)", tx, ty);
        ty += 20;
        p.fill(50, 255, 50);
        p.rect(tx, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Weak", tx + 25, ty);
        p.fill(255, 50, 50);
        p.rect(tx + 90, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Strong", tx + 115, ty);
        ty += 30;

        // Hosts
        p.fill(255);
        p.text("Host Cells (Health)", tx, ty);
        ty += 20;
        p.fill(100, 100, 255);
        p.rect(tx, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Healthy", tx + 25, ty);
        p.fill(255, 100, 100);
        p.rect(tx + 90, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Infected", tx + 115, ty);
        ty += 30;

        // Voters
        p.fill(255);
        p.text("Voters (Opinion)", tx, ty);
        ty += 20;
        p.fill(0, 100, 255);
        p.rect(tx, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Left", tx + 25, ty);
        p.fill(255, 50, 0);
        p.rect(tx + 90, ty - 7, 15, 15, 4);
        p.fill(200);
        p.text("Right", tx + 115, ty);
    }

    private static void drawStyledBox(PApplet p, int x, int y, int w, int h) {
        p.fill(0, 0, 0, 60);
        p.noStroke();
        p.rect(x + 5, y + 5, w, h, 15);

        p.fill(30, 30, 35, 200);
        p.stroke(100);
        p.strokeWeight(1);
        p.rect(x, y, w, h, 15);
        p.noStroke();
    }
}