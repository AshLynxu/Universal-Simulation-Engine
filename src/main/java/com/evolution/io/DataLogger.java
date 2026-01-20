package com.evolution.io;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class DataLogger {
    private static DataLogger instance;
    private FileWriter writer;
    private String fileName = "history.csv";

    // Data buffer
    private List<String> buffer = new ArrayList<>();

    public static synchronized DataLogger getInstance() {
        if (instance == null) {
            instance = new DataLogger();
        }
        return instance;
    }

    public DataLogger() {
        try {
            writer = new FileWriter(fileName, false); // Overwrite mode
            writer.write("Tick,AvgTripDuration,ActiveCars,CompletedTrips\n");
            writer.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void log(long tick, float avgTripDuration, int activeCars, int completedTrips) {
        String line = tick + "," + avgTripDuration + "," + activeCars + "," + completedTrips + "\n";
        try {
            writer.write(line);
            writer.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void close() {
        try {
            if (writer != null) {
                writer.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
