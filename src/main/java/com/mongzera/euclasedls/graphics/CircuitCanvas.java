package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.Bus;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayDeque;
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

        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent event) { controller.releaseButton(); }
        });
        restartHistory();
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
            if (gate.label() != null && gate.labelBounds().contains(point)) {
                return "Double-click or press F2 to edit text";
            }
        }
        return null;
    }

    private JTextField nameField;
    private CircuitGate editing;

    void rename(CircuitGate gate) {
        if (gate.label() == null || nameField != null) return;
        editing = gate;
        JTextField field = new JTextField(gate.label());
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
        if (commit && !name.isBlank()) editing.setLabel(name);
        editing = null;
        recordEdit();
        boolean focused = field.isFocusOwner();
        remove(field);
        if (focused) requestFocusInWindow();
        repaint();
    }

    void addGate(CircuitGate.Kind kind) {
        controller.addGate(kind);
    }

    private boolean groupPorts;

    void addBus(CircuitGate.Kind kind, int bits) {
        controller.place(kind, null, null, bits);
    }

    void addAdapter(int bits, boolean split) {
        controller.addGate(CircuitGate.Kind.CUSTOM, Bus.adapter(bits, split));
    }

    void addCircuit(CircuitDefinition definition) {
        if (groupPorts) definition = Bus.grouped(definition);
        controller.addGate(CircuitGate.Kind.CUSTOM, definition);
    }

    boolean confirmDelete(int count) {
        String what = count == 1 ? "the selected component" : "all " + count + " selected components";
        return JOptionPane.showOptionDialog(this,
                "Delete " + what + " and attached wires from the canvas?\nYou can undo this with Ctrl+Z.",
                "Delete selection", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, new String[]{"Delete", "Cancel"}, "Cancel") == 0;
    }

    void deleteSelection() {
        controller.deleteSelection();
    }

    void reset(boolean sample) {
        controller.reset(sample);
        restartHistory();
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
        restartHistory();
        repaint();
    }

    private final ArrayDeque<CircuitProject> undo = new ArrayDeque<>();
    private final ArrayDeque<CircuitProject> redo = new ArrayDeque<>();
    private CircuitProject current;

    void updateStability() {
        putClientProperty("unstable", doc.gates().stream().anyMatch(CircuitGate::isUnstable));
    }

    private void restartHistory() {
        updateStability();
        undo.clear();
        redo.clear();
        current = CircuitProject.capture(doc, viewport.snapshot());
    }

    void recordEdit() {
        updateStability();
        CircuitProject next = CircuitProject.capture(doc, viewport.snapshot());
        if (current.gates().equals(next.gates()) && current.wires().equals(next.wires())) return;
        undo.push(current);
        if (undo.size() > 100) undo.removeLast();
        current = next;
        redo.clear();
        repaint();
    }

    void history(boolean backwards) {
        finishRename(true);
        var from = backwards ? undo : redo;
        var to = backwards ? redo : undo;
        if (from.isEmpty()) return;
        CircuitDocument restored = from.peek().rebuild();
        to.push(current);
        current = from.pop();
        controller.clearInteraction();
        doc.replaceWith(restored);
        updateStability();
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

    void addEditorMenus(JMenuBar bar) {
        JMenu edit = bar.add(new JMenu("Edit"));
        command(edit, "Undo", "ctrl Z", () -> history(true));
        command(edit, "Redo", "ctrl Y", () -> history(false));
        bind("ctrl shift Z", "redo", () -> history(false));
        edit.addSeparator();
        command(edit, "Duplicate", "ctrl D", controller::duplicate);
        command(edit, "Rotate clockwise", "ctrl R", controller::rotate);
        command(edit, "Align left edges", "ctrl shift LEFT", () -> controller.align(true));
        command(edit, "Align top edges", "ctrl shift UP", () -> controller.align(false));
        command(edit, "Add note", "ctrl shift T", () -> {
            String text = JOptionPane.showInputDialog(this, "Note text", "Add note", JOptionPane.PLAIN_MESSAGE);
            if (text != null && !text.isBlank()) controller.addNote(text.strip());
        });
        JCheckBoxMenuItem snap = new JCheckBoxMenuItem("Snap to grid");
        snap.setAccelerator(KeyStroke.getKeyStroke("ctrl G"));
        snap.addActionListener(e -> controller.snap = snap.isSelected());
        edit.add(snap);
        JCheckBoxMenuItem group = new JCheckBoxMenuItem("Group numbered pins on placement");
        group.addActionListener(event -> groupPorts = group.isSelected());
        edit.add(group);

        JMenu view = bar.add(new JMenu("View"));
        command(view, "Zoom to fit", "ctrl 0", controller::fit);
        view.add("Reset view (Home)").addActionListener(event -> controller.resetView());
        JMenu help = bar.add(new JMenu("Help"));
        help.add("Component guide").addActionListener(event -> JOptionPane.showMessageDialog(this, """
                Buses          Choose 2-32 bits at placement. Bit 0 is first.
                Bus input      Click the value to enter decimal, 0b binary, or 0x hex.
                Bus output     Exposes a bus on a reusable component.
                Displays       BIN, DEC and HEX show unsigned values.
                Splitter       Bus to individual bits. Combiner reverses this.
                Edit menu      Group numbered pins when placing components (A0, A1, ...).

                Feedback       Orange indicates a node hit the per-tick change limit.
                               Change its input or disconnect the loop to retry.
                NOR SR latch   Pulse Set or Reset separately. Both HIGH is invalid.

                Push Button    Hold to drive HIGH. Release to return to LOW.
                LED            Lights when the input is HIGH.
                7-Segment      Active HIGH. Pins a-f run clockwise from the top; g is the middle.
                Buffer         Copies its input. HIGH and LOW are fixed sources.

                Words          Bit 0 is the least significant bit. A inputs precede B inputs.
                Subtractors    A - B - Bin. Bout indicates an unsigned borrow.
                Multiplexer    Select 0 chooses A, 1 chooses B.
                Demultiplexer  Select routes Data to Y0 or Y1.
                Encoder        Use one active input D0-D3. Valid indicates any active input.
                Decoder        A1:A0 selects one of Y0-Y3.
                Comparator     Unsigned four-bit comparison.
                Shifter        Shift one position with zero fill. Right = 1 shifts right.
                               Out is the bit shifted out.
                ALU            Op1:Op0 selects 00 add, 01 subtract, 10 AND, 11 OR.
                               Carry/Borrow is LOW for logic operations. Zero tests the result.

                Component export uses buttons as inputs. Use output terminals for outputs.
                LED and display indicators stay in the project.
                """, "Component guide", JOptionPane.PLAIN_MESSAGE));
        command(help, "Keyboard shortcuts", "F1", () -> JOptionPane.showMessageDialog(this, """
                Ctrl+N / O / S     New / Open / Save
                Ctrl+Shift+S       Save as
                Ctrl+W             Close project
                Ctrl+Z / Y         Undo / Redo
                Ctrl+A / C / V     Select all / Copy / Paste
                Ctrl+D / R         Duplicate / Rotate clockwise
                Ctrl+Shift+Left    Align left edges
                Ctrl+Shift+Up      Align top edges
                Ctrl+G             Toggle grid snapping
                Ctrl+Shift+T       Add note
                F2 or double-click Edit terminal label or note
                Delete             Remove selection or wire branch
                Esc                Cancel connection or rename
                Ctrl+0 / Home      Fit circuit / Reset view

                Middle drag        Pan
                Wheel              Zoom at pointer
                Ctrl / Shift click Toggle / Extend selection
                Click wire         Select branch
                Shift-click wire   Start a branch, then click an input
                Right-click input  Disconnect
                """, "Editor shortcuts", JOptionPane.PLAIN_MESSAGE));
    }

    private void command(JMenu menu, String title, String key, Runnable action) {
        JMenuItem item = menu.add(title);
        item.setAccelerator(KeyStroke.getKeyStroke(key));
        item.addActionListener(e -> {
            finishRename(true);
            action.run();
        });
    }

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

        if (getZoom() < 0.25) return;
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

        var junctions = new java.util.HashSet<com.mongzera.euclasedls.sim.nodes.Node>();
        for (CircuitWire wire : doc.wires()) {
            var points = wire.route(doc.gates());
            var path = new java.awt.geom.Path2D.Double();
            path.moveTo(points.getFirst().x, points.getFirst().y);
            for (Point point : points) path.lineTo(point.x, point.y);
            boolean selected = controller.selectedWire == wire;
            boolean bus = wire.source.outputWidth(wire.output) > 1;
            var pin = wire.source.outputs[wire.source.outputStart(wire.output)];
            Color signal = bus ? CircuitPainter.BUS : CircuitPainter.signal(pin.getState());
            if (wire.isUnstable()) signal = CircuitPainter.UNSTABLE;
            g.setColor(selected ? CircuitPainter.ACCENT : signal);
            g.setStroke(new BasicStroke(selected ? 7f : bus ? 5f : 2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
            Point dot = wire.junction();
            if (!junctions.add(pin)) g.fillOval(dot.x - 5, dot.y - 5, 10, 10);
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
            if (gate.isUnstable()) {
                Rectangle box = gate.bounds();
                g.setColor(CircuitPainter.UNSTABLE);
                g.setStroke(new BasicStroke(3));
                g.drawRoundRect(box.x - 5, box.y - 5, box.width + 10, box.height + 10, 10, 10);
            }
        }
    }
}