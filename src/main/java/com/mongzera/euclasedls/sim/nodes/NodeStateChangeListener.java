package com.mongzera.euclasedls.sim.nodes;

public interface NodeStateChangeListener {
    void onStateChange(NodeType type, byte state);
}
