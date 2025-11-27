package com.evolution.ui;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class SimGraphPanel extends JPanel {

    private List<int[]> history;
    private final int MAX_HISTORY = 300;

    // Colors for the 3 lines (Bac, Host, Voter)
    private final Color[] COLORS = { Color.GREEN, new Color(50, 150, 255), Color.ORANGE };

    public SimGraphPanel() {
        this.history = new ArrayList<>();
        setBackground(new Color(20, 20, 20));
        setBorder(BorderFactory.createLineBorder(Color.GRAY));
        setPreferredSize(new Dimension(600, 150));
        setMaximumSize(new Dimension(2000, 150));
    }

    public void addPoint(int bac, int host, int voter) {
        history.add(new int[] { bac, host, voter });
        if (history.size() > MAX_HISTORY) {
            history.remove(0);
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (history.isEmpty())
            return;

        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int maxVal = 10;

        // Auto-scale vertical axis
        for (int[] point : history) {
            maxVal = Math.max(maxVal, Math.max(point[0], Math.max(point[1], point[2])));
        }
        maxVal = (int) (maxVal * 1.1); // +10% padding

        // Draw Grid
        g2.setColor(new Color(50, 50, 50));
        g2.drawLine(0, h / 2, w, h / 2);
        g2.drawLine(0, h / 4, w, h / 4);
        g2.drawLine(0, h * 3 / 4, w, h * 3 / 4);

        // Draw Series
        drawSeries(g2, 0, w, h, maxVal); // Bac
        drawSeries(g2, 1, w, h, maxVal); // Host
        drawSeries(g2, 2, w, h, maxVal); // Voter
    }

    private void drawSeries(Graphics2D g2, int index, int w, int h, int max) {
        g2.setColor(COLORS[index]);
        g2.setStroke(new BasicStroke(2f));

        double xStep = (double) w / (MAX_HISTORY - 1);

        for (int i = 1; i < history.size(); i++) {
            int[] p1 = history.get(i - 1);
            int[] p2 = history.get(i);

            int x1 = (int) ((i - 1) * xStep);
            int y1 = h - (int) ((p1[index] / (double) max) * h);
            int x2 = (int) (i * xStep);
            int y2 = h - (int) ((p2[index] / (double) max) * h);

            g2.drawLine(x1, y1, x2, y2);
        }
    }
}