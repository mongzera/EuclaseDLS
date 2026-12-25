package com.mongzera.euclasedls.graphics;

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

    static Color signal(byte state) { return state == State.ON ? HIGH : LOW; }

    static void wire(Graphics2D g, Point a, Point b, Color color) {
        int mid = (a.x + b.x) / 2;
        Path2D p = new Path2D.Double();
        p.moveTo(a.x, a.y);
        p.lineTo(mid, a.y);
        p.lineTo(mid, b.y);
        p.lineTo(b.x, b.y);
        g.setColor(color);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
    }

    static void gate(Graphics2D g, CircuitGate gate, boolean selected, CircuitDocument doc) {
        Graphics2D d = (Graphics2D) g.create();
        d.translate(gate.x, gate.y);
        if (selected) {
            d.setColor(ACCENT);
            d.setStroke(new BasicStroke(1.5f));
            d.drawRoundRect(-8, -7, CircuitGate.WIDTH + 16, CircuitGate.HEIGHT + 14, 14, 14);
        }

        // ANSI-inspired gate shapes, with space at either end for pins.
        Path2D p = new Path2D.Double();
        if (gate.kind == CircuitGate.Kind.TERMINAL_NODE) {
            drawInput(d, gate);
            d.dispose();
            return;
        }
        else if (gate.kind == CircuitGate.Kind.AND) {
            p.moveTo(22, 10);
            p.lineTo(51, 10);
            p.curveTo(101, 10, 101, 66, 51, 66);
            p.lineTo(22, 66);
        } else {
            p.moveTo(18, 10);
            p.curveTo(53, 8, 75, 11, 92, 38);
            p.curveTo(75, 65, 53, 68, 18, 66);
            p.curveTo(35, 48, 35, 28, 18, 10);
        }
        p.closePath();

        d.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 2; i++) {
            int y = 23 + i * 30;
            d.setColor(signal(gate.inputs[i].getState()));
            d.drawLine(0, y, 31, y);
        }
        d.setColor(signal(gate.output.getState()));
        d.drawLine(82, 38, 110, 38);
        d.setColor(FILL);
        d.fill(p);
        d.setColor(selected ? ACCENT : LOW);
        d.draw(p);
        d.setColor(TEXT);
        d.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        String name = gate.kind.name();
        d.drawString(name, 54 - d.getFontMetrics().stringWidth(name) / 2, 43);

        for (int i = 0; i < 2; i++) {
            int y = 23 + i * 30;
            boolean connected = doc.connected(gate, i);
            pin(d, 0, y, gate.inputs[i].getState(), !connected);
            if (!connected) {
                d.setColor(signal(gate.inputs[i].getState()));
                d.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
                d.drawString(gate.inputs[i].getState() == State.ON ? "1" : "0", -24, y + 4);
            }
        }
        pin(d, 110, 38, gate.output.getState(), false);
        d.dispose();
    }

    private static void drawInput( Graphics2D g, CircuitGate gate ) {
        boolean high = gate.output.getState() == State.ON;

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

        g.drawString(high ? "1" : "0", 33, 46);

        pin(g, 110, 38, gate.output.getState(), false);
    }

    private static void pin(Graphics2D g, int x, int y, byte state, boolean toggle) {
        g.setColor(BACKGROUND);
        g.fillOval(x - 6, y - 6, 12, 12);
        g.setColor(signal(state));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(x - 6, y - 6, 12, 12);
        if (state == State.ON || toggle) g.fillOval(x - 3, y - 3, 6, 6);
    }
}
