package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.gates.*;
import com.mongzera.euclasedls.sim.nodes.State;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GateTest {

    @Test
    void testOrGate() {
        verifyBinaryGate(new OrGate(), 0, 1, 1, 1);
    }

    @Test
    void testNorGate() {
        verifyBinaryGate(new NorGate(), 1, 0, 0, 0);
    }

    @Test
    void testNotGate() {
        verifyUnaryGate(new NotGate(), 1, 0);
    }

    @Test
    void testXnorGate() {
        verifyBinaryGate(new XnorGate(), 1, 0, 0, 1);
    }

    @Test
    void testNandGate() {
        verifyBinaryGate(new NandGate(), 1, 1, 1, 0);
    }

    @Test
    void testAndGate() {
        verifyBinaryGate(new AndGate(), 0, 0, 0, 1);
    }

    @Test
    void testXorGate() {
        verifyBinaryGate(new XorGate(), 0, 1, 1, 0);
    }

    // --------------------------------------------------
    // Binary gate testing
    // --------------------------------------------------

    private void verifyBinaryGate(
            Gate gate,
            int... expected
    ) {
        // Visit every combination and return to the initial
        // state. Only one input changes at each transition.
        int[] sequence = {0b00, 0b01, 0b11, 0b10, 0b00};

        for (int index : sequence) {

            int a = (index >>> 1) & 1;
            int b = index & 1;

            gate.getInputNode(0).setState(
                    a == 1 ? State.ON : State.OFF
            );

            gate.getInputNode(1).setState(
                    b == 1 ? State.ON : State.OFF
            );

            assertEquals(
                    expected[index],
                    gate.getOutputNode(0).getState(),
                    String.format(
                            "%s failed for inputs A=%d, B=%d",
                            gate.getClass().getSimpleName(),
                            a, b
                    )
            );
        }
    }

    // --------------------------------------------------
    // Unary gate testing
    // --------------------------------------------------

    private void verifyUnaryGate(
            Gate gate,
            int... expected
    ) {
        int[] sequence = {0, 1, 0};

        for (int input : sequence) {

            gate.getInputNode(0).setState(
                    input == 1 ? State.ON : State.OFF
            );

            assertEquals(
                    expected[input],
                    gate.getOutputNode(0).getState(),
                    String.format(
                            "%s failed for input A=%d",
                            gate.getClass().getSimpleName(),
                            input
                    )
            );
        }
    }
}