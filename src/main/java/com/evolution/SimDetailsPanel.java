package com.evolution;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class SimDetailsPanel extends JPanel {

    private String simId;
    private World world;
    private Object lock;
    private JTabbedPane parentTabs;
    private Timer refreshTimer;

    // UI Components
    private JLabel populationLabel;
    private JLabel bacterialStatsLabel;
    private JLabel hostStatsLabel;
    private JLabel voterStatsLabel;

    // Visual Bars
    private JProgressBar leftOpinionBar; // Blue
    private JProgressBar rightOpinionBar; // Red
    private JProgressBar healthBar; // Green

    // Graphing
    private GraphPanel graphPanel;
    private List<int[]> history; // Stores [bac, host, voter]
    private final int MAX_HISTORY = 300;

    public SimDetailsPanel(String id, World w, Object lock, JTabbedPane tabs) {
        this.simId = id;
        this.world = w;
        this.lock = lock;
        this.parentTabs = tabs;
        this.history = new ArrayList<>();

        setLayout(new BorderLayout());
        setBackground(new Color(40, 40, 45));

        // --- Header ---
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(30, 30, 35));
        header.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Details: " + simId);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        title.setForeground(Color.WHITE);

        JButton closeBtn = new JButton("Close Tab");
        closeBtn.addActionListener(e -> closeTab());

        header.add(title, BorderLayout.WEST);
        header.add(closeBtn, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // --- Content Wrapper (Scrollable) ---
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(new Color(40, 40, 45));
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // 1. Stats Text
        populationLabel = createLabel("Population: Loading...");
        content.add(populationLabel);
        content.add(Box.createVerticalStrut(15));

        // 2. The Graph
        content.add(createHeader("Population History (Green=Bac, Blue=Host, Orange=Voter)"));
        graphPanel = new GraphPanel();
        graphPanel.setPreferredSize(new Dimension(600, 150));
        graphPanel.setMaximumSize(new Dimension(2000, 150)); // Fix height
        content.add(graphPanel);
        content.add(Box.createVerticalStrut(15));

        // 3. Biology Stats
        content.add(createHeader("Biology Analysis"));
        bacterialStatsLabel = createLabel("Bacteria: ...");
        content.add(bacterialStatsLabel);
        hostStatsLabel = createLabel("Hosts: ...");
        content.add(hostStatsLabel);

        content.add(Box.createVerticalStrut(5));
        JLabel hLabel = createLabel("Global Host Health:");
        hLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        content.add(hLabel);

        healthBar = new JProgressBar(0, 100);
        healthBar.setForeground(new Color(50, 200, 50));
        healthBar.setBackground(new Color(20, 20, 20));
        healthBar.setStringPainted(true);
        content.add(healthBar);

        content.add(Box.createVerticalStrut(20));

        // 4. Politics Stats
        content.add(createHeader("Political Polarization"));
        voterStatsLabel = createLabel("Voters: ...");
        content.add(voterStatsLabel);

        content.add(Box.createVerticalStrut(5));

        JLabel lLabel = createLabel("Left Wing (Liberal) Share:");
        lLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        content.add(lLabel);
        leftOpinionBar = new JProgressBar(0, 100);
        leftOpinionBar.setForeground(new Color(50, 100, 255));
        leftOpinionBar.setBackground(new Color(20, 20, 20));
        leftOpinionBar.setStringPainted(true);
        content.add(leftOpinionBar);

        JLabel rLabel = createLabel("Right Wing (Conservative) Share:");
        rLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        content.add(rLabel);
        rightOpinionBar = new JProgressBar(0, 100);
        rightOpinionBar.setForeground(new Color(255, 50, 50));
        rightOpinionBar.setBackground(new Color(20, 20, 20));
        rightOpinionBar.setStringPainted(true);
        content.add(rightOpinionBar);

        add(content, BorderLayout.CENTER);

        // --- Timer ---
        refreshTimer = new Timer(200, e -> updateData());
        refreshTimer.start();
    }

    private JLabel createLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Color.LIGHT_GRAY);
        l.setFont(new Font("Consolas", Font.PLAIN, 14));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel createHeader(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Color.ORANGE);
        l.setFont(new Font("SansSerif", Font.BOLD, 14));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void updateData() {
        if (world == null)
            return;

        int total = 0;
        int bac = 0, host = 0, voter = 0;
        float totalHealth = 0;
        int leftVoters = 0, rightVoters = 0;

        // Thread-safe read (CRITICAL: Must lock to prevent crash)
        synchronized (lock) {
            total = world.population.size();
            for (Agent a : world.population) {
                if (a instanceof Bacterium) {
                    bac++;
                } else if (a instanceof HostCell) {
                    host++;
                    if (a.data.containsKey("health")) {
                        totalHealth += (float) a.data.get("health");
                    }
                } else if (a instanceof Voter) {
                    voter++;
                    if (a.data.containsKey("opinion")) {
                        float op = (float) a.data.get("opinion");
                        if (op < 0)
                            leftVoters++;
                        else
                            rightVoters++;
                    }
                }
            }
        }

        // --- Update Graph History ---
        history.add(new int[] { bac, host, voter });
        if (history.size() > MAX_HISTORY) {
            history.remove(0);
        }
        graphPanel.repaint();

        // Update Labels
        populationLabel.setText(
                "Total Population: " + total + " | World: " + world.width + "x" + world.height + "x" + world.depth);
        bacterialStatsLabel.setText("  Bacteria Count: " + bac);
        hostStatsLabel.setText("  Host Cell Count: " + host);
        voterStatsLabel.setText("  Voter Count:    " + voter);

        // Update Bars
        int avgHealth = (host > 0) ? (int) (totalHealth / host) : 0;
        healthBar.setValue(avgHealth);
        healthBar.setString("Avg Health: " + avgHealth + "%");

        int totalV = leftVoters + rightVoters;
        if (totalV > 0) {
            int leftPct = (int) ((leftVoters / (float) totalV) * 100);
            int rightPct = (int) ((rightVoters / (float) totalV) * 100);

            leftOpinionBar.setValue(leftPct);
            leftOpinionBar.setString(leftPct + "%");

            rightOpinionBar.setValue(rightPct);
            rightOpinionBar.setString(rightPct + "%");
        } else {
            leftOpinionBar.setValue(0);
            rightOpinionBar.setValue(0);
        }
    }

    private void closeTab() {
        refreshTimer.stop();
        parentTabs.remove(this);
    }

    // --- Custom Graph Component ---
    private class GraphPanel extends JPanel {
        public GraphPanel() {
            setBackground(new Color(20, 20, 20));
            setBorder(BorderFactory.createLineBorder(Color.GRAY));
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

            // Find Max for scaling
            for (int[] point : history) {
                maxVal = Math.max(maxVal, Math.max(point[0], Math.max(point[1], point[2])));
            }
            maxVal = (int) (maxVal * 1.1); // Add 10% padding

            // Draw Grid lines
            g2.setColor(new Color(50, 50, 50));
            g2.drawLine(0, h / 2, w, h / 2);
            g2.drawLine(0, h / 4, w, h / 4);
            g2.drawLine(0, h * 3 / 4, w, h * 3 / 4);

            // Draw Lines
            drawSeries(g2, 0, Color.GREEN, w, h, maxVal); // Bacteria
            drawSeries(g2, 1, new Color(50, 150, 255), w, h, maxVal); // Host (Light Blue)
            drawSeries(g2, 2, Color.ORANGE, w, h, maxVal); // Voter
        }

        private void drawSeries(Graphics2D g2, int index, Color c, int w, int h, int max) {
            g2.setColor(c);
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
}