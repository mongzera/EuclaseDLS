package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.function.Consumer;

public class CircuitCanvas extends JPanel {

    private final CircuitDocument doc;

    private final CanvasViewport viewport;
    private final CircuitMouseController controller;

    CircuitCanvas(
            CircuitDocument doc,
            Consumer<String> status
    ) {
        this.doc = doc;
        setLayout(null);
        ToolTipManager.sharedInstance().registerComponent(this);

        setBackground(CircuitPainter.BACKGROUND);
        setFocusable(true);

        viewport = new CanvasViewport(this);

        controller = new CircuitMouseController(
                this,
                doc,
                viewport,
                status
        );

        addMouseListener(controller);
        addMouseMotionListener(controller);
        addMouseWheelListener(controller);

        bind("HOME", "resetView", controller::resetView);
        bind("F2", "renameTerminal", () -> {
            var selected = controller.getSelection().getSelected();
            if (selected.size() == 1) rename(selected.iterator().next());
        });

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

    @Override
    public String getToolTipText(java.awt.event.MouseEvent event) {
        Point point = viewport.toWorld(event.getPoint());
        for (CircuitGate gate : doc.gates()) {
            if (gate.terminal() != null && gate.labelBounds().contains(point)) {
                return "Double-click or press F2 on a selected terminal to rename";
            }
        }
        return null;
    }

    private JTextField nameField;
    private CircuitGate editing;

    void rename(CircuitGate gate) {
        if (gate.terminal() == null || nameField != null) return;
        editing = gate;
        JTextField field = new JTextField(gate.terminal().getName());
        nameField = field;
        Rectangle label = gate.labelBounds();
        Point center = viewport.toScreen(new Point(label.x + label.width / 2, label.y + label.height / 2));
        int width = Math.max(150, field.getPreferredSize().width + 16);
        int height = field.getPreferredSize().height;
        field.setBounds(Math.max(0, Math.min(center.x - width / 2, getWidth() - width)),
                Math.max(0, center.y - height / 2), width, height);
        field.addActionListener(e -> finishRename(true));
        field.registerKeyboardAction(e -> finishRename(false), KeyStroke.getKeyStroke("ESCAPE"), WHEN_FOCUSED);
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                if (field == nameField) finishRename(true);
            }
        });
        add(field);
        field.selectAll();
        field.requestFocusInWindow();
        repaint();
    }

    void finishRename(boolean commit) {
        if (nameField == null) return;
        JTextField field = nameField;
        nameField = null;
        String name = field.getText().strip();
        if (commit && !name.isBlank()) editing.terminal().setName(name);
        editing = null;
        boolean focused = field.isFocusOwner();
        remove(field);
        if (focused) requestFocusInWindow();
        repaint();
    }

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

    CircuitProject snapshot() {
        finishRename(true);
        return CircuitProject.capture(doc, viewport.snapshot());
    }

    void openProject(CircuitProject project) {
        CircuitDocument loaded = project.rebuild();
        controller.reset(false);
        doc.replaceWith(loaded);
        viewport.restore(project.view());
        repaint();
    }

    void resetView() {
        controller.resetView();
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
            clip = new Rectangle(viewport.toWorld(new Point()),
                    new Dimension((int) Math.ceil(getWidth() / getZoom()),
                                  (int) Math.ceil(getHeight() / getZoom())));
        }
        g.setColor(CircuitPainter.GRID);
        long startX = Math.floorDiv((long) clip.x, 20) * 20;
        long startY = Math.floorDiv((long) clip.y, 20) * 20;
        for (long x = startX; x < clip.getMaxX(); x += 20) {
            for (long y = startY; y < clip.getMaxY(); y += 20) {
                g.fillOval((int) x, (int) y, 2, 2);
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