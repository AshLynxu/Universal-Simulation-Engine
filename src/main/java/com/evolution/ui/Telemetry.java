package com.evolution.ui;

import processing.core.PApplet;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// --- NEW IMPORTS ---
import com.evolution.core.SimSettings;
import com.evolution.core.World;
import com.evolution.headless.HeadlessSimulation;

public class Telemetry extends JFrame {

    private DefaultTableModel tableModel;
    private JTable table;
    private Map<String, Integer> rowMap;

    public volatile int simulationSpeed = 1;

    private Map<String, HeadlessSimulation> activeSims;
    private Set<String> terminatedSims;
    private int simCounter = 0;

    // UI
    private JTabbedPane tabbedPane;
    private JTextField widthField, heightField, depthField;
    private JButton startVisualBtn;

    // State Tracking
    private String currentViewedId = "Visual-Sim-1"; // Default start

    public Telemetry() {
        super("Evolution Control Center");

        activeSims = new HashMap<>();
        terminatedSims = Collections.synchronizedSet(new HashSet<>());

        setSize(900, 600);
        setLocation(50, 50);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // --- Root Layout is now a Tabbed Pane ---
        tabbedPane = new JTabbedPane();
        tabbedPane.setBackground(new Color(30, 30, 30));
        tabbedPane.setForeground(Color.WHITE);

        // --- Tab 1: Dashboard (The original UI) ---
        JPanel dashboardPanel = createDashboardPanel();
        tabbedPane.addTab("Dashboard", dashboardPanel);

        add(tabbedPane);
        setVisible(true);
    }

    private JPanel createDashboardPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        // --- Table Setup ---
        String[] columns = { "Sim ID", "Total", "Bac", "Host", "Voter", "Avg Var 1", "Avg Var 2", "FPS", "Size" };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        rowMap = new HashMap<>();

        // Set column widths
        table.getColumnModel().getColumn(0).setPreferredWidth(100);
        table.getColumnModel().getColumn(1).setPreferredWidth(50);
        table.getColumnModel().getColumn(2).setPreferredWidth(40);
        table.getColumnModel().getColumn(3).setPreferredWidth(40);
        table.getColumnModel().getColumn(4).setPreferredWidth(40);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    JTable target = (JTable) e.getSource();
                    int row = target.getSelectedRow();
                    if (row != -1) {
                        String id = (String) tableModel.getValueAt(row, 0);
                        handleSimSwitch(id);
                    }
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        table.setBackground(new Color(40, 40, 40));
        table.setForeground(Color.GREEN);
        table.setFont(new Font("Consolas", Font.PLAIN, 14));
        panel.add(scrollPane, BorderLayout.CENTER);

        JLabel hint = new JLabel("  Double-click row to Visualize! | Double-click AGAIN for Details Tab");
        hint.setForeground(Color.GRAY);
        panel.add(hint, BorderLayout.NORTH);

        // --- CONTROL PANEL (Moved inside Dashboard) ---
        JPanel controlPanel = new JPanel();
        controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
        controlPanel.setBackground(new Color(30, 30, 30));

        JPanel configPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        configPanel.setBackground(new Color(30, 30, 30));
        configPanel.setBorder(BorderFactory.createTitledBorder(null, "World Configuration", 0, 0, null, Color.WHITE));
        widthField = createInput("Width:", "40", configPanel);
        heightField = createInput("Height:", "30", configPanel);
        depthField = createInput("Depth:", "40", configPanel);
        controlPanel.add(configPanel);

        JPanel sliderPanel = new JPanel();
        sliderPanel.setBackground(new Color(30, 30, 30));
        JLabel speedLabel = new JLabel("Time Scale: 1x");
        speedLabel.setForeground(Color.WHITE);
        JSlider speedSlider = new JSlider(0, 20, 1);
        speedSlider.setBackground(new Color(30, 30, 30));
        speedSlider.addChangeListener(e -> {
            simulationSpeed = speedSlider.getValue();
            speedLabel.setText(simulationSpeed == 0 ? "Time Scale: PAUSED" : "Time Scale: " + simulationSpeed + "x");
        });
        sliderPanel.add(speedLabel);
        sliderPanel.add(speedSlider);
        controlPanel.add(sliderPanel);

        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(new Color(30, 30, 30));

        startVisualBtn = new JButton("Start Visual Sim");
        JButton hideVisualBtn = new JButton("Close/Hide Visual");
        JButton addHeadlessBtn = new JButton("Add Background Sim");
        JButton stopBtn = new JButton("Kill Selected");

        startVisualBtn.setBackground(new Color(59, 130, 246));
        startVisualBtn.setForeground(Color.WHITE);
        hideVisualBtn.setBackground(new Color(100, 100, 100));
        hideVisualBtn.setForeground(Color.WHITE);
        addHeadlessBtn.setBackground(new Color(74, 222, 128));
        stopBtn.setBackground(new Color(239, 68, 68));
        stopBtn.setForeground(Color.WHITE);

        startVisualBtn.addActionListener(e -> launchVisual());
        hideVisualBtn.addActionListener(e -> hideVisual());
        addHeadlessBtn.addActionListener(e -> spawnHeadless());
        stopBtn.addActionListener(e -> stopSelectedSimulation());

