package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.StandardCircuits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class StandardCircuitsTest {
    @Test
    void exportedLibraryComputesEveryInputCombination(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("component.json");
        for (var definition : StandardCircuits.ALL) {
            CircuitJson.save(file, definition);
            var loaded = CircuitJson.load(file);
            assertEquals(definition, loaded);
            var circuit = loaded.instantiate();
            for (int bits = 0; bits < (1 << circuit.getInputNodeCount()); bits++) {
                for (int pin = 0; pin < circuit.getInputNodeCount(); pin++) {
                    circuit.getInputNode(pin).setState((byte) ((bits >> pin) & 1));
                }
                int actual = 0;
                for (int pin = 0; pin < circuit.getOutputNodeCount(); pin++) {
                    actual |= circuit.getOutputNode(pin).getState() << pin;
                }
                assertEquals(expected(definition.name(), bits), actual, definition.name() + " inputs " + bits);
            }
        }
    }

    private int expected(String name, int bits) {
        int a = bits & 15;
        int b = (bits >> 4) & 15;
        return switch (name) {
            case "Half Adder", "Full Adder" -> Integer.bitCount(bits);
            case "Half Subtractor", "Full Subtractor" -> ((bits & 1) - ((bits >> 1) & 1) - (bits >> 2)) & 3;
            case "4-bit Subtractor" -> (a - b - (bits >> 8)) & 31;
            case "8-bit Subtractor" -> ((bits & 255) - ((bits >> 8) & 255) - (bits >> 16)) & 511;
            case "2:1 Multiplexer" -> (bits >> (bits >> 2)) & 1;
            case "1:2 Demultiplexer" -> (bits & 1) << (bits >> 1);
            case "4:2 Encoder" -> (bits == 0 ? 0 : 4) | ((bits & 10) != 0 ? 1 : 0) | ((bits & 12) != 0 ? 2 : 0);
            case "2:4 Decoder" -> 1 << bits;
            case "4-bit Comparator" -> a < b ? 1 : a == b ? 2 : 4;
            case "4-bit Shifter" -> bits < 16 ? a << 1 : (a >> 1) | ((a & 1) << 4);
            case "4-bit ALU" -> {
                int result = switch (bits >> 8) {
                    case 0 -> a + b;
                    case 1 -> (a - b) & 31;
                    case 2 -> a & b;
                    default -> a | b;
                };
                yield result | ((result & 15) == 0 ? 32 : 0);
            }
            default -> throw new AssertionError(name);
        };
    }
}
