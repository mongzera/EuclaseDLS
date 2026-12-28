package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.*;
import com.mongzera.euclasedls.sim.gates.Gate;
import com.mongzera.euclasedls.sim.nodes.Node;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.util.List;
import java.util.Objects;

/** Visual placement and references to the real simulation nodes. */
final class CircuitGate {
    enum Kind { INPUT_TERMINAL_NODE, OUTPUT_TERMINAL_NODE, AND, OR, XOR, XNOR, NAND, NOR, NOT, CUSTOM, NOTE,
        BUFFER, HIGH, LOW, BUTTON, LED, SEVEN_SEGMENT, BUS_INPUT, BUS_OUTPUT, BINARY, DECIMAL, HEX }
    static final Font LABEL = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    private static final FontRenderContext METRICS = new FontRenderContext(null, true, true);
    private static int inputTerminalNodeCount;
    private static int outputTerminalNodeCount;

    final Kind kind;
    final GateDefinition definition;
    private Circuit nested;
    final int bits;
    private List<Integer> inputWidths, outputWidths;
    final Node[] inputs;
    final Node[] outputs;
    int width;
    final int height;
    int turns;
    private String note;
    int x, y;

    CircuitGate(Kind kind, CircuitDefinition custom, int x, int y) {
        this(kind, custom, x, y, 0);
    }

    CircuitGate(Kind kind, CircuitDefinition custom, int x, int y, int bits) {
        this.kind = kind;
        this.bits = bits;
        this.x = x;
        this.y = y;
        if (kind == Kind.BUS_INPUT || kind == Kind.BUS_OUTPUT || numerical()) {
            definition = null;
            Bus.checkWidth(bits);
            boolean source = kind == Kind.BUS_INPUT;
            inputs = new Node[source ? 0 : bits];
            outputs = new Node[source ? bits : 0];
            for (int i = 0; i < bits; i++) {
                if (source) outputs[i] = new InputTerminalNode();
                else inputs[i] = new OutputTerminalNode();
            }
            if (source) setLabel("Input " + inputTerminalNodeCount++);
            if (kind == Kind.BUS_OUTPUT) setLabel("Output " + outputTerminalNodeCount++);
            inputWidths = source ? List.of() : List.of(bits);
            outputWidths = source ? List.of(bits) : List.of();
            width = Math.max(172, 56 + (kind == Kind.BINARY ? bits * 10 : 112));
            height = 82;
            return;
        }
        if (bits != 0) throw new IllegalArgumentException("Unexpected bus width");
        if (kind == Kind.NOTE) {
            definition = null;
            inputs = outputs = new Node[0];
            height = 32;
            setLabel("Note");
            return;
        }
        if (kind == Kind.LED || kind == Kind.SEVEN_SEGMENT) {
            definition = null;
            inputs = new Node[kind == Kind.LED ? 1 : 7];
            for (int i = 0; i < inputs.length; i++) inputs[i] = new com.mongzera.euclasedls.sim.nodes.InputNode();
            outputs = new Node[0];
            width = kind == Kind.LED ? 110 : 160;
            height = kind == Kind.LED ? 76 : 226;
            return;
        }
        if (isInputTerminal()) {
            InputTerminalNode node = new InputTerminalNode();
            node.setName((kind == Kind.BUTTON ? "Button " : "Input Terminal ") + inputTerminalNodeCount++);
            inputs = new Node[0];
            outputs = new Node[]{node};
            definition = null;
        } else if (kind == Kind.OUTPUT_TERMINAL_NODE) {
            OutputTerminalNode node = new OutputTerminalNode();
            node.setName("Output Terminal " + outputTerminalNodeCount++);
            inputs = new Node[]{node};
            outputs = new Node[0];
            definition = null;
        } else {
            definition = kind == Kind.CUSTOM ? Objects.requireNonNull(custom)
                    : GateDefinition.Basic.valueOf(kind.name());
            Gate gate = definition.instantiate();
            if (gate instanceof Circuit circuit) nested = circuit;
            inputs = gate.getInputNodes();
            outputs = new Node[gate.getOutputNodeCount()];
            for (int i = 0; i < outputs.length; i++) outputs[i] = gate.getOutputNode(i);
        }
        if (definition instanceof CircuitDefinition circuit) {
            inputWidths = circuit.inputWidths();
            outputWidths = circuit.outputWidths();
            width = Math.max(140, Math.max(textWidth(circuit.name()) + 44,
                    widest(inputLabels()) + widest(outputLabels()) + 80));
            height = 40 + 32 * Math.max(1, Math.max(inputCount(), outputCount()));
        } else {
            width = 110;
            height = 76;
        }
    }

