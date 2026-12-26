package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeType;
import com.mongzera.euclasedls.sim.nodes.State;

public class OutputTerminalNode extends TerminalNode {
    public OutputTerminalNode() {
        super(NodeType.RECEIVER);
    }
}
