package com.mongzera.euclasedls.sim.nodes;

import com.mongzera.euclasedls.sim.circuit.InputTerminalNode;

/** Pulse source. Elapsed time is supplied by the caller. */
public final class OscillatorNode extends InputTerminalNode {
    private boolean running = true;
    public static final int MAX_MILLIS = 10_000;
    public static final int DEFAULT_MILLIS = 500;
    private int highMillis = DEFAULT_MILLIS;
    private int lowMillis = DEFAULT_MILLIS;
    private int elapsed;

    public int highMillis() { return highMillis; }
    public int lowMillis() { return lowMillis; }

    public static void validateTiming(int high, int low) {
        if (high < 1 || high > MAX_MILLIS || low < 1 || low > MAX_MILLIS)
            throw new IllegalArgumentException("Clock durations must be 1 to 10000 ms");
    }

    public void setTiming(int high, int low) {
        validateTiming(high, low);
        if (high == highMillis && low == lowMillis) return;
        highMillis = high;
        lowMillis = low;
        elapsed = 0;
    }

    public int millisToEdge() {
        return (getState() == State.ON ? highMillis : lowMillis) - elapsed;
    }

    public boolean edgeDue(int millis) {
        if (millis < 0 || millis > millisToEdge()) throw new IllegalArgumentException("Step crosses a clock edge");
        if (!running) return false;
        elapsed += millis;
        return millisToEdge() == 0;
    }

    public boolean isRunning() {
        return running;
    }

    public void setRunning(boolean running) {
        this.running = running;
        if (!running) {
            elapsed = 0;
            setStateOff();
        }
    }

    public void advance() {
        elapsed = 0;
        if (running) toggle();
    }
}
