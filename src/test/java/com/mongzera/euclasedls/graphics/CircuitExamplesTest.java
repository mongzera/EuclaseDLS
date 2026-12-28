package com.mongzera.euclasedls.graphics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CircuitExamplesTest {
    @Test
    void examplesFitSmallCanvasAndComputeExpectedOutputs() {
        assertEquals(10, CircuitExamples.ALL.size());
        for (var example : CircuitExamples.ALL) {
            var project = example.project(600, 320);
            var view = project.view();
            var doc = project.rebuild();
            for (var gate : doc.gates()) {
                double x = gate.x * view.zoom() + view.offsetX();
                double y = gate.y * view.zoom() + view.offsetY();
                assertTrue(x >= 0 && y >= 0 && x + gate.width * view.zoom() <= 600
                        && y + gate.height * view.zoom() <= 320, example.name());
            }
            if (example.name().equals("Signal Fan-out")) {
                doc.gates().getFirst().inputs[0].toggle();
                assertEquals(1, doc.gates().get(1).outputs[0].getState());
                assertEquals(1, doc.gates().get(2).outputs[0].getState());
                continue;
            }
            var circuit = doc.toDefinition(example.name()).instantiate();
            if (example.name().equals("SR Latch (NOR)")) {
                for (int pin : new int[]{0, 1, 0, 1}) {
                    circuit.getInputNode(pin).setStateOn();
                    circuit.getInputNode(pin).setStateOff();
                    assertEquals(1 - pin, circuit.getOutputNode(0).getState());
                    assertEquals(pin, circuit.getOutputNode(1).getState());
                    assertFalse(circuit.isUnstable());
                }
                continue;
            }
            for (int bits = 0; bits < (1 << circuit.getInputNodeCount()); bits++) {
                for (int i = 0; i < circuit.getInputNodeCount(); i++) {
                    circuit.getInputNode(i).setState((byte) ((bits >> i) & 1));
                }
                int a = bits & 1;
                int b = (bits >> 1) & 1;
                int expected = switch (example.name()) {
                    case "4-bit Bus" -> bits;
                    case "NAND Inverter" -> 1 - a;
                    case "3-bit Parity" -> Integer.bitCount(bits) % 2;
                    case "Half Adder", "Full Adder" -> Integer.bitCount(bits);
                    case "Half Subtractor" -> (a - b) & 3;
                    case "2-to-1 Multiplexer" -> bits < 4 ? a : b;
                    case "1-to-2 Demultiplexer" -> a << b;
                    default -> throw new AssertionError(example.name());
                };
                int actual = 0;
                for (int i = 0; i < circuit.getOutputNodeCount(); i++) {
                    actual |= circuit.getOutputNode(i).getState() << i;
                }
                assertEquals(expected, actual, example.name() + " inputs " + bits);
            }
        }
    }
}
