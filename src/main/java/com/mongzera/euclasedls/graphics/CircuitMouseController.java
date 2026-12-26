package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;
import com.mongzera.euclasedls.sim.nodes.State;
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

        mouse = viewport.toWorld(e.getPoint());

        if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
            for (CircuitGate gate : doc.gates().reversed()) {
                if (gate.terminal() != null && gate.labelBounds().contains(mouse)) {
                    selection.endGesture();
                    selection.selectOnly(gate);
                    wireSource = null;
                    canvas.rename(gate);
                    return;
                }
                if (gate.bounds().contains(mouse)) break;
            }
        }

        if (handlePinPress(e)) {
            canvas.repaint();
            return;
        }

        if (SwingUtilities.isLeftMouseButton(e)) {
            handleComponentPress(e);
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

            selection.dragTo(
                    mouse,
                    viewport.getWorldWidth(),
                    viewport.getWorldHeight()
            );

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

        List<CircuitGate> pasted = clipboard.paste(
                doc,
                mouse,
                viewport.getWorldWidth(),
                viewport.getWorldHeight()
        );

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

            for (int i = 0; i < gate.inputs.length; i++) {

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
                for (int i = 0; i < gate.outputs.length; i++) {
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

            gate.inputs[index].setState(
                    gate.inputs[index].getState() == State.ON
                            ? State.OFF
                            : State.ON
            );

            status.accept("Input toggled.");

        } else {

            status.accept(
                    "Connected input: right-click to disconnect."
            );
        }
    }

    // --------------------------------------------------
    // Component interactions
    // --------------------------------------------------

    private void handleComponentPress(MouseEvent e) {

        List<CircuitGate> gates = doc.gates();

        boolean ctrl = e.isControlDown();
        boolean shift = e.isShiftDown();

        for (int k = gates.size() - 1; k >= 0; k--) {

            CircuitGate gate = gates.get(k);

            // Toggle terminals without affecting selection
            if (!ctrl && !shift &&
                    gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE) {

                Rectangle switchBounds = new Rectangle(
                        gate.x + 15,
                        gate.y + 15,
                        50,
                        46
                );

                if (switchBounds.contains(mouse)) {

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

        // Empty canvas: begin rectangular selection
        wireSource = null;

        selection.beginMarquee(
                mouse,
                ctrl || shift
        );

        updateSelectionStatus();
    }

    private void moveGate(CircuitGate gate, int x, int y) {

        gate.x = Math.max(30, Math.min(
                x,
                viewport.getWorldWidth()
                        - gate.width - 20
        ));

        gate.y = Math.max(15, Math.min(
                y,
                viewport.getWorldHeight()
                        - gate.height - 14
        ));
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

    public void addGate(CircuitGate.Kind kind) {

        addGate(kind, null);
    }

    void addGate(CircuitGate.Kind kind, CircuitDefinition custom) {
        Rectangle visible = canvas.getVisibleRect();

        Point center = viewport.toWorld(new Point(
                visible.x + visible.width / 2,
                visible.y + visible.height / 2
        ));

        int offset = (doc.gates().size() % 6) * 12;

        CircuitGate gate = doc.add(
                kind, custom,
                center.x,
                center.y
        );

        moveGate(
                gate,
                center.x - gate.width / 2 + offset,
                center.y - gate.height / 2 + offset
        );

        selection.endGesture();
        selection.selectOnly(gate);

        wireSource = null;

        status.accept("Drag the new gate to position it.");

        canvas.requestFocusInWindow();
        canvas.repaint();
    }

    public void deleteSelection() {

        if (selection.isEmpty()) return;

        int count = selection.size();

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

        status.accept(
                count + (count == 1
                        ? " component deleted."
                        : " components deleted.")
        );

        canvas.repaint();
    }

    public void selectAll() {

        selection.endGesture();
        selection.selectAll(doc.gates());

        updateSelectionStatus();

        canvas.repaint();
    }

    public void cancelWire() {

        wireSource = null;

        selection.endGesture();

        status.accept("Connection cancelled.");

        canvas.repaint();
    }

    public void reset(boolean sample) {

        endPan();

        selection.clear();
        wireSource = null;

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
