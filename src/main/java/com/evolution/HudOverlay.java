package com.evolution;

import processing.core.PApplet;
import static processing.core.PConstants.*;

public class HudOverlay {

    public static void draw(PApplet p, float fps, double gpuTime, double cpuTime, boolean batchMode) {
        p.noLights();
        p.hint(p.DISABLE_DEPTH_TEST);

        // --- 1. Top Left Stats ---
        p.fill(255);
        p.textSize(14);
        p.textAlign(p.LEFT, p.BASELINE);

        int y = 20;
        p.text("FPS: " + (int) fps + " | TPS: 64", 20, y);
        y += 20;

        if (batchMode) {
            p.fill(100, 255, 100);
            p.text("Mode: BATCH (Fast)", 20, y);
        } else {
            p.fill(255, 100, 100);
            p.text("Mode: LEGACY (Slow)", 20, y);
        }
        y += 20;

        p.fill(200);
        p.text(String.format("Draw Time (GPU): %.2f ms", gpuTime), 20, y);
        y += 20;

        if (cpuTime > 10.0)
            p.fill(255, 100, 100);
        else
            p.fill(200);
        p.text(String.format("Logic Time (CPU): %.2f ms", cpuTime), 20, y);
        y += 20;

        p.fill(150);
        p.text("[Press 'B' to toggle Render Mode]", 20, y);

        // --- 2. Bottom Left Legend ---
        drawLegend(p);

        p.hint(p.ENABLE_DEPTH_TEST);
    }

    private static void drawLegend(PApplet p) {
        int x = 20;

        // Dynamic layout constants
        int padding = 10;
        int lineHeight = 20;
        int groupGap = 30;
        int iconSize = 15;

        // Calculate content height: 2 full groups + last group (title + icon row)
        // (Title + Row + Gap) * 2 + (Title + Row + IconHeight)
        int contentHeight = (lineHeight + groupGap) * 2 + (lineHeight + iconSize);
        int boxHeight = contentHeight + (padding * 2);

        // Position 'y' (start of text) so the box sits 20px from the bottom
        int bottomMargin = 20;
        int y = p.height - boxHeight - bottomMargin + padding;

        p.fill(0, 0, 0, 150);
        p.noStroke();
        p.rect(x - padding, y - padding, 240, boxHeight);

        p.textSize(12);
        p.textAlign(p.LEFT, p.CENTER);

        // Bacteria
        p.fill(255);
        p.text("Bacteria (Virulence)", x, y);
        y += 20;
        p.fill(50, 255, 50);
        p.rect(x, y, 15, 15);
        p.fill(200);
        p.text("Weak", x + 25, y + 7);
        p.fill(255, 50, 50);
        p.rect(x + 90, y, 15, 15);
        p.fill(200);
        p.text("Strong", x + 115, y + 7);
        y += 30;

        // Hosts
        p.fill(255);
        p.text("Host Cells (Health)", x, y);
        y += 20;
        p.fill(100, 100, 255);
        p.rect(x, y, 15, 15);
        p.fill(200);
        p.text("Healthy", x + 25, y + 7);
        p.fill(255, 100, 100);
        p.rect(x + 90, y, 15, 15);
        p.fill(200);
        p.text("Infected", x + 115, y + 7);
        y += 30;

        // Voters
        p.fill(255);
        p.text("Voters (Opinion)", x, y);
        y += 20;
        p.fill(0, 100, 255);
        p.rect(x, y, 15, 15);
        p.fill(200);
        p.text("Left", x + 25, y + 7);
        p.fill(255, 50, 0);
        p.rect(x + 90, y, 15, 15);
        p.fill(200);
        p.text("Right", x + 115, y + 7);
    }
}