package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.gates.Gate;
import com.mongzera.euclasedls.sim.nodes.Node;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable logical wiring. Terminal list order defines the external pin indices.
 * Component IDs are local to this definition and independent of terminal labels.
 */
public record CircuitDefinition(String name, List<String> inputs, List<String> outputs,
                                Map<String, GateDefinition> components,
                                List<Connection> connections, List<Integer> inputWidths,
                                List<Integer> outputWidths) implements GateDefinition {
    // Logical indices always address individual bits. Widths group consecutive bits into ports.
    public CircuitDefinition(String name, List<String> inputs, List<String> outputs,
                             Map<String, GateDefinition> components, List<Connection> connections) {
        this(name, inputs, outputs, components, connections,
                java.util.Collections.nCopies(inputs.size(), 1),
                java.util.Collections.nCopies(outputs.size(), 1));
    }

    private static List<Integer> checkedWidths(List<Integer> widths, int count) {
        if (widths.stream().anyMatch(width -> width < 1 || width > Bus.MAX_WIDTH) ||
                widths.stream().mapToLong(Integer::longValue).sum() != count) {
            throw new IllegalArgumentException("Port widths must cover every terminal exactly once");
        }
        return List.copyOf(widths);
    }

    public static final String INPUT = "$input";
    public static final String OUTPUT = "$output";

    /** From a component output (or INPUT) to a component input (or OUTPUT). */
    public record Connection(String source, int output, String target, int input) {}

    public CircuitDefinition {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Missing circuit name");
        inputWidths = checkedWidths(inputWidths, inputs.size());
        outputWidths = checkedWidths(outputWidths, outputs.size());
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        components = Map.copyOf(components);
        connections = List.copyOf(connections);
        for (String id : components.keySet()) {
            if (id.isBlank() || INPUT.equals(id) || OUTPUT.equals(id)) {
                throw new IllegalArgumentException("Invalid component ID: " + id);
            }
        }
    }

    /** Resolve endpoints and validate the wiring through Circuit.connect. */
    @Override
    public Circuit instantiate() {
        Circuit circuit = new Circuit(inputs.size(), outputs.size());
        for (int i = 0; i < inputs.size(); i++) circuit.getInputTerminal(i).setName(inputs.get(i));
        for (int i = 0; i < outputs.size(); i++) circuit.getOutputTerminal(i).setName(outputs.get(i));

        Map<String, Gate> gates = new HashMap<>();
        components.forEach((id, definition) -> gates.put(id, circuit.addGate(definition.instantiate())));
        for (Connection wire : connections) {
            try {
                Node source = INPUT.equals(wire.source())
                        ? circuit.getInputTerminal(wire.output())
                        : component(gates, wire.source()).getOutputNode(wire.output());
                Node target = OUTPUT.equals(wire.target())
                        ? circuit.getOutputTerminal(wire.input())
                        : component(gates, wire.target()).getInputNode(wire.input());
                circuit.connect(source, target);
            } catch (IndexOutOfBoundsException | IllegalArgumentException error) {
                throw new IllegalArgumentException(name + ": invalid " + wire + " (" + error.getMessage() + ")", error);
            }
        }
        return circuit;
    }

    private static Gate component(Map<String, Gate> gates, String id) {
        Gate gate = gates.get(id);
        if (gate == null) throw new IllegalArgumentException("Unknown component: " + id);
        return gate;
    }
}
