package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.OutputTerminalNode;
import com.mongzera.euclasedls.sim.gates.*;
import com.mongzera.euclasedls.sim.circuit.InputTerminalNode;
import com.mongzera.euclasedls.sim.nodes.Node;

import java.awt.Point;
import java.awt.Rectangle;

/** Visual placement and references to the real simulation nodes. */
final class CircuitGate {
    enum Kind {INPUT_TERMINAL_NODE, OUTPUT_TERMINAL_NODE, AND, OR, XOR, XNOR, NAND, NOR, NOT }
    static final int WIDTH = 110, HEIGHT = 76;
    final Kind kind;
    final Node[] inputs;
    final Node output;
    int x, y;

    private static int inputTerminalNodeCount = 0;
    private static int outputTerminalNodeCount = 0;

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
            case INPUT_TERMINAL_NODE: {
                InputTerminalNode node = new InputTerminalNode();
                node.setName("Input Terminal " + inputTerminalNodeCount++);
                return new CircuitGate(
                        kind,
                        new Node[]{node},
                        node,
                        x,
                        y
                );
            }
            case OUTPUT_TERMINAL_NODE: {
                OutputTerminalNode node = new OutputTerminalNode();
                node.setName("Output Terminal " + outputTerminalNodeCount++);
                return new CircuitGate(
                        kind,
                        new Node[]{node},
                        node,
                        x,
                        y
                );
            }

            case NOT: {
                NotGate gate = new NotGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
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
            case NAND: {
                NandGate gate = new NandGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
            case NOR: {
                NorGate gate = new NorGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
            case XNOR: {
                XnorGate gate = new XnorGate();
                return new CircuitGate(kind, gate, gate.getOutputNode(0), x, y);
            }
        }
        return null;
    }

    Rectangle bounds() { return new Rectangle(x, y, WIDTH, HEIGHT); }
    Point inputPoint(int index) {
        if (index < 0 || index >= inputs.length) {
            throw new IndexOutOfBoundsException(index);
        }

        if (inputs.length == 1) {
            return new Point(x, y + HEIGHT / 2);
        }

        int spacing = (HEIGHT - 16) / inputs.length;

        return new Point(
                x,
                y + 8 + spacing / 2 + index * spacing
        );
    }
    Point outputPoint() { return new Point(x + WIDTH, y + HEIGHT / 2); }
}
