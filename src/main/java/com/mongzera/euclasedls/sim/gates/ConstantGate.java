package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;
import com.mongzera.euclasedls.sim.nodes.State;

public final class ConstantGate extends Gate {
    public ConstantGate(boolean high) {
        super(0, 1);
        outputNodes[0].setState(high ? State.ON : State.OFF);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        // Fixed sources have no input listeners.
    }
}
