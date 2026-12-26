package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;

public final class BufferGate extends Gate {
    public BufferGate() {
        super(1, 1);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        outputNodes[0].setState(state);
    }
}