        buttonPanel.add(startVisualBtn);
        buttonPanel.add(hideVisualBtn);
        buttonPanel.add(addHeadlessBtn);
        buttonPanel.add(stopBtn);
        controlPanel.add(buttonPanel);

        panel.add(controlPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void handleSimSwitch(String id) {
        if (Main.instance == null) {
            JOptionPane.showMessageDialog(this, "Visual Simulation not launched yet. Click 'Start Visual Sim' first.");
            return;
        }

        // Logic: If we are ALREADY viewing this sim, open the Details Tab
        if (id.equals(currentViewedId)) {
            openDetailsTab(id);
        } else {
            // Otherwise, switch the visualizer to it
            currentViewedId = id; // Update state
            if (id.equals("Visual-Sim-1")) {
                Main.instance.viewLocal();
            } else if (activeSims.containsKey(id)) {
                Main.instance.viewRemote(activeSims.get(id));
            }
        }
    }

    private void openDetailsTab(String id) {
        // Check if tab already exists
        int index = tabbedPane.indexOfTab("Details: " + id);
        if (index != -1) {
            tabbedPane.setSelectedIndex(index);
            return;
        }

        // Gather Data Source
        World w = null;
        Object lock = null;

        if (id.equals("Visual-Sim-1")) {
            if (Main.instance != null) {
                w = Main.instance.localWorld;
                lock = Main.instance.localWorld; // Main locks on localWorld when viewing it
            }
        } else if (activeSims.containsKey(id)) {
            HeadlessSimulation sim = activeSims.get(id);
            w = sim.world;
            lock = sim.lock;
        }

        if (w != null) {
            SimDetailsPanel details = new SimDetailsPanel(id, w, lock, tabbedPane);
            tabbedPane.addTab("Details: " + id, details);
            tabbedPane.setSelectedComponent(details);
        }
    }

    private void hideVisual() {
        if (Main.instance != null) {
            Main.instance.hideWindow();
        }
    }

    private JTextField createInput(String label, String val, JPanel parent) {
        JLabel l = new JLabel(label);
        l.setForeground(Color.LIGHT_GRAY);
        parent.add(l);
        JTextField tf = new JTextField(val, 5);
        parent.add(tf);
        return tf;
    }

    private void updateSettingsFromUI() {
        try {
            SimSettings.worldWidth = Integer.parseInt(widthField.getText());
            SimSettings.worldHeight = Integer.parseInt(heightField.getText());
            SimSettings.worldDepth = Integer.parseInt(depthField.getText());
        } catch (NumberFormatException e) {
        }
    }

    private void launchVisual() {
        updateSettingsFromUI();
        if (Main.instance != null) {
            Main.instance.viewLocal();
        } else {
            new Thread(() -> PApplet.main(Main.class.getName())).start();
        }
        startVisualBtn.setEnabled(false);
        currentViewedId = "Visual-Sim-1"; // Reset state
    }

    private void spawnHeadless() {
        updateSettingsFromUI();
        simCounter++;
        String id = "Worker-" + simCounter;
        int w = SimSettings.worldWidth;
        int h = SimSettings.worldHeight;
        int d = SimSettings.worldDepth;

        HeadlessSimulation sim = new HeadlessSimulation(id, this, w, h, d);
        activeSims.put(id, sim);
        new Thread(sim).start();
    }

    private void stopSelectedSimulation() {
        int row = table.getSelectedRow();
        if (row == -1)
            return;
        String id = (String) tableModel.getValueAt(row, 0);

        if (activeSims.containsKey(id)) {
            activeSims.get(id).stop();
            activeSims.remove(id);
            terminatedSims.add(id);
        } else if (id.equals("Visual-Sim-1")) {
            hideVisual();
        }
        tableModel.removeRow(row);
        rowMap.remove(id);
        reindexRows();
    }

    private void reindexRows() {
        rowMap.clear();
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String id = (String) tableModel.getValueAt(i, 0);
            rowMap.put(id, i);
        }
    }

    public void updateStats(String simId, int pop, int bac, int host, int voter, float avgVar1, float avgVar2,
            float fps, String sizeStr) {
        if (terminatedSims.contains(simId))
            return;
        SwingUtilities.invokeLater(() -> {
            if (!rowMap.containsKey(simId)) {
                rowMap.put(simId, tableModel.getRowCount());
                tableModel.addRow(new Object[] { simId, pop, bac, host, voter, String.format("%.2f", avgVar1),
                        String.format("%.2f", avgVar2), (int) fps, sizeStr });
            } else {
                int row = rowMap.get(simId);
                if (row < tableModel.getRowCount()) {
                    tableModel.setValueAt(pop, row, 1);
                    tableModel.setValueAt(bac, row, 2);
                    tableModel.setValueAt(host, row, 3);
                    tableModel.setValueAt(voter, row, 4);
                    tableModel.setValueAt(String.format("%.2f", avgVar1), row, 5);
                    tableModel.setValueAt(String.format("%.2f", avgVar2), row, 6);
                    tableModel.setValueAt((int) fps, row, 7);
                    tableModel.setValueAt(sizeStr, row, 8);
                }
            }
        });
    }
}