package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.circuit.*;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Owns the graph and delegates actual signal propagation to NodeLink. */
final class CircuitDocument {
    private final List<CircuitGate> gates = new ArrayList<>();
    private final List<CircuitWire> wires = new ArrayList<>();
    private final Map<Node, NodeLink> nets = new IdentityHashMap<>();

    List<CircuitGate> gates() { return Collections.unmodifiableList(gates); }
    List<CircuitWire> wires() { return Collections.unmodifiableList(wires); }

    CircuitGate add(CircuitGate.Kind kind, int x, int y) {
        return add(kind, null, x, y);
    }

    CircuitGate add(CircuitGate.Kind kind, CircuitDefinition custom, int x, int y) {
        CircuitGate gate = new CircuitGate(kind, custom, x, y);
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
        if (output < 0 || output >= source.outputs.length ||
                input < 0 || input >= target.inputs.length) return "Invalid connection.";
        if (connected(target, input)) return "Disconnect this input first.";
        if (reachable(target, source, new HashSet<>())) return "Feedback loops are disabled for now.";

        Node pin = source.outputs[output];
        NodeLink net = nets.get(pin);
        if (net == null) {
            net = new NodeLink();
            net.addNode(pin);
            nets.put(pin, net);
        }
        net.addNode(target.inputs[input]);
        wires.add(new CircuitWire(source, output, target, input));

        return "Connected.";
    }

    private boolean reachable(CircuitGate from, CircuitGate to, Set<CircuitGate> visited) {
        if (from == to) return true;
        if (!visited.add(from)) return false;
        for (CircuitWire wire : wires) {
            if (wire.source == from && reachable(wire.target, to, visited)) return true;
        }
        return false;
    }

    void disconnect(CircuitGate target, int input) {
        for (CircuitWire wire : new ArrayList<>(wires)) {
            if (wire.target == target && wire.input == input) {
                Node pin = wire.source.outputs[wire.output];
                NodeLink net = nets.get(pin);
                net.removeNode(target.inputs[input]);
                wires.remove(wire);
                if (wires.stream().noneMatch(w -> w.source.outputs[w.output] == pin)) {
                    net.removeNode(pin);
                    nets.remove(pin);
                }
                target.inputs[input].setState(State.OFF);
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
        Map<String, GateDefinition> components = new HashMap<>();
        Map<CircuitGate, String> ids = new IdentityHashMap<>();
        Map<CircuitGate, Integer> pins = new IdentityHashMap<>();
        for (CircuitGate gate : gates) {
            if (gate.kind == CircuitGate.Kind.NOTE || gate.isDisplay()) continue;
            if (gate.isInputTerminal()) {
                pins.put(gate, inputs.size());
                inputs.add(labelFor.apply((TerminalNode) gate.outputs[0]));
                ids.put(gate, CircuitDefinition.INPUT);
            } else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE) {
                String label = labelFor.apply((TerminalNode) gate.inputs[0]);
                if (!connected(gate, 0)) throw new IllegalArgumentException("Connect " + label + " first.");
                pins.put(gate, outputs.size());
                outputs.add(label);
                ids.put(gate, CircuitDefinition.OUTPUT);
            } else {
                String id = "g" + components.size();
                ids.put(gate, id);
                components.put(id, gate.definition);
            }
        }
        if (outputs.isEmpty()) throw new IllegalArgumentException("Add an output terminal first.");
        List<CircuitDefinition.Connection> connections = new ArrayList<>();
        for (CircuitWire wire : wires) {
            if (wire.target.isDisplay()) continue;
            connections.add(new CircuitDefinition.Connection(
                    ids.get(wire.source), pins.getOrDefault(wire.source, wire.output),
                    ids.get(wire.target), pins.getOrDefault(wire.target, wire.input)));
        }
        CircuitDefinition result = new CircuitDefinition(name, inputs, outputs, components, connections);
        result.instantiate(); // Validate the complete graph before exposing it to the palette.
        return result;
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
