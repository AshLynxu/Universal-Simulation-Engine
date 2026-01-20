package com.evolution.ui;

import processing.core.PApplet;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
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

    // Graph
    private TrafficGraphPanel trafficGraph;

    // --- RECIPE COMPONENTS ---
    private JComboBox<String> agentTypeSelector;
    private JTextField countField;
    private DefaultListModel<String> recipeListModel;
    private JList<String> recipeList;
    private Map<String, Integer> currentRecipeMap;

    // --- MAP COMPONENTS ---
    private File selectedMapFile = null;
    private JLabel mapStatusLabel;

    private String currentViewedId = "Visual-Sim-1";

    public Telemetry() {
        super("Evolution Control Center");

        activeSims = new HashMap<>();
        terminatedSims = Collections.synchronizedSet(new HashSet<>());
        currentRecipeMap = new HashMap<>();

        setSize(1000, 750);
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

    public void updateTrafficGraph(java.util.List<int[]> history) {
        if (trafficGraph != null) {
            trafficGraph.setHistory(history);
        }
    }

    private JPanel createDashboardPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        // --- 1. STATS TABLE ---
        String[] columns = { "Sim ID", "Total", "Bac", "Host/Car", "Voter", "Avg Var 1", "Avg Var 2", "FPS", "Size" };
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

        // Table Styling
        table.setBackground(new Color(40, 40, 40));
        table.setForeground(Color.GREEN);
        table.setFont(new Font("Consolas", Font.PLAIN, 14));

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setPreferredSize(new Dimension(800, 200));

        // --- 2. TRAFFIC GRAPH ---
        trafficGraph = new TrafficGraphPanel();

        // Combine Table and Graph in CENTER
        JPanel centerContainer = new JPanel(new GridLayout(2, 1));
        centerContainer.add(tableScroll);
        centerContainer.add(trafficGraph);

        panel.add(centerContainer, BorderLayout.CENTER);

        // --- 3. CONTROL PANEL ---
        JPanel controlPanel = new JPanel();
        controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
        controlPanel.setBackground(new Color(30, 30, 30));

        // A. World Config & Map Selection
        JPanel configPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        configPanel.setBackground(new Color(30, 30, 30));
        configPanel.setBorder(BorderFactory.createTitledBorder(null, "1. Environment", 0, 0, null, Color.WHITE));

        widthField = createInput("W:", "40", configPanel);
        heightField = createInput("H:", "30", configPanel);
        depthField = createInput("D:", "40", configPanel);

        // MAP SELECTOR
        JButton selectMapBtn = new JButton("Load .osm");
        selectMapBtn.setBackground(new Color(60, 60, 70));
        selectMapBtn.setForeground(Color.WHITE);
        selectMapBtn.addActionListener(e -> selectMapFile());
        configPanel.add(selectMapBtn);

        // NEW: CLEAR MAP BUTTON
        JButton clearMapBtn = new JButton("Clear");
        clearMapBtn.setBackground(new Color(80, 50, 50));
        clearMapBtn.setForeground(Color.WHITE);
        clearMapBtn.addActionListener(e -> clearMapFile());
        configPanel.add(clearMapBtn);

        mapStatusLabel = new JLabel(" Map: [None]");
        mapStatusLabel.setForeground(Color.GRAY);
        configPanel.add(mapStatusLabel);

        controlPanel.add(configPanel);

        // B. Recipe Builder
        JPanel recipePanel = new JPanel(new BorderLayout());
        recipePanel.setBackground(new Color(30, 30, 30));
        recipePanel.setBorder(BorderFactory.createTitledBorder(null, "2. Composition", 0, 0, null, Color.WHITE));

        JPanel inputRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        inputRow.setBackground(new Color(30, 30, 30));

        String[] agentTypes = { "Bacterium", "Host Cell", "Voter", "Car" };
        agentTypeSelector = new JComboBox<>(agentTypes);
        inputRow.add(agentTypeSelector);

        inputRow.add(new JLabel(" Count: "));
        countField = new JTextField("20", 4);
        inputRow.add(countField);

        JButton addAgentBtn = new JButton("Add");
        addAgentBtn.setBackground(new Color(100, 100, 100));
        addAgentBtn.setForeground(Color.WHITE);
        addAgentBtn.addActionListener(e -> addToRecipe());
        inputRow.add(addAgentBtn);

        JButton clearBtn = new JButton("Clear List");
        clearBtn.setBackground(new Color(80, 50, 50));
        clearBtn.setForeground(Color.WHITE);
        clearBtn.addActionListener(e -> clearRecipe());
        inputRow.add(clearBtn);

        recipePanel.add(inputRow, BorderLayout.NORTH);

        recipeListModel = new DefaultListModel<>();
        recipeList = new JList<>(recipeListModel);
        recipeList.setBackground(new Color(50, 50, 55));
        recipeList.setForeground(Color.ORANGE);
        JScrollPane listScroll = new JScrollPane(recipeList);
        listScroll.setPreferredSize(new Dimension(300, 80));
        recipePanel.add(listScroll, BorderLayout.CENTER);

        controlPanel.add(recipePanel);

        // C. Execution Control
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actionPanel.setBackground(new Color(30, 30, 30));
        actionPanel.setBorder(BorderFactory.createTitledBorder(null, "3. Execution", 0, 0, null, Color.WHITE));

        JButton buildAndRunBtn = new JButton("BUILD & RUN VISUAL");
        buildAndRunBtn.setBackground(new Color(0, 150, 0));
        buildAndRunBtn.setForeground(Color.WHITE);
        buildAndRunBtn.addActionListener(e -> runSimulationRecipe());
        actionPanel.add(buildAndRunBtn);

        JButton addHeadlessBtn = new JButton("Run Background Sim");
        addHeadlessBtn.setBackground(new Color(70, 130, 180));
        addHeadlessBtn.setForeground(Color.WHITE);
        addHeadlessBtn.addActionListener(e -> spawnHeadless());
        actionPanel.add(addHeadlessBtn);

        JButton stopBtn = new JButton("Kill Selected");
        stopBtn.setBackground(new Color(200, 60, 60));
        stopBtn.setForeground(Color.WHITE);
        stopBtn.addActionListener(e -> stopSelectedSimulation());
        actionPanel.add(stopBtn);

        startVisualBtn = new JButton("Re-Open Window");
        startVisualBtn.addActionListener(e -> launchWindowOnly());
        actionPanel.add(startVisualBtn);

        JSlider speedSlider = new JSlider(0, 20, 1);
        speedSlider.setBackground(new Color(30, 30, 30));
        speedSlider.addChangeListener(e -> {
            simulationSpeed = speedSlider.getValue();
        });
        actionPanel.add(new JLabel(" Speed: "));
        actionPanel.add(speedSlider);

        controlPanel.add(actionPanel);

        panel.add(controlPanel, BorderLayout.SOUTH);
        return panel;
    }

    private void selectMapFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setCurrentDirectory(new File("."));
        int returnVal = chooser.showOpenDialog(this);
        if (returnVal == JFileChooser.APPROVE_OPTION) {
            selectedMapFile = chooser.getSelectedFile();
            mapStatusLabel.setText(" Map: " + selectedMapFile.getName());
            mapStatusLabel.setForeground(Color.ORANGE);
        }
    }

    private void clearMapFile() {
        selectedMapFile = null;
        mapStatusLabel.setText(" Map: [None]");
        mapStatusLabel.setForeground(Color.GRAY);
    }

    // --- RECIPE LOGIC ---
    private void addToRecipe() {
        String type = (String) agentTypeSelector.getSelectedItem();
        int count = 0;
        try {
            count = Integer.parseInt(countField.getText());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Invalid number");
            return;
        }
        if (count <= 0)
            return;
        currentRecipeMap.put(type, currentRecipeMap.getOrDefault(type, 0) + count);
        refreshRecipeList();
    }

    private void clearRecipe() {
        currentRecipeMap.clear();
        refreshRecipeList();
    }

    private void refreshRecipeList() {
        recipeListModel.clear();
        for (Map.Entry<String, Integer> entry : currentRecipeMap.entrySet()) {
            recipeListModel.addElement(" + " + entry.getValue() + " x " + entry.getKey());
        }
    }

    // --- VISUAL EXECUTION ---
    private void runSimulationRecipe() {
        updateSettingsFromUI();

        int w = SimSettings.worldWidth;
        int h = SimSettings.worldHeight;
        int d = SimSettings.worldDepth;
        String mapPath = (selectedMapFile != null) ? selectedMapFile.getAbsolutePath() : null;

        // Update Static Context for Main to see on startup
        Main.INIT_W = w;
        Main.INIT_H = h;
        Main.INIT_D = d;
        Main.INIT_COMPOSITION = new HashMap<>(currentRecipeMap);
        Main.INIT_MAP_PATH = mapPath;

        if (Main.instance != null) {
            // Hot Reload
            Main.instance.reloadSimulation(w, h, d, Main.INIT_COMPOSITION, mapPath);
        } else {
            // Launch new thread
            launchWindowOnly();
        }
    }

    private void launchWindowOnly() {
        if (Main.instance != null) {
            Main.instance.viewLocal();
        } else {
            new Thread(() -> PApplet.main(Main.class.getName())).start();
        }
        startVisualBtn.setEnabled(false);
    }

    // --- HEADLESS EXECUTION ---
    private void spawnHeadless() {
        updateSettingsFromUI();
        simCounter++;
        String id = "Worker-" + simCounter;

        Map<String, Integer> workerRecipe = new HashMap<>(currentRecipeMap);

        HeadlessSimulation sim = new HeadlessSimulation(
                id,
                this,
                SimSettings.worldWidth,
                SimSettings.worldHeight,
                SimSettings.worldDepth,
                workerRecipe);

        activeSims.put(id, sim);
        new Thread(sim).start();
    }

    // --- UTILS (Unchanged) ---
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

    private void hideVisual() {
        if (Main.instance != null) {
            Main.instance.hideWindow();
        }
    }

    private void reindexRows() {
        rowMap.clear();
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String id = (String) tableModel.getValueAt(i, 0);
            rowMap.put(id, i);
        }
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

    private void handleSimSwitch(String id) {
        if (Main.instance == null) {
            JOptionPane.showMessageDialog(this, "Visual Simulation not launched.");
            return;
        }
        if (id.equals(currentViewedId)) {
            openDetailsTab(id);
        } else {
            currentViewedId = id;
            if (id.equals("Visual-Sim-1")) {
                Main.instance.viewLocal();
            } else if (activeSims.containsKey(id)) {
                Main.instance.viewRemote(activeSims.get(id));
            }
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
                lock = Main.instance.worldLock;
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