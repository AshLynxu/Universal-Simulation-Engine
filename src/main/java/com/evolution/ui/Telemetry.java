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

    // UI Components
    private JTabbedPane tabbedPane;
    private JTextField widthField, heightField, depthField;
    private JButton startVisualBtn;
    private JComboBox<String> modeSelector;

    // NEW FIELDS
    private JTextField primaryPopField;
    private JTextField secondaryPopField;

    private String currentViewedId = "Visual-Sim-1";

    public Telemetry() {
        super("Evolution Control Center");

        activeSims = new HashMap<>();
        terminatedSims = Collections.synchronizedSet(new HashSet<>());

        setSize(950, 650);
        setLocation(50, 50);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        tabbedPane = new JTabbedPane();
        tabbedPane.setBackground(new Color(30, 30, 30));
        tabbedPane.setForeground(Color.WHITE);

        JPanel dashboardPanel = createDashboardPanel();
        tabbedPane.addTab("Dashboard", dashboardPanel);

        add(tabbedPane);
        setVisible(true);
    }

    private JPanel createDashboardPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        // --- Table ---
        String[] columns = { "Sim ID", "Total", "Bac", "Host", "Voter", "Avg Var 1", "Avg Var 2", "FPS", "Size" };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        rowMap = new HashMap<>();
        table.getColumnModel().getColumn(0).setPreferredWidth(100);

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

        // --- CONTROLS ---
        JPanel controlPanel = new JPanel();
        controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
        controlPanel.setBackground(new Color(30, 30, 30));

        // 1. Config
        JPanel configPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        configPanel.setBackground(new Color(30, 30, 30));
        configPanel.setBorder(BorderFactory.createTitledBorder(null, "World Configuration", 0, 0, null, Color.WHITE));

        widthField = createInput("W:", "40", configPanel);
        heightField = createInput("H:", "30", configPanel);
        depthField = createInput("D:", "40", configPanel);

        // NEW: Agent Counts
        primaryPopField = createInput("Pop A:", "40", configPanel);
        secondaryPopField = createInput("Pop B:", "5", configPanel);

        JLabel modeLabel = new JLabel("  Mode: ");
        modeLabel.setForeground(Color.LIGHT_GRAY);
        configPanel.add(modeLabel);

        String[] modes = { "Biology", "Traffic", "Social" };
        modeSelector = new JComboBox<>(modes);
        configPanel.add(modeSelector);

        JButton resetBtn = new JButton("Reset / Load");
        resetBtn.setBackground(new Color(255, 140, 0));
        resetBtn.addActionListener(e -> resetVisualSim());
        configPanel.add(resetBtn);

        controlPanel.add(configPanel);

        // 2. Sliders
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

        // 3. Actions
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(new Color(30, 30, 30));

        startVisualBtn = new JButton("Launch Visual Sim");
        JButton addHeadlessBtn = new JButton("Add Background Worker");
        JButton stopBtn = new JButton("Kill Selected");

        startVisualBtn.setBackground(new Color(59, 130, 246));
        startVisualBtn.setForeground(Color.WHITE);
        addHeadlessBtn.setBackground(new Color(74, 222, 128));
        stopBtn.setBackground(new Color(239, 68, 68));
        stopBtn.setForeground(Color.WHITE);

        startVisualBtn.addActionListener(e -> launchVisual());
        addHeadlessBtn.addActionListener(e -> spawnHeadless());
        stopBtn.addActionListener(e -> stopSelectedSimulation());

        buttonPanel.add(startVisualBtn);
        buttonPanel.add(addHeadlessBtn);
        buttonPanel.add(stopBtn);
        controlPanel.add(buttonPanel);

        panel.add(controlPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void resetVisualSim() {
        updateSettingsFromUI();
        String selectedMode = (String) modeSelector.getSelectedItem();
        int popA = parse(primaryPopField.getText(), 40);
        int popB = parse(secondaryPopField.getText(), 5);

        if (Main.instance != null) {
            Main.instance.resetWorld(selectedMode, popA, popB);
        } else {
            launchVisual();
        }
    }

    private void launchVisual() {
        updateSettingsFromUI();
        String selectedMode = (String) modeSelector.getSelectedItem();
        int popA = parse(primaryPopField.getText(), 40);
        int popB = parse(secondaryPopField.getText(), 5);

        // Pass to Main static context before thread start
        Main.INITIAL_MODE = selectedMode;
        Main.INITIAL_POP_A = popA;
        Main.INITIAL_POP_B = popB;

        if (Main.instance != null) {
            Main.instance.viewLocal();
        } else {
            new Thread(() -> PApplet.main(Main.class.getName())).start();
        }
        startVisualBtn.setEnabled(false);
        currentViewedId = "Visual-Sim-1";
    }

    private int parse(String txt, int def) {
        try {
            return Integer.parseInt(txt);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    // --- Rest of the class remains identical ---
    private void hideVisual() {
        if (Main.instance != null)
            Main.instance.hideWindow();
    }

    private JTextField createInput(String label, String val, JPanel parent) {
        JLabel l = new JLabel(label);
        l.setForeground(Color.LIGHT_GRAY);
        parent.add(l);
        JTextField tf = new JTextField(val, 3);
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

    private void spawnHeadless() {
        updateSettingsFromUI();
        simCounter++;
        String id = "Worker-" + simCounter;
        HeadlessSimulation sim = new HeadlessSimulation(id, this, SimSettings.worldWidth, SimSettings.worldHeight,
                SimSettings.worldDepth);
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

    private void handleSimSwitch(String id) {
        if (Main.instance == null) {
            JOptionPane.showMessageDialog(this, "Visual Simulation not launched.");
            return;
        }
        if (id.equals(currentViewedId)) {
            openDetailsTab(id);
        } else {
            currentViewedId = id;
            if (id.equals("Visual-Sim-1"))
                Main.instance.viewLocal();
            else if (activeSims.containsKey(id))
                Main.instance.viewRemote(activeSims.get(id));
        }
    }

    private void openDetailsTab(String id) {
        int index = tabbedPane.indexOfTab("Details: " + id);
        if (index != -1) {
            tabbedPane.setSelectedIndex(index);
            return;
        }
        World w = null;
        Object lock = null;
        if (id.equals("Visual-Sim-1")) {
            if (Main.instance != null) {
                w = Main.instance.localWorld;
                lock = Main.instance.localWorld;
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