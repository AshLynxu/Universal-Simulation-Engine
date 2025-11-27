package com.evolution.ui;

import javax.swing.*;
import java.awt.*;

public class StatsBar extends JPanel {

    private JLabel label;
    private JProgressBar bar;

    public StatsBar(String title, Color barColor) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(new Color(40, 40, 45));
        setAlignmentX(Component.LEFT_ALIGNMENT);

        // 1. Title Label
        label = new JLabel(title);
        label.setForeground(Color.LIGHT_GRAY);
        label.setFont(new Font("SansSerif", Font.ITALIC, 12));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(label);

        add(Box.createVerticalStrut(3));

        // 2. Progress Bar
        bar = new JProgressBar(0, 100);
        bar.setForeground(barColor);
        bar.setBackground(new Color(20, 20, 20));
        bar.setStringPainted(true);
        bar.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(bar);
    }

    public void update(int value, String textOverride) {
        bar.setValue(value);
        if (textOverride != null) {
            bar.setString(textOverride);
        } else {
            bar.setString(value + "%");
        }
    }
}