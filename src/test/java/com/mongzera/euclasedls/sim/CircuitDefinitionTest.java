package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.circuit.Circuit;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition.Connection;
import com.mongzera.euclasedls.sim.circuit.GateDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.mongzera.euclasedls.persistence.CircuitJson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.*;

import static com.mongzera.euclasedls.sim.circuit.CircuitDefinition.*;
import static com.mongzera.euclasedls.sim.circuit.GateDefinition.Basic.*;
import static org.junit.jupiter.api.Assertions.*;

class CircuitDefinitionTest {
    private static final CircuitDefinition HALF = new CircuitDefinition(
            "Half Adder", List.of("A", "B"), List.of("Sum", "Carry"),
            Map.of("sum", XOR, "carry", AND), List.of(
            new Connection(INPUT, 0, "sum", 0),
            new Connection(INPUT, 1, "sum", 1),
            new Connection(INPUT, 0, "carry", 0),
            new Connection(INPUT, 1, "carry", 1),
            new Connection("sum", 0, OUTPUT, 0),
            new Connection("carry", 0, OUTPUT, 1)));

    private static final CircuitDefinition FULL = new CircuitDefinition(
            "Full Adder", List.of("A", "B", "Cin"), List.of("Sum", "Cout"),
            Map.of("first", HALF, "second", HALF, "combine", OR), List.of(
            new Connection(INPUT, 0, "first", 0),
            new Connection(INPUT, 1, "first", 1),
            new Connection("first", 0, "second", 0),
            new Connection(INPUT, 2, "second", 1),
            new Connection("first", 1, "combine", 0),
            new Connection("second", 1, "combine", 1),
            new Connection("second", 0, OUTPUT, 0),
            new Connection("combine", 0, OUTPUT, 1)));

    private static CircuitDefinition fourBitAdder() {
        Map<String, GateDefinition> components = new HashMap<>();
        List<Connection> wires = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String stage = "bit" + i;
            components.put(stage, FULL);
            wires.add(new Connection(INPUT, i, stage, 0));
            wires.add(new Connection(INPUT, 4 + i, stage, 1));
            wires.add(i == 0 ? new Connection(INPUT, 8, stage, 2)
                    : new Connection("bit" + (i - 1), 1, stage, 2));
            wires.add(new Connection(stage, 0, OUTPUT, i));
        }
        wires.add(new Connection("bit3", 1, OUTPUT, 4));
        return new CircuitDefinition("4-bit Adder",
                List.of("A0", "A1", "A2", "A3", "B0", "B1", "B2", "B3", "Cin"),
                List.of("S0", "S1", "S2", "S3", "Cout"), components, wires);
    }

    private int evaluate(Circuit circuit, int bits) {
        for (int i = 0; i < circuit.getInputNodeCount(); i++) {
            circuit.getInputNode(i).setState((byte) ((bits >> i) & 1));
        }
        int result = 0;
        for (int i = 0; i < circuit.getOutputNodeCount(); i++) {
            result |= circuit.getOutputNode(i).getState() << i;
        }
        return result;
    }

    @Test
    void independentFullAddersPreservePinOrder() {
        Circuit first = FULL.instantiate();
        Circuit second = FULL.instantiate();
        assertEquals("Cin", first.getInputTerminal(2).getName());
        assertEquals("Cout", first.getOutputTerminal(1).getName());
        assertEquals(3, evaluate(second, 7));
        for (int bits = 0; bits < 8; bits++) {
            assertEquals(Integer.bitCount(bits), evaluate(first, bits));
            assertEquals(1, second.getOutputNode(0).getState());
            assertEquals(1, second.getOutputNode(1).getState());
        }
    }

    @Test
    void allFourBitSumsWithCarry() {
        verifyFourBitAdder(fourBitAdder().instantiate());
    }

    @Test
    void nestedJsonRoundTrip(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("adder.json");
        CircuitDefinition original = fourBitAdder();
        CircuitJson.save(file, original);
        CircuitDefinition loaded = CircuitJson.load(file);
        assertEquals(original, loaded);
        verifyFourBitAdder(loaded.instantiate());
    }

    @Test
    void invalidFilesAreRejected(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("bad.json");
        CircuitJson.save(file, HALF);
        String json = Files.readString(file);
        for (String bad : List.of("", "{", "null", json + " garbage",
                json.replace("\"version\": 1", "\"version\": 2"),
                json.replace("\"XOR\"", "\"UNKNOWN\""),
                json.replace("\"id\": \"sum\"", "\"id\": \"carry\""),
                json.replace("\"source\": \"sum\"", "\"source\": \"unknown\""),
                json.replace("\"output\": 0", "\"output\": 99"),
                json.replace("\"input\": 0", "\"input\": null"))) {
            Files.writeString(file, bad);
            assertThrows(IOException.class, () -> CircuitJson.load(file), bad);
        }
    }

    private void verifyFourBitAdder(Circuit adder) {
        for (int bits = 0; bits < 512; bits++) {
            int a = bits & 15;
            int b = (bits >> 4) & 15;
            int carry = bits >> 8;
            assertEquals(a + b + carry, evaluate(adder, bits), a + " + " + b + " + " + carry);
        }
    }

    @Test
    void rejectsInvalidWiring() {
        for (Connection bad : List.of(
                new Connection(INPUT, 0, "missing", 0),
                new Connection(INPUT, 0, "inv", 1),
                new Connection("inv", -1, OUTPUT, 0),
                new Connection("inv", 0, "inv", 0),
                new Connection(OUTPUT, 0, "inv", 0))) {
            CircuitDefinition definition = new CircuitDefinition("Invalid", List.of("A"), List.of("B"),
                    Map.of("inv", NOT), List.of(bad));
            assertThrows(IllegalArgumentException.class, definition::instantiate);
        }
    }

    @Test
    void exportedAddersUseGroupedInputsAndNumberedOutputs() throws IOException {
        for (int width : new int[]{4, 8}) {
            CircuitDefinition definition = CircuitJson.load(
                    Path.of("examples", "components", width + "-bit Adder.json"));
            List<String> inputs = new ArrayList<>();
            List<String> outputs = new ArrayList<>();
            for (int i = 0; i < width; i++) inputs.add("A" + i);
            for (int i = 0; i < width; i++) inputs.add("B" + i);
            for (int i = 0; i < width; i++) outputs.add("Bit " + i);
            inputs.add("Cin");
            outputs.add("Cout");
            assertEquals(inputs, definition.inputs());
            assertEquals(outputs, definition.outputs());

            Circuit adder = definition.instantiate();
            int limit = 1 << width;
            for (int a = 0; a < limit; a++) {
                for (int b = 0; b < limit; b++) {
                    for (int carry = 0; carry <= 1; carry++) {
                        int bits = a | (b << width) | (carry << (2 * width));
                        assertEquals(a + b + carry, evaluate(adder, bits), a + " + " + b + " + " + carry);
                    }
                }
            }
        }
    }
}
