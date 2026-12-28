package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import java.util.ArrayList;
import java.util.List;

/** Advances a fixed set of live devices. Device state survives rebuilding this list. */
public final class SimulationClock {
    private final List<OscillatorNode> clocks;
    private final List<DelayGate> delays;

    public SimulationClock(List<OscillatorNode> clocks, List<DelayGate> delays) {
        this.clocks = List.copyOf(clocks);
        this.delays = List.copyOf(delays);
    }

    public boolean isActive() {
        return !delays.isEmpty() || clocks.stream().anyMatch(OscillatorNode::isRunning);
    }

    /** Deliver delayed signals before simultaneous oscillator edges, as in the editor. */
    public boolean advance(int millis) {
        if (millis < 0) throw new IllegalArgumentException("Negative elapsed time");
        boolean changed = false;
        List<OscillatorNode> due = new ArrayList<>();
        while (millis > 0) {
            int step = millis;
            for (OscillatorNode clock : clocks) {
                if (clock.isRunning()) step = Math.min(step, clock.millisToEdge());
            }
            changed |= DelayGate.advance(delays, step);
            for (OscillatorNode clock : clocks) {
                if (clock.isRunning() && clock.edgeDue(step)) due.add(clock);
            }
            if (!due.isEmpty()) {
                SimulationEngine.tick(() -> due.forEach(OscillatorNode::advance));
                due.clear();
                changed = true;
            }
            millis -= step;
        }
        return changed;
    }
}
