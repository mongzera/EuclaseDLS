package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import com.mongzera.euclasedls.sim.circuit.TerminalNode;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.nodes.State;

import java.awt.*;
import java.awt.geom.*;

final class CircuitPainter {

    static final Color BACKGROUND = new Color(32, 33, 36);
    static final Color GRID = new Color(58, 60, 64);
    static final Color BUS = new Color(195, 151, 255);
    static final Color UNSTABLE = new Color(255, 159, 67);
    static final Color HIGH = new Color(65, 220, 156);
    static final Color LOW = new Color(137, 147, 160);
    static final Color ACCENT = new Color(107, 166, 255);
    static final Color TEXT = new Color(225, 234, 245);
    static final Color FILL = new Color(54, 57, 63);

    private CircuitPainter() {}

    static Color signal(byte state) {
        return state == State.ON ? HIGH : LOW;
    }

    // --------------------------------------------------
    // Wire rendering
    // --------------------------------------------------

    static void wire(Graphics2D g, Point a, Point b, Color color) {
        int mid = (a.x + b.x) / 2;

        Path2D p = new Path2D.Double();

        p.moveTo(a.x, a.y);
        p.lineTo(mid, a.y);
        p.lineTo(mid, b.y);
        p.lineTo(b.x, b.y);

        g.setColor(color);
        g.setStroke(new BasicStroke(
                2.5f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));

        g.draw(p);
    }

    // --------------------------------------------------
    // Component rendering
    // --------------------------------------------------

