package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.SimulationClock;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.circuit.*;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Owns the graph and delegates actual signal propagation to NodeLink. */
final class CircuitDocument {
    private final List<CircuitGate> gates = new ArrayList<>();
    private final List<CircuitWire> wires = new ArrayList<>();
    private final Map<Node, NodeLink> nets = new IdentityHashMap<>();

    SimulationClock simulationClock() {
        List<OscillatorNode> clocks = new ArrayList<>();
        List<DelayGate> delays = new ArrayList<>();
        for (CircuitGate gate : gates) {
            gate.collectDelays(delays);
            if (gate.terminal() instanceof OscillatorNode clock) clocks.add(clock);
        }
        return new SimulationClock(clocks, delays);
    }

    List<CircuitGate> gates() { return Collections.unmodifiableList(gates); }
    List<CircuitWire> wires() { return Collections.unmodifiableList(wires); }

    CircuitGate add(CircuitGate.Kind kind, int x, int y) {
        return add(kind, null, x, y);
    }

    CircuitGate add(CircuitGate.Kind kind, CircuitDefinition custom, int x, int y) {
        return add(kind, custom, x, y, 0);
    }

    CircuitGate add(CircuitGate.Kind kind, CircuitDefinition custom, int x, int y, int bits) {
        CircuitGate gate = new CircuitGate(kind, custom, x, y, bits);
        gates.add(gate);
        return gate;
    }

    boolean connected(CircuitGate target, int input) {
        return wires.stream().anyMatch(w -> w.target == target && w.input == input);
    }

    String connect(CircuitGate source, CircuitGate target, int input) {
        return connect(source, 0, target, input);
    }

    String connect(CircuitGate source, int output, CircuitGate target, int input) {
        if (!gates.contains(source) || !gates.contains(target)) return "Gate no longer exists.";
        if (output < 0 || output >= source.outputCount() ||
                input < 0 || input >= target.inputCount()) return "Invalid connection.";
        int width = source.outputWidth(output);
        if (width != target.inputWidth(input))
            return "Width mismatch: " + width + " bits to " + target.inputWidth(input) + " bits.";
        if (connected(target, input)) return "Disconnect this input first.";

        for (int bit = 0; bit < width; bit++) {
            Node pin = source.outputs[source.outputStart(output) + bit];
            NodeLink net = nets.computeIfAbsent(pin, emitter -> {
                NodeLink link = new NodeLink();
                link.addNode(emitter);
                return link;
            });
            net.addNode(target.inputs[target.inputStart(input) + bit]);
        }
        wires.add(new CircuitWire(source, output, target, input));

        return "Connected.";
    }

    void disconnect(CircuitGate target, int input) {
        for (CircuitWire wire : new ArrayList<>(wires)) {
            if (wire.target == target && wire.input == input) {
                wires.remove(wire);
                for (int bit = 0; bit < target.inputWidth(input); bit++) {
                    Node pin = wire.source.outputs[wire.source.outputStart(wire.output) + bit];
                    Node receiver = target.inputs[target.inputStart(input) + bit];
                    NodeLink net = nets.get(pin);
                    net.removeNode(receiver);
                    if (net.getNodes().size() == 1) {
                        net.removeNode(pin);
                        nets.remove(pin);
                    }
                    receiver.setState(State.OFF);
                }
                return;
            }
        }
    }

    void remove(CircuitGate gate) {
        for (CircuitWire wire : new ArrayList<>(wires)) {
            if (wire.source == gate || wire.target == gate)
                disconnect(wire.target, wire.input);
        }
        gates.remove(gate);
    }

    // Adopt the already validated graph without reconnecting its live nodes.
    void replaceWith(CircuitDocument loaded) {
        gates.clear();
        wires.clear();
        nets.clear();
        gates.addAll(loaded.gates);
        wires.addAll(loaded.wires);
        nets.putAll(loaded.nets);
    }

    void clear() {
        for (CircuitGate gate : new ArrayList<>(gates)) remove(gate);
    }

    /** Pin order follows insertion order, independent of layout and selection. */
    CircuitDefinition toDefinition(String name) {
        return toDefinition(name, TerminalNode::getName);
    }

    CircuitDefinition toDefinition(String name, Function<TerminalNode, String> labelFor) {
        List<String> inputs = new ArrayList<>();
        List<String> outputs = new ArrayList<>();
        List<Integer> inputWidths = new ArrayList<>(), outputWidths = new ArrayList<>();
        Map<String, GateDefinition> components = new HashMap<>();
        Map<CircuitGate, String> ids = new IdentityHashMap<>();
        Map<CircuitGate, Integer> pins = new IdentityHashMap<>();
        for (CircuitGate gate : gates) {
            if (gate.kind == CircuitGate.Kind.NOTE || gate.isDisplay()) continue;
            if (gate.isInputTerminal()) {
                pins.put(gate, inputs.size());
                inputWidths.add(gate.outputWidth(0));
                addLabels(inputs, labelFor.apply(gate.terminal()), gate.outputWidth(0));
                ids.put(gate, CircuitDefinition.INPUT);
            } else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE || gate.kind == CircuitGate.Kind.BUS_OUTPUT) {
                String label = labelFor.apply((TerminalNode) gate.inputs[0]);
                if (!connected(gate, 0)) throw new IllegalArgumentException("Connect " + label + " first.");
                pins.put(gate, outputs.size());
                outputWidths.add(gate.inputWidth(0));
                addLabels(outputs, label, gate.inputWidth(0));
                ids.put(gate, CircuitDefinition.OUTPUT);
            } else {
                String id = "g" + components.size();
                ids.put(gate, id);
                components.put(id, gate.exportDefinition());
            }
        }
        if (outputs.isEmpty()) throw new IllegalArgumentException("Add an output terminal first.");
        List<CircuitDefinition.Connection> connections = new ArrayList<>();
        for (CircuitWire wire : wires) {
            if (wire.target.isDisplay()) continue;
            int from = pins.getOrDefault(wire.source, wire.source.outputStart(wire.output));
            int to = pins.getOrDefault(wire.target, wire.target.inputStart(wire.input));
            for (int bit = 0; bit < wire.source.outputWidth(wire.output); bit++) {
                connections.add(new CircuitDefinition.Connection(ids.get(wire.source), from + bit,
                        ids.get(wire.target), to + bit));
            }
        }
        CircuitDefinition result = new CircuitDefinition(name, inputs, outputs, components, connections,
                inputWidths, outputWidths);
        result.instantiate(); // Validate the complete graph before exposing it to the palette.
        return result;
    }

    private static void addLabels(List<String> labels, String name, int width) {
        for (int bit = 0; bit < width; bit++) labels.add(width == 1 ? name : name + "[" + bit + "]");
    }

    void sample() {
        clear();
        CircuitGate source = add(CircuitGate.Kind.OR, 180, 240);
        CircuitGate and = add(CircuitGate.Kind.AND, 480, 150);
        CircuitGate or = add(CircuitGate.Kind.OR, 480, 330);
        and.inputs[1].setState(State.ON);
        connect(source, and, 0);
        connect(source, or, 0);
    }
}
