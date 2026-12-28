package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.circuit.Bus;
import com.mongzera.euclasedls.sim.gates.*;
import com.mongzera.euclasedls.sim.nodes.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimulationEngineTest {
    private void connect(Node source, Node target) {
        NodeLink link = new NodeLink();
        link.addNode(source);
        link.addNode(target);
    }

    @Test
    void deepChainSettlesBeforeReturningWithoutRecursion() {
        var source = new OutputNode();
        Node tail = source;
        for (int i = 0; i < 20000; i++) {
            var gate = new BufferGate();
            connect(tail, gate.getInputNode(0));
            tail = gate.getOutputNode(0);
        }
        source.setStateOn();
        assertEquals(State.ON, tail.getState());
        source.setStateOff();
        assertEquals(State.OFF, tail.getState());
    }

    @Test
    void fifoDrainsChildrenAfterSiblingsAndPreservesTransitions() {
        var first = new OutputNode();
        var second = new OutputNode();
        var events = new ArrayList<String>();
        first.addNodeStateListener((type, state) -> {
            events.add("A" + state);
            second.setState(state);
        });
        first.addNodeStateListener((type, state) -> events.add("B" + state));
        second.addNodeStateListener((type, state) -> events.add("C" + state));
        events.clear();
        SimulationEngine.tick(() -> {
            first.setStateOn();
            first.setStateOff();
            assertTrue(events.isEmpty());
        });
        assertEquals(List.of("A1", "B1", "A0", "B0", "C1", "C0"), events);
    }

    @Test
    void inverterIsLimitedWhileAnotherBranchFinishesInTheSameTick() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            NotGate inverter = new NotGate();
            Node blocked = inverter.getInputNode(0);
            NodeLink loop = new NodeLink();
            loop.addNode(inverter.getOutputNode(0));
            var stable = new BufferGate();
            int[] changes = {0};
            blocked.addNodeStateListener((type, state) -> {
                if (++changes[0] == SimulationEngine.MAX_CHANGES_PER_NODE) {
                    stable.getInputNode(0).setStateOn();
                }
            });
            changes[0] = 0;
            int count = SimulationEngine.tick(() -> loop.addNode(blocked));
            assertEquals(1, count);
            assertEquals(64, changes[0]);
            assertEquals(State.OFF, blocked.getState());
            assertTrue(blocked.isUnstable());
            assertFalse(stable.getOutputNode(0).isUnstable());
            assertEquals(State.ON, stable.getOutputNode(0).getState());
            loop.removeNode(blocked);
            blocked.setStateOn();
            assertFalse(blocked.isUnstable());
            assertEquals(State.OFF, inverter.getOutputNode(0).getState());
        });
    }

    @Test
    void gatedFeedbackRecoversAndCanBeTriggeredAgain() {
        var nand = new NandGate();
        Node enable = nand.getInputNode(1);
        Node output = nand.getOutputNode(0);
        connect(output, nand.getInputNode(0));
        for (int attempt = 0; attempt < 2; attempt++) {
            assertEquals(1, SimulationEngine.tick(enable::setStateOn));
            assertTrue(output.isUnstable());
            enable.setStateOff();
            assertFalse(output.isUnstable());
            assertEquals(State.ON, output.getState());
            assertEquals(State.ON, nand.getInputNode(0).getState());
        }
    }

    @Test
    void redundantWritesAreFreeAndOnlyTheNextTickCanResume() {
        Node node = new OutputNode();
        assertEquals(1, SimulationEngine.tick(() -> {
            for (int i = 0; i < 100; i++) node.setStateOff();
            for (int i = 0; i < 64; i++) node.toggle();
            assertFalse(node.isUnstable());
            node.toggle();
            node.toggle();
            assertTrue(node.isUnstable());
            assertEquals(State.OFF, node.getState());
        }));
        node.toggle();
        assertFalse(node.isUnstable());
        assertEquals(State.ON, node.getState());
    }

    @Test
    void busWriteUpdatesAllBitsBeforeEvaluation() {
        var xor = new XorGate();
        var transitions = new ArrayList<Byte>();
        xor.getOutputNode(0).addNodeStateListener((type, state) -> transitions.add(state));
        Bus.write(xor.getInputNodes(), 0, 2, 3);
        assertEquals(List.of(State.OFF), transitions);
    }

    @Test
    void failedTickLeavesNoPendingWork() {
        var calls = new ArrayList<Integer>();
        assertThrows(IllegalStateException.class, () -> SimulationEngine.tick(() -> {
            SimulationEngine.schedule(() -> { throw new IllegalStateException(); });
            SimulationEngine.schedule(() -> calls.add(1));
        }));
        SimulationEngine.schedule(() -> calls.add(2));
        assertEquals(List.of(2), calls);
    }
}
