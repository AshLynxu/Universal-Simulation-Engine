package com.evolution;

import processing.core.PApplet;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Telemetry extends JFrame {

    private DefaultTableModel tableModel;
    private JTable table;
    private Map<String, Integer> rowMap;

    public volatile int simulationSpeed = 1;

    private Map<String, HeadlessSimulation> activeSims;
    private Set<String> terminatedSims;
    private int simCounter = 0;

    // Input Fields
    private JTextField widthField, heightField, depthField;
    private JButton startVisualBtn;

    public Telemetry() {
        super("Evolution Control Center");

        activeSims = new HashMap<>();
        terminatedSims = Collections.synchronizedSet(new HashSet<>());

        setSize(700, 500);
        setLocation(50, 50);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Close app when this closes
        setLayout(new BorderLayout());

        // --- Table Setup ---
        String[] columns = { "Sim ID", "Population", "Avg Speed", "Avg Size", "FPS", "World Size" };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        rowMap = new HashMap<>();

        JScrollPane scrollPane = new JScrollPane(table);
        table.setBackground(new Color(40, 40, 40));
        table.setForeground(Color.GREEN);
        table.setFont(new Font("Consolas", Font.PLAIN, 14));
        add(scrollPane, BorderLayout.CENTER);

        // --- CONTROL PANEL ---
        JPanel controlPanel = new JPanel();
        controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
        controlPanel.setBackground(new Color(30, 30, 30));

        // 1. Configuration Section
        JPanel configPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        configPanel.setBackground(new Color(30, 30, 30));
        configPanel.setBorder(BorderFactory.createTitledBorder(null, "World Configuration", 0, 0, null, Color.WHITE));

        widthField = createInput("Width:", "800", configPanel);
        heightField = createInput("Height:", "600", configPanel);
        depthField = createInput("Depth:", "800", configPanel);

        controlPanel.add(configPanel);

        // 2. Slider Section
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

        // 3. Action Buttons
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(new Color(30, 30, 30));

        startVisualBtn = new JButton("Launch Visual Sim");
        JButton addHeadlessBtn = new JButton("Add Background Sim");
        JButton stopBtn = new JButton("Stop Selected");

        startVisualBtn.setBackground(new Color(59, 130, 246)); // Blue
        startVisualBtn.setForeground(Color.WHITE);
        addHeadlessBtn.setBackground(new Color(74, 222, 128)); // Green
        stopBtn.setBackground(new Color(239, 68, 68)); // Red
        stopBtn.setForeground(Color.WHITE);

        startVisualBtn.addActionListener(e -> launchVisual());
        addHeadlessBtn.addActionListener(e -> spawnHeadless());
        stopBtn.addActionListener(e -> stopSelectedSimulation());

        buttonPanel.add(startVisualBtn);
        buttonPanel.add(addHeadlessBtn);
        buttonPanel.add(stopBtn);
        controlPanel.add(buttonPanel);

        add(controlPanel, BorderLayout.SOUTH);
        setVisible(true);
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
            JOptionPane.showMessageDialog(this, "Please enter valid integers for dimensions.");
        }
    }

    private void launchVisual() {
        updateSettingsFromUI();
        // Processing PApplet.main() is static.
        // We disable the button because launching multiple visual instances
        // in one JVM usually causes OpenGL conflicts.
        startVisualBtn.setEnabled(false);
        startVisualBtn.setText("Visual Running...");

        // Launch Main in a new Thread so it doesn't block the UI
        new Thread(() -> PApplet.main("com.evolution.Main")).start();
    }

    private void spawnHeadless() {
        updateSettingsFromUI(); // Use currently entered values
        simCounter++;
        String id = "Worker-" + simCounter;

        // Capture current config values to pass to the specific instance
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
        } else {
            JOptionPane.showMessageDialog(this, "Cannot stop the visual simulation externally. Close its window.");
            return;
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

    public void updateStats(String simId, int pop, float avgSpd, float avgSz, float fps, String sizeStr) {
        if (terminatedSims.contains(simId))
            return;

        SwingUtilities.invokeLater(() -> {
            if (!rowMap.containsKey(simId)) {
                rowMap.put(simId, tableModel.getRowCount());
                tableModel.addRow(new Object[] { simId, pop, avgSpd, avgSz, fps, sizeStr });
            } else {
                int row = rowMap.get(simId);
                if (row < tableModel.getRowCount()) {
                    tableModel.setValueAt(pop, row, 1);
                    tableModel.setValueAt(String.format("%.2f", avgSpd), row, 2);
                    tableModel.setValueAt(String.format("%.2f", avgSz), row, 3);
                    tableModel.setValueAt((int) fps, row, 4);
                    tableModel.setValueAt(sizeStr, row, 5);
                }
            }
        });
    }
}