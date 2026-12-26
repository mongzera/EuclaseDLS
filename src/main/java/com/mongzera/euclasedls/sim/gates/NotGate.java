package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;
import com.mongzera.euclasedls.sim.nodes.State;

public class NotGate extends Gate{
    public NotGate() {
        super(1, 1);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        if(type == NodeType.RECEIVER){
            this.getOutputNode(0).setState(State.toggle(state));
        }
    }
}
