package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.Bus;

import java.awt.Point;
import java.util.*;

final class CircuitClipboard {

    private record GateSnapshot(
            CircuitGate.Kind kind,
            CircuitDefinition custom,
            int x,
            int y,
            byte[] inputStates,
            String label,
            int turns,
            int bits, long word,
            Byte terminalState, Integer highMillis, Integer lowMillis, Integer delayMillis
    ) {}

    private record WireSnapshot(
            int sourceIndex,
            int sourceOutput,
            int targetIndex,
            int targetInput
    ) {}

    private final List<GateSnapshot> gates = new ArrayList<>();
    private final List<WireSnapshot> wires = new ArrayList<>();


    public boolean isEmpty() {
        return gates.isEmpty();
    }

    public int size() {
        return gates.size();
    }

    // --------------------------------------------------
    // Copy
    // --------------------------------------------------

    public void copy(
            CircuitDocument doc,
            Collection<CircuitGate> selected
    ) {
        if (selected.isEmpty()) return;

        gates.clear();
        wires.clear();

        Map<CircuitGate, Integer> indices =
                new IdentityHashMap<>();

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;

        for (CircuitGate gate : selected) {
            minX = Math.min(minX, gate.x);
            minY = Math.min(minY, gate.y);
        }

        // Copy selected components
        for (CircuitGate gate : selected) {

            byte[] inputStates = new byte[gate.inputs.length];

            for (int i = 0; i < gate.inputs.length; i++) {

                // Only preserve manually assigned inputs.
                // Connected inputs will be resolved by wires.
                inputStates[i] = doc.connected(gate, gate.inputPort(i))
                        ? State.OFF
                        : gate.inputs[i].getState();
            }

            indices.put(gate, gates.size());

            gates.add(new GateSnapshot(
                    gate.kind,
                    gate.definition instanceof CircuitDefinition custom ? custom : null,
                    gate.x - minX,
                    gate.y - minY,
                    inputStates,
                    gate.label(), gate.turns, gate.bits,
                    gate.kind == CircuitGate.Kind.BUS_INPUT ? Bus.read(gate.outputs, 0, gate.bits) : 0,
                    gate.switchState(), gate.highMillis(), gate.lowMillis(), gate.delayMillis()
            ));
        }

        // Copy internal connections
        for (CircuitWire wire : doc.wires()) {

            Integer source = indices.get(wire.source);
            Integer target = indices.get(wire.target);

            if (source == null || target == null) {
                continue;
            }

            wires.add(new WireSnapshot(
                    source,
                    wire.output,
                    target,
                    wire.input
            ));
        }
    }

    // --------------------------------------------------
    // Paste
    // --------------------------------------------------

    public List<CircuitGate> paste(CircuitDocument doc, Point position) {
        List<CircuitGate> created = new ArrayList<>();
        // Create independent component instances
        for (GateSnapshot snapshot : gates) {

            CircuitGate gate = doc.add(
                    snapshot.kind(),
                    snapshot.custom(),
                    position.x + snapshot.x(),
                    position.y + snapshot.y(), snapshot.bits()
            );

            // Restore manually assigned inputs
            for (int i = 0; i < snapshot.inputStates().length; i++) {

                gate.inputs[i].setState(
                        snapshot.inputStates()[i]
                );
            }

            gate.restoreTiming(snapshot.highMillis(), snapshot.lowMillis());
            gate.restoreDelay(snapshot.delayMillis());
            gate.turns = snapshot.turns();
            if (snapshot.label() != null) gate.setLabel(snapshot.label());

            if (gate.kind == CircuitGate.Kind.BUS_INPUT) Bus.write(gate.outputs, 0, gate.bits, snapshot.word());

            // Restore external terminal state
            if (snapshot.terminalState() != null) gate.restoreSwitch(snapshot.terminalState());

            created.add(gate);
        }

        // Reconstruct connections using the new instances
        for (WireSnapshot wire : wires) {

            doc.connect(
                    created.get(wire.sourceIndex()),
                    wire.sourceOutput(),
                    created.get(wire.targetIndex()),
                    wire.targetInput()
            );
        }

        return created;
    }
}