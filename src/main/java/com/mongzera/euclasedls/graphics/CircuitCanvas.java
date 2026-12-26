package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.function.Consumer;

public class CircuitCanvas extends JPanel {

    private static final int WORLD_WIDTH = 1600;
    private static final int WORLD_HEIGHT = 1000;

    private final CircuitDocument doc;

    private final CanvasViewport viewport;
    private final CircuitMouseController controller;

    CircuitCanvas(
            CircuitDocument doc,
            Consumer<String> status
    ) {
        this.doc = doc;

        setBackground(CircuitPainter.BACKGROUND);
        setFocusable(true);

        viewport = new CanvasViewport(
                this,
                WORLD_WIDTH,
                WORLD_HEIGHT
        );

        controller = new CircuitMouseController(
                this,
                doc,
                viewport,
                status
        );

        addMouseListener(controller);
        addMouseMotionListener(controller);
        addMouseWheelListener(controller);

        bind(
                "DELETE",
                "deleteGate",
                controller::deleteSelection
        );

        bind(
                "ESCAPE",
                "cancelWire",
                controller::cancelWire
        );

        bind(
                "ctrl A",
                "selectAll",
                controller::selectAll
        );

        bind(
                "ctrl C",
                "copySelection",
                controller::copySelection
        );

        bind(
                "ctrl V",
                "pasteSelection",
                controller::pasteSelection
        );
    }

    // --------------------------------------------------
    // Public interface
    // --------------------------------------------------

    void addGate(CircuitGate.Kind kind) {
        controller.addGate(kind);
    }

    void addCircuit(CircuitDefinition definition) {
        controller.addGate(CircuitGate.Kind.CUSTOM, definition);
    }

    void deleteSelection() {
        controller.deleteSelection();
    }

    void reset(boolean sample) {
        controller.reset(sample);
    }

    public double getZoom() {
        return viewport.getZoom();
    }

    // --------------------------------------------------
    // Keyboard bindings
    // --------------------------------------------------

    private void bind(
            String key,
            String name,
            Runnable action
    ) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(key),
                name
        );

        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // --------------------------------------------------
    // Rendering
    // --------------------------------------------------

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        Graphics2D g = (Graphics2D) graphics.create();

        try {
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            viewport.apply(g);

            drawGrid(g);
            drawWires(g);
            drawComponents(g);
            drawMarquee(g);

        } finally {
            g.dispose();
        }
    }

    private void drawMarquee(Graphics2D g) {

        Rectangle marquee = controller
                .getSelection()
                .getMarquee();

        if (marquee == null) return;

        Graphics2D d = (Graphics2D) g.create();

        try {
            d.setColor(new Color(107, 166, 255, 35));
            d.fill(marquee);

            d.setColor(CircuitPainter.ACCENT);

            d.setStroke(new BasicStroke(
                    (float) (1.5 / viewport.getZoom())
            ));

            d.draw(marquee);

        } finally {
            d.dispose();
        }
    }

    private void drawGrid(Graphics2D g) {

        Rectangle clip = g.getClipBounds();

        if (clip == null) {
            clip = new Rectangle(
                    0, 0, WORLD_WIDTH, WORLD_HEIGHT
            );
        }

        g.setColor(CircuitPainter.GRID);

        for (int x = clip.x / 20 * 20;
             x < clip.x + clip.width;
             x += 20) {

            for (int y = clip.y / 20 * 20;
                 y < clip.y + clip.height;
                 y += 20) {

                g.fillOval(x, y, 2, 2);
            }
        }
    }

    private void drawWires(Graphics2D g) {

        for (CircuitWire wire : doc.wires()) {

            CircuitPainter.wire(
                    g,
                    wire.source.outputPoint(wire.output),
                    wire.target.inputPoint(wire.input),
                    CircuitPainter.signal(
                            wire.source.outputs[wire.output].getState()
                    )
            );
        }

        CircuitGate source = controller.getWireSource();

        if (source != null) {

            CircuitPainter.wire(
                    g,
                    source.outputPoint(controller.getWireOutput()),
                    controller.getMouse(),
                    CircuitPainter.ACCENT
            );
        }
    }

    private void drawComponents(Graphics2D g) {

        CircuitSelection selection = controller.getSelection();

        for (CircuitGate gate : doc.gates()) {

            CircuitPainter.gate(
                    g,
                    gate,
                    selection.contains(gate),
                    doc
            );
        }
    }
}