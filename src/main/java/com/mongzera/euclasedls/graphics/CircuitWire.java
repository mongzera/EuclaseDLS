package com.mongzera.euclasedls.graphics;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.util.List;

/** A visual branch of a simulation net. */
final class CircuitWire {
    final CircuitGate source;
    final CircuitGate target;
    final int output, input;

    CircuitWire(CircuitGate source, int output, CircuitGate target, int input) {
        this.source = source;
        this.output = output;
        this.target = target;
        this.input = input;
    }

    boolean isUnstable() {
        for (int i = 0; i < source.outputWidth(output); i++) {
            if (source.outputs[source.outputStart(output) + i].isUnstable()
                    || target.inputs[target.inputStart(input) + i].isUnstable()) return true;
        }
        return false;
    }

    Point junction() {
        return source.worldPoint(source.width + 22, source.outputY(output));
    }

    // Try a centered elbow, then lanes just outside obstructing components.
    List<Point> route(List<CircuitGate> gates) {
        Point start = source.outputPoint(output);
        Point end = target.inputPoint(input);
        Point a = junction();
        Point b = target.worldPoint(-22, target.inputY(input));
        int mid = a.x + (b.x - a.x) / 2;
        List<Point> best = List.of(start, a, new Point(mid, a.y), new Point(mid, b.y), b, end);
        if (clear(best, gates)) return best;
        for (Point corner : List.of(new Point(a.x, b.y), new Point(b.x, a.y))) {
            var elbow = List.of(start, a, corner, b, end);
            if (clear(elbow, gates)) return elbow;
        }
        double length = Double.POSITIVE_INFINITY;
        for (CircuitGate gate : gates) {
            Rectangle box = gate.bounds();
            for (int y : new int[]{box.y - 20, box.y + box.height + 20}) {
                double cost = Math.abs((double) y - a.y) + Math.abs((double) y - b.y) + Math.abs((double) a.x - b.x);
                if (cost >= length) continue;
                var candidate = List.of(start, a, new Point(a.x, y), new Point(b.x, y), b, end);
                if (clear(candidate, gates)) {
                    best = candidate;
                    length = cost;
                }
            }
            for (int x : new int[]{box.x - 20, box.x + box.width + 20}) {
                double cost = Math.abs((double) x - a.x) + Math.abs((double) x - b.x) + Math.abs((double) a.y - b.y);
                if (cost >= length) continue;
                var candidate = List.of(start, a, new Point(x, a.y), new Point(x, b.y), b, end);
                if (clear(candidate, gates)) {
                    best = candidate;
                    length = cost;
                }
            }
        }
        return best;
    }

    private static boolean clear(List<Point> path, List<CircuitGate> gates) {
        for (CircuitGate gate : gates) {
            Rectangle r = gate.bounds();
            r.grow(6, 6);
            for (int i = 2; i < path.size() - 1; i++) {
                Point a = path.get(i - 1), b = path.get(i);
                if (r.intersectsLine(a.x, a.y, b.x, b.y)) return false;
            }
        }
        return true;
    }

    boolean hit(Point mouse, double tolerance, List<CircuitGate> gates) {
        List<Point> path = route(gates);
        for (int i = 1; i < path.size(); i++) {
            Point a = path.get(i - 1), b = path.get(i);
            if (Line2D.ptSegDist(a.x, a.y, b.x, b.y, mouse.x, mouse.y) <= tolerance) return true;
        }
        return false;
    }
}
