package com.evolution.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.LinkedList;

public class TrafficGraphPanel extends JPanel {

    private List<int[]> history;
    private final int MAX_HISTORY = 100;

    // Vibrant colors for up to 4 roads
    private final Color[] COLORS = {
            new Color(255, 50, 50), // Red
            new Color(50, 255, 50), // Green
            new Color(50, 100, 255), // Blue
            new Color(255, 255, 50) // Yellow
    };

    public TrafficGraphPanel() {
        this.history = null; // No data initially
        setBackground(new Color(20, 20, 20));
        setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Color.GRAY),
                "Selected Intersection Load",
                javax.swing.border.TitledBorder.LEFT,
                javax.swing.border.TitledBorder.TOP,
                new Font("Arial", Font.BOLD, 12),
                Color.WHITE));
        setPreferredSize(new Dimension(800, 200));
    }

    public void setHistory(List<int[]> data) {
        if (data == null) {
            this.history = null;
        } else {
            // Copy data to avoid concurrent mod exceptions issues if possible,
            // though Swing runs on EDT, data comes from Sim thread.
            // For visualization, a direct reference is risky but fast.
            // Let's shallow copy the list structure.
            synchronized (data) {
                this.history = new LinkedList<>(data);
            }
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (history == null || history.isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("No Traffic Light Selected", 10, getHeight() / 2);
            return;
        }

        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        // Data format: last element is active state, rest are queues
        int lanes = history.get(0).length - 1;

        int maxVal = 1;
        // Find max
        for (int[] point : history) {
            for (int i = 0; i < lanes; i++) {
                maxVal = Math.max(maxVal, point[i]);
            }
        }
        maxVal = (int) (maxVal * 1.2); // +20% padding
        if (maxVal < 5)
            maxVal = 5;

        double xStep = (double) w / (Math.max(1, history.size() - 1));

        // 1. Draw Timing Background (Vertical Regions)
        for (int i = 0; i < history.size() - 1; i++) {
            int state = history.get(i)[lanes]; // Last element
            if (state >= 0 && state < lanes) {
                int x1 = (int) (i * xStep);
                int x2 = (int) ((i + 1) * xStep) + 1;

                Color c = COLORS[state % COLORS.length];
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 40)); // Low Alpha
                g2.fillRect(x1, 0, x2 - x1, h);
            }
        }

        // 2. Draw Grid
        g2.setColor(new Color(50, 50, 50));
        g2.drawLine(0, h - 20, w, h - 20); // X-axis roughly

        // 3. Draw Series
        for (int l = 0; l < lanes; l++) {
            drawSeries(g2, l, w, h, maxVal);
        }

        // 4. Legend & Explanation
        drawLegend(g2, w, h, lanes);
    }

    private void drawLegend(Graphics2D g2, int w, int h, int lanes) {
        int lx = w - 160;
        int ly = 20;

        // Bg for legend
        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRect(lx - 10, ly - 10, 160, (lanes * 15) + 60);

        for (int l = 0; l < lanes; l++) {
            g2.setColor(COLORS[l % COLORS.length]);
            g2.fillRect(lx, ly + (l * 15), 10, 10);

            // Draw faint box to show it matches background
            g2.setColor(new Color(COLORS[l % COLORS.length].getRed(), COLORS[l].getGreen(), COLORS[l].getBlue(), 100));
            g2.drawRect(lx, ly + (l * 15), 10, 10);

            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Arial", Font.PLAIN, 10));
            g2.drawString("Lane " + l + " Load", lx + 15, ly + (l * 15) + 10);
        }

        // Explanation
        int ey = ly + (lanes * 15) + 20;
        g2.setColor(Color.LIGHT_GRAY);
        g2.drawString("* Shaded Region =", lx, ey);
        g2.drawString("  Active Green Light", lx, ey + 12);

        g2.drawString("Y: Queue Size", 10, 20);
    }

    private void drawSeries(Graphics2D g2, int laneIndex, int w, int h, int max) {
        g2.setColor(COLORS[laneIndex % COLORS.length]);
        g2.setStroke(new BasicStroke(2f));

        // Shadow for readability
        // g2.setStroke(new BasicStroke(4f));
        // g2.setColor(new Color(0,0,0,100));
        // ... draw shadow path ...

        double xStep = (double) w / (Math.max(1, history.size() - 1));

        for (int i = 1; i < history.size(); i++) {
            int val1 = history.get(i - 1)[laneIndex];
            int val2 = history.get(i)[laneIndex];

            int x1 = (int) ((i - 1) * xStep);
            int y1 = h - (int) ((val1 / (double) max) * (h - 30)) - 10;
            int x2 = (int) (i * xStep);
            int y2 = h - (int) ((val2 / (double) max) * (h - 30)) - 10;

            g2.drawLine(x1, y1, x2, y2);
        }
    }
}