    boolean isUnstable() {
        for (Node node : inputs) if (node.isUnstable()) return true;
        for (Node node : outputs) if (node.isUnstable()) return true;
        return nested != null && nested.isUnstable();
    }

    boolean numerical() { return kind == Kind.BINARY || kind == Kind.DECIMAL || kind == Kind.HEX; }

    int inputCount() { return inputWidths == null ? inputs.length : inputWidths.size(); }
    int outputCount() { return outputWidths == null ? outputs.length : outputWidths.size(); }
    int inputWidth(int i) { return inputWidths == null ? 1 : inputWidths.get(i); }
    int outputWidth(int i) { return outputWidths == null ? 1 : outputWidths.get(i); }

    private static int start(List<Integer> widths, int port) {
        if (widths == null) return port;
        int bit = 0;
        for (int i = 0; i < port; i++) bit += widths.get(i);
        return bit;
    }

    int inputStart(int i) { return start(inputWidths, i); }
    int outputStart(int i) { return start(outputWidths, i); }

    int inputPort(int bit) {
        if (inputWidths == null) return bit;
        for (int i = 0; i < inputCount(); i++) {
            bit -= inputWidth(i);
            if (bit < 0) return i;
        }
        throw new IndexOutOfBoundsException();
    }

    private static List<String> labels(List<String> names, List<Integer> widths) {
        if (widths.size() == names.size()) return names;
        List<String> result = new java.util.ArrayList<>();
        int bit = 0;
        for (int width : widths) {
            String label = names.get(bit);
            if (width > 1) label = label.replaceFirst("(?:\\[0\\]|0)$", "").strip() + " [" + width + "]";
            result.add(label);
            bit += width;
        }
        return result;
    }

    List<String> inputLabels() { return labels(((CircuitDefinition) definition).inputs(), inputWidths); }
    List<String> outputLabels() { return labels(((CircuitDefinition) definition).outputs(), outputWidths); }

    private static int widest(List<String> names) {
        return names.stream().mapToInt(CircuitGate::textWidth).max().orElse(0);
    }

    private static int textWidth(String text) {
        return (int) Math.ceil(LABEL.getStringBounds(text, METRICS).getWidth());
    }

    boolean isInputTerminal() {
        return kind == Kind.INPUT_TERMINAL_NODE || kind == Kind.BUTTON || kind == Kind.BUS_INPUT;
    }

    boolean isDisplay() {
        return numerical() || kind == Kind.LED || kind == Kind.SEVEN_SEGMENT;
    }

    TerminalNode terminal() {
        return switch (kind) {
            case INPUT_TERMINAL_NODE, BUTTON, BUS_INPUT -> (TerminalNode) outputs[0];
            case OUTPUT_TERMINAL_NODE, BUS_OUTPUT -> (TerminalNode) inputs[0];
            default -> null;
        };
    }

    String label() {
        return terminal() == null ? note : terminal().getName();
    }

    void setLabel(String text) {
        if (kind == Kind.NOTE) {
            note = text;
            width = Math.max(60, textWidth(text) + 24);
        } else {
            terminal().setName(text);
        }
    }

    java.awt.geom.AffineTransform transform() {
        var transform = java.awt.geom.AffineTransform.getTranslateInstance(x, y);
        transform.quadrantRotate(turns, width / 2, height / 2);
        return transform;
    }

    Rectangle worldBounds(Rectangle local) {
        return transform().createTransformedShape(local).getBounds();
    }

    Rectangle labelBounds() {
        if (kind == Kind.NOTE) return bounds();
        int center = bits > 0 ? width / 2 : isInputTerminal() ? 40 : 70;
        int size = Math.max(70, textWidth(label()) + 8);
        return worldBounds(new Rectangle(center - size / 2, bits > 0 ? 2 : -6, size, 20));
    }

    Rectangle bounds() { return worldBounds(new Rectangle(0, 0, width, height)); }

    private int pinY(int index, int count) {
        Objects.checkIndex(index, count);
        int top = kind == Kind.CUSTOM ? 32 : 8;
        return top + (2 * index + 1) * (height - top - 8) / (2 * count);
    }

    int inputY(int index) { return pinY(index, inputCount()); }
    int outputY(int index) { return pinY(index, outputCount()); }

    Point worldPoint(int x, int y) {
        Point point = new Point(x, y);
        transform().transform(point, point);
        return point;
    }

    Point inputPoint(int index) { return worldPoint(0, inputY(index)); }
    Point outputPoint(int index) { return worldPoint(width, outputY(index)); }
}
