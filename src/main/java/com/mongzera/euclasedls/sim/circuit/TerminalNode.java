package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeType;

public abstract class TerminalNode extends Node {
    protected String name;

    public TerminalNode(NodeType type) {
        super(type);
        setStateOff();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}