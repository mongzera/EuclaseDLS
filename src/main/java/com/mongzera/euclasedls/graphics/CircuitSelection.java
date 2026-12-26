package com.mongzera.euclasedls.graphics;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.*;

final class CircuitSelection {

    private final Set<CircuitGate> selected =
            new LinkedHashSet<>();

    private final Set<CircuitGate> marqueeBase =
            new LinkedHashSet<>();

    private final Map<CircuitGate, Point> dragOrigins =
            new LinkedHashMap<>();

    private Point dragStart;

    private Point marqueeStart;
    private Rectangle marquee;

    // --------------------------------------------------
    // Selection
    // --------------------------------------------------

    public boolean contains(CircuitGate gate) {
        return selected.contains(gate);
    }

    public void add(CircuitGate gate) {
        selected.add(gate);
    }

    public void toggle(CircuitGate gate) {
        if (!selected.remove(gate)) {
            selected.add(gate);
        }
    }

    public void selectOnly(CircuitGate gate) {
        selected.clear();
        selected.add(gate);
    }

    public void selectAll(Collection<CircuitGate> gates) {
        selected.clear();
        selected.addAll(gates);
    }

    public void clear() {
        selected.clear();
        endGesture();
    }

    public int size() {
        return selected.size();
    }

    public boolean isEmpty() {
        return selected.isEmpty();
    }

    public Set<CircuitGate> getSelected() {
        return Collections.unmodifiableSet(selected);
    }

    // --------------------------------------------------
    // Group dragging
    // --------------------------------------------------

    public void beginDrag(Point mouse) {

        if (selected.isEmpty()) return;

        dragStart = new Point(mouse);

        dragOrigins.clear();

        for (CircuitGate gate : selected) {
            dragOrigins.put(
                    gate,
                    new Point(gate.x, gate.y)
            );
        }
    }

    public boolean isDragging() {
        return dragStart != null;
    }

    public void dragTo(
            Point mouse,
            int worldWidth,
            int worldHeight
    ) {
        if (!isDragging()) return;

        int dx = mouse.x - dragStart.x;
        int dy = mouse.y - dragStart.y;

        int minDx = Integer.MIN_VALUE;
        int minDy = Integer.MIN_VALUE;

        int maxDx = Integer.MAX_VALUE;
        int maxDy = Integer.MAX_VALUE;

        // Calculate movement limits for the entire group
        for (var entry : dragOrigins.entrySet()) {
            CircuitGate gate = entry.getKey();
            Point origin = entry.getValue();

            minDx = Math.max(minDx, 30 - origin.x);
            minDy = Math.max(minDy, 15 - origin.y);

            maxDx = Math.min(
                    maxDx,
                    worldWidth - gate.width - 20 - origin.x
            );

            maxDy = Math.min(
                    maxDy,
                    worldHeight - gate.height - 14 - origin.y
            );
        }

        dx = Math.max(minDx, Math.min(maxDx, dx));
        dy = Math.max(minDy, Math.min(maxDy, dy));

        for (Map.Entry<CircuitGate, Point> entry
                : dragOrigins.entrySet()) {

            CircuitGate gate = entry.getKey();
            Point origin = entry.getValue();

            gate.x = origin.x + dx;
            gate.y = origin.y + dy;
        }
    }

    // --------------------------------------------------
    // Marquee selection
    // --------------------------------------------------

    public void beginMarquee(Point mouse, boolean additive) {

        marqueeStart = new Point(mouse);
        marquee = new Rectangle(mouse);

        marqueeBase.clear();

        if (additive) {
            marqueeBase.addAll(selected);
        } else {
            selected.clear();
        }
    }

    public boolean isMarqueeSelecting() {
        return marqueeStart != null;
    }

    public Rectangle getMarquee() {
        return marquee == null
                ? null
                : new Rectangle(marquee);
    }

    public void updateMarquee(
            Point mouse,
            Collection<CircuitGate> gates
    ) {
        if (!isMarqueeSelecting()) return;

        marquee.setBounds(
                Math.min(mouse.x, marqueeStart.x),
                Math.min(mouse.y, marqueeStart.y),
                Math.abs(mouse.x - marqueeStart.x),
                Math.abs(mouse.y - marqueeStart.y)
        );

        selected.clear();
        selected.addAll(marqueeBase);

        for (CircuitGate gate : gates) {

            if (marquee.intersects(gate.bounds())) {
                selected.add(gate);
            }
        }
    }

    public boolean isInteracting() {
        return isDragging() || isMarqueeSelecting();
    }

    public void endGesture() {

        dragStart = null;
        dragOrigins.clear();

        marqueeStart = null;
        marquee = null;
        marqueeBase.clear();
    }
}