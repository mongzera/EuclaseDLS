package com.mongzera.euclasedls.graphics;

import java.util.ArrayDeque;

/** Bounded circuit edits. Panning, zooming and live clock edges are outside the history. */
final class EditorHistory {
    private static final int LIMIT = 100;
    private final ArrayDeque<CircuitSnapshot> undo = new ArrayDeque<>();
    private final ArrayDeque<CircuitSnapshot> redo = new ArrayDeque<>();
    private CircuitSnapshot current;

    void reset(CircuitDocument doc) {
        undo.clear();
        redo.clear();
        current = CircuitSnapshot.capture(doc);
    }

    boolean record(CircuitDocument doc) {
        CircuitSnapshot next = CircuitSnapshot.capture(doc);
        if (next.equals(current)) return false;
        undo.push(current);
        if (undo.size() > LIMIT) undo.removeLast();
        current = next;
        redo.clear();
        return true;
    }

    CircuitDocument undo() { return restore(undo, redo); }
    CircuitDocument redo() { return restore(redo, undo); }

    private CircuitDocument restore(ArrayDeque<CircuitSnapshot> from, ArrayDeque<CircuitSnapshot> to) {
        if (from.isEmpty()) return null;
        // Rebuild first so a failed restoration cannot consume a checkpoint.
        CircuitDocument restored = from.peek().rebuild();
        to.push(current);
        current = from.pop();
        return restored;
    }
}
