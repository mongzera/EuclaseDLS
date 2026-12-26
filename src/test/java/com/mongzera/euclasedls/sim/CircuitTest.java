package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.circuit.Circuit;
import com.mongzera.euclasedls.sim.gates.*;
import com.mongzera.euclasedls.sim.nodes.State;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CircuitTest {
    private Circuit halfAdder() {
        Circuit circuit = new Circuit(2, 2);
        circuit.getInputTerminal(0).setName("A");
        circuit.getInputTerminal(1).setName("B");
        circuit.getOutputTerminal(0).setName("Sum");
        circuit.getOutputTerminal(1).setName("Carry");
        Gate sum = circuit.addGate(new XorGate());
        Gate carry = circuit.addGate(new AndGate());
        for (int i = 0; i < 2; i++) {
            circuit.connect(circuit.getInputTerminal(i), sum.getInputNode(i));
            circuit.connect(circuit.getInputTerminal(i), carry.getInputNode(i));
        }
        circuit.connect(sum.getOutputNode(0), circuit.getOutputTerminal(0));
        circuit.connect(carry.getOutputNode(0), circuit.getOutputTerminal(1));
        return circuit;
    }

    @Test
    void nestedHalfAdderDrivesBothOutputsIndependently() {
        Circuit parent = new Circuit(2, 2);
        Circuit child = parent.addGate(halfAdder());
        Circuit other = halfAdder();
        for (int i = 0; i < 2; i++) {
            parent.connect(parent.getInputTerminal(i), child.getInputNode(i));
            parent.connect(child.getOutputNode(i), parent.getOutputTerminal(i));
        }
        for (int pair : new int[]{0, 1, 3, 2, 0}) {
            int a = pair >> 1;
            int b = pair & 1;
            parent.getInputNode(0).setState((byte) a);
            parent.getInputNode(1).setState((byte) b);
            assertEquals(a ^ b, parent.getOutputNode(0).getState());
            assertEquals(a & b, parent.getOutputNode(1).getState());
            assertEquals(State.OFF, other.getOutputNode(0).getState());
            assertEquals(State.OFF, other.getOutputNode(1).getState());
        }
    }

    @Test
    void synchronizesInitialSignalsAndNormalizesEvents() {
        Circuit circuit = new Circuit(1, 1);
        Gate inverter = circuit.addGate(new NotGate());
        circuit.connect(inverter.getOutputNode(0), circuit.getOutputTerminal(0));
        assertEquals(State.ON, circuit.getOutputNode(0).getState());
        List<Byte> events = new ArrayList<>();
        circuit.getInputNode(0).addNodeStateListener((type, state) -> events.add(state));
        circuit.getInputNode(0).setState((byte) 2);
        circuit.getInputNode(0).setState((byte) -1);
        assertEquals(List.of(State.OFF, State.ON), events);
        circuit.connect(circuit.getInputTerminal(0), inverter.getInputNode(0));
        assertEquals(State.OFF, circuit.getOutputNode(0).getState());
    }

    @Test
    void rejectsInvalidConnectionsAndRecursion() {
        Circuit circuit = new Circuit(1, 1);
        Gate a = circuit.addGate(new NotGate());
        Gate b = circuit.addGate(new NotGate());
        circuit.connect(a.getOutputNode(0), b.getInputNode(0));
        assertThrows(IllegalArgumentException.class, () ->
                circuit.connect(b.getOutputNode(0), a.getInputNode(0)));
        assertThrows(IllegalArgumentException.class, () ->
                circuit.connect(circuit.getInputTerminal(0), b.getInputNode(0)));
        assertThrows(IllegalArgumentException.class, () ->
                circuit.connect(new NotGate().getOutputNode(0), a.getInputNode(0)));
        assertThrows(IllegalArgumentException.class, () ->
                circuit.connect(a.getInputNode(0), b.getOutputNode(0)));
        Circuit child = circuit.addGate(halfAdder());
        assertThrows(IllegalArgumentException.class, () -> child.addGate(circuit));
    }
}
