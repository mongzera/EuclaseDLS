package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.TruthTable;
import com.mongzera.euclasedls.sim.nodes.NodeType;

import static com.mongzera.euclasedls.util.MathUtil.clamp;

public class PrimitiveGate extends Gate{

    /**
     * A primitive gate is a basic gate with a truth table defined else where rather than in code
     * @param nInputNode (maximum = 2)
     * @param nOutputNode (maximum = 1)
     */
    private TruthTable truthTable;

    public PrimitiveGate(int nInputNode, int nOutputNode, TruthTable truthTable) {

        super(clamp(nInputNode, 0, 2), clamp(nOutputNode, 1, 1));

        this.truthTable = truthTable;
    }

    @Override
    public void onStateChange(NodeType type, byte state) {

    }
}
