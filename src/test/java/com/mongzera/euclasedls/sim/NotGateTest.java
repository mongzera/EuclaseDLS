package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.gates.AndGate;
import com.mongzera.euclasedls.sim.gates.NotGate;
import com.mongzera.euclasedls.sim.nodes.State;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class NotGateTest {
    @Test
    public void testNotGate(){
        NotGate notGate = new NotGate();

        notGate.getInputNode(0).setState(State.ON);

        assertEquals(State.OFF, notGate.getOutputNode(0).getState());
    }

    @Test
    public void testNandGate(){
        AndGate andGate = new AndGate();

        andGate.getInputNode(0).setStateOn();
        andGate.getInputNode(1).setStateOn();

        NotGate notGate = new NotGate();

        NodeLink link = new NodeLink();
        link.addNode(andGate.getOutputNode(0));
        link.addNode(notGate.getInputNode(0));


        assertEquals(State.ON, andGate.getOutputNode(0).getState());
        assertEquals(State.ON, notGate.getInputNode(0).getState());
        assertEquals(State.OFF, notGate.getOutputNode(0).getState());
    }
}
