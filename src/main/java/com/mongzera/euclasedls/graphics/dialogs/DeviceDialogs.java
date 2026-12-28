package com.mongzera.euclasedls.graphics.dialogs;

import com.mongzera.euclasedls.sim.circuit.Bus;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;

import javax.swing.*;
import java.awt.*;

public final class DeviceDialogs {
    private DeviceDialogs() {}

    public static int chooseWidth(Component parent, String label) {
        JSpinner width = new JSpinner(new SpinnerNumberModel(8, 2, Bus.MAX_WIDTH, 1));
        String range = "2 to " + Bus.MAX_WIDTH;
        while (JOptionPane.showConfirmDialog(parent, new Object[]{"Bit width (" + range + ")", width},
                label, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                width.commitEdit();
                int bits = (Integer) width.getValue();
                Bus.checkWidth(bits);
                return bits;
            } catch (java.text.ParseException | IllegalArgumentException invalid) {
                JOptionPane.showMessageDialog(parent, "Enter a width from " + range + ".");
            }
        }
        return 0;
    }

    public static boolean editWord(Component canvas, Node[] nodes, int start, int width) {
        String value = Long.toString(Bus.read(nodes, start, width));
        while (true) {
            value = JOptionPane.showInputDialog(canvas,
                    "Unsigned " + width + "-bit value (decimal, 0x hex, or 0b binary)", value);
            if (value == null) return false;
            try {
                value = value.strip().toLowerCase(java.util.Locale.ROOT);
                int radix = value.startsWith("0x") ? 16 : value.startsWith("0b") ? 2 : 10;
                long parsed = Long.parseLong(radix == 10 ? value : value.substring(2), radix);
                Bus.write(nodes, start, width, parsed);
                return true;
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(canvas, "Enter a value from 0 to " + ((1L << width) - 1));
            }
        }
    }

    public static boolean editClock(Component canvas, OscillatorNode clock) {
        var high = new TimingControl("HIGH duration", clock.highMillis(), OscillatorNode.MAX_MILLIS);
        var low = new TimingControl("LOW duration", clock.lowMillis(), OscillatorNode.MAX_MILLIS);
        JLabel cycle = new JLabel("", SwingConstants.CENTER);
        Runnable preview = () -> cycle.setText("Full cycle = " + (high.value() + low.value()) + " ms");
        high.slider.addChangeListener(event -> preview.run());
        low.slider.addChangeListener(event -> preview.run());
        preview.run();
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.add(high, BorderLayout.NORTH);
        panel.add(low, BorderLayout.CENTER);
        panel.add(cycle, BorderLayout.SOUTH);
        if (!confirmTiming(canvas, "Oscillator timing", panel, high, low)) return false;
        clock.setTiming(high.value(), low.value());
        return true;
    }

    public static int editDelay(Component canvas, int initial) {
        var delay = new TimingControl("Delay", initial, DelayGate.MAX_MILLIS);
        return confirmTiming(canvas, "Signal delay", delay, delay) ? delay.value() : initial;
    }

    private static boolean confirmTiming(Component canvas, String title, JPanel panel, TimingControl... controls) {
        while (JOptionPane.showConfirmDialog(canvas, panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            TimingControl invalid = java.util.Arrays.stream(controls)
                    .filter(control -> !control.validInput()).findFirst().orElse(null);
            if (invalid == null) return true;
            JOptionPane.showMessageDialog(canvas, "Enter a whole number from 1 to " + invalid.slider.getMaximum() + " ms.",
                    title, JOptionPane.WARNING_MESSAGE);
        }
        return false;
    }

}
