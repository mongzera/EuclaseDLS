package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.gates.AndGate;
import com.mongzera.euclasedls.sim.gates.Gate;
import com.mongzera.euclasedls.sim.gates.OrGate;
import com.mongzera.euclasedls.sim.gates.XorGate;
import com.mongzera.euclasedls.sim.nodes.InputNode;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.TerminalNode;

import java.awt.Point;
import java.awt.Rectangle;

/** Visual placement and references to the real simulation nodes. */
final class CircuitGate {
    enum Kind {TERMINAL_NODE, AND, OR, XOR }
    static final int WIDTH = 110, HEIGHT = 76;
    final Kind kind;
    final Node[] inputs;
    final Node output;
    int x, y;

    private CircuitGate(Kind kind, Gate gate, Node output, int x, int y) {
        this.kind = kind;
        this.inputs = gate.getInputNodes();
        this.output = output;
        this.x = x;
        this.y = y;
    }

    private CircuitGate(Kind kind, Node[] inputs, Node output, int x, int y) {
        this.kind = kind;
        this.inputs = inputs;
        this.output = output;
        this.x = x;
        this.y = y;
    }

    static CircuitGate create(Kind kind, int x, int y) {

        switch (kind){
            case TERMINAL_NODE: {
                TerminalNode node = new TerminalNode();
                return new CircuitGate(
                        kind,
                        new Node[]{node},
                        node,
                        x,
                        y
                );
            }
            case AND: {
                AndGate gate = new AndGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
            case OR: {
                OrGate gate = new OrGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
            case XOR: {
                XorGate gate = new XorGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
        }
        return null;
    }

    Rectangle bounds() { return new Rectangle(x, y, WIDTH, HEIGHT); }
    Point inputPoint(int index) { return new Point(x, y + 23 + index * 30); }
    Point outputPoint() { return new Point(x + WIDTH, y + HEIGHT / 2); }
}
