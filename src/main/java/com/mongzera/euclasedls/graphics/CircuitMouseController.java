package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;
import com.mongzera.euclasedls.sim.circuit.Bus;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class CircuitMouseController extends MouseAdapter {

    private final CircuitCanvas canvas;
    private final CircuitDocument doc;
    private final CanvasViewport viewport;
    private final Consumer<String> status;

    private final CircuitSelection selection = new CircuitSelection();
    private final CircuitClipboard clipboard = new CircuitClipboard();

    private CircuitGate pressedButton;
    CircuitWire selectedWire;
    boolean snap;
    private CircuitGate wireSource;
    private int wireOutput;

    int getWireOutput() { return wireOutput; }

    private Point mouse = new Point();

    private boolean panning;
    private Point lastPanPoint;

    CircuitMouseController(
            CircuitCanvas canvas,
            CircuitDocument doc,
            CanvasViewport viewport,
            Consumer<String> status
    ) {
        this.canvas = canvas;
        this.doc = doc;
        this.viewport = viewport;
        this.status = status;
    }

    public CircuitSelection getSelection() {
        return selection;
    }

    public CircuitGate getWireSource() {
        return wireSource;
    }

    public Point getMouse() {
        return new Point(mouse);
    }

    // --------------------------------------------------
    // Mouse events
    // --------------------------------------------------

    @Override
    public void mousePressed(MouseEvent e) {

        canvas.finishRename(true);
        canvas.requestFocusInWindow();

        if (SwingUtilities.isMiddleMouseButton(e)) {
            beginPan(e);
            return;
        }

        if (panning) return;

        selectedWire = null;
        mouse = viewport.toWorld(e.getPoint());

        if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
            for (CircuitGate gate : doc.gates().reversed()) {
                if (gate.label() != null && gate.labelBounds().contains(mouse)) {
                    selection.endGesture();
                    selection.selectOnly(gate);
                    wireSource = null;
                    canvas.rename(gate);
                    return;
                }
                if (gate.bounds().contains(mouse)) break;
            }
        }

        if (SwingUtilities.isRightMouseButton(e)) {
            for (CircuitGate gate : doc.gates().reversed()) {
                if (!gate.bounds().contains(mouse)) continue;
                if (gate.terminal() instanceof OscillatorNode clock) {
                    editClock(clock);
                    return;
                }
                if (gate.kind == CircuitGate.Kind.DELAY &&
                        gate.worldBounds(new Rectangle(18, 10, 74, 56)).contains(mouse)) {
                    int initial = gate.delayMillis();
                    int chosen = editDelay(initial);
                    if (chosen != initial) {
                        gate.restoreDelay(chosen);
                        canvas.recordEdit();
                        status.accept("Delay set to " + gate.delayMillis() + " ms.");
                    }
                    return;
                }
                break;
            }
        }

        if (handlePinPress(e)) {
            canvas.recordEdit();
            canvas.repaint();
            return;
        }

        if (SwingUtilities.isLeftMouseButton(e)) {
            handleComponentPress(e);
            if (!selection.isInteracting()) canvas.recordEdit();
        }

        canvas.repaint();
    }

    @Override
    public void mouseDragged(MouseEvent e) {

        if (panning) {
            updatePan(e);
            return;
        }

        mouse = viewport.toWorld(e.getPoint());

        if (selection.isDragging()) {

            selection.dragTo(mouse);
            snapGroup();
        } else if (selection.isMarqueeSelecting()) {

            selection.updateMarquee(
                    mouse,
                    doc.gates()
            );

            updateSelectionStatus();
        }

        canvas.repaint();
    }

    @Override
    public void mouseMoved(MouseEvent e) {

        mouse = viewport.toWorld(e.getPoint());

        if (wireSource != null) {
            canvas.repaint();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) releaseButton();

        if (SwingUtilities.isMiddleMouseButton(e)) {
            endPan();
        }

        if (SwingUtilities.isLeftMouseButton(e)) {

            if (selection.isMarqueeSelecting()) {

                mouse = viewport.toWorld(e.getPoint());

                selection.updateMarquee(
                        mouse,
                        doc.gates()
                );

                updateSelectionStatus();
            }

            if (selection.isDragging()) canvas.recordEdit();
            selection.endGesture();
        }

        canvas.repaint();
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {

        e.consume();

        canvas.finishRename(true);
        if (panning || selection.isInteracting()) {
            return;
        }

        mouse = viewport.zoomAt(
                e.getPoint(),
                e.getPreciseWheelRotation()
        );

        status.accept(String.format(
                "Zoom: %.0f%%",
                viewport.getZoom() * 100
        ));
    }

    // --------------------------------------------------
    // Copy & Pasting
    // --------------------------------------------------
    public void copySelection() {

        if (selection.isEmpty()) return;

        clipboard.copy(
                doc,
                selection.getSelected()
        );

        status.accept(
                clipboard.size() + " component(s) copied."
        );
    }

    public void pasteSelection() {

        if (clipboard.isEmpty()) return;

        endPan();
        selection.endGesture();

        selectedWire = null;
        List<CircuitGate> pasted = clipboard.paste(doc, snapped(mouse));
        canvas.recordEdit();

        wireSource = null;

        // Automatically select the pasted circuit
        selection.selectAll(pasted);

        status.accept(
                pasted.size() + " component(s) pasted."
        );

        canvas.repaint();
    }

    // --------------------------------------------------
    // Panning
    // --------------------------------------------------

    private void beginPan(MouseEvent e) {

        panning = true;

        selection.endGesture();

        lastPanPoint = e.getLocationOnScreen();

        canvas.setCursor(Cursor.getPredefinedCursor(
                Cursor.MOVE_CURSOR
        ));

        canvas.repaint();
    }

    private void updatePan(MouseEvent e) {

        if (lastPanPoint == null) return;

        Point current = e.getLocationOnScreen();

        int dx = current.x - lastPanPoint.x;
        int dy = current.y - lastPanPoint.y;

        mouse = viewport.panBy(e.getPoint(), dx, dy);

        lastPanPoint = current;
    }

    private void endPan() {

        panning = false;
        lastPanPoint = null;

        canvas.setCursor(Cursor.getDefaultCursor());
    }

    // --------------------------------------------------
    // Pin interactions
    // --------------------------------------------------

    private boolean handlePinPress(MouseEvent e) {

        List<CircuitGate> gates = doc.gates();

        for (int k = gates.size() - 1; k >= 0; k--) {

            CircuitGate gate = gates.get(k);

            for (int i = 0; i < gate.inputCount(); i++) {

                if (mouse.distance(gate.inputPoint(i)) > 13) {
                    continue;
                }

                if (SwingUtilities.isRightMouseButton(e)) {

                    doc.disconnect(gate, i);

                    status.accept("Input disconnected.");

                } else if (SwingUtilities.isLeftMouseButton(e)) {

                    handleInputPress(gate, i);
                }

                return true;
            }

            if (SwingUtilities.isLeftMouseButton(e)) {
                for (int i = 0; i < gate.outputCount(); i++) {
                    if (mouse.distance(gate.outputPoint(i)) > 13) continue;
                    wireSource = gate;
                    wireOutput = i;
                    status.accept("Select an unconnected input.");
                    return true;
                }
            }
        }

        return false;
    }

    private void handleInputPress(
            CircuitGate gate,
            int index
    ) {
        if (wireSource != null) {

            status.accept(
                    doc.connect(wireSource, wireOutput, gate, index)
            );

            wireSource = null;

        } else if (!doc.connected(gate, index)) {

            if (gate.inputWidth(index) > 1) {
                editWord(gate.inputs, gate.inputStart(index), gate.inputWidth(index));
            } else {
                gate.inputs[gate.inputStart(index)].toggle();
                status.accept("Input toggled.");
            }
        } else {

            status.accept(
                    "Connected input: right-click to disconnect."
            );
        }
    }

    // --------------------------------------------------
    // Component interactions
    // --------------------------------------------------

    private void editWord(Node[] nodes, int start, int width) {
        String value = Long.toString(Bus.read(nodes, start, width));
        while (true) {
            value = JOptionPane.showInputDialog(canvas,
                    "Unsigned " + width + "-bit value (decimal, 0x hex, or 0b binary)", value);
            if (value == null) return;
            try {
                value = value.strip().toLowerCase(java.util.Locale.ROOT);
                int radix = value.startsWith("0x") ? 16 : value.startsWith("0b") ? 2 : 10;
                long parsed = Long.parseLong(radix == 10 ? value : value.substring(2), radix);
                Bus.write(nodes, start, width, parsed);
                status.accept("Bus value: " + parsed);
                return;
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(canvas, "Enter a value from 0 to " + ((1L << width) - 1));
            }
        }
    }

    private void handleComponentPress(MouseEvent e) {

        List<CircuitGate> gates = doc.gates();

        boolean ctrl = e.isControlDown();
        boolean shift = e.isShiftDown();

        for (int k = gates.size() - 1; k >= 0; k--) {

            CircuitGate gate = gates.get(k);

            if (!ctrl && !shift && gate.kind == CircuitGate.Kind.BUS_INPUT &&
                    gate.worldBounds(new Rectangle(15, 24, gate.width - 30, 34)).contains(mouse)) {
                editWord(gate.outputs, 0, gate.bits);
                return;
            }
            // Toggle terminals without affecting selection
            if (!ctrl && !shift &&
                    gate.isInputTerminal() && gate.bits == 0) {

                Rectangle switchBounds = gate.worldBounds(new Rectangle(15, 15, 50, 46));
                if (switchBounds.contains(mouse)) {

                    if (gate.outputs[0] instanceof OscillatorNode clock) {
                        clock.setRunning(!clock.isRunning());
                        status.accept(clock.isRunning() ? "Clock running with a " + (clock.highMillis() + clock.lowMillis()) + " ms cycle." : "Clock paused at LOW.");
                        return;
                    }
                    if (gate.kind == CircuitGate.Kind.BUTTON) {
                        pressedButton = gate;
                        gate.outputs[0].setStateOn();
                        status.accept("Button pressed.");
                        return;
                    }
                    gate.outputs[0].toggle();

                    status.accept("Input toggled.");

                    return;
                }
            }

            if (!gate.bounds().contains(mouse)) {
                continue;
            }

            if (ctrl) {

                selection.toggle(gate);

            } else if (shift) {

                selection.add(gate);

            } else {

                // Clicking an already selected component
                // preserves the entire selection.
                if (!selection.contains(gate)) {
                    selection.selectOnly(gate);
                }

                selection.beginDrag(mouse);
            }

            updateSelectionStatus();

            return;
        }

        for (CircuitWire wire : doc.wires().reversed()) {
            if (!wire.hit(mouse, 6 / viewport.getZoom(), gates)) continue;
            selection.clear();
            if (shift) {
                wireSource = wire.source;
                wireOutput = wire.output;
                status.accept("Branch selected. Click an input to connect.");
            } else {
                selectedWire = wire;
                wireSource = null;
                status.accept("Wire selected. Delete removes this branch; Shift-click starts another.");
            }
            return;
        }

        // Empty canvas: begin rectangular selection
        wireSource = null;

        selection.beginMarquee(
                mouse,
                ctrl || shift
        );

        updateSelectionStatus();
    }

    void resetView() {
        canvas.finishRename(true);
        endPan();
        selection.endGesture();
        mouse = viewport.toScreen(mouse);
        viewport.reset();
        status.accept("View reset. Zoom: 100%");
    }

    private void updateSelectionStatus() {

        int count = selection.size();

        if (count == 0) {

            status.accept("No components selected.");

        } else if (count == 1) {

            status.accept("1 component selected.");

        } else {

            status.accept(count + " components selected.");
        }
    }

    // --------------------------------------------------
    // Editor actions
    // --------------------------------------------------

    private void editClock(OscillatorNode clock) {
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
        if (!confirmTiming("Oscillator timing", panel, high, low)) return;
        clock.setTiming(high.value(), low.value());
        canvas.recordEdit();
        status.accept("Clock set to " + clock.highMillis() + " ms HIGH, " + clock.lowMillis() + " ms LOW.");
    }

    private int editDelay(int initial) {
        var delay = new TimingControl("Delay", initial, DelayGate.MAX_MILLIS);
        return confirmTiming("Signal delay", delay, delay) ? delay.value() : initial;
    }

    private boolean confirmTiming(String title, JPanel panel, TimingControl... controls) {
        while (JOptionPane.showConfirmDialog(canvas, panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (java.util.Arrays.stream(controls).allMatch(TimingControl::validInput)) return true;
            JOptionPane.showMessageDialog(canvas, "Enter a whole number from 1 to 10,000 ms.",
                    title, JOptionPane.WARNING_MESSAGE);
        }
        return false;
    }

    public void addGate(CircuitGate.Kind kind) {

        addGate(kind, null);
    }

    void addGate(CircuitGate.Kind kind, CircuitDefinition custom) {
        place(kind, custom, null, 0);
    }

    void addNote(String text) {
        place(CircuitGate.Kind.NOTE, null, text, 0);
    }

    void place(CircuitGate.Kind kind, CircuitDefinition custom, String note, int bits) {
        canvas.finishRename(true);
        Rectangle visible = canvas.getVisibleRect();

        Point center = viewport.toWorld(new Point(
                visible.x + visible.width / 2,
                visible.y + visible.height / 2
        ));

        int offset = (doc.gates().size() % 6) * 12;

        CircuitGate gate = doc.add(
                kind, custom,
                center.x,
                center.y, bits
        );

        if (note != null) gate.setLabel(note);
        Point location = snapped(new Point(center.x - gate.width / 2 + offset, center.y - gate.height / 2 + offset));
        gate.x = location.x;
        gate.y = location.y;
        selectedWire = null;
        canvas.recordEdit();

        selection.endGesture();
        selection.selectOnly(gate);

        wireSource = null;

        status.accept("Drag the new gate to position it.");

        canvas.requestFocusInWindow();
        canvas.repaint();
    }

    public void deleteSelection() {
        if (selectedWire != null) {
            doc.disconnect(selectedWire.target, selectedWire.input);
            selectedWire = null;
            canvas.recordEdit();
            status.accept("Wire deleted.");
            return;
        }

        if (selection.isEmpty()) return;

        int count = selection.size();
        if (!canvas.confirmDelete(count)) return;

        // Copy the selected components before modifying
        // the circuit document.
        for (CircuitGate gate :
                new ArrayList<>(selection.getSelected())) {

            if (wireSource == gate) {
                wireSource = null;
            }

            doc.remove(gate);
        }

        selection.clear();
        canvas.recordEdit();

        status.accept(
                count + (count == 1
                        ? " component deleted."
                        : " components deleted.")
        );

        canvas.repaint();
    }

    public void selectAll() {
        selectedWire = null;

        selection.endGesture();
        selection.selectAll(doc.gates());

        updateSelectionStatus();

        canvas.repaint();
    }

    public void cancelWire() {
        selectedWire = null;

        wireSource = null;

        selection.endGesture();

        status.accept("Connection cancelled.");

        canvas.repaint();
    }

    void releaseButton() {
        if (pressedButton == null) return;
        pressedButton.outputs[0].setStateOff();
        pressedButton = null;
        canvas.updateStability();
        status.accept("Button released.");
        canvas.repaint();
    }

    void clearInteraction() {
        releaseButton();
        endPan();
        selection.clear();
        selectedWire = null;
        wireSource = null;
    }

    private Point snapped(Point p) {
        if (!snap) return p;
        return new Point((int) Math.round(p.x / 20.0) * 20, (int) Math.round(p.y / 20.0) * 20);
    }

    private void snapGroup() {
        if (!snap || selection.isEmpty()) return;
        var first = selection.getSelected().iterator().next();
        Point p = snapped(new Point(first.x, first.y));
        int dx = p.x - first.x, dy = p.y - first.y;
        for (CircuitGate gate : selection.getSelected()) {
            gate.x += dx;
            gate.y += dy;
        }
    }

    void duplicate() {
        if (selection.isEmpty()) return;
        var copy = new CircuitClipboard();
        copy.copy(doc, selection.getSelected());
        int x = selection.getSelected().stream().mapToInt(g -> g.x).min().orElseThrow();
        int y = selection.getSelected().stream().mapToInt(g -> g.y).min().orElseThrow();
        clearInteraction();
        selection.selectAll(copy.paste(doc, snapped(new Point(x + 40, y + 40))));
        canvas.recordEdit();
    }

    void rotate() {
        for (CircuitGate gate : selection.getSelected()) gate.turns = (gate.turns + 1) % 4;
        canvas.recordEdit();
    }

    void align(boolean left) {
        if (selection.size() < 2) return;
        Rectangle anchor = selection.getSelected().iterator().next().bounds();
        for (CircuitGate gate : selection.getSelected()) {
            if (left) gate.x += anchor.x - gate.bounds().x;
            else gate.y += anchor.y - gate.bounds().y;
        }
        canvas.recordEdit();
    }

    void fit() {
        if (doc.gates().isEmpty()) {
            resetView();
            return;
        }
        Rectangle area = doc.gates().getFirst().bounds();
        for (CircuitGate gate : doc.gates()) {
            area.add(gate.bounds());
            if (gate.label() != null) area.add(gate.labelBounds());
        }
        Point cursor = viewport.toScreen(mouse);
        viewport.fit(area);
        mouse = viewport.toWorld(cursor);
        status.accept("Circuit fitted to canvas.");
    }

    public void reset(boolean sample) {
        releaseButton();
        selectedWire = null;

        endPan();

        selection.clear();
        wireSource = null;

        resetView();
        if (sample) {
            doc.sample();
        } else {
            doc.clear();
        }

        status.accept(
                sample ? "Example loaded." : "Empty circuit."
        );

        canvas.repaint();
    }
}
