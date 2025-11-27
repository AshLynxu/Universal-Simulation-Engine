// package com.evolution.io;

// import com.evolution.core.World;
// import org.w3c.dom.*;
// import javax.xml.parsers.*;
// import java.io.File;
// import java.util.ArrayList;
// import java.util.HashMap;
// import java.util.List;
// import java.util.Map;

// public class OsmLoader {

// public static void load(World world, String filePath) {
// try {
// System.out.println("Loading OSM Map: " + filePath);
// File fXmlFile = new File(filePath);
// DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
// DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
// Document doc = dBuilder.parse(fXmlFile);
// doc.getDocumentElement().normalize();

// // 1. First Pass: Read Nodes and find Bounds
// NodeList nodes = doc.getElementsByTagName("node");
// Map<String, float[]> nodeMap = new HashMap<>();

// float minLat = Float.MAX_VALUE, maxLat = -Float.MAX_VALUE;
// float minLon = Float.MAX_VALUE, maxLon = -Float.MAX_VALUE;

// for (int i = 0; i < nodes.getLength(); i++) {
// Element e = (Element) nodes.item(i);
// String id = e.getAttribute("id");
// float lat = Float.parseFloat(e.getAttribute("lat"));
// float lon = Float.parseFloat(e.getAttribute("lon"));

// nodeMap.put(id, new float[] { lat, lon });

// if (lat < minLat)
// minLat = lat;
// if (lat > maxLat)
// maxLat = lat;
// if (lon < minLon)
// minLon = lon;
// if (lon > maxLon)
// maxLon = lon;
// }

// System.out.println("Map Bounds: Lat[" + minLat + " : " + maxLat + "] Lon[" +
// minLon + " : " + maxLon + "]");

// // 2. Second Pass: Read Ways and Draw Lines
// NodeList ways = doc.getElementsByTagName("way");
// int roadsCount = 0;

// for (int i = 0; i < ways.getLength(); i++) {
// Element way = (Element) ways.item(i);

// // Check if it is a road (has 'highway' tag)
// boolean isRoad = false;
// NodeList tags = way.getElementsByTagName("tag");
// for (int t = 0; t < tags.getLength(); t++) {
// Element tag = (Element) tags.item(t);
// if (tag.getAttribute("k").equals("highway")) {
// isRoad = true;
// break;
// }
// }

// if (isRoad) {
// roadsCount++;
// NodeList nds = way.getElementsByTagName("nd");
// float[] prevPos = null;

// for (int n = 0; n < nds.getLength(); n++) {
// Element nd = (Element) nds.item(n);
// String ref = nd.getAttribute("ref");
// float[] coords = nodeMap.get(ref);

// if (coords != null) {
// // PROJECT TO GRID (Normalize 0..1 then scale to Width/Height)
// // Note: Lat increases Up (Y), Lon increases Right (X)
// // But usually Map Y is inverted in screens. We map Lat to Y (invert)

// int x = (int) map(coords[1], minLon, maxLon, 2, world.width - 3);
// int y = (int) map(coords[0], minLat, maxLat, world.height - 3, 2);

// // Draw line from prev to current
// if (prevPos != null) {
// drawLine(world, (int) prevPos[0], (int) prevPos[1], x, y);
// }

// prevPos = new float[] { x, y };
// }
// }
// }
// }

// System.out.println("Imported " + roadsCount + " roads.");

// } catch (Exception e) {
// System.err.println("Error loading OSM: " + e.getMessage());
// e.printStackTrace();
// }
// }

// // Bresenham's Line Algorithm to mark grid cells
// private static void drawLine(World world, int x0, int y0, int x1, int y1) {
// int dx = Math.abs(x1 - x0);
// int dy = Math.abs(y1 - y0);
// int sx = x0 < x1 ? 1 : -1;
// int sy = y0 < y1 ? 1 : -1;
// int err = dx - dy;

// while (true) {
// world.setTerrain(x0, y0, 0, (byte) 1); // 1 = Road

// // Make roads slightly thicker (3x3 brush) for cars to pass
// for (int ix = -1; ix <= 1; ix++) {
// for (int iy = -1; iy <= 1; iy++) {
// world.setTerrain(x0 + ix, y0 + iy, 0, (byte) 1);
// }
// }

// if (x0 == x1 && y0 == y1)
// break;
// int e2 = 2 * err;
// if (e2 > -dy) {
// err -= dy;
// x0 += sx;
// }
// if (e2 < dx) {
// err += dx;
// y0 += sy;
// }
// }
// }

// private static float map(float value, float start1, float stop1, float
// start2, float stop2) {
// return start2 + (stop2 - start2) * ((value - start1) / (stop1 - start1));
// }
// }