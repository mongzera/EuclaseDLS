package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.State;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Owns the graph and delegates actual signal propagation to NodeLink. */
final class CircuitDocument {
    private final List<CircuitGate> gates = new ArrayList<>();
    private final List<CircuitWire> wires = new ArrayList<>();
    private final Map<CircuitGate, NodeLink> nets = new IdentityHashMap<>();

    List<CircuitGate> gates() { return Collections.unmodifiableList(gates); }
    List<CircuitWire> wires() { return Collections.unmodifiableList(wires); }

    CircuitGate add(CircuitGate.Kind kind, int x, int y) {
        CircuitGate gate = CircuitGate.create(kind, x, y);
        for (Node input : gate.inputs) {
            input.setState(State.OFF);
        }
        gates.add(gate);
        return gate;
    }

    boolean connected(CircuitGate target, int input) {
        return wires.stream().anyMatch(w -> w.target == target && w.input == input);
    }

    String connect(CircuitGate source, CircuitGate target, int input) {
        if (!gates.contains(source) || !gates.contains(target)) return "Gate no longer exists.";
        if (connected(target, input)) return "Disconnect this input first.";
        if (reachable(target, source, new HashSet<>())) return "Feedback loops are disabled for now.";

        NodeLink net = nets.get(source);
        if (net == null) {
            net = new NodeLink();
            net.addNode(source.output);
            nets.put(source, net);
        }
        net.addNode(target.inputs[input]);
        wires.add(new CircuitWire(source, target, input));

        // Also works if addNode() does not synchronize newly connected receivers.
        target.inputs[input].setState(source.output.getState());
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
                NodeLink net = nets.get(wire.source);
                net.removeNode(target.inputs[input]);
                wires.remove(wire);
                if (wires.stream().noneMatch(w -> w.source == wire.source)) {
                    net.removeNode(wire.source.output);
                    nets.remove(wire.source);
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

    void clear() {
        for (CircuitGate gate : new ArrayList<>(gates)) remove(gate);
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
