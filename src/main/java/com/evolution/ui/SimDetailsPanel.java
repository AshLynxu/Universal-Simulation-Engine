package com.evolution.ui;

import javax.swing.*;

import com.evolution.core.World;
import com.evolution.core.Agent;
import com.evolution.impl.bio.Bacterium;
import com.evolution.impl.bio.HostCell;
import com.evolution.impl.social.Voter;

import java.awt.*;

public class SimDetailsPanel extends JPanel {

    private String simId;
    private World world;
    private Object lock;
    private JTabbedPane parentTabs;
    private Timer refreshTimer;

    // --- REUSABLE COMPONENTS ---
    private JLabel populationLabel;
    private SimGraphPanel graphPanel;

    private JLabel bacterialStatsLabel;
    private JLabel hostStatsLabel;
    private JLabel voterStatsLabel;

    // Custom Bars
    private StatsBar healthBar;
    private StatsBar leftOpinionBar;
    private StatsBar rightOpinionBar;

    public SimDetailsPanel(String id, World w, Object lock, JTabbedPane tabs) {
        this.simId = id;
        this.world = w;
        this.lock = lock;
        this.parentTabs = tabs;

        setLayout(new BorderLayout());
        setBackground(new Color(40, 40, 45));

        // 1. Header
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

        // 2. Content
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(new Color(40, 40, 45));
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Stats Text
        populationLabel = createLabel("Population: Loading...");
        content.add(populationLabel);
        content.add(Box.createVerticalStrut(15));

        // Graph
        content.add(createHeader("Population History"));
        graphPanel = new SimGraphPanel();
        content.add(graphPanel);
        content.add(Box.createVerticalStrut(15));

        // Biology Section
        content.add(createHeader("Biology Analysis"));
        bacterialStatsLabel = createLabel("Bacteria: ...");
        content.add(bacterialStatsLabel);
        hostStatsLabel = createLabel("Hosts: ...");
        content.add(hostStatsLabel);
        content.add(Box.createVerticalStrut(5));

        healthBar = new StatsBar("Global Host Health:", new Color(50, 200, 50));
        content.add(healthBar);
        content.add(Box.createVerticalStrut(20));

        // Politics Section
        content.add(createHeader("Political Polarization"));
        voterStatsLabel = createLabel("Voters: ...");
        content.add(voterStatsLabel);
        content.add(Box.createVerticalStrut(5));

        leftOpinionBar = new StatsBar("Left Wing (Liberal) Share:", new Color(50, 100, 255));
        content.add(leftOpinionBar);

        rightOpinionBar = new StatsBar("Right Wing (Conservative) Share:", new Color(255, 50, 50));
        content.add(rightOpinionBar);

        add(content, BorderLayout.CENTER);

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
        int total = 0, bac = 0, host = 0, voter = 0;
        float totalHealth = 0;
        int leftVoters = 0, rightVoters = 0;

        // Synchronized Data Read
        synchronized (lock) {
            total = world.population.size();
            for (Agent a : world.population) {
                if (a instanceof Bacterium) {
                    bac++;
                } else if (a instanceof HostCell) {
                    host++;
                    if (a.data.containsKey("health"))
                        totalHealth += (float) a.data.get("health");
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

        // Update Components
        graphPanel.addPoint(bac, host, voter);

        populationLabel.setText(
                "Total Population: " + total + " | World: " + world.width + "x" + world.height + "x" + world.depth);
        bacterialStatsLabel.setText("  Bacteria Count: " + bac);
        hostStatsLabel.setText("  Host Cell Count: " + host);
        voterStatsLabel.setText("  Voter Count:    " + voter);

        int avgHealth = (host > 0) ? (int) (totalHealth / host) : 0;
        healthBar.update(avgHealth, "Avg Health: " + avgHealth + "%");

        int totalV = leftVoters + rightVoters;
        if (totalV > 0) {
            int leftPct = (int) ((leftVoters / (float) totalV) * 100);
            int rightPct = (int) ((rightVoters / (float) totalV) * 100);
            leftOpinionBar.update(leftPct, leftPct + "%");
            rightOpinionBar.update(rightPct, rightPct + "%");
        } else {
            leftOpinionBar.update(0, "0%");
            rightOpinionBar.update(0, "0%");
        }
    }

    private void closeTab() {
        refreshTimer.stop();
        parentTabs.remove(this);
    }
}