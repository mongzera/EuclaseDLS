package com.mongzera.euclasedls.graphics;

import com.google.gson.*;
import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.Bus;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Editable workspace. Wires reference placements by their index in drawing order. */
record CircuitProject(int version, View view, List<Placement> gates, List<Wire> wires) {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT)
            .registerTypeAdapter(CircuitDefinition.class, (JsonSerializer<CircuitDefinition>)
                    (definition, type, context) -> CircuitJson.encode(definition))
            .registerTypeAdapter(CircuitDefinition.class, (JsonDeserializer<CircuitDefinition>)
                    (element, type, context) -> CircuitJson.decode(element.getAsJsonObject()))
            .setPrettyPrinting().create();

    record Placement(CircuitGate.Kind kind, Integer x, Integer y, String name,
                     CircuitDefinition custom, List<Byte> inputs, Byte switchState, int turns, int bits, long word) {}

    record Wire(Integer source, Integer output, Integer target, Integer input) {}

    CircuitProject {
        if (version != 1 || view == null || gates == null || wires == null) {
            throw new IllegalArgumentException("Expected a version 1 EuclaseDLS project");
        }
        gates = List.copyOf(gates);
        wires = List.copyOf(wires);
    }

    static CircuitProject capture(CircuitDocument doc, View view) {
        Map<CircuitGate, Integer> index = new IdentityHashMap<>();
        List<Placement> gates = new ArrayList<>();
        List<Wire> wires = new ArrayList<>();
        for (CircuitGate gate : doc.gates()) {
            index.put(gate, gates.size());
            List<Byte> inputs = new ArrayList<>();
            for (int i = 0; i < gate.inputs.length; i++) {
                // Driven values are recomputed when the wires are restored.
                inputs.add(doc.connected(gate, gate.inputPort(i)) ? (byte) 0 : gate.inputs[i].getState());
            }
            gates.add(new Placement(gate.kind, gate.x, gate.y,
                    gate.label(),
                    gate.definition instanceof CircuitDefinition custom ? custom : null,
                    List.copyOf(inputs), gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE
                            ? gate.outputs[0].getState() : null, gate.turns, gate.bits,
                    gate.kind == CircuitGate.Kind.BUS_INPUT ? Bus.read(gate.outputs, 0, gate.bits) : 0));
        }
        for (CircuitWire wire : doc.wires()) {
            wires.add(new Wire(index.get(wire.source), wire.output, index.get(wire.target), wire.input));
        }
        return new CircuitProject(1, view, gates, wires);
    }

    private static byte binary(Byte value) {
        if (value == null || (value != 0 && value != 1)) throw new IllegalArgumentException("Invalid signal");
        return value;
    }

    CircuitDocument rebuild() {
        CircuitDocument doc = new CircuitDocument();
        for (Placement part : gates) {
            if (part.kind == null || part.x == null || part.y == null || part.inputs == null ||
                    (part.kind == CircuitGate.Kind.CUSTOM) != (part.custom != null)) {
                throw new IllegalArgumentException("Invalid placement");
            }
            CircuitGate gate = doc.add(part.kind, part.custom, part.x, part.y, part.bits);
            gate.turns = Math.floorMod(part.turns, 4);
            if (gate.label() != null) {
                if (part.name == null || part.name.isBlank()) throw new IllegalArgumentException("Missing terminal name");
                gate.setLabel(part.name);
            }
            if (part.kind == CircuitGate.Kind.BUS_INPUT) Bus.write(gate.outputs, 0, gate.bits, part.word);
            if (part.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE) {
                gate.outputs[0].setState(binary(part.switchState));
            }
            if (part.inputs.size() != gate.inputs.length) throw new IllegalArgumentException("Wrong input count");
            for (int i = 0; i < gate.inputs.length; i++) gate.inputs[i].setState(binary(part.inputs.get(i)));
        }
        List<CircuitGate> placed = doc.gates();
        for (Wire wire : wires) {
            if (wire.source == null || wire.target == null || wire.output == null || wire.input == null ||
                    wire.source < 0 || wire.source >= placed.size() || wire.target < 0 || wire.target >= placed.size()) {
                throw new IllegalArgumentException("Invalid wire endpoint");
            }
            String result = doc.connect(placed.get(wire.source), wire.output, placed.get(wire.target), wire.input);
            if (!"Connected.".equals(result)) throw new IllegalArgumentException(result);
        }
        return doc;
    }

    static CircuitProject read(Path path) throws IOException {
        try {
            CircuitProject project = JSON.fromJson(Files.readString(path), CircuitProject.class);
            if (project == null) throw new IllegalArgumentException("Empty file");
            return project;
        } catch (RuntimeException error) {
            throw new IOException("Invalid project: " + error.getMessage(), error);
        }
    }

    void save(Path path) throws IOException {
        Path temp = Files.createTempFile(path.toAbsolutePath().getParent(), ".euclase-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(this));
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
