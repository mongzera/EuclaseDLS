package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.nodes.InputNode;
import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.nodes.TerminalNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.Consumer;

final class CircuitCanvas extends JPanel {
    private final CircuitDocument doc;
    private final Consumer<String> status;
    private CircuitGate selected, wireSource;
    private Point mouse = new Point(), dragOffset;

    CircuitCanvas(CircuitDocument doc, Consumer<String> status) {
        this.doc = doc;
        this.status = status;
        setBackground(CircuitPainter.BACKGROUND);
        setPreferredSize(new Dimension(1600, 1000));
        setFocusable(true);

        MouseAdapter adapter = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { handlePress(e); }
            @Override public void mouseDragged(MouseEvent e) {
                mouse = e.getPoint();
                if (dragOffset != null && selected != null) {
                    selected.x = Math.max(30, Math.min(getWidth() - 130, mouse.x - dragOffset.x));
                    selected.y = Math.max(15, Math.min(getHeight() - 90, mouse.y - dragOffset.y));
                }
                repaint();
            }
            @Override public void mouseMoved(MouseEvent e) {
                mouse = e.getPoint();
                if (wireSource != null) repaint();
            }
            @Override public void mouseReleased(MouseEvent e) { dragOffset = null; }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);

        bind("DELETE", "deleteGate", this::deleteSelection);
        bind("ESCAPE", "cancelWire", () -> {
            wireSource = null;
            status.accept("Connection cancelled.");
            repaint();
        });
    }

    private void bind(String key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    void addGate(CircuitGate.Kind kind) {
        Rectangle visible = getVisibleRect();
        int offset = (doc.gates().size() % 6) * 24;
        selected = doc.add(kind, visible.x + 100 + offset, visible.y + 90 + offset);
        wireSource = null;
        status.accept("Drag the new gate to position it.");
        requestFocusInWindow();
        repaint();
    }

    void deleteSelection() {
        if (selected != null) {
            if (wireSource == selected) wireSource = null;
            doc.remove(selected);
            selected = null;
            status.accept("Gate deleted.");
            repaint();
        }
    }

    void reset(boolean sample) {
        selected = wireSource = null;
        dragOffset = null;
        if (sample) doc.sample(); else doc.clear();
        status.accept(sample ? "Example loaded. Toggle the leftmost OR inputs." : "Empty circuit.");
        repaint();
    }

    private void handlePress(MouseEvent e) {
        requestFocusInWindow();
        mouse = e.getPoint();
        List<CircuitGate> gates = doc.gates();

        for (int k = gates.size() - 1; k >= 0; k--) {
            CircuitGate gate = gates.get(k);
            for (int i = 0; i < gate.inputs.length; i++) {
                if (mouse.distance(gate.inputPoint(i)) > 13) continue;
                if (SwingUtilities.isRightMouseButton(e)) {
                    doc.disconnect(gate, i);
                    status.accept("Input disconnected.");
                } else if (SwingUtilities.isLeftMouseButton(e)) {
                    if (wireSource != null) {
                        status.accept(doc.connect(wireSource, gate, i));
                        wireSource = null;
                    } else if (!doc.connected(gate, i)) {
                        gate.inputs[i].setState(gate.inputs[i].getState() == State.ON
                                ? State.OFF : State.ON);
                        status.accept("Input toggled.");
                    } else status.accept("Connected input: right-click to disconnect.");
                }
                repaint();
                return;
            }
            if (mouse.distance(gate.outputPoint()) <= 13 && SwingUtilities.isLeftMouseButton(e)) {
                wireSource = gate;
                status.accept("Select an unconnected input to complete the wire.");
                repaint();
                return;
            }
        }

        if (!SwingUtilities.isLeftMouseButton(e)) return;

        for (int k = gates.size() - 1; k >= 0; k--) {
            CircuitGate gate = gates.get(k);

            // NEW: Handle standalone input switch
            if (gate.kind == CircuitGate.Kind.TERMINAL_NODE) {
                Rectangle switchBounds = new Rectangle(
                        gate.x + 15,
                        gate.y + 15,
                        50,
                        46
                );

                if (switchBounds.contains(mouse)) {
                    ((TerminalNode) gate.output).toggle();

                    status.accept("Input toggled.");
                    repaint();
                    return;
                }
            }

            // Existing gate selection and dragging
            if (gate.bounds().contains(mouse)) {
                selected = gate;
                dragOffset = new Point(
                        mouse.x - gate.x,
                        mouse.y - gate.y
                );

                repaint();
                return;
            }
        }

        selected = null;
        wireSource = null;
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Rectangle clip = g.getClipBounds();
        g.setColor(CircuitPainter.GRID);
        for (int x = clip.x / 20 * 20; x < clip.x + clip.width; x += 20)
            for (int y = clip.y / 20 * 20; y < clip.y + clip.height; y += 20)
                g.fillOval(x, y, 2, 2);

        for (CircuitWire wire : doc.wires())
            CircuitPainter.wire(g, wire.source.outputPoint(), wire.target.inputPoint(wire.input),
                    CircuitPainter.signal(wire.source.output.getState()));

        if (wireSource != null)
            CircuitPainter.wire(g, wireSource.outputPoint(), mouse, CircuitPainter.ACCENT);

        for (CircuitGate gate : doc.gates())
            CircuitPainter.gate(g, gate, gate == selected, doc);

        g.dispose();
    }
}
