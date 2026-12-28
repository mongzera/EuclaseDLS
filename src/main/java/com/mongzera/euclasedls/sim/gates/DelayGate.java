package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.SimulationEngine;
import com.mongzera.euclasedls.sim.nodes.NodeType;
import java.util.ArrayDeque;
import java.util.List;

/** Transport delay. Each input transition is delivered in order, including short pulses. */
public final class DelayGate extends Gate {
    public static final int MAX_MILLIS = 10_000;
    public static final int DEFAULT_MS = 500;
    private record Edge(long time, byte value) {}
    private final ArrayDeque<Edge> pending = new ArrayDeque<>();
    private long now;
    private int delayMillis;

    public DelayGate(int millis) {
        super(1, 1, false);
        delayMillis = validate(millis);
        listenToInputs();
    }

    public static int validate(int millis) {
        if (millis < 1 || millis > MAX_MILLIS)
            throw new IllegalArgumentException("Delay must be 1 to 10000 ms");
        return millis;
    }

    public int delayMillis() { return delayMillis; }

    public void setDelayMillis(int millis) {
        if (delayMillis == millis) return;
        delayMillis = validate(millis);
        pending.clear();
        onStateChange(inputNodes[0].getType(), inputNodes[0].getState());
    }

    @Override public void onStateChange(NodeType type, byte state) {
        byte last = pending.isEmpty() ? outputNodes[0].getState() : pending.getLast().value();
        if (last != state) pending.addLast(new Edge(now + delayMillis, state));
    }

    // Advance all devices to the same instant before propagating any due outputs.
    public static boolean advance(List<DelayGate> gates, int millis) {
        if (millis < 0) throw new IllegalArgumentException("Negative elapsed time");
        boolean changed = false;
        while (!gates.isEmpty()) {
            long next = Long.MAX_VALUE;
            for (DelayGate gate : gates) {
                if (!gate.pending.isEmpty()) next = Math.min(next, gate.pending.getFirst().time() - gate.now);
            }
            int step = (int) Math.min(millis, next);
            for (DelayGate gate : gates) gate.now += step;
            if (next > millis) break;
            millis -= step;
            changed = true;
            SimulationEngine.tick(() -> {
                for (DelayGate gate : gates) {
                    if (!gate.pending.isEmpty() && gate.pending.getFirst().time() == gate.now)
                        gate.outputNodes[0].setState(gate.pending.removeFirst().value());
                }
            });
        }
        return changed;
    }
}
