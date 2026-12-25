package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.gates.AndGate;
import com.mongzera.euclasedls.sim.gates.OrGate;
import com.mongzera.euclasedls.sim.nodes.State;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NodeLinkTest {

    @Test
    void testSignalPropagation() {
        OrGate orGate = new OrGate();
        AndGate andGate = new AndGate();
        OrGate orGate1 = new OrGate();

        orGate.getInputNode(0).setState(State.OFF);
        orGate.getInputNode(1).setState(State.OFF);

        andGate.getInputNode(1).setState(State.ON);
        orGate1.getInputNode(1).setState(State.OFF);

        NodeLink link = new NodeLink();

        link.addNode(orGate.getOutputNode(0));
        link.addNode(andGate.getInputNode(0));
        link.addNode(orGate1.getInputNode(0));

        byte[][] testCases = {
                {State.OFF, State.OFF, State.OFF},
                {State.ON,  State.OFF, State.ON},
                {State.ON,  State.ON,  State.ON},
                {State.OFF, State.ON,  State.ON},
                {State.OFF, State.OFF, State.OFF}
        };

        for (int i = 0; i < testCases.length; i++) {
            byte a = testCases[i][0];
            byte b = testCases[i][1];
            byte expected = testCases[i][2];

            orGate.getInputNode(0).setState(a);
            orGate.getInputNode(1).setState(b);

            String message = "Test case " + (i + 1);

            assertAll(
                    message,
                    () -> assertEquals(expected,
                            orGate.getOutputNode(0).getState(),
                            "OR output"),

                    () -> assertEquals(expected,
                            andGate.getOutputNode(0).getState(),
                            "AND output"),

                    () -> assertEquals(expected,
                            orGate1.getOutputNode(0).getState(),
                            "OR 1 output")
            );
        }
    }

    @Test
    void testMultipleEmitters() {
        OrGate emitterA = new OrGate();
        OrGate emitterB = new OrGate();
        OrGate receiver = new OrGate();

        emitterA.getInputNode(1).setState(State.OFF);
        emitterB.getInputNode(1).setState(State.OFF);
        receiver.getInputNode(1).setState(State.OFF);

        NodeLink link = new NodeLink();

        link.addNode(emitterA.getOutputNode(0));
        link.addNode(emitterB.getOutputNode(0));
        link.addNode(receiver.getInputNode(0));

        emitterA.getInputNode(0).setState(State.OFF);
        emitterB.getInputNode(0).setState(State.OFF);

        assertEquals(State.OFF,
                receiver.getOutputNode(0).getState());

        emitterA.getInputNode(0).setState(State.ON);

        assertEquals(State.ON,
                receiver.getOutputNode(0).getState());

        emitterB.getInputNode(0).setState(State.ON);
        emitterA.getInputNode(0).setState(State.OFF);

        // Emitter B is still high
        assertEquals(State.ON,
                receiver.getOutputNode(0).getState());

        // Receiver must not affect either emitter
        assertEquals(State.OFF,
                emitterA.getOutputNode(0).getState());

        emitterB.getInputNode(0).setState(State.OFF);

        // Both emitters are now low
        assertEquals(State.OFF,
                receiver.getOutputNode(0).getState());
    }
}
