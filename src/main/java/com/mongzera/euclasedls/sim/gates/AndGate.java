package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;

public class AndGate extends Gate{
    public AndGate() {
        super(2, 1);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        byte result = (byte) (inputNodes[0].getState() & inputNodes[1].getState());

        outputNodes[0].setState(result);
    }

    public void setLeft(byte state){
        this.inputNodes[0].setState(state);
    }

    public void setRight(byte state){
        this.inputNodes[1].setState(state);
    }
}
