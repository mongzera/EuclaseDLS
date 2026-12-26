package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;
import com.mongzera.euclasedls.sim.nodes.State;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.Consumer;

public class CircuitMouseController extends MouseAdapter {

    private final CircuitCanvas canvas;
    private final CircuitDocument doc;
    private final CanvasViewport viewport;
    private final Consumer<String> status;

    private final CircuitSelection selection = new CircuitSelection();
    private CircuitGate wireSource;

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

        canvas.requestFocusInWindow();

        if (SwingUtilities.isMiddleMouseButton(e)) {
            beginPan(e);
            return;
        }

        if (panning) return;

        mouse = viewport.toWorld(e.getPoint());

        if (handlePinPress(e)) {
            canvas.repaint();
            return;
        }

        if (SwingUtilities.isLeftMouseButton(e)) {
            handleComponentPress();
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

        if (dragOffset != null && selected != null) {

            moveGate(
                    selected,
                    mouse.x - dragOffset.x,
                    mouse.y - dragOffset.y
            );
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
            dragOffset = null;
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {

        e.consume();

        if (panning || dragOffset != null) return;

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
    // Panning
    // --------------------------------------------------

    private void beginPan(MouseEvent e) {

        panning = true;
        dragOffset = null;

        lastPanPoint = e.getLocationOnScreen();

        canvas.setCursor(Cursor.getPredefinedCursor(
                Cursor.MOVE_CURSOR
        ));
    }

    private void updatePan(MouseEvent e) {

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

            if (mouse.distance(gate.outputPoint()) <= 13 &&
                    SwingUtilities.isLeftMouseButton(e)) {

                wireSource = gate;

                status.accept(
                        "Select an unconnected input."
                );

                return true;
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
                    doc.connect(wireSource, gate, index)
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

            // Toggle terminal unless selecting with modifiers
            if (!ctrl && !shift &&
                    gate.kind == CircuitGate.Kind.TERMINAL_NODE) {

                Rectangle switchBounds = new Rectangle(
                        gate.x + 15,
                        gate.y + 15,
                        50,
                        46
                );

                if (switchBounds.contains(mouse)) {

                    gate.output.toggle();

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

                // Preserve the group when clicking
                // an already selected component.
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

        selection.beginMarquee(mouse, ctrl || shift);
    }

    private void moveGate(CircuitGate gate, int x, int y) {

        gate.x = Math.max(30, Math.min(
                x,
                viewport.getWorldWidth()
                        - CircuitGate.WIDTH - 20
        ));

        gate.y = Math.max(15, Math.min(
                y,
                viewport.getWorldHeight()
                        - CircuitGate.HEIGHT - 14
        ));
    }

    // --------------------------------------------------
    // Editor actions
    // --------------------------------------------------

    public void addGate(CircuitGate.Kind kind) {

        Rectangle visible = canvas.getVisibleRect();

        Point center = viewport.toWorld(new Point(
                visible.x + visible.width / 2,
                visible.y + visible.height / 2
        ));

        int offset = (doc.gates().size() % 6) * 12;

        selected = doc.add(kind, center.x, center.y);

        moveGate(
                selected,
                center.x - CircuitGate.WIDTH / 2 + offset,
                center.y - CircuitGate.HEIGHT / 2 + offset
        );

        wireSource = null;

        status.accept("Drag the new gate to position it.");

        canvas.requestFocusInWindow();
        canvas.repaint();
    }

    public void deleteSelection() {

        if (selected == null) return;

        if (wireSource == selected) {
            wireSource = null;
        }

        doc.remove(selected);

        selected = null;
        dragOffset = null;

        status.accept("Gate deleted.");

        canvas.repaint();
    }

    public void cancelWire() {

        wireSource = null;

        status.accept("Connection cancelled.");

        canvas.repaint();
    }

    public void reset(boolean sample) {

        endPan();

        selected = null;
        wireSource = null;
        dragOffset = null;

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