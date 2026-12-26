package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;
import com.mongzera.euclasedls.sim.nodes.State;

public class NandGate extends Gate{
    public NandGate() {
        super(2, 1);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        byte result = (byte) (inputNodes[0].getState() & inputNodes[1].getState());

        outputNodes[0].setState(State.toggle(result));
    }
}

