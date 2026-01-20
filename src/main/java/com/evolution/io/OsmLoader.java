package com.evolution.io;

import com.evolution.core.World;
import com.evolution.core.graph.GraphNode;
import com.evolution.core.graph.GraphEdge;
import com.evolution.core.graph.TrafficGraph;
import com.evolution.impl.traffic.TrafficLight;

import processing.core.PApplet;
import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.File;
import java.util.*;
import java.util.function.BiConsumer;

public class OsmLoader {

    public static void load(PApplet p, World world, String filePath, BiConsumer<String, Float> reporter) {
        try {
            if (reporter != null)
                reporter.accept("Opening File...", 0.05f);

            File fXmlFile = new File(filePath);
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(fXmlFile);
            doc.getDocumentElement().normalize();

            // 1. Parsing All Nodes
            NodeList nodes = doc.getElementsByTagName("node");
            Map<String, float[]> nodeMap = new HashMap<>(); // ID -> {lat, lon}
            Set<String> trafficSignalNodes = new HashSet<>();

            int totalNodes = nodes.getLength();
            if (reporter != null)
                reporter.accept("Parsing " + totalNodes + " Nodes...", 0.1f);

            for (int i = 0; i < totalNodes; i++) {
                Element e = (Element) nodes.item(i);
                String id = e.getAttribute("id");
                float lat = Float.parseFloat(e.getAttribute("lat"));
                float lon = Float.parseFloat(e.getAttribute("lon"));
                nodeMap.put(id, new float[] { lat, lon });

                // Check tags for traffic signals
                NodeList tags = e.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    Element tag = (Element) tags.item(t);
                    if (tag.getAttribute("k").equals("highway") && tag.getAttribute("v").equals("traffic_signals")) {
                        trafficSignalNodes.add(id);
                    }
                }

                // Report progress occasionally
                if (reporter != null && i % (Math.max(1, totalNodes / 20)) == 0) {
                    float pct = 0.1f + (0.2f * ((float) i / totalNodes));
                    reporter.accept("Parsing Nodes...", pct);
                }
            }

            // 2. Build Adjacency List (Nodes in Ways) to find LCC
            if (reporter != null)
                reporter.accept("Analyzing Connectivity...", 0.3f);

            Map<String, List<String>> adj = new HashMap<>();
            NodeList ways = doc.getElementsByTagName("way");
            int totalWays = ways.getLength();

            for (int i = 0; i < totalWays; i++) {
                Element way = (Element) ways.item(i);
                boolean isRoad = false;
                NodeList tags = way.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    if (((Element) tags.item(t)).getAttribute("k").equals("highway")) {
                        isRoad = true;
                        break;
                    }
                }

                if (isRoad) {
                    NodeList nds = way.getElementsByTagName("nd");
                    String prevNode = null;
                    for (int n = 0; n < nds.getLength(); n++) {
                        String currNode = ((Element) nds.item(n)).getAttribute("ref");
                        if (!nodeMap.containsKey(currNode))
                            continue; // Skip missing nodes

                        adj.putIfAbsent(currNode, new ArrayList<>());

                        if (prevNode != null) {
                            adj.get(prevNode).add(currNode);
                            adj.get(currNode).add(prevNode);
                        }
                        prevNode = currNode;
                    }
                }
            }

            // 3. Find Largest Connected Component (BFS)
            if (reporter != null)
                reporter.accept("Finding Graph LCC...", 0.4f);

            Set<String> visited = new HashSet<>();
            Set<String> lccNodes = new HashSet<>();
            int maxComponentSize = 0;

            for (String startNode : adj.keySet()) {
                if (visited.contains(startNode))
                    continue;

                Set<String> currentComponent = new HashSet<>();
                Queue<String> queue = new LinkedList<>();
                queue.add(startNode);
                visited.add(startNode);
                currentComponent.add(startNode);

                while (!queue.isEmpty()) {
                    String u = queue.poll();
                    for (String v : adj.getOrDefault(u, Collections.emptyList())) {
                        if (!visited.contains(v)) {
                            visited.add(v);
                            currentComponent.add(v);
                            queue.add(v);
                        }
                    }
                }

                if (currentComponent.size() > maxComponentSize) {
                    maxComponentSize = currentComponent.size();
                    lccNodes = currentComponent;
                }
            }

            System.out.println("LCC Algorithm: Kept " + lccNodes.size() + " nodes (Largest Component) out of "
                    + adj.size() + " road nodes.");

            // 4. Recalculate Bounds using ONLY LCC nodes
            List<Float> lccLats = new ArrayList<>();
            List<Float> lccLons = new ArrayList<>();
            for (String nodeId : lccNodes) {
                float[] coords = nodeMap.get(nodeId);
                lccLats.add(coords[0]);
                lccLons.add(coords[1]);
            }

            if (lccLats.isEmpty()) {
                System.out.println("No road nodes found in LCC!");
                return;
            }

            float[] latBounds = getCleanBounds(lccLats);
            float[] lonBounds = getCleanBounds(lccLons);
            float minLat = latBounds[0], maxLat = latBounds[1];
            float minLon = lonBounds[0], maxLon = lonBounds[1];

