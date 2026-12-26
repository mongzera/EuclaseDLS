package com.mongzera.euclasedls.graphics;

import java.awt.*;
import com.mongzera.euclasedls.sim.circuit.Bus;

import static com.mongzera.euclasedls.graphics.CircuitPainter.*;

final class DevicePainter {
    private DevicePainter() {}

    // Active-high segments a through g, clockwise from the top, then the center.
    private static final Rectangle[] SEGMENTS = {
            new Rectangle(10, 0, 48, 9), new Rectangle(59, 10, 9, 52),
            new Rectangle(59, 73, 9, 52), new Rectangle(10, 126, 48, 9),
            new Rectangle(0, 73, 9, 52), new Rectangle(0, 10, 9, 52),
            new Rectangle(10, 63, 48, 9)
    };

    static String wordText(CircuitGate gate) {
        long value = Bus.read(gate.isInputTerminal() ? gate.outputs : gate.inputs, 0, gate.bits);
        return switch (gate.kind) {
            case BINARY -> String.format("%" + gate.bits + "s", Long.toBinaryString(value)).replace(' ', '0');
            case DECIMAL -> Long.toString(value);
            default -> String.format("0x%0" + ((gate.bits + 3) / 4) + "X", value);
        };
    }

    static void drawWord(Graphics2D g, CircuitGate gate) {
        g.setColor(FILL);
        g.fillRoundRect(12, 0, gate.width - 24, gate.height, 10, 10);
        g.setColor(BACKGROUND);
        g.fillRoundRect(18, 24, gate.width - 36, 34, 8, 8);
        g.setFont(CircuitGate.LABEL);
        g.setColor(TEXT);
        String title = gate.numerical() ? gate.kind.name() : gate.label();
        g.drawString(title, (gate.width - g.getFontMetrics().stringWidth(title)) / 2, 17);
        String label = gate.bits + " bits" + (gate.isInputTerminal() ? "  /  Edit" : "");
        g.setColor(BUS);
        g.drawString(label, (gate.width - g.getFontMetrics().stringWidth(label)) / 2, 74);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
        String value = wordText(gate);
        g.drawString(value, (gate.width - g.getFontMetrics().stringWidth(value)) / 2, 46);
    }

    static void draw(Graphics2D g, CircuitGate gate) {
        g.setStroke(new BasicStroke(2f));
        g.setFont(CircuitGate.LABEL);
        if (gate.kind == CircuitGate.Kind.SEVEN_SEGMENT) {
            g.setColor(FILL);
            g.fillRoundRect(16, 0, 144, gate.height, 12, 12);
            for (int i = 0; i < 7; i++) {
                int y = gate.inputY(i);
                g.setColor(signal(gate.inputs[i].getState()));
                g.drawLine(0, y, 16, y);
                g.setColor(TEXT);
                g.drawString(String.valueOf((char) ('a' + i)), 25, y + 5);
            }
            g.setColor(BACKGROUND);
            g.fillRoundRect(46, 30, 96, 166, 10, 10);
            g.translate(60, 45);
            segments(g, gate);
            g.translate(-60, -45);
        } else if (gate.kind == CircuitGate.Kind.LED) {
            boolean lit = gate.inputs[0].getState() == 1;
            g.setColor(lit ? HIGH : LOW);
            g.drawLine(0, 38, 34, 38);
            g.drawOval(34, 14, 48, 48);
            g.setColor(lit ? HIGH : FILL);
            g.fillOval(38, 18, 40, 40);
            g.setColor(lit ? Color.WHITE : LOW);
            g.fillOval(47, 25, 9, 9);
        } else {
            g.setColor(signal(gate.outputs[0].getState()));
            g.drawLine(78, 38, 110, 38);
            g.drawRoundRect(12, 18, 66, 40, 10, 10);
            String text = gate.kind.name();
            g.drawString(text, 45 - g.getFontMetrics().stringWidth(text) / 2, 43);
        }
    }

    private static void segments(Graphics2D g, CircuitGate gate) {
        for (int i = 0; i < SEGMENTS.length; i++) {
            Rectangle r = SEGMENTS[i];
            g.setColor(gate == null || gate.inputs[i].getState() == 1 ? HIGH : FILL);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
        }
    }

    static GatePalette.IconPainter sourceIcon(String text, Color color) {
        return (g, bounds, fill, outline) -> {
            int x = (int) bounds.getCenterX(), y = (int) bounds.getCenterY();
            g.setStroke(new BasicStroke(2f));
            g.setColor(color);
            g.drawRoundRect(x - 26, y - 14, 48, 28, 12, 12);
            g.drawLine(x + 22, y, x + 32, y);
            g.setFont(CircuitGate.LABEL);
            g.drawString(text, x - 2 - g.getFontMetrics().stringWidth(text) / 2, y + 5);
        };
    }

    static void ledIcon(Graphics2D g, Rectangle bounds, Color fill, Color outline) {
        int x = (int) bounds.getCenterX(), y = (int) bounds.getCenterY();
        g.setColor(HIGH);
        g.drawLine(bounds.x, y, x, y);
        g.fillOval(x - 14, y - 14, 28, 28);
        g.setColor(Color.WHITE);
        g.fillOval(x - 8, y - 8, 6, 6);
    }

    static void displayIcon(Graphics2D g, Rectangle bounds, Color fill, Color outline) {
        double scale = bounds.height / 148.0;
        g.translate(bounds.getCenterX() - 34 * scale, bounds.y + 5 * scale);
        g.scale(scale, scale);
        segments(g, null);
    }
}
