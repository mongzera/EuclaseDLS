package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;

import java.awt.Point;
import java.util.*;

final class CircuitClipboard {

    private record GateSnapshot(
            CircuitGate.Kind kind,
            CircuitDefinition custom,
            int x,
            int y,
            byte[] inputStates,
            String terminalName,
            byte terminalState
    ) {}

    private record WireSnapshot(
            int sourceIndex,
            int sourceOutput,
            int targetIndex,
            int targetInput
    ) {}

    private final List<GateSnapshot> gates = new ArrayList<>();
    private final List<WireSnapshot> wires = new ArrayList<>();

    private int width;
    private int height;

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

        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;

        // Calculate the selection bounds
        for (CircuitGate gate : selected) {

            minX = Math.min(minX, gate.x);
            minY = Math.min(minY, gate.y);

            maxX = Math.max(
                    maxX, gate.x + gate.width
            );

            maxY = Math.max(
                    maxY, gate.y + gate.height
            );
        }

        width = maxX - minX;
        height = maxY - minY;

        // Copy selected components
        for (CircuitGate gate : selected) {

            byte[] inputStates = new byte[gate.inputs.length];

            for (int i = 0; i < gate.inputs.length; i++) {

                // Only preserve manually assigned inputs.
                // Connected inputs will be resolved by wires.
                inputStates[i] = doc.connected(gate, i)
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
                    gate.terminal() == null ? null : gate.terminal().getName(),
                    gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE
                            ? gate.outputs[0].getState()
                            : State.OFF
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

    public List<CircuitGate> paste(
            CircuitDocument doc,
            Point position,
            int worldWidth,
            int worldHeight
    ) {
        List<CircuitGate> created = new ArrayList<>();

        if (isEmpty()) return created;

        // Clamp the entire circuit as a group
        int x = Math.max(30, Math.min(
                position.x,
                worldWidth - width - 20
        ));

        int y = Math.max(15, Math.min(
                position.y,
                worldHeight - height - 14
        ));

        // Create independent component instances
        for (GateSnapshot snapshot : gates) {

            CircuitGate gate = doc.add(
                    snapshot.kind(),
                    snapshot.custom(),
                    x + snapshot.x(),
                    y + snapshot.y()
            );

            // Restore manually assigned inputs
            for (int i = 0; i < snapshot.inputStates().length; i++) {

                gate.inputs[i].setState(
                        snapshot.inputStates()[i]
                );
            }

            if (gate.terminal() != null) gate.terminal().setName(snapshot.terminalName());

            // Restore external terminal state
            if (gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE) {

                gate.outputs[0].setState(
                        snapshot.terminalState()
                );
            }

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