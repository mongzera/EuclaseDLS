package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SimulationClockTest {
    @Test
    void advancesWithoutSwingAndRetainsPendingEdgesAcrossEdits() {
        var pulse = new OscillatorNode();
        pulse.setTiming(1, 99);
        var delay = new DelayGate(20);
        var link = new NodeLink();
        link.addNode(pulse);
        link.addNode(delay.getInputNode(0));
        var clock = new SimulationClock(List.of(pulse), List.of(delay));
        assertThrows(IllegalArgumentException.class, () -> clock.advance(-1));
        assertTrue(clock.advance(110));
        assertEquals(0, pulse.getState());
        pulse.setRunning(false);
        var rebuilt = new SimulationClock(List.of(pulse), List.of(delay));
        assertFalse(rebuilt.advance(8));
        assertTrue(rebuilt.advance(1));
        assertEquals(1, delay.getOutputNode(0).getState());
        assertTrue(rebuilt.advance(1));
        assertEquals(0, delay.getOutputNode(0).getState());
    }
}
