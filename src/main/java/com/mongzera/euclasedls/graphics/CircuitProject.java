package com.mongzera.euclasedls.graphics;

import com.google.gson.*;
import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import com.mongzera.euclasedls.graphics.CircuitSnapshot.Placement;
import com.mongzera.euclasedls.graphics.CircuitSnapshot.Wire;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Editable workspace. Wires reference placements by their index in drawing order. */
record CircuitProject(View view, CircuitSnapshot circuit) {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT)
            .registerTypeAdapter(CircuitDefinition.class, (JsonSerializer<CircuitDefinition>)
                    (definition, type, context) -> CircuitJson.encode(definition))
            .registerTypeAdapter(CircuitDefinition.class, (JsonDeserializer<CircuitDefinition>)
                    (element, type, context) -> CircuitJson.decode(element.getAsJsonObject()))
            .setPrettyPrinting().create();

    static CircuitProject capture(CircuitDocument doc, View view) {
        return new CircuitProject(view, CircuitSnapshot.capture(doc, doc.gates(), 0, 0));
    }

    CircuitDocument rebuild() {
        CircuitDocument doc = new CircuitDocument();
        circuit.place(doc, 0, 0);
        return doc;
    }

    // Only the file boundary needs the original flat version 1 field layout.
    private record FileV1(int version, View view, List<FileGate> gates, List<Wire> wires) {
        CircuitProject decode() {
            if (version != 1 || view == null || gates == null || wires == null)
                throw new IllegalArgumentException("Expected a version 1 EuclaseDLS project");
            return new CircuitProject(view, new CircuitSnapshot(gates.stream().map(FileGate::decode).toList(), wires));
        }
    }

    private record FileGate(CircuitGate.Kind kind, Integer x, Integer y, String name, CircuitDefinition custom,
                            List<Byte> inputs, Byte switchState, int turns, int bits, long word,
                            Integer highMillis, Integer lowMillis, Integer delayMillis,
                            Double frequencyHz, Integer dutyPercent) {
        static FileGate encode(Placement gate) {
            ComponentConfig config = gate.config();
            Byte state = switch (config) {
                case ComponentConfig.Switch input -> input.switchState();
                case ComponentConfig.Oscillator clock -> clock.switchState();
                default -> null;
            };
            return new FileGate(gate.kind(), gate.x(), gate.y(), gate.name(), gate.custom(), gate.inputs(),
                    state, gate.turns(), config.bits(), config instanceof ComponentConfig.BusPort bus ? bus.word() : 0,
                    config instanceof ComponentConfig.Oscillator clock ? clock.highMillis() : null,
                    config instanceof ComponentConfig.Oscillator clock ? clock.lowMillis() : null,
                    config instanceof ComponentConfig.Delay delay ? delay.delayMillis() : null, null, null);
        }

        Placement decode() {
            if (kind == null || x == null || y == null || inputs == null)
                throw new IllegalArgumentException("Invalid placement");
            ComponentConfig config = switch (kind) {
                case INPUT_TERMINAL_NODE -> new ComponentConfig.Switch(ComponentConfig.binary(switchState));
                case OSCILLATOR_TERMINAL_NODE -> oscillator();
                case DELAY -> new ComponentConfig.Delay(delayMillis == null ? DelayGate.DEFAULT_MS : delayMillis);
                case BUS_INPUT, BUS_OUTPUT, BINARY, DECIMAL, HEX -> new ComponentConfig.BusPort(bits, word);
                default -> ComponentConfig.None.INSTANCE;
            };
            if (config.bits() != bits) throw new IllegalArgumentException("Unexpected bus width");
            return new Placement(kind, x, y, name, custom, inputs, turns, config);
        }

        private ComponentConfig.Oscillator oscillator() {
            byte running = ComponentConfig.binary(switchState);
            if (frequencyHz != null && highMillis == null && lowMillis == null) {
                int duty = dutyPercent == null ? 50 : dutyPercent;
                if (!(frequencyHz >= 0.1 && frequencyHz <= 10) || duty < 1 || duty > 99)
                    throw new IllegalArgumentException("Invalid legacy oscillator timing");
                return new ComponentConfig.Oscillator(running, (int) Math.round(10.0 * duty / frequencyHz),
                        (int) Math.round(10.0 * (100 - duty) / frequencyHz));
            }
            return new ComponentConfig.Oscillator(running, highMillis == null ? OscillatorNode.DEFAULT_MILLIS : highMillis,
                    lowMillis == null ? OscillatorNode.DEFAULT_MILLIS : lowMillis);
        }
    }

    static CircuitProject read(Path path) throws IOException {
        try {
            FileV1 file = JSON.fromJson(Files.readString(path), FileV1.class);
            if (file == null) throw new IOException("Empty file");
            return file.decode();
        } catch (RuntimeException error) {
            throw new IOException("Invalid project: " + error.getMessage(), error);
        }
    }

    void save(Path path) throws IOException {
        Path temp = Files.createTempFile(path.toAbsolutePath().getParent(), ".euclase-", ".tmp");
        try {
            FileV1 file = new FileV1(1, view, circuit.gates().stream().map(FileGate::encode).toList(), circuit.wires());
            Files.writeString(temp, JSON.toJson(file));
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
