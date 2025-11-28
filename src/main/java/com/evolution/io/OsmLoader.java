package com.evolution.io;

import com.evolution.core.World;
import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public class OsmLoader {

    // Added 'reporter' callback for progress bars
    public static void load(World world, String filePath, BiConsumer<String, Float> reporter) {
        try {
            if (reporter != null)
                reporter.accept("Opening File...", 0.05f);

            File fXmlFile = new File(filePath);
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(fXmlFile);
            doc.getDocumentElement().normalize();

            // 1. Read Nodes
            NodeList nodes = doc.getElementsByTagName("node");
            Map<String, float[]> nodeMap = new HashMap<>();

            List<Float> lats = new ArrayList<>();
            List<Float> lons = new ArrayList<>();

            int totalNodes = nodes.getLength();
            if (reporter != null)
                reporter.accept("Parsing " + totalNodes + " Nodes...", 0.1f);

            for (int i = 0; i < totalNodes; i++) {
                Element e = (Element) nodes.item(i);
                float lat = Float.parseFloat(e.getAttribute("lat"));
                float lon = Float.parseFloat(e.getAttribute("lon"));
                lats.add(lat);
                lons.add(lon);
                nodeMap.put(e.getAttribute("id"), new float[] { lat, lon });

                // Report progress every 5%
                if (reporter != null && i % (totalNodes / 20) == 0) {
                    float pct = 0.1f + (0.4f * ((float) i / totalNodes)); // 10% -> 50%
                    reporter.accept("Parsing Nodes (" + (i * 100 / totalNodes) + "%)", pct);
                }
            }

            if (reporter != null)
                reporter.accept("Filtering Outliers...", 0.5f);
            float[] latBounds = getCleanBounds(lats);
            float[] lonBounds = getCleanBounds(lons);
            float minLat = latBounds[0], maxLat = latBounds[1];
            float minLon = lonBounds[0], maxLon = lonBounds[1];

            // 2. Read Ways
            NodeList ways = doc.getElementsByTagName("way");
            int totalWays = ways.getLength();
            if (reporter != null)
                reporter.accept("Building Roads...", 0.6f);

            int roadsCount = 0;

            for (int i = 0; i < totalWays; i++) {
                Element way = (Element) ways.item(i);
                boolean isRoad = false;
                NodeList tags = way.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    Element tag = (Element) tags.item(t);
                    if (tag.getAttribute("k").equals("highway")) {
                        isRoad = true;
                        break;
                    }
                }

                if (isRoad) {
                    roadsCount++;
                    NodeList nds = way.getElementsByTagName("nd");
                    float[] prevPos = null;

                    for (int n = 0; n < nds.getLength(); n++) {
                        Element nd = (Element) nds.item(n);
                        String ref = nd.getAttribute("ref");
                        float[] coords = nodeMap.get(ref);

                        if (coords != null) {
                            if (coords[0] < minLat || coords[0] > maxLat || coords[1] < minLon || coords[1] > maxLon)
                                continue;

                            int x = (int) map(coords[1], minLon, maxLon, 2, world.width - 3);
                            int y = (int) map(coords[0], minLat, maxLat, world.height - 3, 2);

                            if (prevPos != null) {
                                drawLine(world, (int) prevPos[0], (int) prevPos[1], x, y);
                            }
                            prevPos = new float[] { x, y };
                        }
                    }
                }

                // Report progress part 2
                if (reporter != null && i % (Math.max(1, totalWays / 20)) == 0) {
                    float pct = 0.6f + (0.35f * ((float) i / totalWays)); // 60% -> 95%
                    reporter.accept("Paving Roads...", pct);
                }
            }

            if (reporter != null)
                reporter.accept("Finalizing...", 1.0f);
            System.out.println("Imported " + roadsCount + " roads.");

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

    private static void drawLine(World world, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            world.setTerrain(x0, y0, 0, (byte) 1);
            if (x0 + 1 < world.width)
                world.setTerrain(x0 + 1, y0, 0, (byte) 1);
            if (y0 + 1 < world.height)
                world.setTerrain(x0, y0 + 1, 0, (byte) 1);
            if (x0 == x1 && y0 == y1)
                break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private static float map(float value, float start1, float stop1, float start2, float stop2) {
        return start2 + (stop2 - start2) * ((value - start1) / (stop1 - start1));
    }
}