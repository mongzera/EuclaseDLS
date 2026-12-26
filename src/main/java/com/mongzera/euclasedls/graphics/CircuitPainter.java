package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.TerminalNode;
import com.mongzera.euclasedls.sim.nodes.State;

import java.awt.*;
import java.awt.geom.*;

final class CircuitPainter {

    static final Color BACKGROUND = new Color(17, 24, 34);
    static final Color GRID = new Color(37, 49, 63);
    static final Color HIGH = new Color(65, 220, 156);
    static final Color LOW = new Color(113, 133, 157);
    static final Color ACCENT = new Color(107, 166, 255);
    static final Color TEXT = new Color(225, 234, 245);
    static final Color FILL = new Color(38, 54, 72);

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
            d.translate(gate.x, gate.y);

            if (selected) {
                drawSelection(d);
            }

            if (gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE) {
                drawInput(d, gate);
                return;
            }else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE) {
                drawOutput(d, gate);
                return;
            }

            drawLeads(d, gate);
            drawGateSymbol(d, gate, selected);
            drawGateLabel(d, gate);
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
                CircuitGate.WIDTH,
                CircuitGate.HEIGHT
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

    private static void drawSelection(Graphics2D g) {
        g.setColor(ACCENT);
        g.setStroke(new BasicStroke(1.5f));

        g.drawRoundRect(
                -8, -7,
                CircuitGate.WIDTH + 16,
                CircuitGate.HEIGHT + 14,
                14, 14
        );
    }

    private static void drawGateLabel(
            Graphics2D g, CircuitGate gate) {

        String name = gate.kind.name();

        g.setColor(TEXT);
        g.setFont(new Font(
                Font.SANS_SERIF, Font.BOLD, 13
        ));

        FontMetrics fm = g.getFontMetrics();

        int x = CircuitGate.WIDTH / 2
                - fm.stringWidth(name) / 2;

        int y = CircuitGate.HEIGHT / 2
                + (fm.getAscent() - fm.getDescent()) / 2;

        g.drawString(name, x, y);
    }

    private static void drawLeads(
            Graphics2D g, CircuitGate gate) {

        g.setStroke(new BasicStroke(2f));

        for (int i = 0; i < gate.inputs.length; i++) {
            Point p = gate.inputPoint(i);

            int y = p.y - gate.y;

            g.setColor(signal(gate.inputs[i].getState()));
            g.drawLine(0, y, 35, y);
        }

        Point output = gate.outputPoint();
        int outputY = output.y - gate.y;

        g.setColor(signal(gate.output.getState()));

        g.drawLine(
                82, outputY,
                CircuitGate.WIDTH, outputY
        );
    }

    private static void drawPins(
            Graphics2D g,
            CircuitGate gate,
            CircuitDocument doc) {

        for (int i = 0; i < gate.inputs.length; i++) {

            Point p = gate.inputPoint(i);
            int y = p.y - gate.y;

            boolean connected = doc.connected(gate, i);
            byte state = gate.inputs[i].getState();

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

        Point p = gate.outputPoint();

        pin(
                g,
                p.x - gate.x,
                p.y - gate.y,
                gate.output.getState(),
                false
        );
    }

    // --------------------------------------------------
    // Terminal rendering
    // --------------------------------------------------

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

        byte state = gate.output.getState();
        boolean high = state == State.ON;

        Color color = high ? HIGH : LOW;

        g.setColor(color);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(65, 38, 110, 38);

        g.setColor(high ? new Color(25, 110, 75) : FILL);
        g.fillRoundRect(15, 15, 50, 46, 8, 8);

        g.setColor(color);
        g.drawRoundRect(15, 15, 50, 46, 8, 8);

        g.setColor(TEXT);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));

        String value = high ? "1" : "0";
        FontMetrics fm = g.getFontMetrics();

        g.drawString(value, 40 - fm.stringWidth(value) / 2, 46);

        pin(g, 110, 38, state, false);

        // Terminal name
        drawTerminalName(g, (TerminalNode) gate.output, 40, 8);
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