            // 5. Pre-Scan LCC Ways for Intersection Detection (Usage Count)
            Map<String, Integer> nodeUsageCount = new HashMap<>(); // How many ways use this node?
            for (int i = 0; i < totalWays; i++) {
                Element way = (Element) ways.item(i);
                boolean isRoad = false;
                NodeList tags = way.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    if (((Element) tags.item(t)).getAttribute("k").equals("highway")) {
                        isRoad = true;
                        break;
                    }
                }
                if (isRoad) {
                    NodeList nds = way.getElementsByTagName("nd");
                    for (int n = 0; n < nds.getLength(); n++) {
                        String ref = ((Element) nds.item(n)).getAttribute("ref");
                        if (lccNodes.contains(ref)) {
                            nodeUsageCount.put(ref, nodeUsageCount.getOrDefault(ref, 0) + 1);
                        }
                    }
                }
            }

            // 6. Build Final Graph
            if (reporter != null)
                reporter.accept("Building Graph...", 0.6f);

            for (int i = 0; i < totalWays; i++) {
                Element way = (Element) ways.item(i);
                boolean isRoad = false;
                boolean isOneWay = false;

                NodeList tags = way.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    Element tag = (Element) tags.item(t);
                    if (tag.getAttribute("k").equals("highway"))
                        isRoad = true;
                    if (tag.getAttribute("k").equals("oneway") && tag.getAttribute("v").equals("yes"))
                        isOneWay = true;
                }

                if (isRoad) {
                    NodeList nds = way.getElementsByTagName("nd");
                    String lastIntersectId = null;

                    for (int n = 0; n < nds.getLength(); n++) {
                        String ref = ((Element) nds.item(n)).getAttribute("ref");

                        // Strict LCC Filter
                        if (!lccNodes.contains(ref)) {
                            // If we hit a gap in the way (non-LCC node), we must break the edge chain
                            lastIntersectId = null;
                            continue;
                        }

                        float[] coords = nodeMap.get(ref);

                        // Map coordinates
                        int x = (int) map(coords[1], minLon, maxLon, 2, world.width - 3);
                        int y = (int) map(coords[0], minLat, maxLat, world.height - 3, 2);

                        // Graph Logic
                        boolean isEnd = (n == 0 || n == nds.getLength() - 1);
                        boolean isIntersect = (nodeUsageCount.getOrDefault(ref, 0) > 1);
                        boolean hasSignal = trafficSignalNodes.contains(ref);

                        if (isEnd || isIntersect || hasSignal) {
                            world.trafficGraph.addNode(ref, x, y);

                            if (lastIntersectId != null) {
                                world.trafficGraph.addEdge(lastIntersectId, ref, isOneWay);
                            }
                            lastIntersectId = ref;
                        }
                    }
                }

                // Report progress
                if (reporter != null && i % (Math.max(1, totalWays / 20)) == 0) {
                    float pct = 0.6f + (0.35f * ((float) i / totalWays));
                    reporter.accept("Paving Roads...", pct);
                }
            }

            // 7. Spawn Signals (Only on LCC nodes)
            if (p != null) {
                for (String signalId : trafficSignalNodes) {
                    if (!lccNodes.contains(signalId))
                        continue;

                    GraphNode gn = world.trafficGraph.getNode(signalId);
                    if (gn != null) {
                        TrafficLight tl = new TrafficLight(p, world, gn);
                        world.population.add(tl);
                    }
                }
            }

            if (reporter != null)
                reporter.accept("Done.", 1.0f);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int[] scanDimensions(String filePath, float metersPerCell, BiConsumer<String, Float> reporter) {
        try {
            if (reporter != null)
                reporter.accept("Scanning Dimensions...", 0.0f);
            File fXmlFile = new File(filePath);
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(fXmlFile);
            doc.getDocumentElement().normalize();

            NodeList nodes = doc.getElementsByTagName("node");
            if (nodes.getLength() == 0)
                return null;

            List<Float> lats = new ArrayList<>();
            List<Float> lons = new ArrayList<>();

            for (int i = 0; i < nodes.getLength(); i++) {
                Element e = (Element) nodes.item(i);
                lats.add(Float.parseFloat(e.getAttribute("lat")));
                lons.add(Float.parseFloat(e.getAttribute("lon")));
            }

            float[] latBounds = getCleanBounds(lats);
            float[] lonBounds = getCleanBounds(lons);

            double heightMeters = (latBounds[1] - latBounds[0]) * 111139.0;
            double avgLat = Math.toRadians((latBounds[0] + latBounds[1]) / 2.0);
            double widthMeters = (lonBounds[1] - lonBounds[0]) * 111139.0 * Math.cos(avgLat);

            int gridW = (int) (widthMeters / metersPerCell);
            int gridH = (int) (heightMeters / metersPerCell);

            return new int[] { Math.max(20, gridW + 10), Math.max(20, gridH + 10) };

        } catch (Exception e) {
            return null;
        }
    }

    // --- UTILS (Same as before) ---
    private static float[] getCleanBounds(List<Float> values) {
        if (values.isEmpty())
            return new float[] { 0, 0 };
        Collections.sort(values);
        int q1 = values.size() / 4;
        int q3 = (values.size() * 3) / 4;
        float iqr = values.get(q3) - values.get(q1);
        float lower = values.get(q1) - (iqr * 3.0f);
        float upper = values.get(q3) + (iqr * 3.0f);
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float v : values) {
            if (v >= lower && v <= upper) {
                if (v < min)
                    min = v;
                if (v > max)
                    max = v;
            }
        }
        if (min == Float.MAX_VALUE)
            return new float[] { values.get(0), values.get(values.size() - 1) };
        return new float[] { min, max };
    }

    private static float map(float value, float start1, float stop1, float start2, float stop2) {
        return start2 + (stop2 - start2) * ((value - start1) / (stop1 - start1));
    }
}