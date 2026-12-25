package com.mongzera.euclasedls.sim.nodes;

public class TerminalNode extends Node{
    public TerminalNode() {
        super(NodeType.EMITTER);
        setState(State.OFF);
    }
}