    static void gate(
            Graphics2D g,
            CircuitGate gate,
            boolean selected,
            CircuitDocument doc) {

        Graphics2D d = (Graphics2D) g.create();

        try {
            d.transform(gate.transform());

            if (selected) {
                drawSelection(d, gate);
            }

            if (gate.kind == CircuitGate.Kind.NOTE) {
                d.setColor(new Color(74, 62, 37));
                d.fillRoundRect(0, 0, gate.width, gate.height, 8, 8);
                d.setColor(new Color(255, 218, 137));
                d.setFont(CircuitGate.LABEL);
                d.drawString(gate.label(), 12, 21);
                return;
            }
            if (gate.bits > 0) {
                drawLeads(d, gate);
                DevicePainter.drawWord(d, gate);
                drawPins(d, gate, doc);
                return;
            }
            if (gate.isInputTerminal()) {
                drawInput(d, gate);
                return;
            }else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE) {
                drawOutput(d, gate);
                return;
            }

            if (gate.isDisplay() || gate.kind == CircuitGate.Kind.HIGH || gate.kind == CircuitGate.Kind.LOW) {
                DevicePainter.draw(d, gate);
                drawPins(d, gate, doc);
                return;
            }
            drawLeads(d, gate);
            if (gate.definition instanceof CircuitDefinition circuit) {
                drawCircuit(d, gate, circuit, selected);
            } else {
                drawGateSymbol(d, gate, selected);
                drawGateLabel(d, gate);
            }
            drawPins(d, gate, doc);

        } finally {
            d.dispose();
        }
    }

    private static void drawGateSymbol(
            Graphics2D g,
            CircuitGate gate,
            boolean selected) {

        Rectangle bounds = new Rectangle(
                0, 0,
                gate.width,
                gate.height
        );

        Color outline = selected ? ACCENT : LOW;

        switch (gate.kind.name()) {
            case "AND" ->
                    GatePainter.drawAnd(g, bounds, FILL, outline);

            case "OR" ->
                    GatePainter.drawOr(g, bounds, FILL, outline);

            case "XOR" ->
                    GatePainter.drawXor(g, bounds, FILL, outline);

            case "XNOR" ->
                    GatePainter.drawXnor(g, bounds, FILL, outline);

            case "NAND" ->
                    GatePainter.drawNand(g, bounds, FILL, outline);

            case "NOR" ->
                    GatePainter.drawNor(g, bounds, FILL, outline);

            case "NOT" ->
                    GatePainter.drawNot(g, bounds, FILL, outline);

            case "BUFFER" ->
                    GatePainter.drawBuffer(g, bounds, FILL, outline);

            default ->
                    GatePainter.drawCustom(g, bounds, FILL, outline);
        }
    }

    // --------------------------------------------------
    // Component decorations
    // --------------------------------------------------

    private static void drawSelection(Graphics2D g, CircuitGate gate) {
        g.setColor(ACCENT);
        g.setStroke(new BasicStroke(1.5f));

        g.drawRoundRect(
                -8, -7,
                gate.width + 16,
                gate.height + 14,
                14, 14
        );
    }

    private static void drawGateLabel(
            Graphics2D g, CircuitGate gate) {

        if (gate.kind == CircuitGate.Kind.BUFFER) return;
        String name = gate.kind == CircuitGate.Kind.DELAY ? gate.delayMillis() + " ms" : gate.kind.name();

        g.setColor(TEXT);
        g.setFont(new Font(
                Font.SANS_SERIF, Font.BOLD, 13
        ));

        FontMetrics fm = g.getFontMetrics();

        int x = gate.width / 2
                - fm.stringWidth(name) / 2;

        int y = gate.height / 2
                + (fm.getAscent() - fm.getDescent()) / 2;

        g.drawString(name, x, y);
    }

    private static void drawLeads(
            Graphics2D g, CircuitGate gate) {

        g.setStroke(new BasicStroke(2f));

        for (int i = 0; i < gate.inputCount(); i++) {
            int y = gate.inputY(i);

            g.setColor(gate.inputWidth(i) > 1 ? BUS : signal(gate.inputs[gate.inputStart(i)].getState()));
            g.drawLine(0, y, 35, y);
        }

        for (int i = 0; i < gate.outputCount(); i++) {
            int y = gate.outputY(i);
            g.setColor(gate.outputWidth(i) > 1 ? BUS : signal(gate.outputs[gate.outputStart(i)].getState()));
            g.drawLine(gate.width - 28, y, gate.width, y);
        }
    }

    private static void drawCircuit(Graphics2D g, CircuitGate gate, CircuitDefinition circuit, boolean selected) {
        g.setColor(FILL);
        g.fillRoundRect(12, 0, gate.width - 24, gate.height, 12, 12);
        g.setColor(selected ? ACCENT : LOW);
        g.drawRoundRect(12, 0, gate.width - 24, gate.height, 12, 12);
        g.drawLine(12, 29, gate.width - 12, 29);
        g.setFont(CircuitGate.LABEL);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(TEXT);
        g.drawString(circuit.name(), (gate.width - fm.stringWidth(circuit.name())) / 2, 20);
        for (int i = 0; i < gate.inputCount(); i++) {
            g.drawString(gate.inputLabels().get(i), 23, gate.inputY(i) + 5);
        }
        for (int i = 0; i < gate.outputCount(); i++) {
            String name = gate.outputLabels().get(i);
            g.drawString(name, gate.width - 23 - fm.stringWidth(name), gate.outputY(i) + 5);
        }
    }

    private static void drawPins(
            Graphics2D g,
            CircuitGate gate,
            CircuitDocument doc) {

        for (int i = 0; i < gate.inputCount(); i++) {

            int y = gate.inputY(i);

            boolean connected = doc.connected(gate, i);
            if (gate.inputWidth(i) > 1) {
                busPin(g, 0, y);
                if (!connected && gate.bits == 0) {
                    long value = com.mongzera.euclasedls.sim.circuit.Bus.read(gate.inputs, gate.inputStart(i), gate.inputWidth(i));
                    String label = "0x" + Long.toHexString(value).toUpperCase(java.util.Locale.ROOT);
                    g.drawString(label, -12 - g.getFontMetrics().stringWidth(label), y + 4);
                }
                continue;
            }
            byte state = gate.inputs[gate.inputStart(i)].getState();

            pin(g, 0, y, state, !connected);

            if (!connected) {
                g.setColor(signal(state));

                g.setFont(new Font(
                        Font.MONOSPACED, Font.BOLD, 12
                ));

                g.drawString(
                        state == State.ON ? "1" : "0",
                        -24, y + 4
                );
            }
        }

        for (int i = 0; i < gate.outputCount(); i++) {
            if (gate.outputWidth(i) > 1) busPin(g, gate.width, gate.outputY(i));
            else pin(g, gate.width, gate.outputY(i), gate.outputs[gate.outputStart(i)].getState(), false);
        }
    }

    // --------------------------------------------------
    // Terminal rendering
    // --------------------------------------------------

    private static void busPin(Graphics2D g, int x, int y) {
        g.setColor(BUS);
        g.fillRoundRect(x - 7, y - 7, 14, 14, 4, 4);
        g.setColor(BACKGROUND);
        g.fillRect(x - 3, y - 3, 6, 6);
        g.setColor(BUS);
    }

    private static void drawTerminalName(
            Graphics2D g, TerminalNode terminal, int centerX, int y) {

        String name = terminal.getName();

        if (name == null || name.isBlank()) return;

        g.setColor(TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));

        FontMetrics fm = g.getFontMetrics();

        g.drawString(
                name,
                centerX - fm.stringWidth(name) / 2,
                y
        );
    }

    private static void drawInput(Graphics2D g, CircuitGate gate) {

        byte state = gate.outputs[0].getState();
        boolean high = state == State.ON;

        Color color = high ? HIGH : LOW;

        g.setColor(color);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(65, 38, 110, 38);

        g.setColor(high ? new Color(25, 110, 75) : FILL);
        int arc = gate.kind == CircuitGate.Kind.BUTTON ? 46 : 8;
        g.fillRoundRect(15, 15, 50, 46, arc, arc);

        g.setColor(color);
        g.drawRoundRect(15, 15, 50, 46, arc, arc);

        g.setColor(TEXT);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));

        String value = gate.kind == CircuitGate.Kind.BUTTON ? "PUSH" : high ? "1" : "0";
        if (gate.outputs[0] instanceof OscillatorNode clock) {
            value = clock.isRunning() ? (clock.highMillis() + clock.lowMillis()) + " ms" : "Off";
            g.setFont(CircuitGate.LABEL.deriveFont(value.length() >= 7 ? 9f : 11f));
        } else if (gate.kind == CircuitGate.Kind.BUTTON) g.setFont(CircuitGate.LABEL);
        FontMetrics fm = g.getFontMetrics();

        g.drawString(value, 40 - fm.stringWidth(value) / 2, 46);

        pin(g, 110, 38, state, false);

        // Terminal name
        drawTerminalName(g, (TerminalNode) gate.outputs[0], 40, 8);
    }

    private static void drawOutput(Graphics2D g, CircuitGate gate) {

        byte state = gate.inputs[0].getState();
        boolean high = state == State.ON;

        Color color = high ? HIGH : LOW;

        g.setColor(color);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(0, 38, 45, 38);

        g.setColor(high ? new Color(25, 110, 75) : FILL);
        g.fillOval(45, 15, 50, 46);

        g.setColor(color);
        g.drawOval(45, 15, 50, 46);

        g.setColor(TEXT);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));

        String value = high ? "1" : "0";
        FontMetrics fm = g.getFontMetrics();

        g.drawString(value, 70 - fm.stringWidth(value) / 2, 46);

        pin(g, 0, 38, state, false);

        // Terminal name
        drawTerminalName(g, (TerminalNode) gate.inputs[0], 70, 8);
    }

    // --------------------------------------------------
    // Pin rendering
    // --------------------------------------------------

    private static void pin(
            Graphics2D g,
            int x, int y,
            byte state,
            boolean toggle) {

        g.setColor(BACKGROUND);
        g.fillOval(x - 6, y - 6, 12, 12);

        g.setColor(signal(state));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(x - 6, y - 6, 12, 12);

        if (state == State.ON || toggle) {
            g.fillOval(x - 3, y - 3, 6, 6);
        }
    }
}