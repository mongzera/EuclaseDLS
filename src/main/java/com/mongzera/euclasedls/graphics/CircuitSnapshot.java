package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import java.util.*;

/** A whole document or a selection. Wire indices are local to this snapshot. */
record CircuitSnapshot(List<Placement> gates, List<Wire> wires) {
    record Placement(CircuitGate.Kind kind, int x, int y, String name, CircuitDefinition custom,
                     List<Byte> inputs, int turns, ComponentConfig config) {
        Placement {
            inputs = List.copyOf(inputs);
            if ((kind == CircuitGate.Kind.CUSTOM) != (custom != null))
                throw new IllegalArgumentException("Invalid custom placement");
        }

        CircuitGate place(CircuitDocument doc, int dx, int dy) {
            CircuitGate gate = doc.add(kind, custom, x + dx, y + dy, config.bits());
            gate.turns = Math.floorMod(turns, 4);
            if (gate.label() != null) {
                if (name == null || name.isBlank()) throw new IllegalArgumentException("Missing terminal name");
                gate.setLabel(name);
            }
            config.apply(gate);
            if (inputs.size() != gate.inputs.length) throw new IllegalArgumentException("Wrong input count");
            for (int i = 0; i < gate.inputs.length; i++)
                gate.inputs[i].setState(ComponentConfig.binary(inputs.get(i)));
            return gate;
        }
    }

    record Wire(Integer source, Integer output, Integer target, Integer input) {}

    CircuitSnapshot {
        gates = List.copyOf(gates);
        wires = List.copyOf(wires);
    }

    static CircuitSnapshot capture(CircuitDocument doc) {
        return capture(doc, doc.gates(), 0, 0);
    }

    CircuitDocument rebuild() {
        CircuitDocument doc = new CircuitDocument();
        place(doc, 0, 0);
        return doc;
    }

    static CircuitSnapshot capture(CircuitDocument doc, Collection<CircuitGate> selected, int originX, int originY) {
        Map<CircuitGate, Integer> index = new IdentityHashMap<>();
        List<Placement> gates = new ArrayList<>();
        List<Wire> wires = new ArrayList<>();
        for (CircuitGate gate : selected) {
            index.put(gate, gates.size());
            List<Byte> inputs = new ArrayList<>();
            for (int i = 0; i < gate.inputs.length; i++) {
                // Only manual inputs persist. Reconnecting the internal wires drives the rest.
                inputs.add(doc.connected(gate, gate.inputPort(i)) ? (byte) 0 : gate.inputs[i].getState());
            }
            gates.add(new Placement(gate.kind, gate.x - originX, gate.y - originY, gate.label(),
                    gate.definition instanceof CircuitDefinition custom ? custom : null,
                    inputs, gate.turns, ComponentConfig.capture(gate)));
        }
        for (CircuitWire wire : doc.wires()) {
            Integer from = index.get(wire.source);
            Integer to = index.get(wire.target);
            if (from != null && to != null) wires.add(new Wire(from, wire.output, to, wire.input));
        }
        return new CircuitSnapshot(gates, wires);
    }

    List<CircuitGate> place(CircuitDocument doc, int dx, int dy) {
        List<CircuitGate> placed = new ArrayList<>();
        for (Placement gate : gates) placed.add(gate.place(doc, dx, dy));
        for (Wire wire : wires) {
            if (wire.source == null || wire.target == null || wire.output == null || wire.input == null ||
                    wire.source < 0 || wire.source >= placed.size() || wire.target < 0 || wire.target >= placed.size())
                throw new IllegalArgumentException("Invalid wire endpoint");
            String result = doc.connect(placed.get(wire.source), wire.output, placed.get(wire.target), wire.input);
            if (!"Connected.".equals(result)) throw new IllegalArgumentException(result);
        }
        return placed;
    }
}
