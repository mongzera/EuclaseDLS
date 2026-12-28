package com.mongzera.euclasedls.sim;

import java.util.ArrayDeque;
import java.util.Objects;

/**
 * A tick includes the initiating writes and all resulting notifications.
 * Only the outermost call drains the queue. The active engine is scoped to
 * the calling thread so nested gates need no global circuit registration.
 * A live graph must be driven by one thread at a time.
 */
public final class SimulationEngine {
    public static final int MAX_CHANGES_PER_NODE = 64;

    private static final ThreadLocal<SimulationEngine> ACTIVE = new ThreadLocal<>();
    private final ArrayDeque<Runnable> pending = new ArrayDeque<>();
    private final Object token = new Object();
    private int suspended;

    private SimulationEngine() {}

    /** Batch simultaneous writes. Returns the number of nodes limited so far. */
    public static int tick(Runnable writes) {
        SimulationEngine engine = ACTIVE.get();
        if (engine != null) {
            writes.run();
            return engine.suspended;
        }
        engine = new SimulationEngine();
        ACTIVE.set(engine);
        try {
            writes.run();
            while (!engine.pending.isEmpty()) engine.pending.removeFirst().run();
            return engine.suspended;
        } finally {
            ACTIVE.remove();
        }
    }

    /** Notifications raised while processing an event always go to the tail. */
    public static void schedule(Runnable event) {
        Objects.requireNonNull(event);
        SimulationEngine engine = ACTIVE.get();
        if (engine == null) tick(event);
        else engine.pending.addLast(event);
    }

    /** Nodes keep this identity, never the queue or other nodes from a previous tick. */
    public static Object tickToken() {
        return ACTIVE.get().token;
    }

    public static void reportSuspension() {
        ACTIVE.get().suspended++;
    }
}
