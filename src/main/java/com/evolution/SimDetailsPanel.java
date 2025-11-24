package com.evolution;

import javax.swing.*;
import java.awt.*;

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

    public SimDetailsPanel(String id, World w, Object lock, JTabbedPane tabs) {
        this.simId = id;
        this.world = w;
        this.lock = lock;
        this.parentTabs = tabs;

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

        // --- Content ---
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(new Color(40, 40, 45));
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        populationLabel = createLabel("Population: Loading...");
        content.add(populationLabel);
        content.add(Box.createVerticalStrut(15));

        // Biology Section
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

        // Politics Section
        content.add(createHeader("Political Polarization"));
        voterStatsLabel = createLabel("Voters: ...");
        content.add(voterStatsLabel);

        content.add(Box.createVerticalStrut(5));

        // Left Wing Bar
        JLabel lLabel = createLabel("Left Wing (Liberal) Share:");
        lLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        content.add(lLabel);
        leftOpinionBar = new JProgressBar(0, 100);
        leftOpinionBar.setForeground(new Color(50, 100, 255));
        leftOpinionBar.setBackground(new Color(20, 20, 20));
        leftOpinionBar.setStringPainted(true);
        content.add(leftOpinionBar);

        // Right Wing Bar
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

        // Thread-safe read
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
}