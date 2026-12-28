package com.mongzera.euclasedls.graphics;

import java.awt.Point;
import java.util.Collection;
import java.util.List;

final class CircuitClipboard {
    private CircuitSnapshot contents = new CircuitSnapshot(List.of(), List.of());

    public boolean isEmpty() { return contents.gates().isEmpty(); }
    public int size() { return contents.gates().size(); }

    public void copy(CircuitDocument doc, Collection<CircuitGate> selected) {
        if (selected.isEmpty()) return;
        int left = selected.stream().mapToInt(gate -> gate.x).min().orElseThrow();
        int top = selected.stream().mapToInt(gate -> gate.y).min().orElseThrow();
        contents = CircuitSnapshot.capture(doc, selected, left, top);
    }

    public List<CircuitGate> paste(CircuitDocument doc, Point position) {
        return contents.place(doc, position.x, position.y);
    }
}
